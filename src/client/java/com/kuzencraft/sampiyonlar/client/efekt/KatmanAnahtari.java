package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.DustParticleBase;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.Vec3;

/**
 * Yalnız testler (savaş okunabilirliği, Ar-Ge 27 aşama 0; {@code SavasOkunabilirlikTest}): çizim katmanlarını tek tek
 * kapatan anahtarlar ve salt okunur kare sayaçları. Hepsi varsayılan kapalı / sıfır; oyunda hiçbir şey açmaz, görünen
 * davranış değişmez. Her çizim yerinde tek satır erken dönüş ya da sayaç artışı vardır:
 * <ul>
 *   <li>{@link #efektKapali}: {@link EfektMotoru}'ndaki yetenek efektleri (savaş/altın yazıları hariç).</li>
 *   <li>{@link #parcacikKapali}: bütün vanilya parçacıkları (takım tozu dahil; {@code mixin/KatmanParcacikMixin}).</li>
 *   <li>{@link #tozKapali}: yalnız toz parçacıkları ({@link DustParticleBase}: takım tozu, {@link TakimTozu}).</li>
 *   <li>{@link #cubukKapali}: birim göstergeleri: şampiyon/minyon can çubukları, "lakap / ad" etiketleri, güç halkaları,
 *       saldırı menzili halkası ({@link SampiyonGorseli}, {@link MinyonGorseli}, {@link Halkalar}, {@link MenzilHalkasi}).</li>
 *   <li>{@link #yaziKapali}: uçan savaş sayıları ({@link SavasYazilari}) ve altın yazıları.</li>
 *   <li>{@link #minyonKapali}: minyon modelleri ({@code MinyonRenderer}) ve minyon can çubukları.</li>
 *   <li>{@link #silahKapali}: şampiyon silahı üçüncü şahısta ele konmaz ({@code model/ModelCizimi}).</li>
 * </ul>
 * HUD için ayrı anahtar yok: vanilyanın F1'i ({@code mc.gui.hud.toggle()}) kullanılır.
 * {@link #kesirDondur}: efekt çiziminin tick kesri sabit 1 olur (oyunda kesir duraklatmada da akar: aynı an iki kez
 * çekilince efektler biraz kayar, katman karşılaştırması ve iki koşunun karşılaştırması bozulur).
 */
public final class KatmanAnahtari {
	public static boolean efektKapali, parcacikKapali, tozKapali, cubukKapali, yaziKapali, minyonKapali;
	/** Test: başkalarının elindeki şampiyon silahı çizilmez (silahın ekran piksellerini ayırmak için). */
	public static boolean silahKapali;
	/** Test (dondurulmuş karede): {@link EfektMotoru} kesri sabit 1 (tick sonu), kare her çekilişte aynı. */
	public static boolean kesirDondur;

	// --- Sayaçlar (salt okunur; testler sıfırlar ve okur) ---------------------------------------------------------------
	/** {@link Ciz} yapı taşı çağrısı (dörtgen, küre, şerit, yazı...: her biri bir {@code submit}). Hep sayılır. */
	public static int ilkel;
	/** Çizilen (görüş konisindeki) parçacık ve bunların toz olanları. */
	public static int parcacik, toz;
	/** Çizilen birim çubuğu (can) ve "lakap / ad" etiketi. */
	public static int etiket;
	/** {@link EfektMotoru}'nun çizdiği kare sayısı (sayaç penceresinde). */
	public static int kare;
	/** Stil numarası → çizilen ilkel (efekt başına; savaş yazıları stil 0). */
	public static final Map<Integer, Integer> STIL_ILKEL = new TreeMap<>();
	/** Son karede ekranda çizilen can çubuklarının piksel dikdörtgenleri {x0, y0, x1, y1} (kare başında boşalır). */
	public static final List<float[]> CUBUKLAR = new ArrayList<>();
	/**
	 * Son karede çizilen yapı (kule, inhibitör, nexus) çubukları: varlık kimliği → dolgunun sağ ucu (çubuk boyu oranı; kare
	 * başında boşalır). {@link #CUBUKLAR} yalnız birim çubuklarıdır.
	 */
	public static final Map<Integer, Float> YAPI_CUBUKLARI = new java.util.HashMap<>();
	/**
	 * Ar-Ge 27 tur 6: çizilen sahiplik işaretleri (birikimli): [0] dost mermi halkası, [1] rakip mermi halkası, [2] kendi
	 * mermi halkası, [3] dost ışın kenarı, [4] rakip ışın kenarı, [5] kendi ışın kenarı.
	 */
	public static final int[] SAHIPLIK = new int[6];
	/** Çizilen yer alanı takım kenarı sayısı ({@code Ciz.takimKenari}; birikimli). */
	public static int takimKenari;
	/** Ar-Ge 27 tur 6: son çizilen sahiplik işaretinin rengi (RGB), {@link #SAHIPLIK} sırasıyla; çizilmediyse -1. */
	public static final int[] SAHIPLIK_RENGI = {-1, -1, -1, -1, -1, -1};
	/** Ar-Ge 27 tur 6: son çizilen ışın kenar şeridi, tür başına (0 dost, 1 rakip, 2 kendi): {şerit başı, şerit ucu, stilin çizdiği en uzak nokta, ışın boyu} (blok, a'dan); çizilmediyse 0. */
	public static final float[][] ISIN_IZ = new float[3][4];
	/** Test: üst üste binen yer dolgularının toplam opaklık tavanı ({@code Ciz.zeminTavani}) kapalı (önce/sonra ölçümü). */
	public static boolean zeminTavaniKapali;
	/** Test: mermi halkası ve ışın kenar şeridi (Ar-Ge 27 tur 6 sahiplik işaretleri) kapalı; takım kenarı açık kalır. */
	public static boolean sahiplikKapali;
	/** Test: açıksa her karede yer dolgusu kayıtlarının dökümü {@link #ZEMIN_DOKUMU}'ne yazılır (son karenin). */
	public static boolean zeminDokumu;
	/** Son karenin yer dolgusu kayıtları ("stil doku tür r a ort carpan @konum"); yalnız {@link #zeminDokumu} açıkken. */
	public static volatile List<String> ZEMIN_DOKUMU = List.of();

	static void zeminDokumu(List<String> l) {
		ZEMIN_DOKUMU = l;
	}

	/** Ar-Ge 27 tur 6 (salt okunur): son karenin yer dolgusu tavanı özeti {kayıt, kısılan, en yüksek ortalama kaplama, en küçük çarpan, sınırı aşan}. */
	public static float[] zeminOzeti() {
		return new float[] {Ciz.sonZeminSayisi, Ciz.sonZeminKisilan, Ciz.sonZeminEnCok, Ciz.sonZeminEnAzCarpan, Ciz.sonZeminTasan};
	}

	static void sahiplik(int tur, int rgb) {
		SAHIPLIK[tur]++;
		SAHIPLIK_RENGI[tur] = rgb & 0xFFFFFF;
	}

	private KatmanAnahtari() {}

	/** Sayaçları sıfırlar (ölçüm penceresinin başı). */
	public static void sayacSifirla() {
		ilkel = 0;
		parcacik = 0;
		toz = 0;
		etiket = 0;
		kare = 0;
		STIL_ILKEL.clear();
		CUBUKLAR.clear();
		YAPI_CUBUKLARI.clear();
		java.util.Arrays.fill(SAHIPLIK, 0);
		takimKenari = 0;
		java.util.Arrays.fill(SAHIPLIK_RENGI, -1);
		for (float[] iz : ISIN_IZ) java.util.Arrays.fill(iz, 0);
	}

	/** Bütün katmanlar açık (varsayılan). */
	public static void hepsiAcik() {
		efektKapali = parcacikKapali = tozKapali = cubukKapali = yaziKapali = minyonKapali = false;
		silahKapali = false;
		zeminTavaniKapali = sahiplikKapali = false;
	}

	/**
	 * {@link EfektMotoru} kare başında. Parçacık ve ilkel sayaçları pencere boyunca birikir (test {@link #kare}'ye böler:
	 * duraklatılmış oyunda kareler aynı); çubuk listesi yalnız son karenindir.
	 */
	static void kareBasi() {
		kare++;
		CUBUKLAR.clear();
		YAPI_CUBUKLARI.clear();
	}

	/** Bu efekt bu katman ayarında çizilir mi? */
	static boolean cizilir(EfektMotoru.Efekt e) {
		if (e instanceof SavasYazilari.Yazi || e instanceof Efektler.AltinYazisi) return !yaziKapali;
		return !efektKapali;
	}

	static void stilIlkel(EfektMotoru.Efekt e, int adet) {
		if (adet > 0) STIL_ILKEL.merge(e.stil, adet, Integer::sum);
	}

	/** Parçacık çizilir mi ({@code mixin/KatmanParcacikMixin}; her çizilen parçacık sayılır). */
	public static boolean parcacikCizilir(Particle p) {
		boolean tozMu = p instanceof DustParticleBase<?>;
		if (parcacikKapali || tozKapali && tozMu) return false;
		parcacik++;
		if (tozMu) toz++;
		return true;
	}

	/** Çizilen can çubuğunun ekran dikdörtgeni ({@link CanCubugu#birimCiz}; geometri {@link CanCubugu#ciz} ile aynı). */
	static void cubuk(Ciz c, Vec3 tepe, float uzun, float kalin) {
		Vec3 bakis = tepe.subtract(c.kamera);
		Vec3 sag = CanCubugu.ekranSag(c), ust = CanCubugu.ekranUst(c);
		org.joml.Vector3f i = c.kameraYon.transform(new org.joml.Vector3f(0, 0, -1));
		if (bakis.dot(new Vec3(i.x, i.y, i.z)) < 0.1) return; // kameranın arkasında
		double yarim = uzun / 2.0 + kalin * 0.3, y = kalin / 2.0 + kalin * 0.3;
		Minecraft mc = Minecraft.getInstance();
		float w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
		float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sy = -1; sy <= 1; sy += 2) {
				Vec3 n = mc.gameRenderer.projectPointToScreen(tepe.add(sag.scale(sx * yarim)).add(ust.scale(sy * y)));
				float px = (float) ((n.x + 1) / 2 * w), py = (float) ((1 - n.y) / 2 * h);
				x0 = Math.min(x0, px);
				x1 = Math.max(x1, px);
				y0 = Math.min(y0, py);
				y1 = Math.max(y1, py);
			}
		}
		if (x1 < 0 || y1 < 0 || x0 > w || y0 > h) return; // ekran dışında
		CUBUKLAR.add(new float[] {x0, y0, x1, y1});
	}

	static {
		MacDurumu.kanca("KatmanAnahtari", () -> {
			hepsiAcik();
			kesirDondur = false;
			zeminTavaniKapali = false;
			zeminDokumu = false;
			ZEMIN_DOKUMU = List.of();
		});
	}
}
