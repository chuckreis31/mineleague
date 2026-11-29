package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciOznitelik;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KaliciYuk;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Kum Bilgesi (Kum Bilgesi esinli): kum rengi cüppeli, uzun beyaz sakallı yaşlı bir çöl bilgesi; ucunda mor ruh taşı olan bir asa taşır.
 * <ul>
 *   <li>Pasif – Ruh Yiyen: normal vuruşlarına %10-20 can çalma.</li>
 *   <li>1 – Emici Darbe: sonraki vuruşun ek hasar verir; bu vuruşla öldürdüğün her birim hasarını kalıcı olarak artırır
 *       (maç boyu; ölünce kaybolmaz, maç başında sıfırlanır — ortak {@link KaliciYuk}).</li>
 *   <li>2 – Soldurma: hedefi gittikçe artan biçimde yavaşlatır ve saldırı hızını düşürür.</li>
 *   <li>3 – Ruh Ateşi: yerde ruh ateşi yakar; içindekiler hasar alır, zırhları azalır.</li>
 *   <li>4 – Kumların Öfkesi: büyür, can/zırh/büyü direnci kazanır, çevresini azami canlarına göre yakar; Emici Darbe
 *       beklemesi yarıya iner.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kum_bilgesi}).
 */
@KayitSirasi(42)
@StilAraligi(5600)
public class KumBilgesi extends Champion {
	// Görsel stiller (5600-5699; çizimleri istemcide client/efekt/stil/KumBilgesiEfektleri)
	public static final int STIL_KUM_Q_HAZIR = 5601;    // Emici Darbe hazır: asada mor-altın ruh alevi (varlık)
	public static final int STIL_KUM_Q_ISABET = 5602;   // Emici Darbe / Ruh Ateşi isabeti: içe çekilen mor ruh kıvılcımı (patlama)
	public static final int STIL_KUM_SOLMA = 5603;      // Soldurma: hedefin çevresinde dönen kurumuş kum-kül sarmalı (varlık)
	public static final int STIL_KUM_SOLMA_BAG = 5604;  // Soldurma atışı: asadan hedefe kısa mor ışık (bağ)
	public static final int STIL_KUM_ATES = 5605;       // Ruh Ateşi: yerde mavi-mor ruh alevi dairesi (yer)
	public static final int STIL_KUM_FIRTINA = 5606;    // Kumların Öfkesi: çevrede dönen kum fırtınası duvarı (varlık; boyut = yarıçap)
	public static final int STIL_KUM_DALGA = 5607;      // Kumların Öfkesi başlangıcı: yayılan kum dalgası (patlama, boyut = yarıçap)

	private static final int DARBE = 0, SOLDURMA = 1, ATES = 2, OFKE = 3;
	/** 3B model: Emici Darbe'nin güçlenen vuruşunun klibi ({@code ModelAnimasyon.OZEL + n}; istemcide KumBilgesiModeli). */
	public static final int ANIM_EMICI_VURUS = 0;
	static final String YUK = "kum_bilgesi.q";
	private static final Identifier BOY = Sampiyonlar.id("kum_bilgesi_r_boy");

	public KumBilgesi() {
		super("kum_bilgesi", "Kum Bilgesi");
	}

	/** Solan hedef. */
	static final class Solma {
		int gecen, kalan, gorsel;
	}

	/** Ruh Ateşi alanı. */
	static final class Ates {
		final Vec3 merkez;
		final double r;
		int gecikme, sure, sayac;

		Ates(Vec3 merkez, double r, int gecikme, int sure) {
			this.merkez = merkez;
			this.r = r;
			this.gecikme = gecikme;
			this.sure = sure;
		}
	}

	static final class Veri {
		int qKalan, qGorsel, rKalan, rGorsel, rSayac;
		final Map<LivingEntity, Solma> solanlar = new HashMap<>();
		Ates ates;
		/** Kumların Öfkesi: bu saniyede canavara verilen hasar (240/sn tavanı için). */
		final Map<LivingEntity, Double> rSaniye = new HashMap<>();
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kum Saati Darbesi", "Kavuran Bakış", "Mezar Alevi", "Çöl Devi"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Tank";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Kumul Susuzluğu", "Normal vuruşların %10-20 can çalar (seviyeyle artar)."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"10 sn içindeki sonraki vuruşun +30-110 (+yük) fiziksel vurur, menzili artar, saldırı sayacı sıfırlanır. Bu vuruşla "
						+ "öldürdüğün birim +4 yük, şampiyon/büyük birim +10 yük verir. Yükler maç boyu kalıcıdır. (7,5-3,5 sn)",
				"Nişangahtaki düşmanı 5 sn yavaşlatır: %35'ten başlar, saniyede %3-15 artarak %47-95'e çıkar; saldırı hızı da "
						+ "yavaşlatmanın %75'i kadar düşer. (15-11 sn)",
				"Baktığın yerde ruh ateşi yakar: 50-170 (+%60 YG) büyü, sonra 5 sn saniyede 10-34 (+%12 YG). İçindeki rakip "
						+ "şampiyonların zırhı %30-50 azalır. (12 sn)",
				"15 sn büyürsün: +300-600 can, +40-70 zırh ve büyü direnci, +menzil. Yarım saniyede bir çevrendeki düşmanlar azami "
						+ "canlarının %1,5-2,5'i kadar büyü alır. Kum Saati Darbesi beklemesi yarıya iner. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case SOLDURMA -> Nisan.hedef(lolBlok(SOLDURMA, "menzil"));
			case ATES -> Nisan.alan(lolBlok(ATES, "menzil"), lolBlok(ATES, "yaricap"));
			case OFKE -> Nisan.cevre(lolBlok(OFKE, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DARBE -> 150;
			case SOLDURMA -> 15 * 20;
			case ATES -> 12 * 20;
			case OFKE -> 120 * 20;
			default -> 0;
		};
	}

	/** Kumların Öfkesi etkinken Emici Darbe beklemesi yarıya iner. */
	@Override
	public int bekleme(int slot, PlayerState durum) {
		int b = super.bekleme(slot, durum);
		if (slot == DARBE && durum != null && durum.<Veri>veri().rKalan > 0) b = (int) Math.round(b * durum.d(OFKE, "qBeklemeCarpani"));
		return b;
	}

	/** Emici Darbe yükü (maç boyu kalıcı). */
	public static int yuk(ServerPlayer p) {
		return (int) KaliciYuk.al(p, YUK);
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case DARBE -> darbe(oyuncu, durum, v);
			case SOLDURMA -> soldurma(oyuncu, durum, v);
			case ATES -> ates(oyuncu, durum, v);
			case OFKE -> ofke(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Ruh Yiyen ----------------------------------------------------------------------------------------------------

	private static int kademe(Statlar st) {
		var esikler = st.veri.pasif.dizi("seviyeler");
		int k = 1;
		for (int i = 0; i < esikler.size(); i++) if (st.seviye >= esikler.get(i).getAsInt()) k = i + 1;
		return k;
	}

	// --- 1: Emici Darbe ------------------------------------------------------------------------------------------------------

	private boolean darbe(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.qKalan = durum.tick(DARBE, "sure");
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0; // saldırı sayacı sıfırlanır
		ServerLevel level = oyuncu.level();
		if (v.qGorsel > 0) GorselEfekt.bitir(level, v.qGorsel, oyuncu.position());
		v.qGorsel = GorselEfekt.varlik(level, STIL_KUM_Q_HAZIR, oyuncu, 1, v.qKalan);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
		return true;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return surekliEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return surekliEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		double ek = 0;
		if (v.qKalan > 0) ek += durum.d(DARBE, "ekMenzil");
		if (v.rKalan > 0) ek += durum.d(OFKE, "ekMenzil");
		return LolVeri.blok(ek);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (v.qKalan <= 0) return;
		v.qKalan = 0;
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_EMICI_VURUS, 0);
		ServerLevel level = oyuncu.level();
		if (v.qGorsel > 0) GorselEfekt.bitir(level, v.qGorsel, oyuncu.position());
		v.qGorsel = 0;
		if (hedef.isAlive()) {
			double ek = durum.d(DARBE, "hasar") + yuk(oyuncu) * durum.d(DARBE, "yukOrani");
			Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
		}
		GorselEfekt.patlama(level, STIL_KUM_Q_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.55, 0), 1.3, 9);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 1.4F);
		if (!hedef.isAlive() && !(hedef instanceof Yapi)) {
			// LoL: Emici Darbe ile öldürülen birim +4, şampiyon / büyük minyon / büyük canavar +10 yük
			int kazanc = (int) durum.d(DARBE, KaliciYuk.buyukBirim(hedef) ? "yukBuyuk" : "yukOldurme");
			KaliciYuk.ekle(oyuncu, YUK, kazanc);
			level.sendParticles(ParticleTypes.SOUL, hedef.getX(), hedef.getY(0.5), hedef.getZ(), 8, 0.2, 0.3, 0.2, 0.04);
		}
	}

	// --- 2: Soldurma ----------------------------------------------------------------------------------------------------------

	private boolean soldurma(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = Hedefleme.nisanAlinan(oyuncu, durum.blok(SOLDURMA, "menzil"));
		if (h == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, SOLDURMA)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		Solma s = v.solanlar.remove(h);
		if (s != null) GorselEfekt.bitir(level, s.gorsel, h.position());
		s = new Solma();
		s.kalan = durum.tick(SOLDURMA, "sure");
		s.gorsel = GorselEfekt.varlik(level, STIL_KUM_SOLMA, h, 1, s.kalan);
		v.solanlar.put(h, s);
		GorselEfekt.bag(level, STIL_KUM_SOLMA_BAG, oyuncu, h, 0.25, 8);
		solmaUygula(durum, h, s);
		level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.6F, 1.6F);
		return true;
	}

	/** Şu anki yavaşlatma oranı (LoL: %35'ten saniyede %3-15 artar, en çok %47-95). */
	static double solmaOrani(PlayerState durum, int gecenTick) {
		return Math.min(durum.d(SOLDURMA, "yavasEnCok"), durum.d(SOLDURMA, "yavasBas") + durum.d(SOLDURMA, "yavasArtis") * gecenTick / 20.0);
	}

	private void solmaUygula(PlayerState durum, LivingEntity h, Solma s) {
		double oran = solmaOrani(durum, s.gecen);
		KitleKontrol.yavaslat(h, s.kalan, oran);
		Statlar hs = Hasar.statlar(h);
		if (hs != null) {
			// Sakatlama: saldırı hızı yavaşlatmanın %75'i kadar düşer (bonus SH'ye eksi olarak)
			hs.geciciEkle("saldiriHizi", "kum_bilgesi_w", -oran * durum.d(SOLDURMA, "sakatOrani"), s.kalan, h.level().getGameTime());
		}
	}

	private void solmaTick(PlayerState durum, Veri v) {
		Iterator<Map.Entry<LivingEntity, Solma>> it = v.solanlar.entrySet().iterator();
		while (it.hasNext()) {
			var en = it.next();
			LivingEntity h = en.getKey();
			Solma s = en.getValue();
			s.gecen++;
			s.kalan--;
			if (s.kalan <= 0 || !h.isAlive()) {
				Statlar hs = Hasar.statlar(h);
				if (hs != null) hs.geciciKaldir("kum_bilgesi_w");
				it.remove();
				continue;
			}
			// Yarım saniyede bir artan yavaşlatmayı yenile (her tick çağırmak rün kancalarını gereksiz tetikler)
			if (s.gecen % 10 == 0) solmaUygula(durum, h, s);
		}
	}

	// --- 3: Ruh Ateşi --------------------------------------------------------------------------------------------------------

	private boolean ates(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(ATES, "menzil"));
		if (m == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, ATES)));
			return false;
		}
		double r = durum.blok(ATES, "yaricap");
		int gecikme = Math.max(1, durum.tick(ATES, "gecikme"));
		int sure = durum.tick(ATES, "sure");
		v.ates = new Ates(m, r, gecikme, sure);
		GorselEfekt.yer(oyuncu.level(), STIL_KUM_ATES, m, r, gecikme + sure);
		oyuncu.level().playSound(null, m.x, m.y, m.z, SoundEvents.SOUL_SAND_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
		oyuncu.level().playSound(null, m.x, m.y, m.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
		return true;
	}

	private void atesTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Ates a = v.ates;
		ServerLevel level = oyuncu.level();
		if (a.gecikme > 0) {
			if (--a.gecikme > 0) return;
			for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, a.merkez, a.r, 2.5)) {
				AbilityManager.ekHasar(oyuncu, h, durum.d(ATES, "hasar") + durum.ap() * durum.d(ATES, "apOrani"), Hasar.Tur.BUYU);
			}
			GorselEfekt.patlama(level, STIL_KUM_Q_ISABET, a.merkez.add(0, 0.6, 0), a.r * 0.8, 10);
			return;
		}
		a.sayac++;
		long simdi = level.getGameTime();
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, a.merkez, a.r, 2.5)) {
			// Zırh azaltma: alandakiler (şampiyon) zırhlarının bir kısmını kaybeder; çıkınca 1 sn daha sürer
			Statlar hs = Hasar.statlar(h);
			if (hs != null) hs.geciciEkle("zirhAzaltma", "kum_bilgesi_e", durum.d(ATES, "zirhAzaltma"), durum.tick(ATES, "kalinti"), simdi);
			if (a.sayac % 20 == 0) {
				AbilityManager.ekHasar(oyuncu, h, durum.d(ATES, "tikHasar") + durum.ap() * durum.d(ATES, "tikApOrani"), Hasar.Tur.BUYU);
			}
		}
		if (a.sayac % 4 == 0) level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, a.merkez.x, a.merkez.y + 0.3, a.merkez.z, 4, a.r * 0.5, 0.2, a.r * 0.5, 0.01);
		if (--a.sure <= 0) v.ates = null;
	}

	// --- 4: Kumların Öfkesi --------------------------------------------------------------------------------------------------

	private boolean ofke(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		int sure = durum.tick(OFKE, "sure");
		ServerLevel level = oyuncu.level();
		v.rKalan = sure;
		v.rSayac = 0;
		Destek.azamiCanEkle(oyuncu, durum.d(OFKE, "bonusCan"), sure, "kum_bilgesi_r");
		if (durum.statlar != null) {
			long simdi = level.getGameTime();
			durum.statlar.geciciEkle("zirh", "kum_bilgesi_r_zirh", durum.d(OFKE, "direnc"), sure, simdi);
			durum.statlar.geciciEkle("buyuDirenci", "kum_bilgesi_r_bd", durum.d(OFKE, "direnc"), sure, simdi);
		}
		GeciciOznitelik.ekle(oyuncu, Attributes.SCALE, BOY, durum.d(OFKE, "boyut"), AttributeModifier.Operation.ADD_MULTIPLIED_BASE, sure);
		if (v.rGorsel > 0) GorselEfekt.bitir(level, v.rGorsel, oyuncu.position());
		v.rGorsel = GorselEfekt.varlik(level, STIL_KUM_FIRTINA, oyuncu, ofkeYaricap(durum), sure);
		GorselEfekt.patlama(level, STIL_KUM_DALGA, oyuncu.position().add(0, 0.1, 0), ofkeYaricap(durum), 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.2F, 0.6F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.5F, 0.5F);
		return true;
	}

	/** Fırtına yarıçapı (blok): 400 + boyut yüzdesi başına 0,8 birim. */
	static double ofkeYaricap(PlayerState durum) {
		return LolVeri.blok(durum.d(OFKE, "yaricap") + durum.d(OFKE, "boyutYaricap") * durum.d(OFKE, "boyut") * 100);
	}

	private void ofkeTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.rSayac++;
		int aralik = Math.max(1, durum.tick(OFKE, "aralik"));
		if (v.rSayac % 20 == 0) v.rSaniye.clear();
		if (v.rSayac % aralik == 0) {
			double oran = durum.d(OFKE, "canOrani") + durum.ap() / 100 * durum.d(OFKE, "ap100Orani");
			double tavan = durum.d(OFKE, "saniyeTavan");
			for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), ofkeYaricap(durum), 3)) {
				double miktar = Hasar.lolCan(h) * oran;
				if (com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(h)) {
					// Canavarlara saniyede en çok 240
					double verilen = v.rSaniye.getOrDefault(h, 0.0);
					miktar = Math.min(miktar, Math.max(0, tavan - verilen));
					v.rSaniye.put(h, verilen + miktar);
				}
				if (miktar > 0) AbilityManager.ekHasar(oyuncu, h, miktar, Hasar.Tur.BUYU);
			}
		}
		if (--v.rKalan <= 0) {
			v.rGorsel = 0;
			v.rSaniye.clear();
		}
	}

	// --- tick, HUD, temizlik ------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar != null) {
			durum.statlar.kaliciAyarla("canCalma", "kum_bilgesi_pasif", durum.statlar.veri.pasif.d("canCalma", kademe(durum.statlar)));
		}
		if (v.qKalan > 0 && --v.qKalan == 0 && v.qGorsel > 0) {
			GorselEfekt.bitir(oyuncu.level(), v.qGorsel, oyuncu.position());
			v.qGorsel = 0;
		}
		if (!v.solanlar.isEmpty()) solmaTick(durum, v);
		if (v.ates != null) atesTick(oyuncu, durum, v);
		if (v.rKalan > 0) ofkeTick(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		GeciciOznitelik.kaldir(oyuncu, Attributes.SCALE, BOY);
		PlayerState d = AbilityManager.durumVarsa(oyuncu, this);
		if (d != null && d.statlar != null) d.statlar.kaliciAyarla("canCalma", "kum_bilgesi_pasif", 0);
		if (d != null) {
			for (LivingEntity h : d.<Veri>veri().solanlar.keySet()) {
				Statlar hs = Hasar.statlar(h);
				if (hs != null) hs.geciciKaldir("kum_bilgesi_w");
			}
		}
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return yuk(oyuncu);
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.kum_bilgesi", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.qKalan, 0, v.ates == null ? 0 : v.ates.gecikme + v.ates.sure, v.rKalan};
	}

	/** Testler: Kumların Öfkesi kalan süresi. */
	public static int ofkeKalan(PlayerState durum) {
		return durum.<Veri>veri().rKalan;
	}
}
