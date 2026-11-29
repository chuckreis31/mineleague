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
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Şampiyonu tanıma (Ar-Ge 8, İ7): 3B modeller gelene kadar kaplamadan başka ayırt edici işaretler. Maçta çubuğun
 * çevresinde ({@link SampiyonGorseli} çağırır):
 * <ul>
 *   <li>Etiket: çubuğun hemen üstünde takım renginde şampiyon lakabı, onun üstünde küçük oyuncu adı
 *       ("lakap · ad" iki satırda; tek satırda yan yana duran oyuncuların etiketleri birbirine giriyordu)</li>
 *   <li>Çubuğun solunda seviye kutusu, takım renginde çerçeveli (LoL; Ar-Ge 16 G2'de portrenin yerine; seviye sunucudan,
 *       sisteki rakibinki hiç gelmez)</li>
 *   <li>Çubuğun (ve altındaki kaynak çubuğunun) altında şampiyona özel ince vurgu şeridi; renk portrenin baskın renginden
 *       ({@link #vurguRengi})</li>
 * </ul>
 * Hepsi uzaklıkla büyür ({@link #olcek}): vanilla isim etiketi dünya boyunda olduğu için 18 blokta okunmuyordu; bu yüzden
 * maçta şampiyonun vanilla etiketi kapatılır ({@code AvatarRendererMixin}) ve etiket burada çizilir. Maç dışında vanilla
 * etiketi tek satır "lakap · ad" olur ({@link #isimEtiketi}).
 * <p>
 * Görünürlük çubukla aynı: sisteki/duvar arkasındaki/gizlenmiş rakibin çubuğu çizilmediği için seviyesi ve etiketi de
 * çizilmez; etiket ayrıca vanilla görünmezliğinde ve F1'de (HUD gizli; vanilla isim etiketleri gibi) çizilmez. Can çubuğu,
 * seviye ve şerit F1'de oyun bilgisi olarak kalır (LoL'de de arayüz gizlenince can çubukları durur).
 */
public final class SampiyonTanima {
	/** Etikette lakabın rengi (dost / rakip, eski isim renkleri), oyuncu adı, yazı zemini. */
	public static final int ETIKET_DOST = 0x6AB0FF, ETIKET_RAKIP = 0xFF6A6A, AD = 0xD8D8E0, ZEMIN = 0xB0000000;
	/** Maç dışında (seçim, deneme dünyası) lakabın rengi ve ayraç. */
	public static final int ETIKET_MAC_DISI = 0xFFD27A, AYRAC = 0x8A8A96;
	/** Portresinde doygun renk olmayan şampiyonun vurgusu. */
	public static final int VARSAYILAN_VURGU = 0xD8D8E0;
	/** Bu uzaklığa (blok) kadar dünya boyunda; ötesinde uzaklığın karekökü kadar büyür. */
	public static final double SABIT_BOY = 9;

	/** Son karede çizilen etiketler ("lakap · ad"; testler okur). */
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

	// --- Çubuğun çevresi: portre, vurgu şeridi, etiket -------------------------------------------------------------

	/** Seviye kutusunun çerçevesi ve vurgu şeridi kalınlığı (blok, büyütmesiz). */
	static final double CERCEVE = 0.03, SERIT = 0.045;
	/** Lakap ve oyuncu adı yazısının boyu (1 = vanilla isim etiketi). */
	static final float LAKAP = 0.7F, AD_BOYU = 0.55F;
	/** Seviye yazısının rengi. */
	public static final int SEVIYE = 0xFFFFFF;

	/** Son karede çizilen seviye kutuları ("lakap=seviye"; testler okur). */
	public static final List<String> SEVIYELER = new ArrayList<>();

	/** Karenin başında (SampiyonGorseli): çizilen etiket listesini boşalt. */
	static void kareBasi() {
		CIZILEN.clear();
		SEVIYELER.clear();
		ETIKETLER.clear();
	}

	/**
	 * Çubuğun ({@link CanCubugu#ciz} ile aynı {@code tepe}, {@code uzun}, {@code kalin}) soluna seviye kutusu (LoL; eskiden
	 * portre: Ar-Ge 16 G2), altına vurgu şeridi, üstüne etiket. Kutu can ve kaynak çubuğunu birlikte boydan boya kaplar, kare.
	 * Parçalar çubuğun çerçevesine bitişik döşenir, hiçbiri üst üste binmez ({@link Ciz#ustte} sırası önemsiz kalsın).
	 * @param o büyütme ({@link #olcek}) @param takim kutu çerçevesinin rengi @param dost etiket rengi için
	 * @param seviye sunucudan gelen seviye (0 = bilinmiyor: kutu yok) @param kaynak altında kaynak çubuğu var mı
	 */
	static void ciz(Ciz c, Player p, Vec3 tepe, float uzun, float kalin, float o, int takim, boolean dost, int seviye, boolean kaynak) {
		String id = sampiyon(p);
		if (id == null) return;
		Vec3 bakis = tepe.subtract(c.kamera);
		Vec3 sag = new Vec3(-bakis.z, 0, bakis.x);
		if (sag.lengthSqr() < 1.0E-6) return;
		sag = sag.normalize();
		Vec3 ust = sag.cross(bakis).normalize();
		if (ust.y < 0) ust = ust.scale(-1);
		// Çubuğun dış çerçevesi (CanCubugu ile aynı ölçü): yatayda ±(uzun/2 + kenar), dikeyde üstte kalin/2 + kenar, altta
		// kaynak çubuğu varsa onun alt çerçevesine dek
		double kenar = kalin * 0.3, disX = uzun / 2.0 + kenar, disUst = kalin / 2.0 + kenar, disAlt = CanCubugu.altKenar(kalin, kaynak);
		double kutu = disUst + disAlt, cr = CERCEVE * o;
		var duz = Ciz.ustte("beyaz");
		double sol = -disX;
		if (seviye > 0) {
			// Seviye kutusu: çubuğun solunda, can + kaynak boyunda kare; takım renginde çerçeve, koyu iç, beyaz sayı
			int cerceve = renk(takim, 1, false);
			double x1 = -disX, x0 = x1 - kutu, y0 = -disAlt, y1 = disUst;
			c.dortgen(duz, tepe, sag, ust, x0, x1, y1 - cr, y1, cerceve);
			c.dortgen(duz, tepe, sag, ust, x0, x1, y0, y0 + cr, cerceve);
			c.dortgen(duz, tepe, sag, ust, x0, x0 + cr, y0 + cr, y1 - cr, cerceve);
			c.dortgen(duz, tepe, sag, ust, x1 - cr, x1, y0 + cr, y1 - cr, cerceve);
			c.dortgen(duz, tepe, sag, ust, x0 + cr, x1 - cr, y0 + cr, y1 - cr, renk(CanCubugu.ZEMIN, 1, false));
			seviyeYazisi(c, tepe.add(sag.scale((x0 + x1) / 2)).add(ust.scale((y0 + y1) / 2)), String.valueOf(seviye), kutu - 2 * cr);
			sol = x0;
			SEVIYELER.add(Ceviri.sampiyonAdi(id).getString() + "=" + seviye);
		}
		// Vurgu şeridi: en alttaki çerçevenin hemen altında, boydan boya (kutunun altından çubuğun sağ ucuna)
		c.dortgen(duz, tepe, sag, ust, sol, disX, -disAlt - SERIT * o, -disAlt, renk(vurguRengi(id), 1, false));

		// Etiket: lakap çubuğun üst kenarının hemen üstünde, oyuncu adı onun üstünde. Karenin sonunda hepsi birlikte
		// yerleştirilir (etiketleriCiz): üst üste binenler yukarı kaydırılır.
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.hud.isHidden() || mc.player != null && p.isInvisibleTo(mc.player)) return;
		float k = 0.025F * o;
		ETIKETLER.add(new Etiket(tepe.add(ust.scale(disUst + 0.03 * o)), Ceviri.sampiyonAdi(id).getVisualOrderText(),
				Component.literal(p.getScoreboardName()).getVisualOrderText(), (dost ? ETIKET_DOST : ETIKET_RAKIP) | 0xFF000000,
				k * LAKAP, k * AD_BOYU, tepe.distanceToSqr(c.kamera), tepe, -sol, disX, -disAlt - SERIT * o, disUst));
		CIZILEN.add(Ceviri.sampiyonAdi(id).getString() + " · " + p.getScoreboardName());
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

	/**
	 * Bir karede çizilecek etiket: {@code alt} lakabın alt kenarının ortası (dünya), k'ler yazı ölçekleri; {@code cubuk}
	 * çubuğun ortası, {@code sol/sag/alt/ust} çubuk + seviye kutusu + şeridin ortaya göre uzanımı (blok).
	 */
	private record Etiket(Vec3 alt, FormattedCharSequence lakap, FormattedCharSequence ad, int renk, float kLakap, float kAd, double uzak2,
			Vec3 cubuk, double cSol, double cSag, double cAlt, double cUst) {}

	private static final List<Etiket> ETIKETLER = new ArrayList<>();

	/**
	 * Karenin etiketlerini çizer. Yakından uzağa yerleştirir: ekranda daha yakın bir etiketle çakışan etiket, çakışmayana
	 * dek kameranın yukarısına kaydırılır (10 kişilik kümede yazılar birbirine giriyordu). Uzaktan yakına çizilir, zemin
	 * koyu olduğundan yakındaki etiket öndekini örter.
	 */
	static void etiketleriCiz(Ciz c) {
		if (ETIKETLER.isEmpty()) return;
		Font font = Minecraft.getInstance().font;
		org.joml.Vector3f i = c.kameraYon.transform(new org.joml.Vector3f(0, 0, -1));
		org.joml.Vector3f y = c.kameraYon.transform(new org.joml.Vector3f(0, 1, 0));
		org.joml.Vector3f x = c.kameraYon.transform(new org.joml.Vector3f(1, 0, 0));
		Vec3 ileri = new Vec3(i.x, i.y, i.z), yukari = new Vec3(y.x, y.y, y.z), sag = new Vec3(x.x, x.y, x.z);
		ETIKETLER.sort(java.util.Comparator.comparingDouble(Etiket::uzak2));
		// Ekran düzleminde (derinliğe bölünmüş) dikdörtgenler: {sol, sağ, alt, üst, uzaklık²}. Engeller: yerleşen etiketler
		// ve daha yakındaki şampiyonların çubukları (arka sıranın etiketi öndekinin çubuğunu örtmesin)
		List<double[]> cubuklar = new ArrayList<>();
		for (Etiket e : ETIKETLER) {
			Vec3 rel = e.cubuk.subtract(c.kamera);
			double z = rel.dot(ileri);
			if (z < 0.1) continue;
			double sx = rel.dot(sag) / z, sy = rel.dot(yukari) / z;
			cubuklar.add(new double[] {sx - e.cSol / z, sx + e.cSag / z, sy + e.cAlt / z, sy + e.cUst / z, e.uzak2});
		}
		List<double[]> yerlesen = new ArrayList<>();
		List<Vec3> altlar = new ArrayList<>();
		for (Etiket e : ETIKETLER) {
			Vec3 rel = e.alt.subtract(c.kamera);
			double z = rel.dot(ileri);
			if (z < 0.1) {
				altlar.add(e.alt);
				yerlesen.add(new double[] {0, 0, 0, 0});
				continue;
			}
			double yari = Math.max(font.width(e.lakap) * e.kLakap, font.width(e.ad) * e.kAd) / 2 + e.kLakap;
			double boy = 10 * e.kLakap + 10 * e.kAd + e.kLakap;
			double sx = rel.dot(sag) / z, sy = rel.dot(yukari) / z, w = yari / z, h = boy / z;
			double kay = 0;
			// En çok birkaç kat: iç içe kümede etiketler ekranın tepesine dek yığılmasın
			for (int tur = 0; tur < 6; tur++) {
				double ust = Double.NEGATIVE_INFINITY;
				for (double[] r : yerlesen) {
					if (sx - w < r[1] && sx + w > r[0] && sy + kay < r[3] && sy + kay + h > r[2]) ust = Math.max(ust, r[3]);
				}
				for (double[] r : cubuklar) {
					if (r[4] < e.uzak2 - 1.0E-6 && sx - w < r[1] && sx + w > r[0] && sy + kay < r[3] && sy + kay + h > r[2]) ust = Math.max(ust, r[3]);
				}
				if (ust == Double.NEGATIVE_INFINITY) break;
				kay = ust - sy + e.kLakap / z;
			}
			yerlesen.add(new double[] {sx - w, sx + w, sy + kay, sy + kay + h});
			altlar.add(e.alt.add(yukari.scale(kay * z)));
		}
		for (int n = ETIKETLER.size() - 1; n >= 0; n--) {
			Etiket e = ETIKETLER.get(n);
			Vec3 alt = altlar.get(n);
			yazi(c, alt, e.lakap, e.renk, e.kLakap);
			yazi(c, alt.add(yukari.scale(10 * e.kLakap)), e.ad, AD | 0xFF000000, e.kAd);
		}
		ETIKETLER.clear();
	}

	/** Kameraya dönük, zeminli, her şeyin önünde yazı; {@code alt} yazının alt kenarının ortası. */
	private static void yazi(Ciz c, Vec3 alt, FormattedCharSequence metin, int argb, float k) {
		Font font = Minecraft.getInstance().font;
		c.poz.pushPose();
		c.poz.translate((float) (alt.x - c.kamera.x), (float) (alt.y - c.kamera.y), (float) (alt.z - c.kamera.z));
		c.poz.rotate(c.kameraYon);
		c.poz.scale(k, -k, k);
		c.toplayici.submitText(c.poz, -font.width(metin) / 2F, -8, metin, false, Font.DisplayMode.SEE_THROUGH,
				LightCoordsUtil.FULL_BRIGHT, argb, ZEMIN, 0);
		c.poz.popPose();
	}
}
