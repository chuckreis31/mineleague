package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Takım beyni (Ar-Ge 4, alt oturum 3 / İ10): her takımın botlarına saniyede bir görev atar; bot kararında görevi
 * {@link BotAlgi#gorev} olarak okur ve davranış zincirindeki takım halkaları ({@link BotZeka}) onu uygular.
 * <ul>
 *   <li><b>Evre:</b> {@link Evre#KORIDOR} (koridor evresi) → ilk dış kule düşünce ya da {@code takim.evreDakika} sonra
 *       {@link Evre#ORTA} (koridorcular dalgayı iter; orta/alt/destek bir koridorda toplanıp kule kuşatır).</li>
 *   <li><b>Görev:</b> {@link GorevTuru#KORIDOR} (rolün koridoru), {@link GorevTuru#IT} (koridorunda dalgayı it, kuleyi
 *       kuşat), {@link GorevTuru#TOPLAN} (ortak hedefin yanında topla: epik çukuru ya da grup koridoru),
 *       {@link GorevTuru#HEDEF} (ortak hedefe saldır: epik canavar ya da grupla koridor kuşatması),
 *       {@link GorevTuru#SAVUN} (üs yapısına minyon / şampiyon geliyor: tehdit kadar en yakın bot oraya döner;
 *       {@link #savunmaBul}).</li>
 *   <li><b>Epik:</b> ejderha / Çukur Gözcüsü / Baron canlıyken, gidebilecek botlar çukur çevresinde tahmin edilen
 *       rakiplerden {@code epikUstunluk} kadar fazlaysa (ve en az {@code enAz}) toplanır, yeter sayı gelince saldırır;
 *       ormancı Çarpma ile bitirir ({@link BotOrman#carpmaEpik}).</li>
 *   <li><b>Takım savaşı:</b> dostların rakip şampiyonla dövüştüğü yerler ({@link Savas}); bot {@code katilimMesafe}
 *       içindeyse gelir, sayıca {@code sayiFarki}'ndan fazla azsa çekilir. Ortak odak ({@link #odak}): savaşlardaki
 *       görünen rakiplerden en kolay öldürülecek (düşük can, taşıyıcı).</li>
 * </ul>
 * Eşikler {@code botlar.json → takim} (genel) ve zorluk blokları (katilimMesafe, sayiFarki, epikUstunluk, katilimCan).
 * Maç değişince (oyun süresi geri gidince) durum kendiliğinden sıfırlanır ({@link #sifirla}).
 */
public final class BotTakim {
	public enum Evre { KORIDOR, ORTA }

	public enum GorevTuru { KORIDOR, IT, TOPLAN, HEDEF, SAVUN }

	/**
	 * Bir bota verilen görev: türü, gideceği koridor ("ust" / "orta" / "alt"), toplanma / savunma noktası (yoksa null)
	 * ve saldırılacak ortak hedef (epik canavar ya da yapı; yoksa null).
	 */
	public record Gorev(GorevTuru tur, String koridor, Vec3 nokta, LivingEntity hedef) {
		/** Ortak hedef epik canavar mı? */
		boolean epik() {
			return hedef instanceof EpikCanavar;
		}
	}

	/** Dostların rakip şampiyonla dövüştüğü yer: merkez, 15 blokta dost / görünen rakip sayısı. */
	record Savas(Vec3 merkez, int dost, int rakip) {}

	private static final BotTakim MAVI = new BotTakim(Takimlar.MAVI), KIRMIZI = new BotTakim(Takimlar.KIRMIZI);

	final String takim;
	Evre evre = Evre.KORIDOR;
	/** Ortak odak (savaşlardaki en kolay rakip; yoksa null). */
	ServerPlayer odak;
	final List<Savas> savaslar = new ArrayList<>();
	/** Epik amaç: hedef canavar, ekip, başlangıç ve saldırı başladı mı. */
	EpikCanavar epik;
	final Set<UUID> epikEkip = new HashSet<>();
	private int epikBas, epikBekleme;
	boolean epikSaldiri;
	/** Savunulan üs yapısı (null = tehdit yok), ona atanan botlar, son tehdit anı ve tehdidin minyon / şampiyon sayısı. */
	LivingEntity savunulan;
	final Set<UUID> savunanlar = new HashSet<>();
	private int savunmaSon, savunmaMinyon, savunmaSampiyon;
	/** Üs yapılarının son değerlendirmedeki canı ve son hasar anı (hasar alıyor mu). */
	private final Map<UUID, Float> yapiCani = new HashMap<>();
	private final Map<UUID, Integer> yapiHasari = new HashMap<>();
	/** Testler / ölçüm: son değerlendirmedeki en yüksek tehdit puanı. */
	public double savunmaPuani;
	/** Grup kuşatması: koridor ve hedef yapı (kule / inhibitör / nexus); toplandılar mı. */
	String grupKoridor;
	MacYapisi grupHedef;
	boolean grupToplandi;
	/** Grup hedefinin seçildiği an (toplanamadan {@code grupYenile} sn geçerse yeniden seçilir). */
	private int grupBas;
	private final Map<UUID, Gorev> gorevler = new HashMap<>();
	private int sonGuncelleme = -100000;

	/** Testler / ölçüm: alınan epik canavar sayısı ve başlatılan epik / grup girişimi. */
	public int epikGirisim, grupGirisim, savunmaGirisim;

	private BotTakim(String takim) {
		this.takim = takim;
	}

	public static BotTakim get(String takim) {
		return Takimlar.KIRMIZI.equals(takim) ? KIRMIZI : MAVI;
	}

	/** Maç başında / testlerde: iki takımın durumu sıfır. */
	public static void sifirla() {
		MAVI.temizle();
		KIRMIZI.temizle();
	}

	private void temizle() {
		evre = Evre.KORIDOR;
		odak = null;
		savaslar.clear();
		epikBitir();
		epikBekleme = 0;
		savunulan = null;
		savunanlar.clear();
		yapiCani.clear();
		yapiHasari.clear();
		savunmaPuani = 0;
		savunmaGirisim = 0;
		grupKoridor = null;
		grupHedef = null;
		grupToplandi = false;
		gorevler.clear();
		sonGuncelleme = -100000;
		epikGirisim = 0;
		grupGirisim = 0;
	}

	/** Testler: takımın evresi. */
	public Evre evre() {
		return evre;
	}

	/** Testler / ölçüm: grup kuşatmasının hedef yapısı (yoksa null). */
	public LivingEntity grupHedef() {
		return grupHedef == null ? null : grupHedef.varlik();
	}

	/** Botun görevi (takım durumu saniyede bir yenilenir). */
	Gorev gorev(BotZeka z) {
		int simdi = Mac.oyunSuresi();
		if (simdi < sonGuncelleme) temizle(); // yeni maç
		if (simdi - sonGuncelleme >= 20) {
			sonGuncelleme = simdi;
			guncelle(z.bot.level().getServer(), z);
		}
		Gorev g = gorevler.get(z.bot.getUUID());
		return g != null ? g : new Gorev(GorevTuru.KORIDOR, z.hareket.rolKoridoru(), null, null);
	}

	// --- Ayarlar ---------------------------------------------------------------------------------------------

	static JsonObject ayarlar() {
		return Botlar.veri().getAsJsonObject("takim");
	}

	static double ayar(String a) {
		return ayarlar().get(a).getAsDouble();
	}

	private static boolean rolde(JsonArray roller, String rol) {
		for (var e : roller) if (e.getAsString().equals(rol)) return true;
		return false;
	}

	// --- Saniyelik değerlendirme -----------------------------------------------------------------------------

	private void guncelle(MinecraftServer server, BotZeka ornek) {
		List<ServerPlayer> dost = new ArrayList<>(), rakip = new ArrayList<>();
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (Mac.oluMu(p) || p.isSpectator() || !p.isAlive()) continue;
			if (takim.equals(Takimlar.takimi(p))) dost.add(p);
			else rakip.add(p);
		}
		int rakipToplam = 0;
		for (ServerPlayer p : Mac.katilimcilar(server)) if (!takim.equals(Takimlar.takimi(p))) rakipToplam++;
		List<Bot> botlar = new ArrayList<>();
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) botlar.add(b);
		BotZeka.Zorluk zorluk = botlar.isEmpty() ? ornek.zorluk : botlar.getFirst().zeka().zorluk;

		// Evre: ilk dış kule düştü ya da süre doldu
		if (evre == Evre.KORIDOR && (Mac.oyunSuresi() >= ayar("evreDakika") * 1200 || disKuleDustu())) evre = Evre.ORTA;

		savaslariBul(dost, rakip);
		odakSec(rakip);
		savunmaBul(dost, rakip, botlar);
		epikDegerlendir(server, botlar, dost, rakip, zorluk);
		grupDegerlendir(botlar, dost, rakip, rakipToplam);

		gorevler.clear();
		for (Bot b : botlar) {
			BotZeka z = b.zeka();
			String rolKoridor = z.hareket.rolKoridoru();
			Gorev g = null;
			double oran = b.getHealth() / Math.max(1, b.getMaxHealth());
			boolean canli = !Mac.oluMu(b) && !b.isSpectator() && b.isAlive();
			if (canli && savunulan != null && savunanlar.contains(b.getUUID())) {
				String k = savunulan instanceof VadiYapisi y && y.koridor != null ? y.koridor : "orta";
				g = new Gorev(GorevTuru.SAVUN, k, savunulan.position(), savunulan);
			} else if (canli && epik != null && epikEkip.contains(b.getUUID())) {
				g = new Gorev(epikSaldiri ? GorevTuru.HEDEF : GorevTuru.TOPLAN, rolKoridor, epik.position(), epik);
			} else if (grupKoridor != null && grupUyesi(z)) {
				g = new Gorev(grupToplandi ? GorevTuru.HEDEF : GorevTuru.TOPLAN, grupKoridor, null, grupToplandi && grupHedef != null ? grupHedef.varlik() : null);
			} else if (evre == Evre.ORTA && !z.ormanci()) {
				g = new Gorev(GorevTuru.IT, rolKoridor, null, null);
			}
			if (g == null) g = new Gorev(GorevTuru.KORIDOR, rolKoridor, null, null);
			gorevler.put(b.getUUID(), g);
		}
	}

	private boolean disKuleDustu() {
		int ayakta = 0;
		for (VadiYapisi y : Yapilar.hepsi()) if (y.isAlive() && y.tur() == VadiYapisi.Tur.DIS) ayakta++;
		return ayakta < 6 && !Yapilar.hepsi().isEmpty();
	}

	/** Dostların (son 3 sn şampiyon/canavar/yapıyla dövüşmüş) 10 blokta görünen rakiple olduğu yerler (12 blokta birleşir). */
	private void savaslariBul(List<ServerPlayer> dost, List<ServerPlayer> rakip) {
		savaslar.clear();
		int simdi = Mac.oyunSuresi();
		List<Vec3> merkezler = new ArrayList<>();
		for (ServerPlayer d : dost) {
			if (simdi - Epikler.sonSavasMinyonsuz(d) > 60) continue;
			ServerPlayer en = null;
			for (ServerPlayer r : rakip) {
				if (!BotAlgi.gorunur(takim, r) || r.distanceTo(d) > 10) continue;
				if (en == null || r.distanceTo(d) < en.distanceTo(d)) en = r;
			}
			if (en == null) continue;
			Vec3 m = d.position().add(en.position()).scale(0.5);
			boolean birlesti = false;
			for (Vec3 v : merkezler) if (BotAlgi.yatay(v, m) < 12) birlesti = true;
			if (!birlesti) merkezler.add(m);
		}
		for (Vec3 m : merkezler) {
			int ds = 0, rs = 0;
			for (ServerPlayer d : dost) if (BotAlgi.yatay(d.position(), m) < 15) ds++;
			for (ServerPlayer r : rakip) if (BotAlgi.gorunur(takim, r) && BotAlgi.yatay(r.position(), m) < 15) rs++;
			savaslar.add(new Savas(m, ds, rs));
		}
	}

	/** Bir noktaya {@code mesafe} içindeki en yakın savaş (yoksa null). */
	Savas enYakinSavas(Vec3 p, double mesafe) {
		Savas en = null;
		for (Savas s : savaslar) {
			double d = BotAlgi.yatay(s.merkez(), p);
			if (d <= mesafe && (en == null || d < BotAlgi.yatay(en.merkez(), p))) en = s;
		}
		return en;
	}

	/** Ortak odak: savaşlardaki görünen rakiplerden en düşük canlı (taşıyıcıya pay). */
	private void odakSec(List<ServerPlayer> rakip) {
		odak = null;
		double en = -Double.MAX_VALUE;
		for (ServerPlayer r : rakip) {
			if (!BotAlgi.gorunur(takim, r)) continue;
			boolean savasta = false;
			for (Savas s : savaslar) if (BotAlgi.yatay(s.merkez(), r.position()) < 15) savasta = true;
			if (!savasta) continue;
			double puan = 1 - r.getHealth() / Math.max(1, r.getMaxHealth()) - r.getHealth() / 3000.0;
			PlayerState ps = AbilityManager.durum(r);
			String tur = ps == null || ps.sampiyon == null ? "" : Botlar.tur(ps.sampiyon);
			if ("nisanci".equals(tur) || "buyucu".equals(tur)) puan += ayar("odakTasiyici");
			if (puan > en) {
				en = puan;
				odak = r;
			}
		}
	}

	// --- Üs savunması (F32 / Ar-Ge 9 B1) ---------------------------------------------------------------------

	static JsonObject savunmaAyar() {
		return ayarlar().getAsJsonObject("savunma");
	}

	private static double savunma(String a) {
		return savunmaAyar().get(a).getAsDouble();
	}

	/** Savunulacak üs yapısı mı ({@code savunma.turler}: inhibitör kulesi, inhibitör, nexus kulesi, nexus)? */
	private static boolean usYapisi(MacYapisi y) {
		String id = y instanceof VadiYapisi v ? v.tur().id : y instanceof Nexus ? "nexus" : null;
		return id != null && rolde(savunmaAyar().getAsJsonArray("turler"), id);
	}

	/**
	 * Üs savunması: kendi üs yapılarının ({@link #usYapisi}) {@code savunma.mesafe} bloğundaki rakip minyon (× {@code minyon})
	 * ve görünen rakip şampiyon (× {@code sampiyon}) puanı, son {@code hasarSn} sn'de hasar aldıysa + {@code hasar}, nexusta
	 * × {@code nexusKat}. En yüksek puanlı yapı {@code basla} eşiğini geçince savunulur; puan {@code sur} üstünde kaldıkça sürer,
	 * altına inince {@code histerezis} sn daha sürer (bir minyon ölünce bırakıp dönmesinler). Savunucu sayısı tehdit kadar
	 * ({@link #savunucuSec}), bütün takım değil.
	 */
	private void savunmaBul(List<ServerPlayer> dost, List<ServerPlayer> rakip, List<Bot> botlar) {
		int simdi = Mac.oyunSuresi();
		double r = savunma("mesafe");
		MacYapisi en = null;
		double enPuan = 0;
		int enMinyon = 0, enSampiyon = 0;
		for (MacYapisi y : Yapilar.macYapilari()) {
			LivingEntity v = y.varlik();
			if (!v.isAlive() || !takim.equals(y.takim()) || !usYapisi(y)) continue;
			// Son hasar: canı bir önceki değerlendirmeden düştüyse
			Float once = yapiCani.put(v.getUUID(), v.getHealth());
			if (once != null && v.getHealth() < once - 0.01F) yapiHasari.put(v.getUUID(), simdi);
			int minyon = 0, sampiyon = 0;
			for (Minyon m : Minyonlar.canli()) {
				if (m.isAlive() && !takim.equals(m.takim()) && BotAlgi.yatay(m.position(), v.position()) < r) minyon++;
			}
			for (ServerPlayer p : rakip) if (BotAlgi.gorunur(takim, p) && BotAlgi.yatay(p.position(), v.position()) < r) sampiyon++;
			double puan = minyon * savunma("minyon") + sampiyon * savunma("sampiyon");
			if (simdi - yapiHasari.getOrDefault(v.getUUID(), -100000) < savunma("hasarSn") * 20 && minyon + sampiyon > 0) puan += savunma("hasar");
			if (y instanceof Nexus) puan *= savunma("nexusKat");
			if (puan > enPuan) {
				enPuan = puan;
				en = y;
				enMinyon = minyon;
				enSampiyon = sampiyon;
			}
		}
		savunmaPuani = enPuan;
		LivingEntity v = en == null ? null : en.varlik();
		boolean yeni = v != null && v != savunulan && enPuan >= savunma("basla");
		boolean suruyor = v != null && v == savunulan && enPuan >= savunma("sur");
		if (yeni || suruyor) {
			if (yeni) {
				savunulan = v;
				savunanlar.clear();
				savunmaGirisim++;
			}
			savunmaSon = simdi;
			savunmaMinyon = enMinyon;
			savunmaSampiyon = enSampiyon;
		} else if (savunulan != null && (!savunulan.isAlive() || simdi - savunmaSon > savunma("histerezis") * 20)) {
			savunulan = null;
			savunanlar.clear();
		}
		if (savunulan != null) savunucuSec(dost, botlar);
	}

	/**
	 * Tehdit kadar savunucu: ⌈minyon / {@code minyonBasina}⌉ + görünen rakip şampiyon (+ {@code sampiyonPay} şampiyon varsa),
	 * en az 1. Yapının {@code yakin} bloğundaki dostlar (gerçek oyuncu da) zaten savunuyor sayılır. Kalanlar canı {@code savunCan}
	 * üstündeki botlardan en yakınlar; önceki savunuculara {@code yapiskan} blok pay (her saniye başka bot seçilip yarı yoldan
	 * dönmesin).
	 */
	private void savunucuSec(List<ServerPlayer> dost, List<Bot> botlar) {
		Vec3 yer = savunulan.position();
		double yakin = savunma("yakin");
		int gerek = (int) Math.ceil(savunmaMinyon / savunma("minyonBasina")) + savunmaSampiyon + (savunmaSampiyon > 0 ? (int) savunma("sampiyonPay") : 0);
		gerek = Math.max(1, gerek);
		Set<UUID> secilen = new HashSet<>();
		for (ServerPlayer d : dost) {
			if (BotAlgi.yatay(d.position(), yer) >= yakin) continue;
			gerek--;
			if (d instanceof Bot) secilen.add(d.getUUID());
		}
		List<Bot> aday = new ArrayList<>();
		for (Bot b : botlar) {
			if (secilen.contains(b.getUUID()) || Mac.oluMu(b) || b.isSpectator() || !b.isAlive()) continue;
			if (b.getHealth() / Math.max(1, b.getMaxHealth()) < ayar("savunCan") || b.zeka().geriCekil) continue;
			aday.add(b);
		}
		double yapiskan = savunma("yapiskan");
		aday.sort((a, b) -> Double.compare(BotAlgi.yatay(a.position(), yer) - (savunanlar.contains(a.getUUID()) ? yapiskan : 0),
				BotAlgi.yatay(b.position(), yer) - (savunanlar.contains(b.getUUID()) ? yapiskan : 0)));
		for (int i = 0; i < aday.size() && gerek > 0; i++, gerek--) secilen.add(aday.get(i).getUUID());
		savunanlar.clear();
		savunanlar.addAll(secilen);
	}

	/** Testler / ölçüm: savunulan üs yapısı (yoksa null) ve savunmaya atanan botlar. */
	public LivingEntity savunulan() {
		return savunulan;
	}

	public boolean savunuyor(Bot b) {
		return savunulan != null && savunanlar.contains(b.getUUID());
	}

	// --- Epik canavarlar -------------------------------------------------------------------------------------

	/** Şu an alınabilecek epik canavar ve ona gidebilecek roller (null = yok). */
	private EpikCanavar epikAday(MinecraftServer server) {
		JsonObject e = ayarlar().getAsJsonObject("epik");
		int simdi = Mac.oyunSuresi();
		EpikCanavar b = Epikler.baron();
		if (b != null && b.isAlive() && simdi >= e.getAsJsonObject("baron").get("dakika").getAsDouble() * 1200) return b;
		EpikCanavar g = Gozcu.gozcu();
		if (g != null && g.isAlive() && simdi >= e.getAsJsonObject("gozcu").get("dakika").getAsDouble() * 1200) return g;
		EpikCanavar j = Epikler.ejder();
		if (j != null && j.isAlive() && simdi >= e.getAsJsonObject("ejder").get("dakika").getAsDouble() * 1200) return j;
		return null;
	}

	private static String epikTuru(EpikCanavar c) {
		return c.baron() ? "baron" : c.gozcu() ? "gozcu" : "ejder";
	}

	/**
	 * Epik amaç: aday canavar için gidebilecek botlar (rolü uygun, canı {@code epik.can} üstünde, üste değil) + yakındaki
	 * gerçek dostlar, çukur çevresinde tahmin edilen rakipten (görünen ve {@code epik.yakin} blokta: 1, görünmeyen:
	 * {@code epik.gizliPay}) {@code epikUstunluk} kadar fazlaysa ve en az {@code enAz} ise ekip toplanır (vazgeçince {@code vazgecBekleme} sn yeniden denemez); ekipten
	 * {@code enAz} kişi canavarın 14 bloğuna gelince saldırı başlar. Sayı üstünlüğü kaybolursa, canavar ölürse ya da
	 * {@code epik.enUzun} sn geçerse amaç biter.
	 */
	private void epikDegerlendir(MinecraftServer server, List<Bot> botlar, List<ServerPlayer> dost, List<ServerPlayer> rakip, BotZeka.Zorluk zorluk) {
		JsonObject e = ayarlar().getAsJsonObject("epik");
		if (epik != null && (!epik.isAlive() || Mac.oyunSuresi() - epikBas > e.get("enUzun").getAsDouble() * 20)) epikBitir();
		if (epik == null && Mac.oyunSuresi() < epikBekleme) return;
		EpikCanavar aday = epik != null ? epik : epikAday(server);
		if (aday == null) return;
		JsonObject t = e.getAsJsonObject(epikTuru(aday));
		Vec3 yer = aday.position();
		double yakin = e.get("yakin").getAsDouble();
		double tahmin = 0;
		for (ServerPlayer r : rakip) {
			if (!BotAlgi.gorunur(takim, r)) tahmin += e.get("gizliPay").getAsDouble();
			else if (BotAlgi.yatay(r.position(), yer) < yakin) tahmin += 1;
		}
		Set<UUID> ekip = new HashSet<>();
		for (Bot b : botlar) {
			BotZeka z = b.zeka();
			if (Mac.oluMu(b) || b.isSpectator() || !b.isAlive()) continue;
			double oran = b.getHealth() / Math.max(1, b.getMaxHealth());
			boolean ekipte = epik != null && epikEkip.contains(b.getUUID());
			if (!ekipte && (!rolde(t.getAsJsonArray("roller"), z.rol) || oran < e.get("can").getAsDouble() || z.geriCekil || Dukkan.dukkanda(b) && oran < 0.9)) continue;
			if (ekipte && (oran < e.get("can").getAsDouble() * 0.6 || z.geriCekil)) continue;
			ekip.add(b.getUUID());
		}
		int bizim = ekip.size();
		for (ServerPlayer d : dost) if (!(d instanceof Bot) && BotAlgi.yatay(d.position(), yer) < yakin) bizim++;
		int enAz = t.get("enAz").getAsInt();
		double ustunluk = zorluk.ayar().get("epikUstunluk").getAsDouble();
		boolean yeter = bizim >= enAz && bizim >= tahmin + ustunluk;
		if (epik == null) {
			if (!yeter) return;
			epik = aday;
			epikBas = Mac.oyunSuresi();
			epikSaldiri = false;
			epikGirisim++;
		} else if (!epikSaldiri && !yeter || epikSaldiri && bizim < tahmin) {
			// Üstünlük kayboldu (rakip geldi / ekip öldü): vazgeç (kavga ediliyorsa takım savaşı halkası yönetir); bir süre yeniden deneme
			epikBitir();
			epikBekleme = Mac.oyunSuresi() + (int) (e.get("vazgecBekleme").getAsDouble() * 20);
			return;
		}
		epikEkip.clear();
		epikEkip.addAll(ekip);
		if (!epikSaldiri) {
			int gelen = 0;
			for (Bot b : botlar) if (ekip.contains(b.getUUID()) && b.distanceTo(epik) < 14) gelen++;
			if (gelen >= Math.min(enAz, ekip.size())) epikSaldiri = true;
		}
	}

	private void epikBitir() {
		epik = null;
		epikEkip.clear();
		epikSaldiri = false;
	}

	// --- Grup kuşatması (orta evre) --------------------------------------------------------------------------

	private boolean grupUyesi(BotZeka z) {
		return rolde(ayarlar().getAsJsonArray("grupRoller"), z.rol) || sayiUstunlugu;
	}

	private boolean sayiUstunlugu;

	/**
	 * Orta evrede: {@code grupRoller} (ve sayıca {@code grupUstunluk} kadar üstünken herkes) en zayıf rakip yapısının
	 * (saldırılabilenlerden {@link MacYapisi#kusatmaSirasi} en önde olan: açılmış nexus, yoksa en dış katman; eşitse dost
	 * dalgamızın en yakın olduğu) koridorunda toplanır; {@code grupEnAz} üye birbirine 25 blok yakın olunca hedef yapıya
	 * kuşatma. Üs içindeki hedefe (nexus kulesi, nexus) inhibitörü yıkık koridordan gidilir ({@link #usKoridorlari}).
	 * Yapı düşünce ya da yeniden korunmaya geçince (inhibitör / nexus kulesi yeniden doğdu) yeni hedef seçilir.
	 */
	private void grupDegerlendir(List<Bot> botlar, List<ServerPlayer> dost, List<ServerPlayer> rakip, int rakipToplam) {
		sayiUstunlugu = evre == Evre.ORTA && rakipToplam - rakip.size() >= ayar("grupUstunluk") && dost.size() > rakip.size();
		if (evre != Evre.ORTA) {
			grupKoridor = null;
			return;
		}
		if (grupHedef != null && (!grupHedef.varlik().isAlive() || grupHedef.korunuyor())) {
			grupHedef = null;
			grupKoridor = null;
			grupToplandi = false;
		}
		if (grupHedef == null) {
			// Saldırılabilen rakip yapılardan sırası en önde olan (açık nexus, yoksa en dış katman), dost dalgamızın en yakın
			// olduğu koridordan (eşitse orta / alt)
			MacYapisi en = null;
			String enKoridor = null;
			double enPuan = Double.MAX_VALUE;
			for (MacYapisi y : Yapilar.macYapilari()) {
				LivingEntity v = y.varlik();
				if (!v.isAlive() || y.takim() == null || takim.equals(y.takim()) || y.korunuyor()) continue;
				for (String k : y.koridor() != null ? List.of(y.koridor()) : usKoridorlari(y.takim())) {
					double dalga = 200;
					for (Minyon m : Minyonlar.canli()) {
						if (m.isAlive() && takim.equals(m.takim()) && k.equals(m.koridor)) dalga = Math.min(dalga, BotAlgi.yatay(m.position(), v.position()));
					}
					double puan = y.kusatmaSirasi() * 1000 + dalga + koridorSirasi(k);
					if (puan < enPuan) {
						enPuan = puan;
						en = y;
						enKoridor = k;
					}
				}
			}
			if (en == null) return;
			grupHedef = en;
			grupKoridor = enKoridor;
			grupToplandi = false;
			grupGirisim++;
			grupBas = Mac.oyunSuresi();
		}
		// Toplandılar mı: grup üyelerinden grupEnAz kişi birbirine yakın (ilk üyeye 25 blok)
		List<Bot> uyeler = new ArrayList<>();
		for (Bot b : botlar) if (!Mac.oluMu(b) && !b.isSpectator() && b.isAlive() && grupUyesi(b.zeka())) uyeler.add(b);
		int enAz = (int) ayar("grupEnAz");
		boolean toplu = false;
		for (Bot a : uyeler) {
			int yakin = 0;
			for (Bot b : uyeler) if (BotAlgi.yatay(a.position(), b.position()) < 25) yakin++;
			if (yakin >= Math.min(enAz, uyeler.size())) toplu = true;
		}
		if (toplu) grupToplandi = true;
		else if (uyeler.size() < 2) grupToplandi = false;
		else if (grupToplandi) {
			// Grup dağıldı (ölenler, savunmaya dönenler): hedefin yakınında enAz kişi kalmadıysa yeniden toplan
			int hedefte = 0;
			for (Bot b : uyeler) if (BotAlgi.yatay(b.position(), grupHedef.varlik().position()) < ayar("grupDagilma")) hedefte++;
			if (hedefte < Math.min(enAz, uyeler.size())) grupToplandi = false;
		}
		// Uzun süre toplanamadı: hedef yeniden puanlansın (dalgalar değişmiş olabilir)
		if (!grupToplandi && Mac.oyunSuresi() - grupBas > ayar("grupYenile") * 20) {
			grupHedef = null;
			grupKoridor = null;
		}
	}

	/**
	 * Rakibin üs içindeki yapısına (nexus kulesi, nexus) gidilecek koridorlar: inhibitörü yıkık olanlar (süper minyonlar
	 * oradan iter); yıkık inhibitör yoksa (inhibitörsüz harita) üçü de.
	 */
	private static List<String> usKoridorlari(String rakip) {
		if (MacModu.aram()) return List.of("orta"); // ARAM: tek koridor (Ar-Ge 26)
		List<String> hepsi = List.of("orta", "alt", "ust"), acik = new ArrayList<>();
		for (String k : hepsi) if (Yapilar.inhibitorKalan(rakip, k) >= 0) acik.add(k);
		return acik.isEmpty() ? hepsi : acik;
	}

	private static int koridorSirasi(String k) {
		return switch (k) {
			case "orta" -> 0;
			case "alt" -> 1;
			default -> 2;
		};
	}
	static { MacDurumu.kaydet("BotTakim", BotTakim::sifirla); } // sıfırlama defteri
}
