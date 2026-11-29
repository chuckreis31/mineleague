package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.HedefliAtis;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Minik Topçu (Minik Topçu esinli): koca topuyla roket gibi zıplayan ufak boylu topçu.
 * <ul>
 *   <li>Pasif – Nişan Al: seviyeyle saldırı menzili +0-168 (Patlayıcı Yük ve Patlatıcı Atış menzili de saldırı menzili).</li>
 *   <li>1 – Hızlı Ateş: 7 sn +%40-120 saldırı hızı.</li>
 *   <li>2 – Roket Zıplayışı: 0,25 sn sonra nişan noktasına sıçrar; inişte çevreye büyü hasarı ve %40 yavaşlatma. Öldürme ya da
 *       asist ve şampiyonda dolu Patlayıcı Yük patlaması beklemeyi sıfırlar.</li>
 *   <li>3 – Patlayıcı Yük: pasif: normal vuruşla ölen düşman patlar. Etkin: hedefe (kuleye de) bomba; her normal vuruş ve
 *       yetenek isabeti +%25, 4 yığında hemen, yoksa 4 sn sonra patlar.</li>
 *   <li>4 – Patlatıcı Atış: hedefe gülle; büyü hasarı, hedefi ve yanındakileri geri iter ve sersemletir.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → minik_topcu}).
 */
@KayitSirasi(46)
@StilAraligi(6600)
public class MinikTopcu extends Champion {
	// Görsel stiller (6600-6699; çizimleri istemcide client/efekt/stil/MinikTopcuEfektleri)
	public static final int STIL_MT_GULLE = 6601;       // gülle: kara küre, turuncu alev izi (mermi)
	public static final int STIL_MT_PATLAMA = 6602;     // turuncu patlama + yerde şok halkası (patlama)
	public static final int STIL_MT_BOMBA = 6603;       // Patlayıcı Yük: hedefte yanıp sönen bomba (varlık; boyut = yığın)
	public static final int STIL_MT_DUMAN = 6604;       // Roket Zıplayışı izi: gri duman topu (patlama)
	public static final int STIL_MT_HIZLI = 6605;       // Hızlı Ateş: gövdede turuncu dönen halkalar (varlık)
	public static final int STIL_MT_BOMBA_ATIS = 6606;  // atılan bomba: kırmızı fitilli küre (mermi)

	private static final int HIZLI = 0, ZIPLAYIS = 1, YUK = 2, GULLE = 3;

	public MinikTopcu() {
		super("minik_topcu", "Minik Topçu");
	}

	/** Hedefe yapışık bomba. */
	static final class Bomba {
		final LivingEntity hedef;
		int yigin;
		final long bitis;
		int gorsel;

		Bomba(LivingEntity hedef, long bitis) {
			this.hedef = hedef;
			this.bitis = bitis;
		}
	}

	static final class Veri {
		Bomba bomba;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Kızgın Namlu", "Patlamalı Sıçrayış", "Fitilli Bomba Çantası", "Geri Savuran Gülle"};
	}

	@Override
	public String rol() {
		return "Nişancı · Suikastçı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Namlu Menzili",
				"Seviye arttıkça saldırı menzilin uzar: +0-168 (550 → 718). Fitilli Bomba Çantası ve Geri Savuran Gülle da bu menzilden atılır."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"7 sn boyunca +%40-120 saldırı hızı. (20-16 sn)",
				"0,25 sn sonra nişan noktasına sıçrarsın: inişte çevredeki düşmanlara 70-210 (+%100 bonus SG) (+%50 YG) büyü hasarı ve 2 sn %40 "
						+ "yavaşlatma. Öldürme/asist ya da şampiyonda dolu Fitilli Bomba Çantası patlaması beklemeyi sıfırlar. (22-14 sn)",
				"Pasif: normal vuruşla öldürdüğün düşman patlar, çevreye 45-105 (+%25 YG) büyü. Etkin: hedefe (kuleye de) bomba; 4 sn sonra "
						+ "60-160 (+%80 bonus SG) (+%50 YG) fiziksel patlar. Her normal vuruş ve yetenek isabeti +%25; 4 yığında hemen patlar. "
						+ "Kritik şansıyla +%40'a kadar. (16-14 sn)",
				"Hedefe gülle: 225-325 (+%70 bonus SG) (+%100 YG) büyü; hedef ve yanındakiler 600-1000 birim geri itilir ve 0,4-0,7 sn sersemler. (100 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case ZIPLAYIS -> Nisan.alan(lolBlok(ZIPLAYIS, "menzil"), lolBlok(ZIPLAYIS, "yaricap")).duvarAsan(); // araziyi aşar
			case YUK, GULLE -> Nisan.hedef(LolVeri.blok(718) + 1);
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case HIZLI -> 18 * 20;
			case ZIPLAYIS -> 18 * 20;
			case YUK -> 15 * 20;
			case GULLE -> 100 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). W sıçrama. */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == ZIPLAYIS;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (durum.statlar == null) return false;
		return switch (slot) {
			case HIZLI -> hizliAtes(oyuncu, durum);
			case ZIPLAYIS -> ziplayis(oyuncu, durum, v);
			case YUK -> yukAt(oyuncu, durum, v);
			case GULLE -> gulle(oyuncu, durum, v);
			default -> false;
		};
	}

	/** Pasif: seviyeye göre ek saldırı menzili (LoL birimi). */
	public static double pasifMenzil(PlayerState durum) {
		return LolVeri.buyumeArasi(0, durum.statlar.veri.pasif.d("menzilEnCok"), durum.statlar.seviye);
	}

	private static double menzil(ServerPlayer oyuncu, PlayerState durum) {
		return OtomatikSaldiri.halkaMenzili(oyuncu, durum) + 0.6;
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return STIL_MT_GULLE;
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		return 0.28;
	}

	// --- 1: Hızlı Ateş ----------------------------------------------------------------------------------------------------

	private boolean hizliAtes(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(HIZLI, "sure");
		durum.statlar.geciciEkle("saldiriHizi", "mt_hizli", durum.d(HIZLI, "saldiriHizi"), sure, level.getGameTime());
		GorselEfekt.varlik(level, STIL_MT_HIZLI, oyuncu, 1, sure);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1.0F, 1.5F);
		return true;
	}

	// --- 2: Roket Zıplayışı -------------------------------------------------------------------------------------------------

	/**
	 * Roket Zıplayışı: LoL'de konum hedefli atılma ("Minik Topçu jumps to the target location", menzil dışı nişan menzile
	 * kısılır); araziyi aşar (wiki Dash: çoğu atılma araziden geçer, Roket Zıplayışı "geçemeyenler" listesinde yok). Yay
	 * çizerek sıçrar ({@link Hareket#atilYay}; tepe json {@code mc*}); duvara bakınca duvarın ardına nişan alınır
	 * ({@link Hedefleme#yereNisanDuvarAsan}). Sıçrarken bütün yetenekler, büyüler ve eşya etkinleri kullanılabilir (wiki:
	 * "Minik Topçu can still use her abilities, summoner spells, and item actives during Rocket Jump"); ışınlanma (Sıçrama)
	 * zıplayışı keser ({@link Hareket#isinlan}).
	 */
	private boolean ziplayis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 nokta = Hedefleme.yereNisanDuvarAsan(oyuncu, durum.blok(ZIPLAYIS, "menzil"));
		if (nokta == null) return false;
		ServerLevel level = oyuncu.level();
		int gecikme = durum.tick(ZIPLAYIS, "gecikme");
		GorselEfekt.patlama(level, STIL_MT_DUMAN, oyuncu.position().add(0, 0.3, 0), 1.2, 8);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.2F, 0.7F);
		Zamanlayici.sonra(oyuncu, gecikme, () -> {
			double hiz = durum.blok(ZIPLAYIS, "hiz") / 20;
			double yatay = Math.hypot(nokta.x - oyuncu.getX(), nokta.z - oyuncu.getZ());
			int[] sayac = {0};
			Hareket.atilYay(oyuncu, nokta, hiz, yatay * durum.d(ZIPLAYIS, "mcTepeOrani"), durum.d(ZIPLAYIS, "mcTepeEnCok"),
					k -> inis(oyuncu, durum, v), p -> {
						if (sayac[0]++ % 2 == 0) GorselEfekt.patlama(level, STIL_MT_DUMAN, p.add(0, 0.2, 0), 0.8, 10);
					});
		});
		return true;
	}

	private void inis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 m = oyuncu.position();
		double hasar = durum.d(ZIPLAYIS, "hasar") + durum.bonusAd() * durum.d(ZIPLAYIS, "bonusAdOrani") + durum.ap() * durum.d(ZIPLAYIS, "apOrani");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, m, durum.blok(ZIPLAYIS, "yaricap"), 2.5)) {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			KitleKontrol.yavaslat(e, durum.tick(ZIPLAYIS, "yavasSure"), durum.d(ZIPLAYIS, "yavas"));
			yiginEkle(oyuncu, durum, v, e);
		}
		GorselEfekt.patlama(level, STIL_MT_PATLAMA, m.add(0, 0.9, 0), durum.blok(ZIPLAYIS, "yaricap"), 10);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.9F, 1.2F);
	}

	@Override
	public void katilim(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen, int tickOnce) {
		if (Katilim.sampiyonMu(olen)) ziplayisSifirla(durum);
	}

	private static void ziplayisSifirla(PlayerState durum) {
		durum.sayaclar[ZIPLAYIS] = 0;
	}

	// --- 3: Patlayıcı Yük ---------------------------------------------------------------------------------------------------

	private boolean yukAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil(oyuncu, durum), e -> OtomatikSaldiri.hedefOlabilir(oyuncu, e));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hedef_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, YUK)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		// Hazırlık = saldırı hazırlığı süresi (0,14801 / saldırı hızı)
		int gecikme = (int) Math.round(durum.d(YUK, "gecikmeOrani") / durum.statlar.saldiriHizi() * 20);
		Zamanlayici.sonra(oyuncu, gecikme, () -> {
			if (!hedef.isAlive()) return;
			HedefliAtis.at(oyuncu, hedef, Hedefleme.namlu(oyuncu, 0.8), durum.blok(YUK, "hiz") / 20, STIL_MT_BOMBA_ATIS, 0.35, e -> {
				if (v.bomba != null) bombaBitir(level, v.bomba);
				v.bomba = new Bomba(e, level.getGameTime() + durum.tick(YUK, "sure"));
				Hedefleme.yapidanIse(e, () -> {
					v.bomba.gorsel = GorselEfekt.varlik(level, STIL_MT_BOMBA, e, 0, durum.tick(YUK, "sure") + 2);
					Vec3 s = Hedefleme.carpmaNoktasi(e, oyuncu.position());
					level.playSound(null, s.x, s.y, s.z, SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 0.8F, 1.3F);
				});
			});
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.8F, 0.8F);
		return true;
	}

	private void bombaBitir(ServerLevel level, Bomba b) {
		if (b.gorsel > 0) GorselEfekt.bitir(level, b.gorsel, b.hedef.position());
	}

	/** Bombalı hedefe bir yığın ekler (normal vuruş, Roket Zıplayışı, Patlatıcı Atış); 4 yığında patlar. */
	private void yiginEkle(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef) {
		yiginEkle(oyuncu, durum, v, hedef, 0);
	}

	/**
	 * @param erteleTick son yığını Patlatıcı Atış koyduysa patlama itme bitene dek ertelenir (LoL: "the detonation will instead
	 *                   be delayed until the end of the knock back or the 4 seconds expire"); dolu bomba yığın almaz
	 */
	private void yiginEkle(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef, int erteleTick) {
		Bomba b = v.bomba;
		int enCok = (int) durum.d(YUK, "yiginEnCok");
		if (b == null || b.hedef != hedef || b.yigin >= enCok) return;
		ServerLevel level = oyuncu.level();
		b.yigin++;
		bombaBitir(level, b);
		int kalan = (int) Math.max(1, b.bitis - level.getGameTime());
		Hedefleme.yapidanIse(hedef, () -> {
			b.gorsel = GorselEfekt.varlik(level, STIL_MT_BOMBA, hedef, b.yigin, kalan + 2);
			Vec3 s = Hedefleme.carpmaNoktasi(hedef, oyuncu.position());
			level.playSound(null, s.x, s.y, s.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.8F, 1.0F + 0.2F * b.yigin);
		});
		if (b.yigin < enCok) return;
		if (erteleTick > 0) Zamanlayici.sonra(oyuncu, erteleTick, () -> {
			if (v.bomba == b) patlat(oyuncu, durum, v); // 4 sn dolduysa tick zaten patlattı
		});
		else patlat(oyuncu, durum, v);
	}

	/** Bombayı patlatır: yığın başına +%25, kritik şansıyla +%0-40; kulede iki kat alan. */
	private void patlat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Bomba b = v.bomba;
		if (b == null) return;
		v.bomba = null;
		ServerLevel level = oyuncu.level();
		bombaBitir(level, b);
		LivingEntity hedef = b.hedef;
		double hasar = (durum.d(YUK, "hasar") + durum.bonusAd() * durum.d(YUK, "bonusAdOrani") + durum.ap() * durum.d(YUK, "apOrani"))
				* (1 + durum.d(YUK, "yiginArtis") * b.yigin) * (1 + durum.d(YUK, "kritikOrani") * durum.statlar.kritik());
		boolean yapi = hedef instanceof Yapi;
		double r = durum.blok(YUK, yapi ? "kuleYaricap" : "yaricap");
		// Görsel/ses: kulede gövde ortası taşın içinde (efekt havada, ses sise takılırdı) → kulenin topçuya bakan yüzü, yerde.
		// Alan hasarı yapının kendisi merkezli (LoL: bomba hedefe yapışık patlar; kulede 600 yarıçap).
		Vec3 m = Hedefleme.carpmaNoktasi(hedef, oyuncu.position());
		if (hedef.isAlive()) {
			// Yapılar yalnız normal vuruş hasarı alır: bomba kulede normal vuruş gibi işlenir
			if (yapi) Hasar.ver(oyuncu, hedef, hasar, Hasar.Tur.FIZIKSEL, true);
			else Hasar.yetenek(oyuncu, hedef, hasar, Hasar.Tur.FIZIKSEL);
		}
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, hedef.position(), r, 3)) {
			if (e != hedef) Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
		}
		if (b.yigin >= (int) durum.d(YUK, "yiginEnCok") && Katilim.sampiyonMu(hedef) && !yapi) ziplayisSifirla(durum);
		Hedefleme.yapidanIse(hedef, () -> {
			GorselEfekt.patlama(level, STIL_MT_PATLAMA, m, Math.max(1.5, r), 12);
			level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.9F);
		});
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		// Pasif patlama: normal vuruşla ölen düşman (yapı değil)
		if (!hedef.isAlive() && !(hedef instanceof Yapi) && durum.statlar.derece[YUK] > 0) {
			ServerLevel level = oyuncu.level();
			double h = durum.d(YUK, "olumHasar") + durum.ap() * durum.d(YUK, "olumApOrani");
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, hedef.position(), durum.blok(YUK, "olumYaricap"), 2.5)) {
				Hasar.procHasar(oyuncu, e, h, Hasar.Tur.BUYU);
			}
			GorselEfekt.patlama(level, STIL_MT_PATLAMA, hedef.getBoundingBox().getCenter(), durum.blok(YUK, "olumYaricap"), 8);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
		}
		yiginEkle(oyuncu, durum, v, hedef);
	}

	// --- 4: Patlatıcı Atış ---------------------------------------------------------------------------------------------------

	private boolean gulle(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil(oyuncu, durum), e -> !(e instanceof Yapi) && KitleKontrol.dusmanMi(oyuncu, e));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hedef_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, GULLE)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.0F, 0.6F);
		Zamanlayici.sonra(oyuncu, durum.tick(GULLE, "gecikme"), () -> {
			if (!hedef.isAlive()) return;
			Vec3 bas = Hedefleme.namlu(oyuncu, 0.8);
			Vec3 itisYon = new Vec3(hedef.getX() - oyuncu.getX(), 0, hedef.getZ() - oyuncu.getZ()); // gecikme sonundaki konuma göre
			GorselEfekt.patlama(level, STIL_MT_PATLAMA, bas, 1.2, 6);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5F, 0.6F);
			HedefliAtis.at(oyuncu, hedef, bas, durum.blok(GULLE, "hiz") / 20, STIL_MT_GULLE, 0.7, e -> gulleIsabet(oyuncu, durum, v, e, itisYon));
		});
		return true;
	}

	private void gulleIsabet(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity hedef, Vec3 itisYon) {
		ServerLevel level = oyuncu.level();
		Vec3 yon = itisYon.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : itisYon.normalize();
		double hasar = durum.d(GULLE, "hasar") + durum.bonusAd() * durum.d(GULLE, "bonusAdOrani") + durum.ap() * durum.d(GULLE, "apOrani");
		Hasar.yetenek(oyuncu, hedef, hasar, Hasar.Tur.BUYU);
		double mesafe = durum.blok(GULLE, "itme"), hiz = durum.blok(GULLE, "itmeHiz") / 20;
		yiginEkle(oyuncu, durum, v, hedef, KitleKontrol.bagisikMi(hedef) ? 0 : (int) Math.ceil(mesafe / hiz));
		int sersem = durum.tick(GULLE, "sersem");
		int sure = (int) Math.ceil(mesafe / hiz) + 4;
		List<LivingEntity> itilen = new ArrayList<>(KitleKontrol.alandakiDusmanlar(oyuncu, hedef.position(), durum.blok(GULLE, "yaricap") + hedef.getBbWidth() / 2, 2.5));
		if (!itilen.contains(hedef)) itilen.add(hedef);
		for (LivingEntity e : itilen) {
			if (e instanceof Yapi) continue;
			if (KitleKontrol.bagisikMi(e)) continue; // yer değiştirmeye bağışık: sersemlemez de
			KitleKontrol.sersemlet(e, sersem);
			Hareket.surukle(e, e.position().add(yon.scale(mesafe)), hiz, sure, null, null);
		}
		GorselEfekt.patlama(level, STIL_MT_PATLAMA, hedef.getBoundingBox().getCenter(), 2.2, 12);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5F, 0.8F);
	}

	// --- Tick ---------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		// Nişan Al: menzil statına seviyeye göre bonus (menzil halkası ve saldırı menzili bunu kullanır)
		durum.statlar.kaliciAyarla("menzil", "mt_nisan_al", pasifMenzil(durum));
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		Bomba b = v.bomba;
		if (b != null && (simdi >= b.bitis || !b.hedef.isAlive())) {
			if (b.hedef.level() == level && b.hedef.distanceTo(oyuncu) < 200) patlat(oyuncu, durum, v);
			else {
				bombaBitir(level, b);
				v.bomba = null;
			}
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (durum.statlar != null) durum.statlar.kaliciAyarla("menzil", "mt_nisan_al", 0);
		if (v.bomba != null) bombaBitir(oyuncu.level(), v.bomba);
		v.bomba = null;
		Zamanlayici.temizle(oyuncu);
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		// Bomba patlamadan söner (tick ölüyken çalışmaz: yoksa dirilince üsten patlardı)
		if (v.bomba != null) bombaBitir(oyuncu.level(), v.bomba);
		v.bomba = null;
		if (durum.statlar != null) durum.statlar.geciciKaldir("mt_hizli"); // Hızlı Ateş
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.bomba == null ? 0 : v.bomba.yigin;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, v.bomba != null ? 1 : 0, 0};
	}

	// --- Testler için -------------------------------------------------------------------------------------------------------

	public static int bombaYigini(PlayerState durum) {
		Veri v = durum.veri();
		return v.bomba == null ? -1 : v.bomba.yigin;
	}
}
