package com.kuzencraft.sampiyonlar.client.efekt;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/**
 * Baş üstü göstergelerin ekran ölçüsü ve yerleşimi (Ar-Ge 27, sorun 3 ve 4). Çubuklar ve yazılar dünyada çizilir ama boyları
 * EKRANDA sınırlanır: yakındaki birimin çubuğu ekranın çeyreğini kaplamaz, uzaktakinin adı okunur kalır. Sınırlar
 * {@code gorunum.json → gosterge} (mc* anahtarları). Şampiyon blokları (ad + can/kaynak çubuğu + seviye + KK) ekran
 * düzleminde tek geçişte yerleşir ({@link #yerlestir}): öncelik düşman şampiyon > dost şampiyon, sonra yakın olan; çakışan
 * blok en az kayacak yere itilir.
 * <p>
 * Ekran birimi: kameranın ileri ekseninde 1 blok derinlikteki düzlemde blok (u = sağ·göreli / derinlik). Ekranın
 * genişliği ve yüksekliği bu birimde {@link #ekranG} / {@link #ekranY} (izdüşümden ölçülür; FOV ve pencere oranı dahil).
 */
public final class GostergeYerlesimi {
	private static final JsonObject AYAR = com.kuzencraft.sampiyonlar.stat.BirimGorunumu.ayar().getAsJsonObject("gosterge");

	/** {@code gorunum.json → gosterge → ad}. */
	public static double ayar(String ad) {
		return AYAR.get(ad).getAsDouble();
	}

	/** Kameranın eksenleri (kare başında, {@link #kare}). */
	static Vec3 ileri = new Vec3(0, 0, 1), yukari = new Vec3(0, 1, 0), sag = new Vec3(1, 0, 0);
	/** Ekranın eni / boyu (ekran birimi; FOV 90'da boy 2). */
	static double ekranG = 3.55, ekranY = 2;

	private GostergeYerlesimi() {}

	/** Karenin kamera eksenleri ve izdüşüm ölçüsü. Ucuz (iki izdüşüm); her çizici kendi başında çağırır. */
	static void kare(Ciz c) {
		org.joml.Vector3f i = c.kameraYon.transform(new org.joml.Vector3f(0, 0, -1));
		org.joml.Vector3f y = c.kameraYon.transform(new org.joml.Vector3f(0, 1, 0));
		org.joml.Vector3f x = c.kameraYon.transform(new org.joml.Vector3f(1, 0, 0));
		ileri = new Vec3(i.x, i.y, i.z);
		yukari = new Vec3(y.x, y.y, y.z);
		sag = new Vec3(x.x, x.y, x.z);
		Minecraft mc = Minecraft.getInstance();
		Vec3 nx = mc.gameRenderer.projectPointToScreen(c.kamera.add(ileri).add(sag));
		Vec3 ny = mc.gameRenderer.projectPointToScreen(c.kamera.add(ileri).add(yukari));
		// Beklenmeyen izdüşümde (kamera dönüşü/sallanma) FOV 90 ve pencere oranına düş
		double oran = mc.getWindow().getWidth() / (double) Math.max(1, mc.getWindow().getHeight());
		ekranG = Math.abs(nx.x) > 0.05 && Math.abs(nx.x) < 20 ? 2 / Math.abs(nx.x) : 2 * oran;
		ekranY = Math.abs(ny.y) > 0.05 && Math.abs(ny.y) < 20 ? 2 / Math.abs(ny.y) : 2;
	}

	/** Noktanın kamera ekseni boyunca derinliği (blok; arkadaysa ≤ 0). */
	static double derinlik(Ciz c, Vec3 p) {
		return p.subtract(c.kamera).dot(ileri);
	}

	/**
	 * Dünya boyu {@code uzun} (blok) olan çubuğun ekran genişliği oranı [enDar, enGenis] aralığında kalsın diye çarpan.
	 * @param z derinlik (blok)
	 */
	static float sinirla(double uzun, double z, double enDar, double enGenis) {
		if (z < 0.05 || uzun <= 0) return 1;
		double f = uzun / z / ekranG;
		double hedef = Math.max(enDar, Math.min(enGenis, f));
		return (float) (hedef / f);
	}

	/**
	 * {@link #sinirla(double, double, double, double)}, {@code tepe}'nin derinliğiyle. Çubuklar ekrana hizalı çizilir
	 * ({@link CanCubugu#ekranSag}): ekrandaki eni, ekranın neresinde olursa olsun, tam {@code uzun / derinlik} (Ar-Ge 27 tur 2;
	 * eskiden kameraya dönük yatay çubuk ekran kenarında eğik düşüyor, ortadaki hesaptan geniş görünüyordu).
	 */
	static float sinirla(Ciz c, Vec3 tepe, double uzun, double enDar, double enGenis) {
		return sinirla(uzun, derinlik(c, tepe), enDar, enGenis);
	}

	/** Harf yüksekliği (font 8 birim) ekran yüksekliğinin {@code oran}ı olan yazı ölçeği, derinlik {@code z}'de. */
	static float yaziK(double z, double oran) {
		return (float) (oran * ekranY * Math.max(0.05, z) / 8);
	}

	/** Ölçeği {@code k} olan yazının ekran yüksekliği oranı (sınırlamak için). */
	static double yaziOrani(double z, float k) {
		return 8 * k / (Math.max(0.05, z) * ekranY);
	}

	/**
	 * Kameraya dönük, her şeyin önünde yazı; {@code alt} yazının alt kenarının ortası (dünya). @param zemin ARGB arka plan (0 =
	 * yok) @param golge gölgeli
	 */
	static void yazi(Ciz c, Vec3 alt, FormattedCharSequence metin, int argb, float k, int zemin, boolean golge) {
		Font font = Minecraft.getInstance().font;
		c.poz.pushPose();
		c.poz.translate((float) (alt.x - c.kamera.x), (float) (alt.y - c.kamera.y), (float) (alt.z - c.kamera.z));
		c.poz.rotate(c.kameraYon);
		c.poz.scale(k, -k, k);
		KatmanAnahtari.ilkel++; // testler: salt okunur sayaç
		c.toplayici.submitText(c.poz, -font.width(metin) / 2F, -8, metin, golge, Font.DisplayMode.SEE_THROUGH,
				LightCoordsUtil.FULL_BRIGHT, argb, zemin, 0);
		c.poz.popPose();
	}

	// --- Ekran düzleminde yerleşim ---------------------------------------------------------------------------------------

	/**
	 * Yerleşecek blok: ekran birimiyle dikdörtgen {x0, x1, y0, y1} (yukarı +), öncelik (küçük önce), derinlik. Sonuç
	 * {@code dx, dy}: bloğun kayması (ekran birimi).
	 */
	public static final class Kutu {
		public final double x0, x1, y0, y1, z;
		public final int oncelik;
		public double dx, dy;
		/** Seçilen yuva: kayma, blok eni / boyu katı ({@link #YATAY} / {@link #DIKEY} değeri). */
		public double kx, ky;
		/** Önceki karedeki yuva (yoksa NaN): blok, yuvası gerçekten çakışana dek yerinde kalır ({@link #yerlestir}). */
		public double oncekiX = Double.NaN, oncekiY = Double.NaN;

		public Kutu(double x0, double x1, double y0, double y1, int oncelik, double z) {
			this.x0 = x0;
			this.x1 = x1;
			this.y0 = y0;
			this.y1 = y1;
			this.oncelik = oncelik;
			this.z = z;
		}

		/** Kaymış dikdörtgen. */
		public double[] son() {
			return new double[] {x0 + dx, x1 + dx, y0 + dy, y1 + dy};
		}
	}

	/** Denenen kaymalar (blok boyu katı): önce yukarı, sonra aşağı (aşağısı başa iner). */
	private static final double[] DIKEY = {0, 0.35, 0.7, -0.35, 1.05, 1.4, -0.7, 1.75, -1.05, 2.1, 2.45};
	/** Yana kayma yok (Ar-Ge 27 tur 2): blok hep sahibinin sütununda; sütun doluysa en az çakışan dikey yuvayı alır. */
	private static final double[] YATAY = {0};

	/**
	 * Blokları öncelik sırasıyla yerleştirir: her blok, yerleşmiş bloklarla çakışmayan en az maliyetli kaymayı alır; hiçbiri
	 * boş değilse en az çakışanı. Kayma en çok {@code enCok} blok boyu. Blok kendi sahibinin sütununda kalır: önce yukarı,
	 * sonra aşağı; yana kayma yok (Ar-Ge 27 tur 2: yana kayan ad "kimin" sorusunu bozuyordu; sütun doluysa bloklar kısmen
	 * üst üste biner). Yan yana duran iki bloğun uçları {@code mcYatayHosgoru} (blok eni oranı) kadar binebilir: küçük bir
	 * değme için blok bir boy yukarı fırlamaz.
	 * <p>
	 * Kararlılık (kullanıcı, 12 Aralık 2026: "yazılar sürekli sağa sola kayıyor"): önceki yuvası bilinen blok
	 * ({@link Kutu#oncekiX}) o yuva gerçekten çakışana dek yerinde kalır; başka yuvaya (eve dönüş dahil) ancak orası
	 * {@code histerezis} blok boyu (dikey) payla boşsa geçer. Sıra da kararlı: evinde duran blok kayandan önce yerleşir (iki blok
	 * derinlik sırası değiştirince "kim kayacak" değişmez). Saf hesap (çizim yok): testler doğrudan çağırır.
	 */
	public static void yerlestir(List<Kutu> kutular, double enCok) {
		yerlestir(kutular, enCok, ayar("mcHisterezis"));
	}

	public static void yerlestir(List<Kutu> kutular, double enCok, double histerezis) {
		List<Kutu> sira = new ArrayList<>(kutular);
		sira.sort(Comparator.comparingInt((Kutu k) -> k.oncelik).thenComparingInt(GostergeYerlesimi::kararlilik).thenComparingDouble(k -> k.z));
		List<double[]> yerlesen = new ArrayList<>();
		for (Kutu k : sira) {
			double w = k.x1 - k.x0, h = k.y1 - k.y0, pay = h * 0.04, genis = pay + h * histerezis;
			boolean hafiza = !Double.isNaN(k.oncekiX);
			// Önceki yuva hâlâ boşsa: yalnız o ve geniş payla boş yuvalar aday (en ucuzu: ev boşaldıysa eve döner)
			boolean eskiBos = hafiza && Math.abs(k.oncekiY) <= enCok + 1.0E-6
					&& cakisma(k, k.oncekiX * w, k.oncekiY * h, pay, yerlesen) <= 1.0E-12;
			double[] yuva = sec(k, w, h, enCok, hafiza ? genis : pay, pay, eskiBos, yerlesen);
			// Geniş payla boş yuva yok: sıkışık sahne, hafızasız seçim (en az çakışan)
			if (hafiza && !eskiBos && yuva[2] > 1.0E-12) yuva = sec(k, w, h, enCok, pay, pay, false, yerlesen);
			double bx = yuva[0], by = yuva[1];
			k.kx = bx;
			k.ky = by;
			k.dx = bx * w;
			k.dy = by * h;
			yerlesen.add(k.son());
		}
	}

	/**
	 * En az çakışan, eşitlikte en ucuz yuva {kx, ky, çakışma}. Önceki yuva {@code eskiPay}, ötekiler {@code pay} boşlukla
	 * ölçülür; {@code yalnizBos}: adaylar yalnız önceki yuva ve (boşsa) ev.
	 */
	private static double[] sec(Kutu k, double w, double h, double enCok, double pay, double eskiPay, boolean yalnizBos, List<double[]> yerlesen) {
		double enIyiCakisma = Double.MAX_VALUE, enIyiBedel = Double.MAX_VALUE, bx = 0, by = 0;
		for (double dyk : DIKEY) {
			if (Math.abs(dyk) > enCok + 1.0E-6) continue;
			for (double dxk : YATAY) {
				boolean eski = dxk == k.oncekiX && dyk == k.oncekiY;
				double bedel = Math.abs(dxk) * 10 + (dyk >= 0 ? dyk : -dyk * 1.8);
				double c = cakisma(k, dxk * w, dyk * h, eski ? eskiPay : pay, yerlesen);
				// Önceki yuva boşken blok yalnız eve dönebilir (kaymış blok daha yakın bir yuva açıldı diye oynamaz)
				if (yalnizBos && !eski && (dxk != 0 || dyk != 0 || c > 1.0E-12)) continue;
				boolean dahaIyi = c < enIyiCakisma - 1.0E-12 || Math.abs(c - enIyiCakisma) <= 1.0E-12 && bedel < enIyiBedel;
				if (dahaIyi) {
					enIyiCakisma = c;
					enIyiBedel = bedel;
					bx = dxk;
					by = dyk;
				}
			}
		}
		return new double[] {bx, by, enIyiCakisma};
	}

	/** Yan yana blokların uçlarının binebileceği pay (blok eni oranı). */
	private static final double HOSGORU = ayar("mcYatayHosgoru");

	/** Sıra anahtarı: evinde duran (0) → yeni gelen (1) → kaymış (2). */
	private static int kararlilik(Kutu k) {
		return Double.isNaN(k.oncekiX) ? 1 : k.oncekiX == 0 && k.oncekiY == 0 ? 0 : 2;
	}

	/** {@code k}'nin ({@code dx}, {@code dy}) kaymış hâlinin yerleşmişlerle çakışan alanı ({@code pay}: çevresindeki boşluk). */
	private static double cakisma(Kutu k, double dx, double dy, double pay, List<double[]> yerlesen) {
		double toplam = 0, hosgoruX = (k.x1 - k.x0) * HOSGORU;
		for (double[] r : yerlesen) {
			double ox = Math.min(k.x1 + dx, r[1]) - Math.max(k.x0 + dx, r[0]) - hosgoruX;
			double oy = Math.min(k.y1 + dy + pay, r[3]) - Math.max(k.y0 + dy - pay, r[2]);
			if (ox > 0 && oy > 0) toplam += ox * oy;
		}
		return toplam;
	}

	/** İki dikdörtgen {x0, x1, y0, y1} kesişiyor mu? */
	static boolean kesisir(double[] a, double[] b) {
		return a[0] < b[1] && a[1] > b[0] && a[2] < b[3] && a[3] > b[2];
	}

	/** Dünya noktasının ekran birimi konumu {u, v} (derinlik z ≤ 0.05 ise null). */
	static double[] ekranda(Ciz c, Vec3 p) {
		Vec3 rel = p.subtract(c.kamera);
		double z = rel.dot(ileri);
		if (z < 0.05) return null;
		return new double[] {rel.dot(sag) / z, rel.dot(yukari) / z, z};
	}
}
