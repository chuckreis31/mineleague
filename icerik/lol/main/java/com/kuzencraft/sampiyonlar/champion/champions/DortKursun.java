package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Cephane;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GizliTuzak;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.HedefliAtis;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Dört Kurşun (Jhin esinli): her şeyi dörde bölen, gösteriye düşkün uzak menzil tetikçisi. Parti 17.
 * <ul>
 *   <li>Pasif – Kusursuz Dörtlü: 4 kurşunluk şarjör ({@link Cephane}); boşalınca 2,5 sn dolar. 4. kurşun her zaman kritik
 *       ve eksik canın %15-25'i ek fiziksel. Saldırı hızı sabit, bonus saldırı hızı ve kritik şansı SG'ye döner; kritikte
 *       kısa süre hız.</li>
 *   <li>1 – Zıplayan Fişek: hedefe atılan, en çok 3 kez yakındaki düşmana seken fişek; her ölen hedef sonrakini güçlendirir.</li>
 *   <li>2 – Uzak Hüküm: hazırlıktan sonra çok uzun çizgi; ilk şampiyonda durur, son 4 sn'de hasar yemişse kökler.</li>
 *   <li>3 – Sahne Kapanı: şarjlı görünmez çiçek tuzağı; basılınca yavaşlatır, açığa çıkarır, 2 sn sonra patlar.</li>
 *   <li>4 – Büyük Final: 10 sn yerinde kanal; koni içine 4 dev kurşun (tekrar bas), eksik cana göre güçlü, sonuncusu iki kat.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → dort_kursun}).
 */
@KayitSirasi(52)
@StilAraligi(17100)
public class DortKursun extends Champion {
	// Görsel stiller (17100-17199; çizimleri istemcide client/efekt/stil/DortKursunEfektleri)
	public static final int STIL_DK_ATIS = 17101;      // normal vuruş: ince altın kurşun (mermi)
	public static final int STIL_DK_DORDUNCU = 17102;  // 4. kurşun: kırmızı-altın iri kurşun (mermi)
	public static final int STIL_DK_FISEK = 17103;     // Zıplayan Fişek: dönen altın fişek (mermi)
	public static final int STIL_DK_HUKUM = 17104;     // Uzak Hüküm: ince kırmızı çizgi ve altın çekirdek (ışın)
	public static final int STIL_DK_CICEK = 17105;     // Sahne Kapanı: yerde kapalı çiçek (varlık)
	public static final int STIL_DK_ACAN = 17106;      // açan tuzak: kırmızı taç yaprakları halkası (yer)
	public static final int STIL_DK_PATLAMA = 17107;   // tuzak patlaması (patlama)
	public static final int STIL_DK_FINAL = 17108;     // Büyük Final kurşunu: uzun kırmızı-altın iz (mermi)
	public static final int STIL_DK_FLAS = 17109;      // namlu flaşı (patlama)
	public static final int STIL_DK_KONI = 17110;      // Büyük Final konisinin kenarı (ışın)

	private static final int FISEK = 0, HUKUM = 1, KAPAN = 2, FINAL = 3;
	/** 3B model özel klipleri ({@code ModelAnimasyon.OZEL + n}; istemcide DortKursunModeli): 4. kurşun, şarjör dolumu, R kurşunu. */
	public static final int ANIM_DORDUNCU = 0, ANIM_DOLUM = 1, ANIM_FINAL_ATIS = 2;
	/** R kurşununun geri tepme klibi (tick); bitince kanal duruşu kalan süreyle yeniden başlar (dort_kursun.json → mcKlipSuresi.final_atisi). */
	private static final int FINAL_ATIS_KLIBI = 16;
	static final String TUZAK_TURU = "dort_kursun.cicek";

	public DortKursun() {
		super("dort_kursun", "Jhin");
	}

	static final class Veri {
		Cephane cephane;
		/** Atılan ama henüz değmemiş 4. kurşunların çıkış tick'leri (isabette eksik can hasarı). */
		final ArrayDeque<Long> dorduncuUcan = new ArrayDeque<>();
		int sarj = -1, sarjSayac;
		boolean rAktif;
		Vec3 rYon;
		long rBas, rSonAtis;
		int rAtilan;
		final List<Integer> rGorseller = new ArrayList<>();
	}

	/** Son 4 sn'de hasar yiyen rakipler: hedef → (vuran takım anahtarı → bitiş tick'i). Uzak Hüküm köklemesi için. */
	private static final Map<LivingEntity, Map<String, Long>> ISARETLER = new HashMap<>();
	/** Son tuzak patlamasını yiyenler (hedef → tick): üst üste tuzak azaltması. */
	private static final Map<LivingEntity, Long> SON_TUZAK = new HashMap<>();

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new DortKursunBotu();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"İlham Ateşi", "Trajedi", "Esaret Çiçeği", "Son Perde"};
	}

	@Override
	public String rol() {
		return "Nişancı · Topçu";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Suflör",
				"Silahında 4 kurşun var; hepsi bitince 2,5 sn doldurursun (bu sırada normal vuruş yok), 10 sn vuruş yapmazsan da dolar. "
						+ "4. kurşun her zaman kritik vurur ve hedefin eksik canının %15-25'i kadar ek fiziksel verir. Saldırı hızın yalnız seviyeyle artar: "
						+ "SG'n %4-44 (seviyeye göre) artar, her %1 kritik şansı +%0,35, her %1 bonus saldırı hızı +%0,3 ekler. Kritik vurunca 2 sn %14 hız."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişangahtaki düşmana fişek atarsın; en çok 3 kez yakındaki başka düşmana seker: her birine 44-144 (+%44-74 SG) (+%60 YG) fiziksel. "
						+ "Vurulup ölen her hedef sonraki sekmeleri %35 güçlendirir. (7-5 sn)",
				"0,75 sn nişan alıp çok uzun bir çizgi atarsın: yoldakilere 70-210 (+%50 SG) fiziksel (minyonlara %75), ilk şampiyonda durur. "
						+ "Son 4 sn'de senden ya da dostundan hasar yemiş (ya da tuzağa basmış) şampiyon 1,25-2,25 sn köklenir. (12 sn)",
				"Nişan yerine görünmez bir çiçek tuzağı kurarsın (2 yük, yük 24-14 sn). Basan düşmanın çevresindekiler 2 sn %35 yavaşlar ve açığa çıkar, "
						+ "sonra tuzak patlar: 20-260 (+%120 SG) (+%100 YG) büyü. Rakip şampiyonu öldürünce yerinde bedava tuzak açar. (2 sn)",
				"10 sn yerinde durup silahını kurarsın; tekrar basınca baktığın yöne (ilk yönün ±30°'si) dev kurşun atarsın, en çok 4 kez. "
						+ "Her kurşun ilk şampiyonda durur: 64-192 (+%25 SG), hedefin eksik canına göre 4 katına kadar; 4. kurşun iki kat. "
						+ "%80 yavaşlatır, 2 sn açığa çıkarır. Bekleme kanal bitince başlar. (120-90 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case FISEK -> Nisan.hedef(lolBlok(FISEK, "menzil"));
			case HUKUM -> Nisan.cizgi(lolBlok(HUKUM, "menzil"), lolBlok(HUKUM, "genislik"));
			case KAPAN -> Nisan.alan(lolBlok(KAPAN, "menzil"), lolBlok(KAPAN, "yaricap"));
			case FINAL -> Nisan.cizgi(lolBlok(FINAL, "menzil"), lolBlok(FINAL, "genislik"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case FISEK -> 6 * 20;
			case HUKUM -> 12 * 20;
			case KAPAN -> 2 * 20;
			case FINAL -> 105 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		Veri v = durum.veri();
		return slot == FINAL && v.rAktif;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (durum.statlar == null) return false;
		if (v.rAktif && slot != FINAL) return false; // Büyük Final kanalında yalnız ulti
		return switch (slot) {
			case FISEK -> fisek(oyuncu, durum);
			case HUKUM -> hukum(oyuncu, durum);
			case KAPAN -> kapan(oyuncu, durum, v);
			case FINAL -> fin(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Kusursuz Dörtlü -----------------------------------------------------------------------------------------------

	private static Cephane cephane(PlayerState durum, Veri v) {
		var p = durum.statlar.veri.pasif;
		int dolum = (int) Math.round(p.d("dolum") * 20);
		if (v.cephane == null) v.cephane = new Cephane((int) Math.round(p.d("mermi")), dolum, (int) Math.round(p.d("vurussuzDolum") * 20), dolum);
		return v.cephane;
	}

	@Override
	public Cephane cephane(PlayerState durum) {
		if (durum.statlar == null) return null;
		return cephane(durum, durum.veri());
	}

	/** 4. kurşun hep kritik: HUD'da ayrı renk, sıradaki mermi o iken ekran kenarı uyarısı. */
	@Override
	public boolean sonMermiOzel() {
		return true;
	}

	/** Büyük Final kanalında sol tık da kurşun atar (R'ye yeniden basmak gibi). */
	@Override
	public int solTikYuvasi(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.rAktif ? FINAL : -1;
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return !v.rAktif;
	}

	/** 4. kurşun her zaman kritik (cephane bu vuruşta harcandı: sırası 4). */
	@Override
	public boolean zorunluKritik(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return v.cephane != null && v.cephane.sonSira() == v.cephane.kapasite();
	}

	/** Mermi atılırken çağrılır (motor, harcanan kurşundan sonra): 4. kurşun iri görünür ve isabette eksik can hasarı alır. */
	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		while (!v.dorduncuUcan.isEmpty() && simdi - v.dorduncuUcan.peekFirst() > 60) v.dorduncuUcan.pollFirst();
		if (v.cephane != null && v.cephane.sonSira() == v.cephane.kapasite()) {
			v.dorduncuUcan.addLast(simdi);
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.35F, 1.8F);
			GorselEfekt.patlama(oyuncu.level(), STIL_DK_FLAS, Hedefleme.namlu(oyuncu, 0.9, 0.3, -0.3), 0.7, 4);
			modelDorduncu(oyuncu, v);
			return STIL_DK_DORDUNCU;
		}
		v.dorduncuUcan.addLast(-simdi - 1); // sıradan kurşun (negatif: sırayı tutar)
		return STIL_DK_ATIS;
	}

	/** 3B model: 4. kurşunun klibi, atış klibi bitince şarjör dolumu (kalan dolum süresince). */
	private static void modelDorduncu(ServerPlayer oyuncu, Veri v) {
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_DORDUNCU, 0);
		Zamanlayici.sonra(oyuncu, 14, () -> {
			int kalan = v.cephane == null ? 0 : v.cephane.dolumKalan(oyuncu.level().getGameTime());
			if (kalan > 4 && !v.rAktif) ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_DOLUM, kalan);
		});
	}

	@Override
	public double saldiriGorselBoyutu(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		Long son = v.dorduncuUcan.peekLast();
		return son != null && son >= 0 ? 0.55 : 0.3;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		Long cikis = v.dorduncuUcan.pollFirst();
		boolean dorduncu = cikis != null && cikis >= 0;
		var p = durum.statlar.veri.pasif;
		if (dorduncu && hedef.isAlive() && !(hedef instanceof Yapi)) {
			double eksik = Hasar.lolCan(hedef) - Hasar.lolCan(hedef, hedef.getHealth());
			double ek = Math.max(0, eksik) * kademe(durum, p.dizi("eksikCanSeviyeleri"), p, "eksikCan");
			if (!(hedef instanceof ServerPlayer) && !(hedef instanceof Kukla) && !(hedef instanceof com.kuzencraft.sampiyonlar.mac.Minyon)) {
				ek = Math.min(ek, p.d("canavarSiniri"));
			}
			if (ek > 0) Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.FIZIKSEL);
		}
		if (kritik) {
			double hiz = p.d("hareket") + p.d("shHareket") * durum.statlar.bonusSaldiriHizi();
			durum.statlar.geciciEkle("hareket", "dk_kritik", hiz, (int) Math.round(p.d("hareketSure") * 20), oyuncu.level().getGameTime());
		}
	}

	private static double kademe(PlayerState durum, com.google.gson.JsonArray esikler, LolVeri.Yetenek p, String anahtar) {
		int k = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) k = i + 1;
		return p.d(anahtar, k);
	}

	/** Bonus SG: toplam SG'nin %4-44'ü + kritik şansı ve bonus saldırı hızı dönüşümü (her tick güncellenir). */
	private static void pasifSg(PlayerState durum) {
		var st = durum.statlar;
		var p = st.veri.pasif;
		double oran = LolVeri.seviyeArasi(p.d("adSv1"), p.d("adSv18"), st.seviye) + p.d("kritikAd") * st.kritik()
				+ p.d("shAd") * st.bonusSaldiriHizi();
		double digeri = st.ad() - st.kalici("ad", "dort_kursun.pasif");
		double yeni = digeri * oran;
		if (Math.abs(yeni - st.kalici("ad", "dort_kursun.pasif")) > 1.0E-6) st.kaliciAyarla("ad", "dort_kursun.pasif", yeni);
	}

	// --- 1: Zıplayan Fişek ---------------------------------------------------------------------------------------------------

	private boolean fisek(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(FISEK, "menzil") + OtomatikSaldiri.MENZIL_PAYI + 0.6;
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil, e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.hedef_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, FISEK)));
			return false;
		}
		Zamanlayici.sonra(oyuncu, durum.tick(FISEK, "gecikme"), () -> {
			if (!oyuncu.isAlive() || KitleKontrol.sersemMi(oyuncu) || KitleKontrol.susturulduMu(oyuncu)) return;
			ServerLevel level = oyuncu.level();
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.9F, 0.7F);
			fisekAt(oyuncu, durum, hedef, Hedefleme.namlu(oyuncu, 0.6, 0.35, 0.3), durum.blok(FISEK, "hiz") / 20, new HashSet<>(), 0, 0);
		});
		return true;
	}

	/** @param sekme kaçıncı atış (0 = ilk) @param olum şimdiye kadar ölen hedef */
	private void fisekAt(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, Vec3 bas, double hiz, Set<LivingEntity> vurulan, int sekme, int olum) {
		vurulan.add(hedef);
		HedefliAtis.at(oyuncu, hedef, bas, hiz, STIL_DK_FISEK, 0.5, e -> {
			double hasar = (durum.d(FISEK, "hasar") + durum.ad() * durum.d(FISEK, "adOrani") + durum.ap() * durum.d(FISEK, "apOrani"))
					* (1 + durum.d(FISEK, "olumArtisi") * olum);
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
			ServerLevel level = oyuncu.level();
			GorselEfekt.patlama(level, STIL_DK_PATLAMA, e.getBoundingBox().getCenter(), 0.8, 6);
			level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.7F, 1.3F);
			int yeniOlum = olum + (e.isAlive() ? 0 : 1);
			if (sekme >= (int) Math.round(durum.d(FISEK, "ekHedef"))) return;
			double r = durum.blok(FISEK, "sekme");
			LivingEntity sonraki = null;
			double en = Double.MAX_VALUE;
			for (LivingEntity x : KitleKontrol.alandakiDusmanlar(oyuncu, e.position(), r, 3)) {
				if (vurulan.contains(x) || x == e || x instanceof Yapi || !Hedefleme.gorunur(oyuncu, x)) continue;
				double d = x.distanceToSqr(e);
				if (d < en) {
					en = d;
					sonraki = x;
				}
			}
			if (sonraki != null) {
				fisekAt(oyuncu, durum, sonraki, e.getBoundingBox().getCenter(), durum.blok(FISEK, "sekmeHiz") / 20, vurulan, sekme + 1, yeniOlum);
			}
		});
	}

	// --- 2: Uzak Hüküm -------------------------------------------------------------------------------------------------------

	private static String anahtar(ServerPlayer p) {
		String t = Takimlar.takimi(p);
		return t != null ? t : p.getStringUUID();
	}

	private static boolean sampiyon(LivingEntity e) {
		return (e instanceof ServerPlayer || e instanceof Kukla) && !(e instanceof Yapi);
	}

	/** Bu takımın son {@code isaretSure} içinde hasar verdiği ya da tuzağına basan rakip mi? */
	private static boolean isaretli(ServerPlayer oyuncu, LivingEntity e) {
		Map<String, Long> m = ISARETLER.get(e);
		Long b = m == null ? null : m.get(anahtar(oyuncu));
		return b != null && b >= oyuncu.level().getGameTime();
	}

	private static void isaretle(ServerPlayer kim, LivingEntity e, int sure) {
		ISARETLER.computeIfAbsent(e, x -> new HashMap<>()).merge(anahtar(kim), kim.level().getGameTime() + sure, Math::max);
	}

	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (hasar <= 0 || !sampiyon(hedef) || !(kaynak.getEntity() instanceof ServerPlayer vuran)) return;
		if (!KitleKontrol.dusmanMi(vuran, hedef)) return;
		var v = LolVeri.get(id());
		if (v == null) return;
		if (ISARETLER.size() > 64) ISARETLER.keySet().removeIf(e -> !e.isAlive() || e.isRemoved());
		isaretle(vuran, hedef, (int) Math.round(v.yetenek(HUKUM).d("isaretSure") * 20));
	}

	private boolean hukum(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		int gecikme = durum.tick(HUKUM, "gecikme");
		Vec3 yon = oyuncu.getLookAngle();
		KitleKontrol.kokle(oyuncu, gecikme);
		GorselEfekt.varlik(level, SerifNisanci.STIL_SN_NISAN, oyuncu, 0.6, gecikme);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
		Zamanlayici.sonra(oyuncu, gecikme, () -> {
			if (!oyuncu.isAlive() || KitleKontrol.sersemMi(oyuncu) || KitleKontrol.susturulduMu(oyuncu)) return;
			Vec3 bas = oyuncu.getEyePosition().add(0, -0.35, 0);
			Vec3 d = oyuncu.getLookAngle(); // hazırlıkta dönülebilir (LoL: atış anındaki yön)
			if (d.lengthSqr() < 1.0E-4) d = yon;
			double uzunluk = durum.blok(HUKUM, "menzil");
			Vec3 son = Hedefleme.isinSonu(oyuncu, bas, d, uzunluk);
			uzunluk = bas.distanceTo(son);
			List<LivingEntity> yoldakiler = new ArrayList<>(Hedefleme.cizgidekiDusmanlar(oyuncu, bas, d, uzunluk, durum.blok(HUKUM, "genislik") / 2 + 0.3));
			yoldakiler.removeIf(e -> e instanceof Yapi);
			Vec3 b0 = bas;
			yoldakiler.sort(java.util.Comparator.comparingDouble(e -> e.position().distanceToSqr(b0)));
			double hasar = durum.d(HUKUM, "hasar") + durum.ad() * durum.d(HUKUM, "adOrani");
			for (LivingEntity e : yoldakiler) {
				boolean sampiyonMu = sampiyon(e);
				boolean kok = sampiyonMu && isaretli(oyuncu, e);
				Hasar.yetenek(oyuncu, e, e instanceof com.kuzencraft.sampiyonlar.mac.Minyon ? hasar * durum.d(HUKUM, "minyonOrani") : hasar, Hasar.Tur.FIZIKSEL);
				if (kok) {
					KitleKontrol.kokle(e, durum.tick(HUKUM, "kok"));
					GorselEfekt.patlama(level, STIL_DK_PATLAMA, e.getBoundingBox().getCenter(), 1.0, 8);
				}
				if (sampiyonMu) {
					son = e.getBoundingBox().getCenter();
					break;
				}
			}
			GorselEfekt.isin(level, STIL_DK_HUKUM, bas.add(d.scale(0.9)), son, (float) durum.blok(HUKUM, "genislik"), 12);
			GorselEfekt.patlama(level, STIL_DK_FLAS, bas.add(d.scale(0.9)), 1.0, 5);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.2F, 0.6F);
		});
		return true;
	}

	// --- 3: Sahne Kapanı -----------------------------------------------------------------------------------------------------

	private static int maksSarj(PlayerState durum) {
		return (int) Math.round(durum.d(KAPAN, "sarj"));
	}

	private boolean kapan(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (v.sarj <= 0) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.dort_kursun.tuzak_yok", String.format("%.1f", v.sarjSayac / 20.0)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(KAPAN, "menzil");
		Vec3 yer = Hedefleme.yereNisan(oyuncu, menzil + 2);
		if (yer == null) return false;
		Vec3 fark = new Vec3(yer.x - oyuncu.getX(), 0, yer.z - oyuncu.getZ());
		if (fark.length() > menzil) {
			Vec3 k = oyuncu.position().add(fark.normalize().scale(menzil));
			Vec3 z = Hedefleme.zemin(level, new Vec3(k.x, yer.y + 1, k.z), 3, 8);
			if (z != null) yer = z;
		}
		if (v.sarj == maksSarj(durum)) v.sarjSayac = durum.tick(KAPAN, "sarjYenileme");
		v.sarj--;
		Vec3 el = oyuncu.getEyePosition().add(0, -0.3, 0);
		GorselEfekt.mermi(level, STIL_DK_FISEK, el, yer.subtract(el), 1.4, el.distanceTo(yer), 0.4, null);
		tuzakKoy(oyuncu, durum, yer);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.PLAYERS, 1.2F, 0.9F);
		return true;
	}

	private void tuzakKoy(ServerPlayer oyuncu, PlayerState durum, Vec3 yer) {
		GizliTuzak.koy(oyuncu, yer, TUZAK_TURU, durum.tick(KAPAN, "kurulma"), durum.tick(KAPAN, "omur"), durum.blok(KAPAN, "tetik"),
				1, 1, 1, STIL_DK_CICEK, (t, sahip) -> ac(sahip, t.position()));
	}

	/** Tuzak açar: çevre yavaşlar ve açığa çıkar, {@code patlama} sn sonra patlar. */
	private void ac(ServerPlayer sahip, Vec3 yer) {
		PlayerState d = AbilityManager.durumVarsa(sahip, this);
		if (d == null || d.statlar == null) return;
		ServerLevel level = sahip.level();
		double r = d.blok(KAPAN, "yaricap");
		int bekle = d.tick(KAPAN, "patlama");
		String takim = Takimlar.takimi(sahip);
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(sahip, yer, r, 3)) {
			if (e instanceof Yapi) continue;
			KitleKontrol.yavaslat(e, bekle, d.d(KAPAN, "yavas"));
			if (takim != null) EkGorus.aciga(takim, e, Mac.oyunSuresi() + d.tick(KAPAN, "acigaSure"));
			if (sampiyon(e)) isaretle(sahip, e, (int) Math.round(d.d(HUKUM, "isaretSure") * 20));
		}
		GorselEfekt.yer(level, STIL_DK_ACAN, yer.add(0, 0.05, 0), r, bekle + 4);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.SPORE_BLOSSOM_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
		Zamanlayici.sonra(sahip, bekle, () -> patlat(sahip, yer));
	}

	private void patlat(ServerPlayer sahip, Vec3 yer) {
		PlayerState d = AbilityManager.durumVarsa(sahip, this);
		if (d == null || d.statlar == null) return;
		ServerLevel level = sahip.level();
		double r = d.blok(KAPAN, "yaricap");
		double hasar = d.d(KAPAN, "hasar") + d.ad() * d.d(KAPAN, "adOrani") + d.ap() * d.d(KAPAN, "apOrani");
		long simdi = level.getGameTime();
		int azaltmaSure = d.tick(KAPAN, "azaltmaSure");
		SON_TUZAK.values().removeIf(t -> simdi - t > azaltmaSure);
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(sahip, yer, r, 3)) {
			if (e instanceof Yapi) continue;
			double h = hasar;
			Long son = SON_TUZAK.get(e);
			if (son != null && simdi - son <= azaltmaSure) h *= d.d(KAPAN, "azaltma");
			if (e instanceof com.kuzencraft.sampiyonlar.mac.Minyon) h *= d.d(KAPAN, "minyonOrani");
			Hasar.yetenek(sahip, e, h, Hasar.Tur.BUYU);
			SON_TUZAK.put(e, simdi);
		}
		GorselEfekt.patlama(level, STIL_DK_PATLAMA, yer.add(0, 0.6, 0), r, 12);
		level.playSound(null, yer.x, yer.y, yer.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
	}

	/** Rakip şampiyonu öldürünce yerinde bedava açan tuzak (LoL: Ölümde Güzellik). */
	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer sahip) || !sampiyon(olen) || sahip.isAlliedTo(olen) || olen == sahip) return;
		PlayerState d = AbilityManager.durumVarsa(sahip, this);
		if (d == null || d.statlar == null || d.derece(KAPAN) <= 0) return;
		ac(sahip, olen.position());
	}

	// --- 4: Büyük Final ------------------------------------------------------------------------------------------------------

	private boolean fin(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		if (v.rAktif) {
			// Tekrar basış: kurşun (ilki kanaldan 0,2 sn sonra, sonrakiler 1 sn arayla)
			if (v.rAtilan == 0 ? simdi - v.rBas >= durum.tick(FINAL, "gecikme") : simdi - v.rSonAtis >= durum.tick(FINAL, "atisAraligi")) {
				finalAtis(oyuncu, durum, v);
			}
			return false;
		}
		Vec3 b = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(b.x, 0, b.z);
		v.rYon = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		v.rAktif = true;
		v.rBas = simdi;
		v.rSonAtis = simdi;
		v.rAtilan = 0;
		int sure = durum.tick(FINAL, "sure");
		// Koninin iki kenarı (yalnız sahibi ve yakındakiler görür; görsel)
		double menzil = Math.min(durum.blok(FINAL, "menzil"), 30);
		double yarim = Math.toRadians(durum.d(FINAL, "aci") / 2);
		Vec3 bas = oyuncu.position().add(0, 0.1, 0);
		for (double a : new double[] {-yarim, yarim}) {
			Vec3 k = dondur(v.rYon, a);
			v.rGorseller.add(GorselEfekt.isin(level, STIL_DK_KONI, bas, bas.add(k.scale(menzil)), 0.15, sure));
		}
		Runnable bitti = () -> finalBitti(oyuncu, durum, v);
		Kanal.baslat(oyuncu, sure, true, null, bitti, bitti);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
		return true;
	}

	private void finalBitti(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.rAktif) return;
		v.rAktif = false;
		for (int id : v.rGorseller) GorselEfekt.bitir(oyuncu.level(), id, oyuncu.position());
		v.rGorseller.clear();
		ModelAnimasyon.dur(oyuncu, FINAL); // 3B model: kanal duruşu biter (son kurşunun geri tepmesi kendi süresince oynar)
		durum.sayaclar[FINAL] = bekleme(FINAL, durum); // LoL: bekleme kanal bitince başlar
		durum.maksSayaclar[FINAL] = durum.sayaclar[FINAL];
	}

	private static Vec3 dondur(Vec3 yon, double aci) {
		double c = Math.cos(aci), s = Math.sin(aci);
		return new Vec3(yon.x * c - yon.z * s, 0, yon.x * s + yon.z * c);
	}

	/** Bakış yönü konide mi tutulur: kilitli yönden en çok yarım açı. */
	private static Vec3 koniYonu(Vec3 kilit, Vec3 bakis, double yarim) {
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		if (duz.lengthSqr() < 1.0E-4) return kilit;
		duz = duz.normalize();
		double aci = Math.atan2(kilit.x * duz.z - kilit.z * duz.x, kilit.x * duz.x + kilit.z * duz.z);
		aci = Math.max(-yarim, Math.min(yarim, aci));
		Vec3 y = dondur(kilit, aci);
		return new Vec3(y.x, bakis.y * 0.3, y.z).normalize();
	}

	private void finalAtis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		v.rAtilan++;
		v.rSonAtis = level.getGameTime();
		int toplam = (int) Math.round(durum.d(FINAL, "atis"));
		boolean son = v.rAtilan >= toplam;
		Vec3 yon = koniYonu(v.rYon, oyuncu.getLookAngle(), Math.toRadians(durum.d(FINAL, "aci") / 2));
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.8, 0.3, -0.25);
		double taban = durum.d(FINAL, "hasar") + durum.ad() * durum.d(FINAL, "adOrani");
		double carpan = son ? durum.d(FINAL, "sonCarpan") : 1;
		Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(FINAL, "hiz") / 20, durum.blok(FINAL, "menzil"))
				.genislik(durum.blok(FINAL, "genislik") / 2 + 0.2)
				.maksIsabet(Integer.MAX_VALUE)
				.filtre(e -> !(e instanceof Yapi))
				.gorsel(STIL_DK_FINAL, son ? 1.0F : 0.7F)
				.isabet((e, m) -> {
					double eksikOran = 1 - e.getHealth() / Math.max(1.0E-3, e.getMaxHealth());
					double h = taban * (1 + durum.d(FINAL, "eksikCanCarpani") * Math.max(0, Math.min(1, eksikOran))) * carpan;
					Hasar.yetenek(oyuncu, e, h, Hasar.Tur.FIZIKSEL);
					if (sampiyon(e)) {
						KitleKontrol.yavaslat(e, durum.tick(FINAL, "yavasSure"), durum.d(FINAL, "yavas"));
						String takim = Takimlar.takimi(oyuncu);
						if (takim != null) EkGorus.aciga(takim, e, Mac.oyunSuresi() + durum.tick(FINAL, "acigaSure"));
						GorselEfekt.patlama(level, STIL_DK_PATLAMA, e.getBoundingBox().getCenter(), son ? 1.6 : 1.1, 8);
						m.dur();
					}
				}));
		GorselEfekt.patlama(level, STIL_DK_FLAS, bas, son ? 1.4 : 1.0, 5);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, son ? 1.2F : 0.8F, son ? 0.6F : 0.9F);
		// 3B model: bir tur geri tepme, sonra kanal duruşu kalan süreyle (son kurşunda kanal biter)
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + ANIM_FINAL_ATIS, FINAL_ATIS_KLIBI);
		if (!son) {
			long atis = v.rSonAtis;
			Zamanlayici.sonra(oyuncu, FINAL_ATIS_KLIBI, () -> {
				int kalan = durum.tick(FINAL, "sure") - (int) (oyuncu.level().getGameTime() - v.rBas);
				if (v.rAktif && v.rSonAtis == atis && kalan > 0) ModelAnimasyon.yayinla(oyuncu, FINAL, kalan);
			});
		}
		if (son) Kanal.kes(oyuncu);
	}

	// --- Tick / HUD ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		pasifSg(durum);
		cephane(durum, v);
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (v.sarj < maksSarj(durum) && --v.sarjSayac <= 0) {
			v.sarj++;
			v.sarjSayac = durum.tick(KAPAN, "sarjYenileme");
		}
		// Bot ultide hedefe nişan alıp tekrar basar (mac/BotOzel.kanalda; kendiliğinden atış yok: hedefsiz kurşun boşa gitmesin)
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.rAktif) finalBitti(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		GizliTuzak.sahibininkileriKaldir(oyuncu.getUUID());
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		Kanal.kes(oyuncu);
		Zamanlayici.temizle(oyuncu);
		for (int id : v.rGorseller) GorselEfekt.bitir(oyuncu.level(), id, oyuncu.position());
		v.rGorseller.clear();
		v.rAktif = false;
		if (durum.statlar != null) {
			durum.statlar.kaliciAyarla("ad", "dort_kursun.pasif", 0);
			durum.statlar.geciciKaldir("dk_kritik");
		}
	}

	@Override
	public void macTemizligi(List<ServerPlayer> oyuncular) {
		hepsiniTemizle();
	}

	private static void hepsiniTemizle() {
		ISARETLER.clear();
		SON_TUZAK.clear();
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.cephane == null ? 4 : v.cephane.kalan(oyuncu.level().getGameTime());
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.dort_kursun", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, Math.max(0, v.sarj) == 0 ? v.sarjSayac : 0, v.rAktif ? 1 : 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int kursun(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.cephane == null ? -1 : v.cephane.kalan(oyuncu.level().getGameTime());
	}

	public static boolean doluyor(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.cephane != null && v.cephane.doluyor(oyuncu.level().getGameTime());
	}

	public static int tuzakSarj(PlayerState durum) {
		Veri v = durum.veri();
		return v.sarj < 0 ? maksSarj(durum) : v.sarj;
	}

	public static List<GizliTuzak> tuzaklar(ServerPlayer oyuncu) {
		return GizliTuzak.sahibinkiler(oyuncu.getUUID(), TUZAK_TURU);
	}

	public static boolean finalSuruyor(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAktif;
	}

	/** Büyük Final kanalında kilitlenen yön (kanal yoksa null). Botlar hedefi koni içinde arar. */
	public static Vec3 finalYonu(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAktif ? v.rYon : null;
	}

	/** Koninin yarım açısı (radyan). */
	public static double finalYarimAci(PlayerState durum) {
		return Math.toRadians(durum.d(FINAL, "aci") / 2);
	}

	/** Kanaldaki tekrar basış şimdi bir kurşun atar mı (ilki 0,2 sn sonra, sonrakiler 1 sn arayla)? */
	public static boolean finalHazir(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (!v.rAktif) return false;
		long simdi = oyuncu.level().getGameTime();
		return v.rAtilan == 0 ? simdi - v.rBas >= durum.tick(FINAL, "gecikme") : simdi - v.rSonAtis >= durum.tick(FINAL, "atisAraligi");
	}

	public static int finalAtilan(PlayerState durum) {
		Veri v = durum.veri();
		return v.rAtilan;
	}

	public static boolean isaretliMi(ServerPlayer oyuncu, LivingEntity e) {
		return isaretli(oyuncu, e);
	}

	static {
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("DortKursun", DortKursun::hepsiniTemizle); // sıfırlama defteri
	}
}
