package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.efekt.GostergeYerlesimi;
import com.kuzencraft.sampiyonlar.client.efekt.KatmanAnahtari;
import com.kuzencraft.sampiyonlar.client.efekt.SampiyonTanima;
import com.kuzencraft.sampiyonlar.client.efekt.SavasYazilari;
import com.kuzencraft.sampiyonlar.client.model.YakinDost;
import com.kuzencraft.sampiyonlar.network.SavasSayisiPayload;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 27 birim göstergeleri (savaş okunabilirliği, sorun 3, 4, 7):
 * <ol>
 *   <li>Yerleşim (saf hesap): aynı noktada üst üste duran 8 blok çakışmasız yerleşir, rakip (öncelik 0) yerinde kalır.</li>
 *   <li>Ekran boyu: dibimdeki rakibin çubuğu ekran eninin {@code mcSampiyonEnGenis}'ini aşmaz; uzaktakinin
 *       {@code mcSampiyonEnDar}'dan dar değil.</li>
 *   <li>Aynı yerde iki rakip: çubukları ekranda kesişmez; rakip bloğunda köşe parantezi var, dostta yok.</li>
 *   <li>Ad ayarı ({@code GorunumAyari.ad}): YOK'ta etiket çizilmez.</li>
 *   <li>Yakın dost saydamlığı: birinci şahısta dibimdeki dost saydam, aynı yerdeki rakip katı; üçüncü şahısta ve ayar kapalıyken
 *       katı; saydam gövde gerçekten çizim hattından geçer. Elindeki silah da saydam: aynı tick'te silahlı / silahsız
 *       kareler; silahın piksellerinde saydamken kalan fark katıdakinin belirgin altında.</li>
 *   <li>Hasar sayıları: aynı hedef + tür pencere içinde tek sayıda toplanır; 20 hedefte ekranda en çok {@code mcEnCok} yazı.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class BirimGostergeTest extends GorunumOrtak {
	private static final String RAKIP2 = "GorRakip2", DOST = "GorDost";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		yerlesimHesabi();
		kararlilikHesabi();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			c.runOnClient(mc -> GorunumAyari.varsayilan());
			macKur(List.of());
			int id = rakipKur();

			// 2. Ekran boyu: dibimde (1,6 blok) ve uzakta
			tasi(BEN.add(0, 0, -1.6));
			c.waitTicks(6);
			double[] w = enGenisCubuk();
			double enGenis = GostergeYerlesimi.ayar("mcSampiyonEnGenis"), enDar = GostergeYerlesimi.ayar("mcSampiyonEnDar");
			System.out.println("[GOSTERGE] yakin cubuk eni orani " + w[0] + " (sinir " + enGenis + "), adet " + w[1]);
			kontrol("yakin rakibin cubugu ekran eninin sinirini asmaz", w[0], w[1] >= 1 && w[0] <= enGenis * 1.15);
			ekran("yakin-rakip");
			tasi(BEN.add(0, 0, -22));
			c.waitTicks(8);
			w = enGenisCubuk();
			System.out.println("[GOSTERGE] uzak cubuk eni orani " + w[0] + " (alt sinir " + enDar + ")");
			kontrol("uzak rakibin cubugu okunur (alt sinir)", w[0], w[1] >= 1 && w[0] >= enDar * 0.9);

			// 3. Aynı yerde iki rakip + bir dost: çubuklar kesişmez, rakipte köşe parantezi
			Vec3 yer = BEN.add(0, 0, -7);
			tasi(yer);
			s.runOnServer(sv -> sahte(sv, RAKIP2, Takimlar.KIRMIZI, "kasif", yer.add(0.3, 0, 0)));
			s.runOnServer(sv -> sahte(sv, DOST, Takimlar.MAVI, "kasif", yer.add(-0.3, 0, 0)));
			c.waitTicks(20);
			int[] kesisen = c.computeOnClient(mc -> {
				List<float[]> l = new ArrayList<>(KatmanAnahtari.CUBUKLAR);
				int n = 0;
				for (int i = 0; i < l.size(); i++) {
					for (int j = i + 1; j < l.size(); j++) {
						float[] a = l.get(i), b = l.get(j);
						if (a[0] < b[2] && a[2] > b[0] && a[1] < b[3] && a[3] > b[1]) n++;
					}
				}
				return new int[] {l.size(), n};
			});
			System.out.println("[GOSTERGE] ayni yerde 3 sampiyon: cubuk " + kesisen[0] + ", kesisen cift " + kesisen[1]);
			kontrol("ayni yerdeki 3 sampiyonun cubugu kesismez", kesisen[1], kesisen[0] == 3 && kesisen[1] == 0);
			List<String> koseler = c.computeOnClient(mc -> new ArrayList<>(SampiyonTanima.RAKIP_KOSELERI));
			kontrol("rakip bloklarinda kose parantezi (dostta yok)", koseler.toString(), koseler.size() == 2);
			ekran("kalabalik");

			// 4. Ad ayarı
			c.runOnClient(mc -> GorunumAyari.get().ad = GorunumAyari.Ad.YOK);
			c.waitTicks(3);
			int etiket = c.computeOnClient(mc -> SampiyonTanima.CIZILEN.size());
			kontrol("ad YOK: etiket cizilmez", etiket, etiket == 0);
			c.runOnClient(mc -> GorunumAyari.get().ad = GorunumAyari.Ad.SAMPIYON_VE_OYUNCU);
			c.waitTicks(3);
			ekran("ad-oyuncu");
			c.runOnClient(mc -> GorunumAyari.get().ad = GorunumAyari.Ad.SAMPIYON);
			c.waitTicks(3);
			etiket = c.computeOnClient(mc -> SampiyonTanima.CIZILEN.size());
			kontrol("ad SAMPIYON: 3 etiket", etiket, etiket == 3);

			// 5. Yakın dost saydamlığı: dost ve rakip 1 blok önümde
			s.runOnServer(sv -> bul(sv, DOST).snapTo(BEN.x - 0.4, BEN.y, BEN.z - 1.2, 0, 0));
			s.runOnServer(sv -> bul(sv, RAKIP2).snapTo(BEN.x + 0.6, BEN.y, BEN.z - 1.2, 0, 0));
			c.waitTicks(8);
			float[] a = alfalar();
			System.out.println("[GOSTERGE] yakin dost alfa " + a[0] + ", yakin rakip alfa " + a[1]);
			kontrol("birinci sahis: dibimdeki dost saydam", a[0], a[0] < 0.9F);
			kontrol("birinci sahis: dibimdeki rakip kati", a[1], a[1] >= 0.999F);
			int once = YakinDost.saydamCizilen;
			c.waitTicks(4);
			kontrol("saydam govde cizim hattindan gecti", YakinDost.saydamCizilen - once, YakinDost.saydamCizilen > once);
			ekran("yakin-dost");
			kontrol("mesafe gecisi yumusak (0,8 < 1,5 < 2,2 blok)", YakinDost.alfa(1.5),
					YakinDost.alfa(0.5) < YakinDost.alfa(1.5) && YakinDost.alfa(1.5) < YakinDost.alfa(3.0) && YakinDost.alfa(3.0) == 1F);
			c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			c.waitTicks(3);
			a = alfalar();
			kontrol("ucuncu sahista dost kati", a[0], a[0] >= 0.999F);
			c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			c.runOnClient(mc -> GorunumAyari.get().yakinDostSaydam = false);
			c.waitTicks(2);
			a = alfalar();
			kontrol("ayar kapali: dost kati", a[0], a[0] >= 0.999F);
			c.runOnClient(mc -> GorunumAyari.varsayilan());
			saydamSilah();

			// 6. Hasar sayıları: birleştirme ve üst sınır
			int[] sayi = c.computeOnClient(mc -> {
				SavasYazilari.temizle();
				Vec3 p = mc.player.position();
				for (int i = 0; i < 5; i++) SavasYazilari.ekle(id, SavasSayisiPayload.FIZIKSEL, false, false, 40, p, SavasYazilari.FIZIKSEL);
				int tek = SavasYazilari.canli().size();
				String metin = SavasYazilari.canli().isEmpty() ? "" : SavasYazilari.canli().get(0);
				for (int h = 0; h < 20; h++) SavasYazilari.ekle(100000 + h, SavasSayisiPayload.BUYU, false, false, 10 + h, p, SavasYazilari.BUYU);
				return new int[] {tek, metin.startsWith("200@") ? 1 : 0, SavasYazilari.canli().size()};
			});
			kontrol("ayni hedef + tur 5 vurus tek sayi (200)", sayi[0], sayi[0] == 1 && sayi[1] == 1);
			int enCok = com.kuzencraft.sampiyonlar.stat.BirimGorunumu.ayar().getAsJsonObject("savasSayilari").get("mcEnCok").getAsInt();
			kontrol("20 hedef: ekranda en cok " + enCok + " yazi", sayi[2], sayi[2] <= enCok && sayi[2] >= enCok - 1);
			c.runOnClient(mc -> SavasYazilari.temizle());

			s.runOnServer(sv -> bul(sv, RAKIP2).snapTo(SIS.x, SIS.y, SIS.z, 0, 0));
			kapat();
		}
		c.runOnClient(mc -> GorunumAyari.varsayilan());
		bitir("Birim gostergeleri");
	}

	/**
	 * Saf yerleşim: aynı yerde 4 blok dikeyde çakışmasız dizilir, öncelik 0 yerinde; hiçbir blok yana kaymaz (Ar-Ge 27 tur 2:
	 * blok sahibinin sütununda kalır). Sütun dolunca (8 blok) ve dağınık 10 blokta çakışma yerleşimsiz hâlden az.
	 */
	private void yerlesimHesabi() {
		List<GostergeYerlesimi.Kutu> l = new ArrayList<>();
		for (int i = 0; i < 4; i++) l.add(new GostergeYerlesimi.Kutu(-0.1, 0.1, -0.02, 0.03, i < 2 ? 0 : 1, 5 + i));
		GostergeYerlesimi.yerlestir(l, 2.2);
		int cakisan = cakisanCift(l);
		kontrol("yerlesim: ayni yerde 4 blok cakismaz", cakisan, cakisan == 0);
		kontrol("yerlesim: en oncelikli (yakin rakip) yerinde", l.get(0).dx + l.get(0).dy, l.get(0).dx == 0 && l.get(0).dy == 0);
		List<GostergeYerlesimi.Kutu> s8 = new ArrayList<>();
		for (int i = 0; i < 8; i++) s8.add(new GostergeYerlesimi.Kutu(-0.1, 0.1, -0.02, 0.03, i < 4 ? 0 : 1, 5 + i));
		GostergeYerlesimi.yerlestir(s8, 2.2);
		cakisan = cakisanCift(s8);
		kontrol("yerlesim: sutun dolu (8 blok) yine de yerlesimsizden (28 cift) az cakisir", cakisan, cakisan < 28);
		List<GostergeYerlesimi.Kutu> d = new ArrayList<>();
		java.util.Random r = new java.util.Random(7);
		for (int i = 0; i < 10; i++) {
			double x = (r.nextDouble() - 0.5) * 0.5, y = (r.nextDouble() - 0.5) * 0.15;
			d.add(new GostergeYerlesimi.Kutu(x - 0.08, x + 0.08, y - 0.02, y + 0.025, i % 2, 4 + i));
		}
		int once = cakisanCift(d);
		GostergeYerlesimi.yerlestir(d, 2.2);
		cakisan = cakisanCift(d);
		kontrol("yerlesim: daginik 10 blokta cakisma azalir (once " + once + ")", cakisan, cakisan * 2 <= once);
		int yana = 0;
		for (List<GostergeYerlesimi.Kutu> liste : List.of(l, s8, d)) for (GostergeYerlesimi.Kutu k : liste) if (k.dx != 0) yana++;
		kontrol("yerlesim: hicbir blok yana kaymaz", yana, yana == 0);
	}

	/**
	 * Kararlılık (Ar-Ge 27 tur 2; kullanıcı: "yazılar sürekli sağa sola kayıyor"): A sabit, B titreyerek onun üstünden
	 * geçer. Hafızalı yerleşimde B'nin yuvası en çok iki kez değişir (çıkar, iner) ve yana hiç kaymaz; hafızasız (eski)
	 * yerleşim aynı geçişte çok daha sık yuva değiştirir.
	 */
	private void kararlilikHesabi() {
		double ox = Double.NaN, oy = Double.NaN, hx = 0, hy = 0;
		int degisim = 0, yana = 0, hafizasiz = 0;
		for (int i = 0; i <= 200; i++) {
			double x = -0.4 + 0.8 * i / 200 + 0.004 * Math.sin(i * 1.7), y = 0.012 * Math.sin(i * 0.9);
			GostergeYerlesimi.Kutu a = new GostergeYerlesimi.Kutu(-0.1, 0.1, -0.02, 0.03, 0, 5);
			GostergeYerlesimi.Kutu b = new GostergeYerlesimi.Kutu(x - 0.1, x + 0.1, y - 0.02, y + 0.03, 0, 6);
			a.oncekiX = 0;
			a.oncekiY = 0;
			b.oncekiX = ox;
			b.oncekiY = oy;
			GostergeYerlesimi.yerlestir(List.of(a, b), 2.0, 0.3);
			if (i > 0 && (b.kx != ox || b.ky != oy)) degisim++;
			if (b.kx != 0) yana++;
			ox = b.kx;
			oy = b.ky;
			GostergeYerlesimi.Kutu a2 = new GostergeYerlesimi.Kutu(-0.1, 0.1, -0.02, 0.03, 0, 5);
			GostergeYerlesimi.Kutu b2 = new GostergeYerlesimi.Kutu(x - 0.1, x + 0.1, y - 0.02, y + 0.03, 0, 6);
			GostergeYerlesimi.yerlestir(List.of(a2, b2), 2.0, 0.3);
			if (i > 0 && (b2.kx != hx || b2.ky != hy)) hafizasiz++;
			hx = b2.kx;
			hy = b2.ky;
		}
		kontrol("kararlilik: gecis boyunca yuva en cok 2 kez degisir", degisim, degisim >= 1 && degisim <= 2);
		kontrol("kararlilik: blok yana kaymaz", yana, yana == 0);
		kontrol("kararlilik: hafizasiz yerlesim daha sik degisir (olcum anlamli)", hafizasiz, hafizasiz > degisim);
	}

	private static int cakisanCift(List<GostergeYerlesimi.Kutu> l) {
		int n = 0;
		for (int i = 0; i < l.size(); i++) {
			for (int j = i + 1; j < l.size(); j++) {
				double[] a = l.get(i).son(), b = l.get(j).son();
				if (a[0] < b[1] && a[1] > b[0] && a[2] < b[3] && a[3] > b[2]) n++;
			}
		}
		return n;
	}

	/**
	 * Saydam dostun elindeki silah (Darius baltası): dört kare aynı tick'te (katı / saydam × silahlı / silahsız). Silahın
	 * pikselleri katı iki karenin farkıdır; o piksellerde saydam iki karenin farkı (silahın saydamken görünürlüğü) katıdakine
	 * oranlanır: katı kalan silahta ≈ 1, saydamlaşan silahta ≈ saydamlık.
	 */
	private void saydamSilah() {
		s.runOnServer(sv -> {
			var d = bul(sv, DOST);
			com.kuzencraft.sampiyonlar.champion.AbilityManager.sampiyonSec(d,
					com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get("kanli_balta"));
			d.snapTo(BEN.x, BEN.y, BEN.z - 1.5, -90, 0);
			d.setYHeadRot(-90);
			d.setYBodyRot(-90);
			bul(sv, RAKIP2).snapTo(SIS.x, SIS.y, SIS.z, 0, 0);
		});
		s.runOnServer(sv -> bul(sv, RAKIP).snapTo(SIS.x + 3, SIS.y, SIS.z, 0, 0));
		c.waitTicks(30);
		BufferedImage katiVar = kare(false, false, "silah-kati");
		BufferedImage katiYok = kare(false, true, "silah-kati-yok");
		BufferedImage saydamVar = kare(true, false, "silah-saydam");
		BufferedImage saydamYok = kare(true, true, "silah-saydam-yok");
		c.runOnClient(mc -> {
			KatmanAnahtari.silahKapali = false;
			GorunumAyari.varsayilan();
		});
		if (katiVar == null || katiYok == null || saydamVar == null || saydamYok == null) {
			kontrol("silah: ekran goruntuleri okunamadi", 0, false);
			return;
		}
		long adet = 0, katiFark = 0, saydamFark = 0;
		// Alt %30 HUD ve kendi elim: ölçüm dışı
		for (int y = 0; y < katiVar.getHeight() * 7 / 10; y++) {
			for (int x = 0; x < katiVar.getWidth(); x++) {
				int f = fark(katiVar.getRGB(x, y), katiYok.getRGB(x, y));
				if (f <= 40) continue;
				adet++;
				katiFark += f;
				saydamFark += fark(saydamVar.getRGB(x, y), saydamYok.getRGB(x, y));
			}
		}
		double oran = katiFark == 0 ? 1 : (double) saydamFark / katiFark;
		System.out.println("[GOSTERGE] silah pikseli " + adet + ", saydamken gorunurluk orani " + oran);
		kontrol("silah: katida ekranda secilir (piksel)", adet, adet > 300);
		kontrol("silah: saydam dostun silahi da saydam (gorunurluk orani < 0,75)", oran, adet > 300 && oran < 0.75);
	}

	private BufferedImage kare(boolean saydam, boolean silahsiz, String ad) {
		c.runOnClient(mc -> {
			GorunumAyari.get().yakinDostSaydam = saydam;
			KatmanAnahtari.silahKapali = silahsiz;
		});
		try {
			return javax.imageio.ImageIO.read(c.takeScreenshot("gosterge-" + ad).toFile());
		} catch (java.io.IOException e) {
			return null;
		}
	}

	/** İki pikselin renk farkı (üç kanalın en büyüğü). */
	private static int fark(int a, int b) {
		return Math.max(Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)),
				Math.max(Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)), Math.abs((a & 0xFF) - (b & 0xFF))));
	}

	/** Son karedeki en geniş çubuğun ekran eni oranı ve çubuk sayısı. */
	private double[] enGenisCubuk() {
		return c.computeOnClient(mc -> {
			double en = 0;
			for (float[] r : new ArrayList<>(KatmanAnahtari.CUBUKLAR)) en = Math.max(en, (r[2] - r[0]) / mc.getWindow().getWidth());
			return new double[] {en, KatmanAnahtari.CUBUKLAR.size()};
		});
	}

	/** {dost, rakip2} şu anki saydamlığı (istemci). */
	private float[] alfalar() {
		return c.computeOnClient(mc -> {
			float d = 1, r = 1;
			for (var p : mc.level.players()) {
				if (p.getScoreboardName().equals(DOST)) d = YakinDost.alfa(p);
				if (p.getScoreboardName().equals(RAKIP2)) r = YakinDost.alfa(p);
			}
			return new float[] {d, r};
		});
	}
}
