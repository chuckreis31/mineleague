package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.client.EfektDurumu;
import com.kuzencraft.sampiyonlar.client.Gorus;
import com.kuzencraft.sampiyonlar.client.TakimRengi;
import com.kuzencraft.sampiyonlar.network.CubukPayload;
import com.kuzencraft.sampiyonlar.stat.KaynakCubugu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Şampiyon can çubukları (LoL gibi başın üstünde): takım arkadaşları mavi, rakipler kırmızı (ortak palet
 * {@link TakimRengi}). Rakip sadece görülebiliyorsa ({@link Gorus}) çizilir; duvar arkasındaki rakip (takımım görüyor, ben
 * görmüyorum) yalnız menzili ona yeten hazır hedefli yeteneğim varken soluk çizilir (Ar-Ge 27 tur 5, {@link UzakNisan};
 * {@code gorunum.json → gosterge → mcDuvarArkasi}); sisteki / çalıdaki / görünmez rakibinki hiç. Her
 * 100 canda bir ince çentik (LoL'deki gibi). Altında kaynak çubuğu (mana / enerji / akış / pasif yük), solunda seviye kutusu
 * (LoL; Ar-Ge 16 G2): değerler sunucudan ({@code champion/CubukBilgisi}), sisteki rakibinki hiç gelmez. Vurgu şeridi,
 * etiket, rakip köşeleri: {@link SampiyonTanima}; KK süresi ve durum adı: {@link KkCubugu}.
 * <p>
 * Ar-Ge 27 (sorun 3, 4): bir şampiyonun ad + çubuklar + seviye + KK'sı tek <b>blok</b>tur. Bloğun ekrandaki boyu sınırlıdır
 * ({@code gorunum.json → gosterge}: yakında ekranın çeyreğini kaplamaz, uzakta okunur kalır); bütün bloklar ekran
 * düzleminde birlikte yerleşir ({@link GostergeYerlesimi#yerlestir}: önce rakipler, sonra dostlar; yakın olan önce).
 * Kayan blokla başı arasına ince bağ çizgisi çekilir: hangi çubuğun kime ait olduğu kaybolmaz. Minyon çubukları
 * ({@link MinyonGorseli}) bu blokların altında kalırsa soluklaşır; bu yüzden yerleşim minyonlardan önce
 * ({@link #hazirla}) yapılır.
 * <p>
 * Menzil: blok 40 bloğa dek çizilir; menzili daha uzun hedefli yeteneğim varken (Caitlyn R) rakip blokları o menzile dek
 * ({@link UzakNisan}, Ar-Ge 27 tur 5). Uzak blok da ekranda {@code mcSampiyonEnDar} altına inmez (okunur kalır).
 */
final class SampiyonGorseli {
	private static final double MENZIL = 40;
	private static final float UZUN = 1.3F, KALIN = 0.13F;

	/** Bir karede çizilecek şampiyon bloğu (yerleşimden önce ölçülür). */
	private static final class Blok {
		Player p;
		Vec3 tepe, bas, kayma = Vec3.ZERO;
		float o, uzun, kalin, kAd, kKk, oran;
		boolean dost, kaynakVar;
		/** Duvar arkasında (takımım görüyor, benim görüş hattımda değil): soluk, normal vuruş hedefi değil. */
		boolean duvar;
		int takim, seviye;
		CubukPayload.Satir bilgi;
		KaynakCubugu.Tur tur;
		/** Çubuk ortasından uzanımlar (blok). */
		double sol, sag, alt, ust, z;
		GostergeYerlesimi.Kutu kutu;
	}

	private static final List<Blok> BLOKLAR = new ArrayList<>();
	private static boolean hazir;
	/** Son karenin yerleşmiş blok dikdörtgenleri (ekran birimi {x0, x1, y0, y1}; {@link MinyonGorseli} okur). */
	static final List<double[]> EKRAN = new ArrayList<>();
	/** Testler: son karede kayan blok ve çizilen bağ çizgisi sayısı. */
	public static int kayan, bag;
	/**
	 * Yerleşim hafızası (Ar-Ge 27 tur 2): varlık kimliği → {yuva x, yuva y, gösterilen x, gösterilen y, kare no}. Yuva
	 * {@link GostergeYerlesimi#yerlestir}'in kararlılığı içindir (blok, yuvası çakışana dek yerinde kalır); gösterilen kayma
	 * yuvaya {@code mcKaymaYumusatma} saniyede yumuşakça yaklaşır (blok sıçramaz). O karede yerleşmeyenin kaydı silinir.
	 */
	private static final java.util.Map<Integer, double[]> YUVA = new java.util.HashMap<>();
	private static long sonZaman;
	private static int kareNo;
	/** Testler: son karede yuvası değişen blok sayısı (toplamı: {@link #yuvaDegisimi}). */
	public static int yuvaDegisimi;

	private SampiyonGorseli() {}

	/** Blokları ölçer ve yerleştirir (karede bir kez; {@link MinyonGorseli} kendinden önce çağırır). */
	static void hazirla(Ciz c) {
		hazir = true;
		BLOKLAR.clear();
		EKRAN.clear();
		Minecraft mc = Minecraft.getInstance();
		// Can çubuğuna bakarak nişan: kare başı (adayları bu blok, MinyonGorseli ve KuleGorseli verir)
		CubukNisani.kareBasla(mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == mc.player);
		if (mc.level == null || mc.player == null) return;
		GostergeYerlesimi.kare(c);
		double enDar = GostergeYerlesimi.ayar("mcSampiyonEnDar"), enGenis = GostergeYerlesimi.ayar("mcSampiyonEnGenis");
		double adEnKucuk = GostergeYerlesimi.ayar("mcAdEnKucuk"), adEnBuyuk = GostergeYerlesimi.ayar("mcAdEnBuyuk");
		float kkOran = (float) GostergeYerlesimi.ayar("mcKkYaziOrani");
		// Uzun menzil (Ar-Ge 27 tur 5): elimdeki hedefli yeteneğin menzili 40'tan uzunsa rakip blokları o menzile dek; duvar
		// arkasındaki rakip yalnız (kip 1) menzili ona yeten hazır hedefli yetenek varken
		double uzakPay = GostergeYerlesimi.ayar("mcUzakBlokPayi");
		double hazirMenzil = UzakNisan.menzil(true);
		double uzakMenzil = UzakNisan.menzil(GostergeYerlesimi.ayar("mcUzakBlokBeklemede") < 0.5);
		double rakipMenzil = uzakMenzil > 0 ? Math.max(MENZIL, uzakMenzil + uzakPay) : MENZIL;
		int duvarKipi = (int) GostergeYerlesimi.ayar("mcDuvarArkasi");
		double duvarMenzil = duvarKipi >= 2 ? rakipMenzil : duvarKipi == 1 && hazirMenzil > 0 ? hazirMenzil + uzakPay : 0;
		List<GostergeYerlesimi.Kutu> kutular = new ArrayList<>();
		UzakNisan.duvarArkasi = 0;
		UzakNisan.uzakBlok = 0;
		for (Player p : mc.level.players()) {
			if (p == mc.player || !p.isAlive() || p.isSpectator() || EfektDurumu.gizli(p)) continue;
			boolean dost = p.getTeam() != null && p.getTeam() == mc.player.getTeam() || p.getTeam() != null && TakimRengi.dost(p.getTeam().getName());
			// Görmediğim rakip: sisteyse (takımım da görmüyor: çalı, sis) hiç; yalnız görüş hattım kesikse duvar arkası
			boolean duvar = !Gorus.gorunur(p);
			if (duvar && (dost || Gorus.sisde(p) || duvarMenzil <= 0)) continue;
			Vec3 konum = p.getPosition(c.kesir);
			double mesafe = konum.distanceTo(c.kamera);
			if (mesafe > (dost ? MENZIL : duvar ? duvarMenzil : rakipMenzil)) continue;
			Blok b = new Blok();
			b.p = p;
			b.duvar = duvar;
			if (duvar) UzakNisan.duvarArkasi++;
			if (mesafe > MENZIL) UzakNisan.uzakBlok++;
			b.oran = Math.max(0, Math.min(1, p.getHealth() / Math.max(1, p.getMaxHealth())));
			// Uzakta büyür (SampiyonTanima.olcek), ekrandaki eni ise [enDar, enGenis] (yakında dev olmaz, uzakta okunur)
			float o0 = SampiyonTanima.olcek(mesafe);
			Vec3 kaba = CanCubugu.yer(c, p, konum, 0.12 * o0);
			b.o = o0 * GostergeYerlesimi.sinirla(c, kaba, UZUN * o0, enDar, enGenis);
			b.uzun = UZUN * b.o;
			b.kalin = KALIN * b.o;
			// Başın biraz üstünde (büyüyünce alt yarısı ve vurgu şeridi başa girmesin)
			b.tepe = CanCubugu.yer(c, p, konum, 0.12 * b.o);
			b.bas = CanCubugu.yer(c, p, konum, 0);
			b.z = GostergeYerlesimi.derinlik(c, b.tepe);
			b.dost = dost;
			b.takim = TakimRengi.iliskiRengi(b.dost);
			b.bilgi = CanCubugu.bilgi(p);
			b.tur = CanCubugu.kaynakTuru(b.bilgi);
			b.kaynakVar = b.tur.cubuk();
			b.seviye = b.bilgi == null ? 0 : b.bilgi.seviye();
			// Ad: dünya boyu yazı, ekrandaki harf yüksekliği [adEnKucuk, adEnBuyuk]
			float k0 = 0.025F * b.o * SampiyonTanima.LAKAP;
			double yo = Math.max(adEnKucuk, Math.min(adEnBuyuk, GostergeYerlesimi.yaziOrani(b.z, k0)));
			b.kAd = GostergeYerlesimi.yaziK(b.z, yo);
			b.kKk = b.kAd * kkOran;
			olc(b, c);
			BLOKLAR.add(b);
			double[] e = GostergeYerlesimi.ekranda(c, b.tepe);
			if (e == null) continue; // kameranın arkasında: yerleşime girmez
			b.kutu = new GostergeYerlesimi.Kutu(e[0] - b.sol / e[2], e[0] + b.sag / e[2], e[1] - b.alt / e[2], e[1] + b.ust / e[2], b.dost ? 1 : 0, e[2]);
			double[] yuva = YUVA.get(p.getId());
			if (yuva != null) {
				b.kutu.oncekiX = yuva[0];
				b.kutu.oncekiY = yuva[1];
			}
			kutular.add(b.kutu);
		}
		GostergeYerlesimi.yerlestir(kutular, GostergeYerlesimi.ayar("mcEnCokKayma"));
		kayan = 0;
		// Gösterilen kayma yuvaya yumuşakça yaklaşır (gerçek süreyle; kare hızından bağımsız)
		long simdi = System.nanoTime();
		double gecen = Math.max(0, Math.min(0.1, (simdi - sonZaman) / 1.0E9)), sure = GostergeYerlesimi.ayar("mcKaymaYumusatma");
		double adim = sure <= 0 ? 1 : 1 - Math.exp(-gecen / sure);
		sonZaman = simdi;
		kareNo++;
		// Can çubuğuna bakarak nişan (CubukNisani): nişangâh = ekranın ortası (0, 0); şampiyon sınıfı aday
		double nisanPayi = GostergeYerlesimi.ayar("mcNisanPayi");
		for (Blok b : BLOKLAR) {
			if (b.kutu == null) continue;
			GostergeYerlesimi.Kutu k = b.kutu;
			double[] yuva = YUVA.get(b.p.getId());
			if (yuva == null) {
				yuva = new double[] {k.kx, k.ky, k.kx, k.ky, kareNo};
				YUVA.put(b.p.getId(), yuva);
			} else {
				if (yuva[0] != k.kx || yuva[1] != k.ky) yuvaDegisimi++;
				yuva[0] = k.kx;
				yuva[1] = k.ky;
				yuva[2] = yaklas(yuva[2], k.kx, adim);
				yuva[3] = yaklas(yuva[3], k.ky, adim);
				yuva[4] = kareNo;
			}
			k.dx = yuva[2] * (k.x1 - k.x0);
			k.dy = yuva[3] * (k.y1 - k.y0);
			b.kayma = GostergeYerlesimi.sag.scale(k.dx * k.z).add(GostergeYerlesimi.yukari.scale(k.dy * k.z));
			if (k.kx != 0 || k.ky != 0) kayan++;
			double[] r = k.son();
			EKRAN.add(r);
			if (b.duvar) CubukNisani.duvarArkasiAday(b.p.getId(), k.z, r[0], r[1], r[2], r[3], nisanPayi * (r[3] - r[2]));
			else CubukNisani.aday(b.p.getId(), true, k.z, r[0], r[1], r[2], r[3], nisanPayi * (r[3] - r[2]));
		}
		YUVA.values().removeIf(y -> y[4] != kareNo);
	}

	/** {@code a}'yı {@code hedef}e {@code adim} oranında yaklaştırır; çok yaklaşınca tam oturur. */
	private static double yaklas(double a, double hedef, double adim) {
		double yeni = a + (hedef - a) * adim;
		return Math.abs(hedef - yeni) < 0.01 ? hedef : yeni;
	}

	/** Bloğun çubuk ortasından uzanımları (blok): seviye kutusu, etiket, KK, rakip köşeleri dahil. */
	private static void olc(Blok b, Ciz c) {
		double kenar = b.kalin * 0.3, disX = b.uzun / 2.0 + kenar, disUst = b.kalin / 2.0 + kenar;
		double altKenar = CanCubugu.altKenar(b.kalin, b.kaynakVar);
		double t = b.dost ? 0 : SampiyonTanima.koseKalinligi(b.kalin, b.o);
		var satir = Gorunum.satir(b.p);
		double kk = KkCubugu.var(satir, c.kesir) ? KkCubugu.yukseklik(b.kalin, b.kKk) : 0;
		double[] etiket = SampiyonTanima.etiketOlcu(b.p, b.kAd, b.o);
		b.sol = Math.max(SampiyonTanima.solUzanim(b.uzun, b.kalin, b.seviye, b.kaynakVar) + t, etiket[0]);
		b.sag = Math.max(disX + t, etiket[0]);
		if (satir != null && satir.var(com.kuzencraft.sampiyonlar.network.GorunumPayload.AGIR_YARA)) b.sag = Math.max(b.sag, disX + b.kalin * 2.5);
		b.alt = altKenar + Math.max(SampiyonTanima.SERIT * b.o + t, kk);
		b.ust = disUst + t + etiket[1];
	}

	static void ciz(Ciz c) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		if (!hazir) hazirla(c);
		hazir = false;
		SampiyonTanima.kareBasi();
		double bagEsigi = GostergeYerlesimi.ayar("mcBagEsigi");
		float duvarAlfa = (float) GostergeYerlesimi.ayar("mcDuvarArkasiAlfa");
		bag = 0;
		for (Blok b : BLOKLAR) {
			// Duvar arkası: bütün blok (çubuk, seviye, ad, KK, köşeler) soluk
			CanCubugu.alfa = b.duvar ? duvarAlfa : 1F;
			try {
				blokCiz(c, b, bagEsigi);
			} finally {
				CanCubugu.alfa = 1F;
			}
		}
	}

	private static void blokCiz(Ciz c, Blok b, double bagEsigi) {
		Player p = b.p;
		Vec3 tepe = b.tepe.add(b.kayma);
		// Kayan blok: başın tepesinden bloğun alt kenarına ince bağ (çubuğun sahibi belli kalsın)
		if (b.kutu != null) {
			double boy = b.kutu.y1 - b.kutu.y0;
			if (Math.hypot(b.kutu.dx, b.kutu.dy) > bagEsigi * boy) {
				bagCiz(c, b.bas, tepe.add(GostergeYerlesimi.yukari.scale(-b.alt)), b.kalin * 0.2F, b.takim);
				bag++;
			}
		}
		// Çentikler: her 100 can (oyuncu canı zaten LoL ölçeğinde)
		// Ar-Ge 23 A5/A6: eriyen iz, kalkanlar, infaz çizgisi, Ağır Yara, altta KK çubuğu ve durum adı (stat/BirimGorunumu)
		CanCubugu.birimCiz(c, p, tepe, b.uzun, b.kalin, b.oran, CanCubugu.cubukRengi(p, b.takim), (int) (p.getMaxHealth() / 100), b.kaynakVar, b.kKk);
		if (b.kaynakVar) {
			CanCubugu.kaynakCiz(c, tepe, b.uzun, b.kalin, b.bilgi.kaynak() / (float) b.bilgi.maks(), b.tur.dunya,
					b.tur.parlar(b.bilgi.kaynak(), b.bilgi.maks()));
		}
		// Şampiyonu tanıma: solda seviye kutusu (takım renginde çerçeve), altta vurgu şeridi, rakipte köşeler, üstte ad
		SampiyonTanima.ciz(c, p, tepe, b.uzun, b.kalin, b.o, b.takim, b.dost, b.seviye, b.kaynakVar, b.kAd);
	}

	/** {@code a}'dan {@code b}'ye ekrana paralel ince çizgi (takım renginde, hafif saydam). */
	private static void bagCiz(Ciz c, Vec3 a, Vec3 b, float kalin, int rgb) {
		Vec3 yon = b.subtract(a);
		double uzun = yon.length();
		if (uzun < 1.0E-3) return;
		yon = yon.scale(1 / uzun);
		Vec3 dik = GostergeYerlesimi.ileri.cross(yon);
		if (dik.lengthSqr() < 1.0E-6) return;
		dik = dik.normalize();
		c.dortgen(Ciz.ustte("beyaz"), a.add(b).scale(0.5), yon, dik, -uzun / 2, uzun / 2, -kalin / 2, kalin / 2, Ciz.renk(rgb, 0.85F * CanCubugu.alfa, false));
	}
}
