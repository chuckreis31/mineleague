package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.ModelBayraklari;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.YetenekEvrimi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Boşluk Gezgini (Kai'Sa esinli): canlı zırhıyla evrilen avcı nişancı. Parti 20; ortak {@link YetenekEvrimi}
 * ({@link YetenekEvrimi.Tur#ESIK}: bonus stat eşiği tutunca yetenek kendiliğinden evrilir).
 * <ul>
 *   <li>Pasif – Plazma Yarası: vuruşlar plazma yükler ve ek büyü hasarı verir; 5. yük patlar (eksik canın %15'i +).</li>
 *   <li>1 – Füze Yağmuru: yakındaki düşmanlara dağılan 6 füze. Evrim (100 SG): 12 füze.</li>
 *   <li>2 – İz Süren Atış: uzun menzilli tek atış; 2 plazma, açığa çıkarır. Evrim (100 YG): 3 plazma, şampiyona isabette %75 iade.</li>
 *   <li>3 – Güç Taşkını: dolarken hızlanır, sonra saldırı hızı. Evrim (%100 bonus saldırı hızı): dolumun başında görünmezlik.</li>
 *   <li>4 – Av Atılımı: plazma yemiş rakip şampiyonun yanına atılır, kalkan alır.</li>
 * </ul>
 * Evrimler zırhın görünüşünü değiştirir ({@link #BAYRAK_KAPSUL}, {@link #BAYRAK_TOP}, {@link #BAYRAK_KANAT}). Sayılar
 * {@code lol_degerleri.json → bosluk_gezgini}.
 */
@KayitSirasi(62)
@StilAraligi(20200)
public class BoslukGezgini extends Champion implements YetenekEvrimi.Evrilen {
	// Görsel stiller (20200-20299; çizimleri istemcide client/efekt/stil/BoslukGezginiEfektleri)
	public static final int STIL_BG_FUZE = 20201;      // Füze Yağmuru füzesi (mermi)
	public static final int STIL_BG_ISIN = 20202;      // İz Süren Atış (mermi)
	public static final int STIL_BG_PLAZMA = 20203;    // plazma yükü / patlaması (patlama)
	public static final int STIL_BG_DOLUM = 20204;     // Güç Taşkını (varlık)
	public static final int STIL_BG_ATILIM = 20205;    // Av Atılımı izi + kalkan (varlık)
	public static final int STIL_BG_VURUS = 20206;     // normal vuruş mermisi (mermi)

	/** Görünüş bayrakları: evrilen yuva = bit (omuz kapsülleri Q, kol topu W, sırt kanatları E). */
	public static final int BAYRAK_KAPSUL = 0, BAYRAK_TOP = 1, BAYRAK_KANAT = 2;

	private static final int YAGMUR = 0, IZ = 1, DOLUM = 2, ATILIM = 3;

	public BoslukGezgini() {
		super("bosluk_gezgini", "Kai'Sa");
	}

	static final class Yuk {
		int sayi;
		long son;
	}

	static final class Veri {
		/** Hedef → plazma yükü (yalnız bu Boşluk Gezgini'nin). */
		final Map<UUID, Yuk> yukler = new HashMap<>();
		/** Hedef → son plazma anı (Av Atılımı işareti; patlama yükü harcasa da kalır). */
		final Map<UUID, Long> isaret = new HashMap<>();
		long dolumBitis;
		int dolumGorsel = -1;
		/** Son Av Atılımı varış noktası (sunucu; testler). */
		Vec3 sonVaris;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Icathia Yaylımı", "Hiçlik Topu", "Gücün Sınırı", "Ölümcül Dürtü"};
	}

	@Override
	public String rol() {
		return "Nişancı · Avcı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"İkinci Deri", "Vuruşların 4 sn süren plazma yükler, 4-30 (+%12 YG) ve yük başına 1-8 (+%3 YG) ek büyü hasarı verir; "
				+ "5. yük patlar: hedefin eksik canının %15'i (+%6 / 100 YG) büyü. Bonus stat eşiği tutunca yeteneklerin kendiliğinden evrilir."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Yakındaki düşmanlara dağılan 6 füze: her biri 40-100 (+%55 bonus SG) (+%20 YG) fiziksel; aynı hedefe sonrakiler %25. "
						+ "Evrim (100 SG): 12 füze. (10-6 sn)",
				"Uzun menzilli iz süren atış: ilk birime 30-130 (+%130 SG) (+%45 YG) büyü, 2 plazma, 4 sn görünür. "
						+ "Evrim (100 YG): 3 plazma, şampiyona isabette beklemenin %75'i geri gelir. (20-14 sn)",
				"1,2 sn dolarken %55-150 hızlanırsın (bonus saldırı hızıyla artar, dolum kısalır), sonra 4 sn %40-80 saldırı hızı. "
						+ "Her vuruş beklemeyi 0,5 sn indirir. Evrim (%100 bonus saldırı hızı): dolumun başında 0,5 sn görünmezlik. (16-10 sn)",
				"Son 4 sn'de plazma yemiş, görünen rakip şampiyonun yanına atılırsın; 2 sn 100-200 (+%90-180 SG) (+%120 YG) kalkan. (130-70 sn)",
		};
	}

	// --- Evrim kuralı (eşik) ------------------------------------------------------------------------------------------------

	@Override
	public YetenekEvrimi.Tur evrimTuru() {
		return YetenekEvrimi.Tur.ESIK;
	}

	@Override
	public int evrimYuvalari() {
		return 0b0111; // ulti evrilmez
	}

	/** Eşiğe göre değer / eşik (Q: eşya + seviye artışı SG, W: YG, E: eşya + seviye artışı bonus saldırı hızı). */
	private static double esikOrani(PlayerState s, int slot) {
		Statlar st = s.statlar;
		if (st == null) return 0;
		LolVeri.Yetenek p = st.veri.pasif;
		return switch (slot) {
			case YAGMUR -> (st.ad() - st.veri.stat("saldiriGucu", 1)) / p.d("esikAd");
			case IZ -> st.ap() / p.d("esikAp");
			case DOLUM -> st.bonusSaldiriHizi() / p.d("esikSaldiriHizi");
			default -> 0;
		};
	}

	@Override
	public boolean esikte(ServerPlayer p, PlayerState s, int slot) {
		return esikOrani(s, slot) >= 1 - 1.0E-9;
	}

	@Override
	public int esikIlerleme(ServerPlayer p, PlayerState s, int slot) {
		return (int) Math.floor(Math.min(1, Math.max(0, esikOrani(s, slot))) * 100);
	}

	private static boolean ev(PlayerState durum, int slot) {
		return YetenekEvrimi.evrildi(durum, slot);
	}

	// --- Gösterge / bekleme -------------------------------------------------------------------------------------------------

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case YAGMUR -> Nisan.cevre(lolBlok(YAGMUR, "menzil"));
			case IZ -> Nisan.cizgi(lolBlok(IZ, "menzil"), lolBlok(IZ, "genislik"));
			case ATILIM -> Nisan.hedef(lolBlok(ATILIM, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case YAGMUR -> 8 * 20;
			case IZ -> 17 * 20;
			case DOLUM -> 13 * 20;
			case ATILIM -> 100 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == ATILIM;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		return switch (slot) {
			case YAGMUR -> yagmur(oyuncu, durum);
			case IZ -> iz(oyuncu, durum);
			case DOLUM -> dolum(oyuncu, durum, v);
			case ATILIM -> atilim(oyuncu, durum, v);
			default -> false;
		};
	}

	private static boolean vurulabilir(LivingEntity e) {
		return !(e instanceof Yapi);
	}

	// --- Pasif: plazma -------------------------------------------------------------------------------------------------------

	/** Hedefe {@code n} plazma yükler; 5. yükte patlar. Hedefi Av Atılımı için işaretler. */
	public void plazma(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, int n) {
		if (durum.statlar == null || !hedef.isAlive() || n <= 0) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		LolVeri.Yetenek p = durum.statlar.veri.pasif;
		Yuk y = v.yukler.computeIfAbsent(hedef.getUUID(), k -> new Yuk());
		if (simdi - y.son > Math.round(p.d("sure") * 20)) y.sayi = 0;
		y.son = simdi;
		v.isaret.put(hedef.getUUID(), simdi);
		int azami = (int) p.d("azami");
		y.sayi += n;
		if (y.sayi >= azami) {
			y.sayi = 0;
			patla(oyuncu, durum, hedef);
		} else {
			GorselEfekt.patlama(oyuncu.level(), STIL_BG_PLAZMA, hedef.getBoundingBox().getCenter(), 0.4 + 0.15 * y.sayi, 6);
		}
	}

	private static void patla(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		LolVeri.Yetenek p = durum.statlar.veri.pasif;
		double eksik = Math.max(0, Hasar.lolCan(hedef) - Hasar.lolCan(hedef, hedef.getHealth()));
		double hasar = eksik * (p.d("patlama") + durum.ap() * p.d("patlamaAp"));
		if (OrmanYavrusu.canavarMi(hedef)) hasar = Math.min(hasar, p.d("canavarSiniri"));
		if (hasar > 0) Hasar.procHasar(oyuncu, hedef, hasar, Hasar.Tur.BUYU);
		ServerLevel level = oyuncu.level();
		GorselEfekt.patlama(level, STIL_BG_PLAZMA, hedef.getBoundingBox().getCenter(), 1.6, 10);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
	}

	/** Testler: hedefteki plazma yükü. */
	public static int yuk(PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		Yuk y = v.yukler.get(hedef.getUUID());
		return y == null ? 0 : y.sayi;
	}

	/** Testler: son Av Atılımı'nın sunucudaki varış noktası (null: yok). */
	public static Vec3 sonVaris(PlayerState durum) {
		Veri v = durum.veri();
		return v.sonVaris;
	}

	/** Av Atılımı işareti: son {@code isaretSure} içinde bu Boşluk Gezgini'nin plazmasını yemiş mi? */
	public static boolean isaretliMi(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		Long t = v.isaret.get(hedef.getUUID());
		return t != null && oyuncu.level().getGameTime() - t <= durum.tick(ATILIM, "isaretSure");
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null || !vurulabilir(hedef)) return;
		Veri v = durum.veri();
		LolVeri.Yetenek p = durum.statlar.veri.pasif;
		int sv = durum.statlar.seviye;
		Yuk y = v.yukler.get(hedef.getUUID());
		long simdi = oyuncu.level().getGameTime();
		int var = y == null || simdi - y.son > Math.round(p.d("sure") * 20) ? 0 : y.sayi;
		double ek = LolVeri.seviyeArasi(p.d("hasar1"), p.d("hasar18"), sv) + durum.ap() * p.d("apOrani")
				+ var * (LolVeri.seviyeArasi(p.d("yukHasar1"), p.d("yukHasar18"), sv) + durum.ap() * p.d("yukApOrani"));
		Hasar.procHasar(oyuncu, hedef, ek, Hasar.Tur.BUYU);
		plazma(oyuncu, durum, hedef, 1);
		// Güç Taşkını: her vuruş beklemeyi 0,5 sn indirir
		durum.sayaclar[DOLUM] = Math.max(0, durum.sayaclar[DOLUM] - durum.tick(DOLUM, "vurusIndirim"));
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return oyuncu.level().getGameTime() >= v.dolumBitis; // dolarken vuramaz
	}

	@Override
	public int saldiriGorseli(ServerPlayer oyuncu, PlayerState durum) {
		return STIL_BG_VURUS;
	}

	// --- 1: Füze Yağmuru ----------------------------------------------------------------------------------------------------

	private boolean yagmur(ServerPlayer oyuncu, PlayerState durum) {
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(YAGMUR, "menzil");
		List<LivingEntity> hedefler = new ArrayList<>();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil, 5)) {
			if (vurulabilir(e) && Hedefleme.gorunur(oyuncu, e)) hedefler.add(e);
		}
		if (hedefler.isEmpty()) return false;
		hedefler.sort((a, b) -> Double.compare(a.distanceToSqr(oyuncu), b.distanceToSqr(oyuncu)));
		int fuze = (int) durum.d(YAGMUR, ev(durum, YAGMUR) ? "evrimFuze" : "fuze");
		double tam = durum.d(YAGMUR, "hasar") + durum.bonusAd() * durum.d(YAGMUR, "bonusAdOrani") + durum.ap() * durum.d(YAGMUR, "apOrani");
		Map<LivingEntity, Integer> sayi = new HashMap<>();
		int gecikme = durum.tick(YAGMUR, "gecikme");
		for (int i = 0; i < fuze; i++) {
			LivingEntity h = hedefler.get(i % hedefler.size());
			int kacinci = sayi.merge(h, 1, Integer::sum);
			double aci = i * Math.PI * 2 / fuze;
			Vec3 bas = oyuncu.position().add(Math.cos(aci) * 0.7, 1.9 + 0.2 * Math.sin(aci * 3), Math.sin(aci) * 0.7);
			Vec3 son = h.getBoundingBox().getCenter();
			GorselEfekt.mermi(level, STIL_BG_FUZE, bas, son.subtract(bas).add(0, 2.5, 0), Math.max(0.5, bas.distanceTo(son) / gecikme), bas.distanceTo(son) + 3, 0.3, h);
			Zamanlayici.sonra(oyuncu, gecikme + i / 3, () -> {
				if (!h.isAlive()) return;
				// Füze bir mermidir: rüzgar duvarı yolu kesiyorsa duvarda kalır (Mermi kullanılmıyor: yol ayrıca denetlenir)
				if (Mermi.engellendi(level, bas, h.getBoundingBox().getCenter(), oyuncu)) return;
				double hasar = tam;
				boolean minyon = h instanceof Minyon;
				if (!minyon && kacinci > 1) hasar *= durum.d(YAGMUR, "tekrarOran");
				if (minyon && h.getHealth() / h.getMaxHealth() < durum.d(YAGMUR, "minyonEsik")) hasar *= durum.d(YAGMUR, "minyonCarpan");
				Hasar.yetenek(oyuncu, h, hasar, Hasar.Tur.FIZIKSEL);
				GorselEfekt.patlama(level, STIL_BG_PLAZMA, h.getBoundingBox().getCenter(), 0.5, 5);
			});
		}
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.4F);
		return true;
	}

	// --- 2: İz Süren Atış ---------------------------------------------------------------------------------------------------

	private boolean iz(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 yon = oyuncu.getLookAngle();
		Zamanlayici.sonra(oyuncu, durum.tick(IZ, "gecikme"), () -> {
			if (!oyuncu.isAlive()) return;
			ServerLevel level = oyuncu.level();
			boolean evrim = ev(durum, IZ);
			Mermi.firlat(new Mermi(oyuncu, Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2), yon, durum.blok(IZ, "hiz") / 20, durum.blok(IZ, "menzil"))
					.genislik(durum.blok(IZ, "genislik") / 2 + 0.2)
					.maksIsabet(1)
					.filtre(BoslukGezgini::vurulabilir)
					.gorsel(STIL_BG_ISIN, 0.5F)
					.isabet((e, m) -> {
						double hasar = durum.d(IZ, "hasar") + durum.ad() * durum.d(IZ, "adOrani") + durum.ap() * durum.d(IZ, "apOrani");
						Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
						plazma(oyuncu, durum, e, (int) durum.d(IZ, evrim ? "evrimYuk" : "yuk"));
						String takim = Takimlar.takimi(oyuncu);
						if (takim != null && e.isAlive()) EkGorus.aciga(takim, e, Mac.oyunSuresi() + durum.tick(IZ, "aciga"));
						if (evrim && Katilim.sampiyonMu(e)) {
							durum.sayaclar[IZ] = (int) Math.round(durum.sayaclar[IZ] * (1 - durum.d(IZ, "evrimIade")));
						}
						level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 1.4F);
					}));
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.9F, 1.8F);
		});
		return true;
	}

	// --- 3: Güç Taşkını ------------------------------------------------------------------------------------------------------

	/** Bonus saldırı hızının etkinliği (0..1; %100 bonus saldırı hızında tam). */
	private static double etkinlik(PlayerState durum) {
		return durum.statlar == null ? 0 : Math.max(0, Math.min(1, durum.statlar.bonusSaldiriHizi()));
	}

	/** Dolum süresi (tick): 1,2 sn → 0,6 sn, bonus saldırı hızıyla doğrusal (TAHMİN). */
	public static int dolumSuresi(PlayerState durum) {
		double uzun = durum.d(DOLUM, "dolumUzun"), kisa = durum.d(DOLUM, "dolumKisa");
		return (int) Math.round((uzun - (uzun - kisa) * etkinlik(durum)) * 20);
	}

	private boolean dolum(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		long simdi = level.getGameTime();
		int sure = dolumSuresi(durum);
		double az = durum.d(DOLUM, "hizAz"), cok = durum.d(DOLUM, "hizCok");
		double hiz = az + (cok - az) * etkinlik(durum);
		durum.statlar.geciciEkle("hareket", "bg_e_hiz", hiz, sure, simdi);
		v.dolumBitis = simdi + sure;
		if (ev(durum, DOLUM)) Gorunmezlik.ver(oyuncu, durum.tick(DOLUM, "evrimGorunmezlik"));
		if (v.dolumGorsel >= 0) GorselEfekt.bitir(level, v.dolumGorsel, oyuncu.position());
		v.dolumGorsel = GorselEfekt.varlik(level, STIL_BG_DOLUM, oyuncu, 1, sure);
		Zamanlayici.sonra(oyuncu, sure, () -> {
			if (durum.statlar != null) durum.statlar.geciciEkle("saldiriHizi", "bg_e_sh", durum.d(DOLUM, "saldiriHizi"), durum.tick(DOLUM, "sure"),
					oyuncu.level().getGameTime());
			v.dolumGorsel = -1;
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7F, 1.9F);
		});
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.6F);
		return true;
	}

	// --- 4: Av Atılımı -------------------------------------------------------------------------------------------------------

	/** Menzildeki, görünen, işaretli rakip şampiyonlardan nişana en yakın olanı. */
	public LivingEntity atilimHedefi(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(ATILIM, "menzil");
		Vec3 bakis = oyuncu.getLookAngle();
		LivingEntity en = null;
		double enIyi = -2;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil, 12)) {
			if (!Katilim.sampiyonMu(e) || !isaretliMi(oyuncu, durum, e) || !Hedefleme.gorunur(oyuncu, e)) continue;
			Vec3 d = e.getBoundingBox().getCenter().subtract(oyuncu.getEyePosition());
			double puan = d.normalize().dot(bakis);
			if (puan > enIyi) {
				enIyi = puan;
				en = e;
			}
		}
		return en;
	}

	private boolean atilim(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = atilimHedefi(oyuncu, durum);
		if (hedef == null) {
			oyuncu.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("sampiyonlar.mesaj.bosluk_gezgini.isaret_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		Vec3 geri = new Vec3(oyuncu.getX() - hedef.getX(), 0, oyuncu.getZ() - hedef.getZ());
		if (geri.lengthSqr() < 1.0E-4) geri = new Vec3(1, 0, 0);
		Vec3 nokta = hedef.position().add(geri.normalize().scale(durum.blok(ATILIM, "inis")));
		double hiz = durum.d(ATILIM, "mcHiz"); // LoL 3800 (3,4 blok/tick) istemcide hedefin içine kayıyordu: Minecraft hızı json'da
		kalkan(oyuncu, durum);
		Hareket.atil(oyuncu, nokta, hiz, (int) Math.ceil(oyuncu.position().distanceTo(nokta) / hiz) + 5, kim -> {
			v.sonVaris = kim.position();
			Hareket.hizVer(kim, Vec3.ZERO); // varışta kalan hızla kaymasın
			kalkan(oyuncu, durum);
		}, null);
		GorselEfekt.varlik(level, STIL_BG_ATILIM, oyuncu, 1, durum.tick(ATILIM, "kalkanSure"));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.4F);
		return true;
	}

	private static void kalkan(ServerPlayer oyuncu, PlayerState durum) {
		double k = durum.d(ATILIM, "kalkan") + durum.ad() * durum.d(ATILIM, "adOrani") + durum.ap() * durum.d(ATILIM, "apOrani");
		Destek.kalkan(oyuncu, (float) k, durum.tick(ATILIM, "kalkanSure"), "bg_r");
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		if (durum.statlar == null) return;
		Veri v = durum.veri();
		long simdi = oyuncu.level().getGameTime();
		if (simdi % 40 == 0) {
			long sinir = Math.round(durum.statlar.veri.pasif.d("sure") * 20);
			v.yukler.values().removeIf(y -> simdi - y.son > sinir);
			v.isaret.values().removeIf(t -> simdi - t > durum.tick(ATILIM, "isaretSure"));
		}
		ModelBayraklari.ayarla(oyuncu, BAYRAK_KAPSUL, ev(durum, YAGMUR));
		ModelBayraklari.ayarla(oyuncu, BAYRAK_TOP, ev(durum, IZ));
		ModelBayraklari.ayarla(oyuncu, BAYRAK_KANAT, ev(durum, DOLUM));
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		v.dolumBitis = 0;
		v.yukler.clear();
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		v.dolumBitis = 0;
		v.yukler.clear();
		v.isaret.clear();
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new BoslukGezginiBotu();
	}
}
