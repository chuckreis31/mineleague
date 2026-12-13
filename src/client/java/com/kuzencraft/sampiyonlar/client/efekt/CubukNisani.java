package com.kuzencraft.sampiyonlar.client.efekt;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Can çubuğuna bakarak nişan (Ar-Ge 27 tur 3-4): nişangâh (ekranın ortası) şu an hangi birimin baş üstü çubuğunda? Her
 * kare, çubuğu çizen her yer kendi ekran dikdörtgenini ({@link GostergeYerlesimi#ekranda} birimi) buraya aday verir:
 * şampiyon blokları ({@link SampiyonGorseli#hazirla}: ad + çubuk + seviye + KK; kukla da şampiyon sayılır), minyon / canavar
 * / çağrılan birim çubukları ({@link MinyonGorseli}) ve yapı çubukları ({@link KuleGorseli}). Yalnız o karede gerçekten
 * çizilen çubuk aday olur (gizlenen minyon çubuğu olmaz; sisteki birimin çubuğu zaten çizilmez: sis bilgisi sızmaz).
 * <p>
 * Seçim: şampiyon bloğu her zaman öbür çubuklardan önce gelir; aynı sınıfta kameraya en yakın olan. Şampiyon olmayan
 * çubuklarda (minyon, canavar, yapı) rakibinki dostunkinden önce gelir; normal vuruş iki sınıfta da yalnız rakibi alır
 * ({@link #rakipVarlik}: dost çubuğu rakibinkinin önündeyken tık boşa gitmez). Yetenek / büyü paketi
 * bu kimliği taşır ({@code YetenekKullanPayload.cubukHedef}), normal vuruş nişangâhta gövde yoksa onu hedef alır. Sunucu
 * doğrular ({@code champion/Hedefleme.cubukBaslat}); bakış kilidi (çizgi yetenek gövdeye yönelir) yalnız şampiyonda.
 * <p>
 * Duvar arkası (Ar-Ge 27 tur 5): takımımın gördüğü ama benim görüş hattımda olmayan rakip şampiyonun soluk bloğu ayrı aday
 * sınıfıdır ({@link #duvarArkasiAday}): hedefli yetenek ve büyü onu seçer (görünen şampiyon bloğundan sonra, öbür
 * çubuklardan önce), normal vuruş seçmez ({@link #rakipVarlik} listelerinde yok). Sisteki / çalıdaki / görünmez rakibin bloğu hiç çizilmez,
 * aday da olmaz.
 * <p>
 * Kare başına ek yük: aday başına birkaç karşılaştırma, ayırma (allocation) yok.
 */
public final class CubukNisani {
	/** Bu karenin adayları: şampiyon sınıfı ve öbür birimler (kimlik, derinlik). */
	private static int sampiyonId = -1, birimId = -1, duvarId = -1;
	private static double sampiyonZ, birimZ, duvarZ;
	/**
	 * Nişangâhın altındaki bütün adaylar (sınıf başına en yakın {@link #EN_COK}; sabit diziler, ayırma yok): "en yakın" dost
	 * çıkarsa arkasındaki rakip de bilinsin diye.
	 */
	private static final int EN_COK = 8;
	private static final int[][] KIMLIK = new int[2][EN_COK];
	private static final double[][] DERINLIK = new double[2][EN_COK];
	private static final int[] SAYI = new int[2];
	private static boolean acik;
	private static long kare;
	/** Testler: nişangâhın bir çubuğun üstünde bulunduğu kare sayısı. */
	public static int bulunan;

	private CubukNisani() {}

	/**
	 * Kare başı ({@link SampiyonGorseli#hazirla}, çubuk çizicilerinden önce): önceki karenin adaylarını kapatır. Nişan yalnız
	 * birinci şahısta (üçüncü şahısta ekranın ortası nişan değildir).
	 */
	static void kareBasla(boolean birinciSahis) {
		if (sampiyonId >= 0 || birimId >= 0 || duvarId >= 0) bulunan++;
		sampiyonId = -1;
		birimId = -1;
		duvarId = -1;
		SAYI[0] = SAYI[1] = 0;
		acik = birinciSahis;
		kare = System.nanoTime();
	}

	/**
	 * Çizilen bir çubuğun ekran dikdörtgeni {x0, x1, y0, y1} (ekran birimi, nişangâh (0, 0)); {@code pay}: kenarlarına eklenen
	 * boşluk (ekran birimi). {@code z}: derinlik (blok). Nişangâh içindeyse aday olur.
	 */
	static void aday(int varlikId, boolean sampiyon, double z, double x0, double x1, double y0, double y1, double pay) {
		if (!acik || x0 - pay > 0 || x1 + pay < 0 || y0 - pay > 0 || y1 + pay < 0) return;
		listeyeEkle(sampiyon ? 0 : 1, varlikId, z);
		if (sampiyon) {
			if (sampiyonId < 0 || z < sampiyonZ) {
				sampiyonId = varlikId;
				sampiyonZ = z;
			}
		} else if (birimId < 0 || z < birimZ) {
			birimId = varlikId;
			birimZ = z;
		}
	}

	/** Sınıfın aday listesine ekler; doluysa en uzaktakinin yerine (daha yakınsa). */
	private static void listeyeEkle(int sinif, int varlikId, double z) {
		int n = SAYI[sinif];
		if (n < EN_COK) {
			KIMLIK[sinif][n] = varlikId;
			DERINLIK[sinif][n] = z;
			SAYI[sinif] = n + 1;
			return;
		}
		int uzak = 0;
		for (int i = 1; i < EN_COK; i++) if (DERINLIK[sinif][i] > DERINLIK[sinif][uzak]) uzak = i;
		if (z < DERINLIK[sinif][uzak]) {
			KIMLIK[sinif][uzak] = varlikId;
			DERINLIK[sinif][uzak] = z;
		}
	}

	/** Sınıfın adaylarından {@code uygun} olan en yakını (canlı varlık); yoksa null. */
	private static LivingEntity enYakin(int sinif, java.util.function.Predicate<LivingEntity> uygun) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return null;
		LivingEntity sonuc = null;
		double enZ = Double.MAX_VALUE;
		for (int i = 0; i < SAYI[sinif]; i++) {
			if (DERINLIK[sinif][i] >= enZ) continue;
			if (mc.level.getEntity(KIMLIK[sinif][i]) instanceof LivingEntity le && le.isAlive() && uygun.test(le)) {
				sonuc = le;
				enZ = DERINLIK[sinif][i];
			}
		}
		return sonuc;
	}

	/** Oyuncuya dost olmayan (rakip ya da tarafsız: canavar) birim. */
	private static boolean rakipMi(LivingEntity e) {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && e != mc.player && !mc.player.isAlliedTo(e);
	}

	/**
	 * Duvar arkasındaki rakip şampiyonun soluk bloğu ({@link SampiyonGorseli}; {@link #aday} gibi ölçülür). Yalnız hedefli
	 * yetenek / büyü hedefi ({@link #hedefId}); normal vuruş hedefi değil ({@link #rakipVarlik}).
	 */
	static void duvarArkasiAday(int varlikId, double z, double x0, double x1, double y0, double y1, double pay) {
		if (!acik || x0 - pay > 0 || x1 + pay < 0 || y0 - pay > 0 || y1 + pay < 0) return;
		if (duvarId < 0 || z < duvarZ) {
			duvarId = varlikId;
			duvarZ = z;
		}
	}

	/**
	 * Yetenek / büyü paketinin çubuk hedefi (varlık kimliği); yoksa ya da çizim durduysa (bayat) -1. Görünen şampiyon bloğu önce
	 * (en yakını; dost da olabilir: şifa, kalkan), sonra duvar arkasındaki rakibin soluk bloğu (Ar-Ge 27 tur 5). Yoksa öbür
	 * çubuklardan en yakın rakip (canavar dahil), o da yoksa en yakın dost.
	 */
	public static int hedefId() {
		if (System.nanoTime() - kare >= 300_000_000L) return -1;
		if (sampiyonId >= 0) return sampiyonId;
		if (duvarId >= 0) return duvarId;
		return birimHedefi();
	}

	/** Şampiyon olmayan çubuklardan hedef: en yakın rakip, yoksa en yakın (dost). */
	private static int birimHedefi() {
		if (birimId < 0 || SAYI[1] <= 1) return birimId;
		LivingEntity rakip = enYakin(1, CubukNisani::rakipMi);
		return rakip != null ? rakip.getId() : birimId;
	}

	/** {@link #hedefId} gibi, ama duvar arkasındaki rakip hariç (normal vuruş duvar arkasına gitmez). */
	private static int vurusId() {
		if (System.nanoTime() - kare >= 300_000_000L) return -1;
		return sampiyonId >= 0 ? sampiyonId : birimHedefi();
	}

	/**
	 * Normal vuruşun çubuk hedefi: nişangâhın altındaki çubuklardan {@code uygun} olan en yakın <b>rakip</b>; şampiyon sınıfı
	 * önce. Dostun çubuğu (şampiyon ya da minyon) rakibinkinin önünde dursa da rakip seçilir. Duvar arkası adayı bu
	 * listelerde yoktur (normal vuruş duvar arkasına gitmez). Yoksa / bayatsa null.
	 */
	public static LivingEntity rakipVarlik(java.util.function.Predicate<LivingEntity> uygun) {
		if (System.nanoTime() - kare >= 300_000_000L) return null;
		java.util.function.Predicate<LivingEntity> suz = e -> rakipMi(e) && uygun.test(e);
		LivingEntity e = enYakin(0, suz);
		return e != null ? e : enYakin(1, suz);
	}

	/** Normal vuruşun çubuk hedefi ({@link #vurusId}: duvar arkası hariç) varlığı (dünyada yoksa / öldüyse null). */
	public static LivingEntity hedefVarlik() {
		Minecraft mc = Minecraft.getInstance();
		int id = vurusId();
		if (id < 0 || mc.level == null) return null;
		Entity e = mc.level.getEntity(id);
		return e instanceof LivingEntity le && le.isAlive() ? le : null;
	}

	/** Testler: öncelik kuralını çizimden bağımsız ölçer (yapay adaylarla bir kare; sonuç {@link #hedefId}). */
	public static int dene(int[] kimlik, boolean[] sampiyon, double[] z) {
		kareBasla(true);
		for (int i = 0; i < kimlik.length; i++) aday(kimlik[i], sampiyon[i], z[i], -0.1, 0.1, -0.05, 0.05, 0);
		int sonuc = hedefId();
		kareBasla(false);
		return sonuc;
	}

	/**
	 * Testler: rakip önceliğini çizimden bağımsız ölçer (gerçek varlık kimlikleriyle yapay bir kare). Sonuç
	 * {{@link #hedefId}, {@link #rakipVarlik} kimliği (yoksa -1)}.
	 */
	public static int[] deneRakip(int[] kimlik, boolean[] sampiyon, double[] z) {
		kareBasla(true);
		for (int i = 0; i < kimlik.length; i++) aday(kimlik[i], sampiyon[i], z[i], -0.1, 0.1, -0.05, 0.05, 0);
		LivingEntity r = rakipVarlik(e -> true);
		int[] sonuc = {hedefId(), r == null ? -1 : r.getId()};
		kareBasla(false);
		return sonuc;
	}

	/** Testler: son karenin şampiyon sınıfı adayı (yoksa / bayatsa -1). */
	public static int sampiyonAdayi() {
		return System.nanoTime() - kare < 300_000_000L ? sampiyonId : -1;
	}

	/** Testler: son karenin öbür birim (minyon, canavar, yapı) adayı (yoksa / bayatsa -1). */
	public static int birimAdayi() {
		return System.nanoTime() - kare < 300_000_000L ? birimId : -1;
	}

	/** Testler: son karenin duvar arkası adayı (yoksa / bayatsa -1). */
	public static int duvarAdayi() {
		return System.nanoTime() - kare < 300_000_000L ? duvarId : -1;
	}

	public static void sifirla() {
		sampiyonId = -1;
		birimId = -1;
		duvarId = -1;
		SAYI[0] = SAYI[1] = 0;
	}
}
