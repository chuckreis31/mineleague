package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.client.Dokular;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Şampiyonu tanıma (Ar-Ge 8, İ7): 3B modeller gelene kadar kaplamadan başka ayırt edici işaretler. Maçta çubuğun
 * çevresinde ({@link SampiyonGorseli} çağırır):
 * <ul>
 *   <li>Etiket: çubuğun hemen üstünde takım renginde şampiyon adı; {@code GorunumAyari.ad} ayarında onun üstünde küçük
 *       oyuncu adı ya da hiç etiket (Ar-Ge 27; varsayılan yalnız şampiyon adı)</li>
 *   <li>Rakipte bloğun dört köşesinde açık renk parantez: düşman renkten bağımsız da okunur (renk körü)</li>
 *   <li>Çubuğun solunda seviye kutusu, takım renginde çerçeveli (LoL; Ar-Ge 16 G2'de portrenin yerine; seviye sunucudan,
 *       sisteki rakibinki hiç gelmez)</li>
 *   <li>Çubuğun (ve altındaki kaynak çubuğunun) altında şampiyona özel ince vurgu şeridi; renk portrenin baskın renginden
 *       ({@link #vurguRengi})</li>
 * </ul>
 * Hepsi uzaklıkla büyür ({@link #olcek}), ekrandaki boyları ise alt ve üst sınırlıdır ({@link GostergeYerlesimi}; Ar-Ge 27):
 * vanilla isim etiketi dünya boyunda olduğu için 18 blokta okunmuyordu; bu yüzden maçta şampiyonun vanilla etiketi kapatılır ({@code AvatarRendererMixin}) ve etiket burada çizilir. Maç dışında vanilla
 * etiketi tek satır "lakap · ad" olur ({@link #isimEtiketi}).
 * <p>
 * Görünürlük çubukla aynı: sisteki/duvar arkasındaki/gizlenmiş rakibin çubuğu çizilmediği için seviyesi ve etiketi de
 * çizilmez; etiket ayrıca vanilla görünmezliğinde ve F1'de (HUD gizli; vanilla isim etiketleri gibi) çizilmez. Can çubuğu,
 * seviye ve şerit F1'de oyun bilgisi olarak kalır (LoL'de de arayüz gizlenince can çubukları durur).
 */
public final class SampiyonTanima {
	/** Etikette oyuncu adının rengi ve yazı zemini (lakap takım renginde: {@link #etiketRengi}). */
	public static final int AD = 0xD8D8E0, ZEMIN = 0xB0000000;
	/** Maç dışında (seçim, deneme dünyası) lakabın rengi ve ayraç. */
	public static final int ETIKET_MAC_DISI = 0xFFD27A, AYRAC = 0x8A8A96;
	/** Portresinde doygun renk olmayan şampiyonun vurgusu. */
	public static final int VARSAYILAN_VURGU = 0xD8D8E0;
	/** Bu uzaklığa (blok) kadar dünya boyunda; ötesinde uzaklığın karekökü kadar büyür. */
	public static final double SABIT_BOY = 9;

	/** Son karede etiketi çizilen şampiyonlar ("lakap · ad" kimliği; görünen satırlar {@code GorunumAyari.ad}'a göre; testler okur). */
	public static final List<String> CIZILEN = new ArrayList<>();

	private static final Map<String, Integer> RENKLER = new HashMap<>();

	private SampiyonTanima() {}

	/**
	 * Çubuk, seviye kutusu ve etiketin büyütmesi: {@link #SABIT_BOY} bloktan ötede √(uzaklık / SABIT_BOY). Tam orantılı (ekranda
	 * sabit boy) büyütmede 18 blokta 2 blok arayla duran 10 kişinin etiketleri ve çubukları birbirine giriyordu; hiç
	 * büyütmeyince de okunmuyordu (TanimaTest "tanima-uzak"). Karekök ikisinin arası: 18 blokta ×1,4, 36 blokta ×2.
	 */
	public static float olcek(double mesafe) {
		return (float) Math.sqrt(Math.max(1, mesafe / SABIT_BOY));
	}

	// --- Maç dışı isim etiketi -----------------------------------------------------------------------------------

	/**
	 * Maç dışında şampiyon seçmiş oyuncunun vanilla etiketi: "lakap · ad". @param vanilla vanillanın etiketi (korunur)
	 * @return yeni etiket, şampiyonu yoksa {@code null} (etiket değişmez)
	 */
	public static Component isimEtiketi(Player p, Component vanilla) {
		String id = sampiyon(p);
		if (id == null) return null;
		MutableComponent m = Ceviri.sampiyonAdi(id).withColor(ETIKET_MAC_DISI);
		m.append(Component.literal(" · ").withColor(AYRAC));
		m.append(vanilla.copy());
		return m;
	}

	/** Şampiyon etiketleri çubuklarla birlikte çiziliyor mu (maçın her aşaması; {@code EfektMotoru} ile aynı koşul)? */
	public static boolean etiketCiziliyor() {
		return com.kuzencraft.sampiyonlar.client.Gorus.macEkrani();
	}

	/** Oyuncunun geçerli şampiyonu ya da null. */
	public static String sampiyon(Player p) {
		String id = p.getAttached(Sampiyonlar.SECILI_SAMPIYON);
		return id == null || ChampionRegistry.get(id) == null ? null : id;
	}

	// --- Vurgu rengi ----------------------------------------------------------------------------------------------

	/**
	 * Şampiyonun vurgu rengi (RGB): portresindeki doygun piksellerin en ağır ton dilimi, okunur bir parlaklığa
	 * getirilmiş. Şampiyon başına bir kez hesaplanır (önbellek). Yeni şampiyon için ayrıca tanım gerekmez: portresi yeter.
	 */
	public static int vurguRengi(String id) {
		Integer r = RENKLER.get(id);
		if (r == null) {
			r = hesapla(id);
			RENKLER.put(id, r);
		}
		return r;
	}

	private static int hesapla(String id) {
		var kaynak = Minecraft.getInstance().getResourceManager().getResource(Dokular.portre(id));
		if (kaynak.isEmpty()) return VARSAYILAN_VURGU;
		try (InputStream in = kaynak.get().open(); NativeImage im = NativeImage.read(in)) {
			int[] pikseller = new int[im.getWidth() * im.getHeight()];
			for (int y = 0; y < im.getHeight(); y++) {
				for (int x = 0; x < im.getWidth(); x++) pikseller[y * im.getWidth() + x] = im.getPixel(x, y);
			}
			return baskinRenk(pikseller);
		} catch (Exception e) {
			Sampiyonlar.LOGGER.warn("Portre rengi okunamadı: {}", id, e);
			return VARSAYILAN_VURGU;
		}
	}

	/** ARGB piksellerden vurgu rengi: 24 ton dilimi, ağırlık = doygunluk × parlaklık; seçilen dilimin ortalaması. */
	static int baskinRenk(int[] argb) {
		final int dilim = 24;
		double[] agirlik = new double[dilim], kr = new double[dilim], kg = new double[dilim], kb = new double[dilim];
		float[] hsb = new float[3];
		for (int p : argb) {
			if ((p >>> 24) < 128) continue;
			int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
			java.awt.Color.RGBtoHSB(r, g, b, hsb);
			if (hsb[1] < 0.3F || hsb[2] < 0.25F) continue;
			double w = hsb[1] * hsb[2];
			int i = Math.min(dilim - 1, (int) (hsb[0] * dilim));
			agirlik[i] += w;
			kr[i] += r * w;
			kg[i] += g * w;
			kb[i] += b * w;
		}
		int en = -1;
		for (int i = 0; i < dilim; i++) if (agirlik[i] > 0 && (en < 0 || agirlik[i] > agirlik[en])) en = i;
		if (en < 0) return VARSAYILAN_VURGU;
		java.awt.Color.RGBtoHSB((int) (kr[en] / agirlik[en]), (int) (kg[en] / agirlik[en]), (int) (kb[en] / agirlik[en]), hsb);
		float s = Math.max(0.55F, Math.min(0.9F, hsb[1]));
		return java.awt.Color.HSBtoRGB(hsb[0], s, 0.95F) & 0xFFFFFF;
	}

	// --- Çubuğun çevresi: seviye kutusu, vurgu şeridi, rakip köşeleri, etiket ---------------------------------------------

	/** Seviye kutusunun çerçevesi ve vurgu şeridi kalınlığı (blok, büyütmesiz). */
	static final double CERCEVE = 0.03, SERIT = 0.045;
	/** Lakap ve oyuncu adı yazısının boyu (1 = vanilla isim etiketi). */
	static final float LAKAP = 0.7F, AD_BOYU = 0.55F;
	/** Seviye yazısının rengi; rakip bloğunun köşe parantezleri (renkten bağımsız ayırt edici biçim, renk körü dahil). */
	public static final int SEVIYE = 0xFFFFFF, RAKIP_KOSE = 0xF2F2F2;

	/** Son karede çizilen seviye kutuları ("lakap=seviye"; testler okur). */
	public static final List<String> SEVIYELER = new ArrayList<>();
	/** Son karede çizilen rakip köşe parantezleri (lakap; testler okur). */
	public static final List<String> RAKIP_KOSELERI = new ArrayList<>();

	/** Karenin başında (SampiyonGorseli): çizilen etiket listesini boşalt. */
	static void kareBasi() {
		CIZILEN.clear();
		SEVIYELER.clear();
		RAKIP_KOSELERI.clear();
	}

	/** Seviye kutusu dahil bloğun çubuk ortasından sola uzanımı (blok). */
	static double solUzanim(float uzun, float kalin, int seviye, boolean kaynak) {
		double kenar = kalin * 0.3, disX = uzun / 2.0 + kenar;
		return seviye > 0 ? disX + kalin / 2.0 + kenar + CanCubugu.altKenar(kalin, kaynak) : disX;
	}

	/** Rakip köşe parantezinin kalınlığı (blok): bloğun dört yanına bu kadar taşar. */
	static double koseKalinligi(float kalin, float o) {
		return Math.max(CERCEVE * o, kalin * 0.22);
	}

	/** Çubuğun üstünde etiket çizilir mi (ad ayarı, F1, görünmezlik)? */
	static boolean etiketVar(Player p) {
		Minecraft mc = Minecraft.getInstance();
		if (com.kuzencraft.sampiyonlar.client.GorunumAyari.get().ad == com.kuzencraft.sampiyonlar.client.GorunumAyari.Ad.YOK) return false;
		return !mc.gui.hud.isHidden() && !(mc.player != null && p.isInvisibleTo(mc.player)) && sampiyon(p) != null;
	}

	/** Oyuncu adı satırı da var mı ({@code GorunumAyari.ad = SAMPIYON_VE_OYUNCU})? */
	private static boolean oyuncuSatiri() {
		return com.kuzencraft.sampiyonlar.client.GorunumAyari.get().ad == com.kuzencraft.sampiyonlar.client.GorunumAyari.Ad.SAMPIYON_VE_OYUNCU;
	}

	/** Ad kutusuyla çubuk arası boşluk (font pikseli): yazının arka plan kutusu 1 piksel aşağı taşar, çubuğa yapışmasın. */
	static final double AD_BOSLUGU = 2.5;

	/**
	 * Etiketin ölçüsü (blok): {yarı genişlik, yükseklik}, çubuğun üst kenarından boşluk dahil; etiket yoksa {0, 0}.
	 * @param k lakap yazısının ölçeği
	 */
	static double[] etiketOlcu(Player p, float k, float o) {
		if (!etiketVar(p)) return new double[] {0, 0};
		Font font = Minecraft.getInstance().font;
		String id = sampiyon(p);
		double yari = font.width(Ceviri.sampiyonAdi(id).getVisualOrderText()) * k / 2 + k;
		double boy = 0.03 * o + (10 + AD_BOSLUGU) * k;
		if (oyuncuSatiri()) {
			float kAd = k * AD_BOYU / LAKAP;
			yari = Math.max(yari, font.width(p.getScoreboardName()) * kAd / 2 + kAd);
			boy += 10 * kAd;
		}
		return new double[] {yari, boy};
	}

	/** Etiket yazısının rengi: takım rengi ({@code TakimRengi}; renk körü paleti dahil), yazı için açılmış. */
	static int etiketRengi(boolean dost) {
		int r = com.kuzencraft.sampiyonlar.client.TakimRengi.iliskiRengi(dost);
		int kr = (r >> 16 & 0xFF), kg = (r >> 8 & 0xFF), kb = (r & 0xFF);
		return 0xFF000000 | (kr + (255 - kr) * 3 / 10) << 16 | (kg + (255 - kg) * 3 / 10) << 8 | (kb + (255 - kb) * 3 / 10);
	}

	/**
	 * Çubuğun ({@link CanCubugu#ciz} ile aynı {@code tepe}, {@code uzun}, {@code kalin}) soluna seviye kutusu (LoL; eskiden
	 * portre: Ar-Ge 16 G2), altına vurgu şeridi, rakipse dört köşesine açık renk parantez, üstüne etiket (şampiyon adı; ayarda
	 * oyuncu adı da). Kutu can ve kaynak çubuğunu birlikte boydan boya kaplar, kare. Parçalar çubuğun çerçevesine bitişik
	 * döşenir, hiçbiri üst üste binmez ({@link Ciz#ustte} sırası önemsiz kalsın). Bütün blok {@code SampiyonGorseli}'nin
	 * yerleşimiyle birlikte kayar (Ar-Ge 27: eskiden etiketler ayrı yerleşiyordu, çubuklar hiç).
	 * @param o büyütme @param takim kutu çerçevesinin rengi @param dost etiket rengi / rakip köşeleri için
	 * @param seviye sunucudan gelen seviye (0 = bilinmiyor: kutu yok) @param kaynak altında kaynak çubuğu var mı
	 * @param k lakap yazısının ölçeği (ekran boyu sınırlı)
	 */
	static void ciz(Ciz c, Player p, Vec3 tepe, float uzun, float kalin, float o, int takim, boolean dost, int seviye, boolean kaynak, float k) {
		String id = sampiyon(p);
		if (id == null) return;
		// Ekrana hizalı (Ar-Ge 27 tur 2): çubuk yazıyla aynı eksende, yukarıdan/aşağıdan bakınca çapraz dönmez
		Vec3 sag = CanCubugu.ekranSag(c), ust = CanCubugu.ekranUst(c);
		// Çubuğun dış çerçevesi (CanCubugu ile aynı ölçü): yatayda ±(uzun/2 + kenar), dikeyde üstte kalin/2 + kenar, altta
		// kaynak çubuğu varsa onun alt çerçevesine dek
		double kenar = kalin * 0.3, disX = uzun / 2.0 + kenar, disUst = kalin / 2.0 + kenar, disAlt = CanCubugu.altKenar(kalin, kaynak);
		double kutu = disUst + disAlt, cr = CERCEVE * o;
		float a = CanCubugu.alfa;
		var duz = Ciz.ustte("beyaz");
		double sol = -disX;
		if (seviye > 0) {
			// Seviye kutusu: çubuğun solunda, can + kaynak boyunda kare; takım renginde çerçeve, koyu iç, beyaz sayı
			int cerceve = renk(takim, a, false);
			double x1 = -disX, x0 = x1 - kutu, y0 = -disAlt, y1 = disUst;
			c.dortgen(duz, tepe, sag, ust, x0, x1, y1 - cr, y1, cerceve);
			c.dortgen(duz, tepe, sag, ust, x0, x1, y0, y0 + cr, cerceve);
			c.dortgen(duz, tepe, sag, ust, x0, x0 + cr, y0 + cr, y1 - cr, cerceve);
			c.dortgen(duz, tepe, sag, ust, x1 - cr, x1, y0 + cr, y1 - cr, cerceve);
			c.dortgen(duz, tepe, sag, ust, x0 + cr, x1 - cr, y0 + cr, y1 - cr, renk(CanCubugu.ZEMIN, a, false));
			seviyeYazisi(c, tepe.add(sag.scale((x0 + x1) / 2)).add(ust.scale((y0 + y1) / 2)), String.valueOf(seviye), kutu - 2 * cr);
			sol = x0;
			SEVIYELER.add(Ceviri.sampiyonAdi(id).getString() + "=" + seviye);
		}
		// Vurgu şeridi: en alttaki çerçevenin hemen altında, boydan boya (kutunun altından çubuğun sağ ucuna)
		double serit = SERIT * o;
		c.dortgen(duz, tepe, sag, ust, sol, disX, -disAlt - serit, -disAlt, renk(vurguRengi(id), a, false));
		// Rakip: bloğun dört köşesinde dışa taşan açık parantez (renge bakmadan "düşman" okunur)
		if (!dost) {
			koseler(c, duz, tepe, sag, ust, sol, disX, -disAlt - serit, disUst, koseKalinligi(kalin, o), kalin * 1.0, renk(RAKIP_KOSE, 0.95F * a, false));
			RAKIP_KOSELERI.add(Ceviri.sampiyonAdi(id).getString());
		}

		// Etiket: lakap çubuğun üst kenarının hemen üstünde (rakipte parantezin de üstünde), ayarda oyuncu adı onun üstünde
		if (!etiketVar(p)) return;
		KatmanAnahtari.etiket++; // testler: salt okunur sayaç
		double taban = disUst + 0.03 * o + AD_BOSLUGU * k + (dost ? 0 : koseKalinligi(kalin, o));
		int zemin = Math.round(0xB0 * a) << 24, harf = etiketRengi(dost) & 0xFFFFFF | Math.round(255 * a) << 24;
		Vec3 alt = tepe.add(ust.scale(taban));
		GostergeYerlesimi.yazi(c, alt, Ceviri.sampiyonAdi(id).getVisualOrderText(), harf, k, zemin, false);
		if (oyuncuSatiri()) {
			float kAd = k * AD_BOYU / LAKAP;
			GostergeYerlesimi.yazi(c, alt.add(ust.scale(10 * k)), Component.literal(p.getScoreboardName()).getVisualOrderText(),
					AD & 0xFFFFFF | Math.round(255 * a) << 24, kAd, zemin, false);
		}
		CIZILEN.add(Ceviri.sampiyonAdi(id).getString() + " · " + p.getScoreboardName());
	}

	/** Dikdörtgenin [x0, x1] × [y0, y1] dışında dört köşe parantezi (her biri iki dörtgen, üst üste binmez). */
	private static void koseler(Ciz c, net.minecraft.client.renderer.rendertype.RenderType rt, Vec3 m, Vec3 sag, Vec3 ust, double x0, double x1,
			double y0, double y1, double t, double l, int argb) {
		// Sol üst, sağ üst, sol alt, sağ alt: yatay parça köşeyi de kapsar, dikey parça bitişik
		c.dortgen(rt, m, sag, ust, x0 - t, x0 - t + l, y1, y1 + t, argb);
		c.dortgen(rt, m, sag, ust, x0 - t, x0, y1 - l + t, y1, argb);
		c.dortgen(rt, m, sag, ust, x1 + t - l, x1 + t, y1, y1 + t, argb);
		c.dortgen(rt, m, sag, ust, x1, x1 + t, y1 - l + t, y1, argb);
		c.dortgen(rt, m, sag, ust, x0 - t, x0 - t + l, y0 - t, y0, argb);
		c.dortgen(rt, m, sag, ust, x0 - t, x0, y0, y0 + l - t, argb);
		c.dortgen(rt, m, sag, ust, x1 + t - l, x1 + t, y0 - t, y0, argb);
		c.dortgen(rt, m, sag, ust, x1, x1 + t, y0, y0 + l - t, argb);
	}

	/** Seviye sayısı: {@code orta}da (dünya), kameraya dönük, her şeyin önünde; {@code boy} kutunun iç kenarı (blok). */
	private static void seviyeYazisi(Ciz c, Vec3 orta, String metin, double boy) {
		Font font = Minecraft.getInstance().font;
		// İki hane ("18") iç kenara sığsın: yazı ölçeği boyun 1/12'si (hane ~5,5 piksel, yükseklik 7)
		float k = (float) (boy / 12.5);
		c.poz.pushPose();
		c.poz.translate((float) (orta.x - c.kamera.x), (float) (orta.y - c.kamera.y), (float) (orta.z - c.kamera.z));
		c.poz.rotate(c.kameraYon);
		c.poz.scale(k, -k, k);
		c.toplayici.submitText(c.poz, -(font.width(metin) - 1) / 2F, -3.5F, Component.literal(metin).getVisualOrderText(), false,
				Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT, SEVIYE | 0xFF000000, 0, 0);
		c.poz.popPose();
	}
}
