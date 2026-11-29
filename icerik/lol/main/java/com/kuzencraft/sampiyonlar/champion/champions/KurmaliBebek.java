package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Alan;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kurmalı Bebek (Kurmalı Bebek esinli): pirinç dişlilerle çalışan kurmalı bir bebek; büyüsünü yanında süzülen Top'a yaptırır.
 * <ul>
 *   <li>Pasif – Kurgu: normal vuruşlar ek büyü hasarı verir; aynı hedefe art arda vuruşlar daha çok vurur (en çok 2 yığın).</li>
 *   <li>Top: yetenekler Top'un bulunduğu yerde çalışır. Top yerde durur, ya da sana / bir dosta bağlıdır; çok uzaklaşırsan
 *       sana döner.</li>
 *   <li>1 – Komut: Saldırı: Top nişangahtaki yere uçar; yolundakilere ve vardığı yerin çevresine büyü hasarı.</li>
 *   <li>2 – Komut: Ahenksizlik: Top'un çevresinde elektrik patlaması ve 3 sn alan (dostlar hızlanır, düşmanlar yavaşlar).</li>
 *   <li>3 – Komut: Koruma: Top bir dosta (ya da sana) uçar, kalkan verir ve ona bağlanır (bağlı olduğu birime zırh/büyü direnci).</li>
 *   <li>4 – Komut: Şok Dalgası: kısa bir hazırlıktan sonra Top çevresindeki düşmanları hasar verip sersemletir ve Top'a çeker.</li>
 * </ul>
 * Top uçarken verilen Ahenksizlik/Şok Dalgası, Top varınca uygulanır. Top'un uçuşu rüzgar duvarına takılır (orada düşer).
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kurmali_bebek}).
 */
@KayitSirasi(28)
@StilAraligi(4800)
public class KurmaliBebek extends Champion {
	// Görsel stiller (4800-4899; çizimleri istemcide client/efekt/stil/KurmaliBebekEfektleri)
	public static final int STIL_KUR_TOP = 4801;        // Top yerde: süzülen pirinç küre, çevresinde dönen dişli halkası (yer)
	public static final int STIL_KUR_TOP_BAGLI = 4802;  // Top bir birime bağlı: omuz hizasında dönen küre (varlık)
	public static final int STIL_KUR_TOP_UCUS = 4803;   // Top uçarken: arkasında mavi iz (mermi)
	public static final int STIL_KUR_AHENK = 4804;      // Ahenksizlik: topun çevresinde mavi elektrik alanı (yer)
	public static final int STIL_KUR_SOK = 4805;        // Şok Dalgası: içe çöken mavi-beyaz dalga (patlama, boyut = yarıçap)
	public static final int STIL_KUR_UYARI = 4806;      // Şok Dalgası hazırlığı: topun çevresinde daralan halka (yer)
	public static final int STIL_KUR_ISABET = 4807;     // mavi kıvılcım (patlama)
	public static final int STIL_KUR_KALKAN = 4808;     // Koruma kalkanı: gövdede mavi petek kabuk (varlık)

	private static final int SALDIRI = 0, AHENK = 1, KORUMA = 2, SOK = 3;
	private static final int GORSEL_SURE = 20 * 60 * 5;

	public KurmaliBebek() {
		super("kurmali_bebek", "Kurmalı Bebek");
	}

	/** Uçan Top (Saldırı ya da Koruma). */
	static final class Ucus {
		Vec3 konum;
		final Vec3 hedefNokta;
		final LivingEntity hedefVarlik;
		final double adim;
		final int slot;
		final Set<LivingEntity> vurulan = new HashSet<>();
		int gorsel;
		int omur;

		Ucus(Vec3 konum, Vec3 hedefNokta, LivingEntity hedefVarlik, double adim, int slot) {
			this.konum = konum;
			this.hedefNokta = hedefNokta;
			this.hedefVarlik = hedefVarlik;
			this.adim = adim;
			this.slot = slot;
		}

		Vec3 hedef() {
			return hedefVarlik != null ? hedefVarlik.position().add(0, hedefVarlik.getBbHeight() * 0.6, 0) : hedefNokta;
		}
	}

	static final class Veri {
		/** Top yerdeyse konumu (null: bir birime bağlı). */
		Vec3 topYer;
		/** Top'un bağlı olduğu birim (null ve topYer null: sahibine bağlı). */
		LivingEntity topBagli;
		Ucus ucus;
		int topGorsel;
		long gorselBitis;
		boolean gorselYenile = true;
		boolean bekleyenAhenk, bekleyenSok;
		int sokKalan = -1;
		Alan ahenkAlani;
		// Pasif
		LivingEntity sonHedef;
		int yigin;
		long yiginBitis;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Küre Fırlatışı", "Statik Uğultu", "Refakatçi Küre", "Ana Yay Patlaması"};
	}

	@Override
	public String rol() {
		return "Büyücü · Kontrol";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Kurgu Yayı",
				"Normal vuruşların 10-55 (+%15 YG) ek büyü hasarı verir. Aynı hedefe art arda vuruşlar her yığında 1,5-8,2 (+%2,25 YG) "
						+ "daha fazla vurur (en çok 2 yığın, 4 sn). Yetenekler yanında süzülen Top'un yerinde çalışır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Top nişangahtaki yere uçar; yolundaki ve vardığı yerin çevresindeki düşmanlara 60-180 (+%60 YG) büyü (ilkinden "
						+ "sonrakilere %70). Top orada kalır. (7-3 sn)",
				"Top çevresine elektrik yayar: 70-230 (+%85 YG) büyü. 3 sn kalan alanda dostlar %20-40 hızlanır, düşmanlar aynı oranda "
						+ "yavaşlar (çıkınca 2 sn'de azalır). (7 sn)",
				"Top nişangahtaki dosta (yoksa sana) uçar: yolundaki düşmanlara 60-180 (+%30 YG) büyü, dosta 2,5 sn 55-195 "
						+ "(+%45 YG) kalkan. Top ona bağlanır; bağlı olduğu birim +6-30 zırh ve büyü direnci kazanır. (9 sn)",
				"Yarım saniye sonra Top şok dalgası yayar: çevresindeki düşmanlar 225-475 (+%110 YG) büyü alır, 0,75 sn sersemler "
						+ "ve Top'a doğru çekilir. (110-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case SALDIRI -> Nisan.alan(lolBlok(SALDIRI, "menzil"), lolBlok(SALDIRI, "yaricap"));
			case KORUMA -> Nisan.dost(lolBlok(KORUMA, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case SALDIRI -> 7 * 20;
			case AHENK -> 7 * 20;
			case KORUMA -> 9 * 20;
			case SOK -> 110 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case SALDIRI -> saldiri(oyuncu, durum, v);
			case AHENK -> {
				if (v.ucus != null) v.bekleyenAhenk = true;
				else ahenk(oyuncu, durum, v);
				yield true;
			}
			case KORUMA -> koruma(oyuncu, durum, v);
			case SOK -> {
				if (v.sokKalan >= 0) yield false;
				if (v.ucus != null) v.bekleyenSok = true;
				else sokBaslat(oyuncu, durum, v);
				yield true;
			}
			default -> false;
		};
	}

	// --- Top ---------------------------------------------------------------------------------------------------------------

	/** Top'un şu anki konumu (ayak hizası). */
	private static Vec3 topKonum(ServerPlayer oyuncu, Veri v) {
		if (v.ucus != null) return v.ucus.konum;
		if (v.topYer != null) return v.topYer;
		LivingEntity b = v.topBagli != null ? v.topBagli : oyuncu;
		return b.position();
	}

	/** Top'un bağlı olduğu birim (yerde ya da uçuyorsa null). */
	private static LivingEntity bagliBirim(ServerPlayer oyuncu, Veri v) {
		if (v.ucus != null || v.topYer != null) return null;
		return v.topBagli != null ? v.topBagli : oyuncu;
	}

	private static void gorselGuncelle(ServerPlayer oyuncu, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (!v.gorselYenile && simdi < v.gorselBitis) return;
		GorselEfekt.bitir(level, v.topGorsel, topKonum(oyuncu, v));
		v.gorselYenile = false;
		v.gorselBitis = simdi + GORSEL_SURE;
		if (v.ucus != null) {
			v.topGorsel = 0;
			return;
		}
		LivingEntity b = bagliBirim(oyuncu, v);
		v.topGorsel = b != null ? GorselEfekt.varlik(level, STIL_KUR_TOP_BAGLI, b, 1, GORSEL_SURE)
				: GorselEfekt.yer(level, STIL_KUR_TOP, v.topYer, 0.5, GORSEL_SURE);
	}

	private static void sahibineDon(Veri v) {
		v.topYer = null;
		v.topBagli = null;
		v.gorselYenile = true;
	}

	private static Vec3 zemin(ServerLevel level, Vec3 p) {
		Vec3 z = Hedefleme.zemin(level, p, 2, 8);
		return z != null ? z : p;
	}

	private void ucusBaslat(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 hedefNokta, LivingEntity hedefVarlik, int slot) {
		ServerLevel level = oyuncu.level();
		Vec3 bas = topKonum(oyuncu, v).add(0, 1.1, 0);
		double adim = durum.blok(slot, "hiz") / 20;
		Ucus u = new Ucus(bas, hedefNokta, hedefVarlik, adim, slot);
		Vec3 fark = u.hedef().subtract(bas);
		double m = Math.max(0.1, fark.length());
		GorselEfekt.bitir(level, v.topGorsel, bas);
		v.ucus = u;
		v.topYer = null;
		v.topBagli = null;
		u.gorsel = GorselEfekt.mermi(level, STIL_KUR_TOP_UCUS, bas, fark.scale(1 / m), adim, m, 0.7, hedefVarlik);
		v.topGorsel = 0;
	}

	private void ucusTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Ucus u = v.ucus;
		ServerLevel level = oyuncu.level();
		if (u.hedefVarlik != null && (!u.hedefVarlik.isAlive() || u.hedefVarlik.level() != level)) {
			ucusBitti(oyuncu, durum, v, u.konum, false);
			return;
		}
		Vec3 hedef = u.hedef();
		Vec3 fark = hedef.subtract(u.konum);
		double m = fark.length();
		Vec3 yeni = m <= u.adim ? hedef : u.konum.add(fark.scale(u.adim / m));
		if (Mermi.engellendi(level, u.konum, yeni, oyuncu)) {
			ucusBitti(oyuncu, durum, v, u.konum, false);
			return;
		}
		// Yoldakiler
		double r = durum.blok(u.slot, "genislik") / 2;
		for (int i = 1; i <= 2; i++) {
			Vec3 k = u.konum.lerp(yeni, i / 2.0);
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, k.add(0, -1.1, 0), r + 0.4, 2.5)) {
				if (!u.vurulan.add(e)) continue;
				topVurdu(oyuncu, durum, u, e);
			}
		}
		u.konum = yeni;
		if (m <= u.adim || ++u.omur > 200) ucusBitti(oyuncu, durum, v, yeni, true);
	}

	private void topVurdu(ServerPlayer oyuncu, PlayerState durum, Ucus u, LivingEntity e) {
		double h = durum.d(u.slot, "hasar") + durum.ap() * durum.d(u.slot, "apOrani");
		if (u.slot == SALDIRI && u.vurulan.size() > 1) h *= durum.d(SALDIRI, "sonrakiOran");
		Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
		GorselEfekt.patlama(oyuncu.level(), STIL_KUR_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 0.9, 6);
	}

	private void ucusBitti(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 son, boolean vardi) {
		Ucus u = v.ucus;
		ServerLevel level = oyuncu.level();
		v.ucus = null;
		GorselEfekt.bitir(level, u.gorsel, son);
		if (vardi && u.slot == KORUMA && u.hedefVarlik != null) {
			LivingEntity dost = u.hedefVarlik;
			double kalkan = durum.d(KORUMA, "kalkan") + durum.ap() * durum.d(KORUMA, "kalkanApOrani");
			int sure = durum.tick(KORUMA, "sure");
			Destek.kalkan(dost, (float) kalkan, sure, "kur_e");
			GorselEfekt.varlik(level, STIL_KUR_KALKAN, dost, 1, sure);
			v.topBagli = dost == oyuncu ? null : dost;
			v.topYer = null;
			level.playSound(null, dost.getX(), dost.getY(), dost.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 1.2F);
		} else {
			if (vardi && u.slot == SALDIRI) {
				// Varış patlaması (yolda vurulmayanlara)
				double r = durum.blok(SALDIRI, "yaricap");
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, zemin(level, son), r, 2.5)) {
					if (!u.vurulan.add(e)) continue;
					topVurdu(oyuncu, durum, u, e);
				}
				GorselEfekt.patlama(level, STIL_KUR_ISABET, son, r, 8);
				level.playSound(null, son.x, son.y, son.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.2F, 1.4F);
			}
			v.topYer = zemin(level, son);
			v.topBagli = null;
		}
		v.gorselYenile = true;
		gorselGuncelle(oyuncu, v);
		if (v.bekleyenAhenk) {
			v.bekleyenAhenk = false;
			ahenk(oyuncu, durum, v);
		}
		if (v.bekleyenSok) {
			v.bekleyenSok = false;
			sokBaslat(oyuncu, durum, v);
		}
	}

	// --- Pasif: Kurgu ------------------------------------------------------------------------------------------------------

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null || hedef instanceof Yapi || !hedef.isAlive()) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		var p = durum.statlar.veri.pasif;
		if (hedef != v.sonHedef || simdi >= v.yiginBitis) v.yigin = 0;
		int sv = durum.statlar.seviye;
		double ek = LolVeri.buyumeArasi(p.d("hasar", 1), p.d("hasar", 2), sv) + durum.ap() * p.d("apOrani")
				+ v.yigin * (LolVeri.buyumeArasi(p.d("yiginHasar", 1), p.d("yiginHasar", 2), sv) + durum.ap() * p.d("yiginApOrani"));
		Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
		v.sonHedef = hedef;
		v.yigin = Math.min((int) p.d("yiginEnCok"), v.yigin + 1);
		v.yiginBitis = simdi + Math.round(p.d("yiginSure") * 20);
	}

	// --- 1: Saldırı --------------------------------------------------------------------------------------------------------

	private boolean saldiri(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.ucus != null) return false;
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(SALDIRI, "menzil");
		Vec3 hedef = Hedefleme.yereNisan(oyuncu, menzil);
		if (hedef == null) {
			Vec3 bakis = oyuncu.getLookAngle();
			Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
			duz = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
			hedef = zemin(level, oyuncu.position().add(duz.scale(menzil)).add(0, 1, 0));
		}
		// Menzil Kurmalı Bebek'e göre
		Vec3 fark = hedef.subtract(oyuncu.position());
		Vec3 yatay = new Vec3(fark.x, 0, fark.z);
		if (yatay.length() > menzil) hedef = zemin(level, oyuncu.position().add(yatay.normalize().scale(menzil)).add(0, fark.y + 1, 0));
		ucusBaslat(oyuncu, durum, v, hedef.add(0, 1.1, 0), null, SALDIRI);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.8F, 1.6F);
		return true;
	}

	// --- 2: Ahenksizlik ----------------------------------------------------------------------------------------------------

	private void ahenk(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 m = topKonum(oyuncu, v);
		double r = durum.blok(AHENK, "yaricap");
		double h = durum.d(AHENK, "hasar") + durum.ap() * durum.d(AHENK, "apOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 2.5)) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
		}
		int sure = durum.tick(AHENK, "sure");
		double hiz = durum.d(AHENK, "hiz");
		int sonme = durum.tick(AHENK, "sonmeSure");
		if (v.ahenkAlani != null) v.ahenkAlani.iptal();
		v.ahenkAlani = new Alan(oyuncu, m, r, sure).aralik(5)
				.dusmanlara(e -> {
					if (!(e instanceof Yapi)) KitleKontrol.yavaslatAzalan(e, sonme, hiz);
				})
				.dostlara(e -> {
					Statlar st = Hasar.statlar(e);
					if (st == null) return;
					long simdi = e.level().getGameTime();
					// Azalan hız: üç parça, kısalan sürelerle
					for (int k = 0; k < 3; k++) st.geciciEkle("hareket", "kur_w" + k, hiz / 3, Math.max(5, sonme * (3 - k) / 3), simdi);
				});
		Alan.koy(v.ahenkAlani);
		GorselEfekt.yer(level, STIL_KUR_AHENK, m, r, sure);
		GorselEfekt.patlama(level, STIL_KUR_ISABET, m.add(0, 1.1, 0), 1.6, 8);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.8F);
	}

	// --- 3: Koruma ---------------------------------------------------------------------------------------------------------

	private boolean koruma(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.ucus != null) return false;
		LivingEntity dost = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(KORUMA, "menzil"));
		if (dost == null || dost == oyuncu) dost = oyuncu;
		if (bagliBirim(oyuncu, v) == dost) {
			// Top zaten onda: hemen kalkan
			double kalkan = durum.d(KORUMA, "kalkan") + durum.ap() * durum.d(KORUMA, "kalkanApOrani");
			int sure = durum.tick(KORUMA, "sure");
			Destek.kalkan(dost, (float) kalkan, sure, "kur_e");
			GorselEfekt.varlik(oyuncu.level(), STIL_KUR_KALKAN, dost, 1, sure);
			return true;
		}
		ucusBaslat(oyuncu, durum, v, null, dost, KORUMA);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 1.4F);
		return true;
	}

	// --- 4: Şok Dalgası ----------------------------------------------------------------------------------------------------

	private void sokBaslat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.sokKalan = Math.max(0, durum.tick(SOK, "gecikme"));
		Vec3 m = topKonum(oyuncu, v);
		GorselEfekt.yer(oyuncu.level(), STIL_KUR_UYARI, m, durum.blok(SOK, "yaricap"), Math.max(2, v.sokKalan));
		oyuncu.level().playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2F, 0.6F);
	}

	private void sokPatla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 m = topKonum(oyuncu, v);
		double r = durum.blok(SOK, "yaricap");
		double h = durum.d(SOK, "hasar") + durum.ap() * durum.d(SOK, "apOrani");
		double cekme = durum.blok(SOK, "cekme");
		int sersem = durum.tick(SOK, "sersem");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, r, 3)) {
			Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
			KitleKontrol.sersemlet(e, sersem);
			Vec3 fark = new Vec3(m.x - e.getX(), 0, m.z - e.getZ());
			double d = fark.length();
			if (d > 0.3) {
				Vec3 nokta = e.position().add(fark.scale(Math.min(cekme, d - 0.3) / d));
				Hareket.surukle(e, nokta, Math.max(0.5, Math.min(cekme, d) / Math.max(2, sersem / 2.0)), sersem + 6, null, null);
			}
			GorselEfekt.patlama(level, STIL_KUR_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.0, 8);
		}
		GorselEfekt.patlama(level, STIL_KUR_SOK, m, r, 14);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0F, 1.6F);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.ucus != null) ucusTick(oyuncu, durum, v);
		if (v.sokKalan >= 0 && v.sokKalan-- == 0) sokPatla(oyuncu, durum, v);
		if (v.ucus == null) {
			// Bağ: sahibinden (ya da bağlı dosttan) çok uzaklaşınca Top sahibine döner
			var p = durum.statlar.veri.pasif;
			double bag = LolVeri.blok(p.d("topBag"));
			if (v.topYer != null && (oyuncu.position().distanceTo(v.topYer) > bag || oyuncu.level() != level)) sahibineDon(v);
			if (v.topBagli != null && (!v.topBagli.isAlive() || v.topBagli.level() != level
					|| v.topBagli.position().distanceTo(oyuncu.position()) > bag + LolVeri.blok(p.d("dostBagEk")))) sahibineDon(v);
		}
		gorselGuncelle(oyuncu, v);
		// Koruma pasifi: Top'un bağlı olduğu birime zırh ve büyü direnci
		if (simdi % 5 == 0 && durum.derece(KORUMA) > 0) {
			LivingEntity b = bagliBirim(oyuncu, v);
			Statlar st = b == null ? null : Hasar.statlar(b);
			if (st != null) {
				double d = durum.d(KORUMA, "direnc");
				st.geciciEkle("zirh", "kur_e_zirh", d, 8, simdi);
				st.geciciEkle("buyuDirenci", "kur_e_bd", d, 8, simdi);
			}
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		ServerLevel level = oyuncu.level();
		if (v.ucus != null) GorselEfekt.bitir(level, v.ucus.gorsel, v.ucus.konum);
		GorselEfekt.bitir(level, v.topGorsel, topKonum(oyuncu, v));
		if (v.ahenkAlani != null) v.ahenkAlani.iptal();
		v.ucus = null;
		v.topYer = null;
		v.topBagli = null;
		v.sokKalan = -1;
		if (durum.statlar != null) {
			durum.statlar.geciciKaldir("kur_e_zirh");
			durum.statlar.geciciKaldir("kur_e_bd");
		}
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		return new int[4];
	}

	// --- Testler için ------------------------------------------------------------------------------------------------------

	/** Top'un konumu (uçuyorsa uçtuğu yer). */
	public static Vec3 top(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return topKonum(oyuncu, v);
	}

	public static boolean topUcuyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.ucus != null;
	}

	public static boolean topYerde(PlayerState durum) {
		Veri v = durum.veri();
		return v.ucus == null && v.topYer != null;
	}

	/** Top'un bağlı olduğu birim (yerdeyse/uçuyorsa null). */
	public static LivingEntity topBagli(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return bagliBirim(oyuncu, v);
	}
}
