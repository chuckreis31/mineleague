package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.ustte;

import java.util.ArrayList;
import java.util.List;
import com.kuzencraft.sampiyonlar.network.CubukPayload;
import com.kuzencraft.sampiyonlar.stat.KaynakCubugu;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Birimlerin başındaki can çubuğu (şampiyon, kukla, minyon, orman ve epik canavar): koyu çerçeve, takım/birim renginde
 * dolu kısım, koyu boş kısım, isteğe bağlı her 100 canda bir çentik. Kameraya dönük, ekrana paralel.
 * <p>
 * Neden karardığı (kullanıcı, 15 Kasım 2026: "can azaldıkça bar kararıyor"): eskiden koyu zemin bütün çubuk boyunca, dolgu
 * onun üstüne, ikisi de {@link Ciz#saydam} ile çiziliyordu. O tip dörtgenleri MERKEZLERİNİN kameraya uzaklığına göre
 * arkadan öne sıralar. Can azaldıkça dolgunun merkezi sola kayıp kameraya zeminin merkezinden uzak sayılıyor, önce
 * çiziliyor, %90 opak koyu zemin üstüne biniyordu. Şimdi hiçbir parça üst üste binmez (çerçeve, dolu, çentik, boş yan
 * yana döşenir), sıra önemsizdir.
 * <p>
 * {@link Ciz#ustte} ile derinlik testi olmadan çizilir: büyük birimlerde (Alamet, Baron) yakından alçaktan bakınca modelin
 * ön-üst kenarı çubuğu örtüyordu ("bar gövdenin içinde"). LoL'deki gibi çubuk her zaman görünür; sisteki/duvar
 * arkasındaki rakibin çubuğunu çağıran taraf ({@link Gorus}) zaten çizmiyor.
 */
public final class CanCubugu {
	public static final int ZEMIN = 0x101014;
	/** Varsayılan paletin takım renkleri ({@link com.kuzencraft.sampiyonlar.client.TakimRengi}); çizim {@link #dost()} / {@link #rakip()} kullanır. */
	public static final int DOST = com.kuzencraft.sampiyonlar.client.TakimRengi.DOST;
	public static final int RAKIP = com.kuzencraft.sampiyonlar.client.TakimRengi.RAKIP;
	/**
	 * Çizilen çubuğun saydamlığı (1 = katı): şampiyon bloğunun altında kalan minyon çubuğu soluk çizilir (Ar-Ge 27, sorun 4).
	 * Çizici çağrıdan önce kurar, sonra 1'e döndürür; {@link KkCubugu} ve Ağır Yara simgesi de uyar.
	 */
	static float alfa = 1F;
	/** Hasar verilemeyen (ölümsüz) birimin çubuğu: dost da rakip de altın görür (LoL). */
	public static final int ALTIN = 0xFFC83C;
	/** Kaynak çubuğunun kalınlığı (can çubuğunun kalınlığına oranı). */
	public static final float KAYNAK_ORAN = 0.45F;
	private static volatile java.util.Set<Integer> olumsuz = java.util.Set.of();
	/** Sunucudan ({@code CubukPayload}): görülen şampiyonların seviyesi ve kaynağı (sisteki rakip listede yok). */
	private static volatile java.util.Map<Integer, CubukPayload.Satir> bilgi = java.util.Map.of();

	private CanCubugu() {}

	/** Sunucudan ({@code OlumsuzPayload}): şu an hasar verilemeyen birimler. */
	public static void olumsuzGeldi(List<Integer> kimlikler) {
		olumsuz = java.util.Set.copyOf(kimlikler);
	}

	/** Sunucudan ({@code CubukPayload}): liste tamdır, listede olmayanın bilgisi silinir. */
	public static void bilgiGeldi(List<CubukPayload.Satir> satirlar) {
		java.util.Map<Integer, CubukPayload.Satir> m = new java.util.HashMap<>();
		for (CubukPayload.Satir s : satirlar) m.put(s.kimlik(), s);
		bilgi = m;
	}

	/** Şampiyonun seviye/kaynak bilgisi; sunucu göndermediyse (görmüyorum, şampiyonu yok) null. */
	public static CubukPayload.Satir bilgi(LivingEntity e) {
		return bilgi.get(e.getId());
	}

	/** Testler: bu kimliğin bilgisi geldi mi (varlık istemcide olmasa da). */
	public static boolean bilgiKimlik(int kimlik) {
		return bilgi.containsKey(kimlik);
	}

	/** Bağlantı kesilince / yeni dünyada (IstemciDurumu): kimlikler başka dünyada başka varlıklara ait. */
	public static void sifirla() {
		olumsuz = java.util.Set.of();
		bilgi = java.util.Map.of();
	}

	/** Şampiyonun kaynak çubuğu türü ({@code stat/KaynakCubugu}; alt paneldekiyle aynı); bilgi yoksa ya da çubuk yoksa YOK. */
	public static KaynakCubugu.Tur kaynakTuru(CubukPayload.Satir b) {
		if (b == null || b.maks() <= 0) return KaynakCubugu.Tur.YOK;
		return KaynakCubugu.Tur.of(b.tur());
	}

	public static boolean olumsuzMu(LivingEntity e) {
		return olumsuz.contains(e.getId());
	}

	/** Dost rengi (ortak palet: {@code TakimRengi.dostRengi}). */
	public static int dost() {
		return com.kuzencraft.sampiyonlar.client.TakimRengi.dostRengi();
	}

	/** Rakip rengi (ortak palet; renk körü ayarında turuncu: {@code TakimRengi.rakipRengi}). */
	public static int rakip() {
		return com.kuzencraft.sampiyonlar.client.TakimRengi.rakipRengi();
	}

	/** Testler için: çizilen çağrılmış birim ({@code Yoldas}) çubuğu sayısı (birikir). */
	public static volatile int yoldasCizilen;

	/**
	 * Takımı skor tablosundan gelen birimin (çağrılmış birim) rengi: Vadi takımındaysa {@link com.kuzencraft.sampiyonlar.client.TakimRengi}
	 * (herkes kendini mavi görür), değilse benim takımımla aynıysa dost.
	 */
	public static int takimRengi(net.minecraft.world.entity.Entity e) {
		var t = e.getTeam();
		if (t != null && (com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI.equals(t.getName())
				|| com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI.equals(t.getName()))) {
			return com.kuzencraft.sampiyonlar.client.TakimRengi.dost(t.getName()) ? dost() : rakip();
		}
		var ben = net.minecraft.client.Minecraft.getInstance().player;
		return t != null && ben != null && t == ben.getTeam() ? dost() : rakip();
	}

	/** Birimin çubuk rengi: ölümsüzse altın, değilse {@code normal}. */
	public static int cubukRengi(LivingEntity e, int normal) {
		return olumsuzMu(e) ? ALTIN : normal;
	}

	/**
	 * Görünen modelin tepesi (ayaktan, blok); çubuk bunun biraz üstüne konur. Çarpışma kutusunun boyu (ölçek dahil), modeli
	 * kutusuna uymayan epiklerde kutunun katı. Katsayılar {@code CanCubuguTest}'in ekran görüntüsü ölçümünden (15 Kasım
	 * 2026; kanat çırpan ejderhalarda kanadın en üst noktası): Ejder ×1,30, Kadim ×1,66, Baron ×0,44 (wither modeli vanilla
	 * çizicisindeki 2× büyütme olmadan çiziliyor, 5,6 blokluk kutunun alt yarısında kalıyor). Alamet (Gözcü), Larva ve kıymık
	 * kutuyla aynı ya da altında. Model değişirse test uyarır.
	 */
	public static double tepe(LivingEntity m) {
		// Ölçek (SCALE) istemcide kutuya geç yansıyabilir: türün boyu × ölçek ile de bak
		double kutu = Math.max(m.getBbHeight(), m.getType().getDimensions().height() * m.getScale());
		// Şampiyonun 3B modeli kutusundan uzun / kısa olabilir (yaratık 2,2 blok, minik 1,2): çubuk görünen tepeye
		if (m instanceof net.minecraft.world.entity.player.Player) {
			float boy = com.kuzencraft.sampiyonlar.client.model.Modeller.boy(m);
			if (boy > 0) return boy * m.getScale();
		}
		if (m instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar e) {
			String tur = e.tur();
			if (tur.equals("kadim")) return kutu * 1.75;
			if (e.ucan()) return kutu * 1.35;
			if (tur.equals("baron")) return kutu * 0.46;
		}
		return kutu;
	}

	/** Ekranın sağı (dünya yönü): çubuklar ve ekleri yazılar gibi ekrana hizalı çizilir (kameranın dönüşünden). */
	public static Vec3 ekranSag(Ciz c) {
		org.joml.Vector3f v = c.kameraYon.transform(new org.joml.Vector3f(1, 0, 0));
		return new Vec3(v.x, v.y, v.z);
	}

	/** Ekranın yukarısı (dünya yönü). */
	public static Vec3 ekranUst(Ciz c) {
		org.joml.Vector3f v = c.kameraYon.transform(new org.joml.Vector3f(0, 1, 0));
		return new Vec3(v.x, v.y, v.z);
	}

	/**
	 * Çubuğun ortası: modelin tepesinin {@code pay} blok üstü, ve kameraya bakan kenarının üstünde (kule çubuğundaki gibi).
	 * Ortanın üstünde dursa, büyük birime yakından alçaktan bakınca modelin ön-üst kenarı ekranda çubuğun üstüne çıkıyor,
	 * çubuk gövdenin ortasında görünüyordu (Alamet; kullanıcı, 15 Kasım 2026).
	 */
	public static Vec3 yer(Ciz c, LivingEntity m, Vec3 konum, double pay) {
		double yari = m.getBbWidth() / 2;
		// Gözcü (Alamet) modeli enine göre uzun (burun-kuyruk)
		if (m instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar e && e.gozcu()) yari *= 1.4;
		Vec3 yon = new Vec3(c.kamera.x - konum.x, 0, c.kamera.z - konum.z);
		double uzak = yon.length();
		Vec3 one = uzak < 1.0E-3 || yari < 0.5 ? Vec3.ZERO : yon.scale(Math.min(yari, uzak * 0.5) / uzak);
		return konum.add(one).add(0, tepe(m) + pay, 0);
	}

	/**
	 * @param tepe çubuğun ortası (dünya koordinatı) @param uzun çubuğun boyu (blok) @param kalin dolgunun kalınlığı (blok)
	 * @param oran kalan can (0..1) @param rgb dolgu rengi @param centik kaç parçaya bölünsün (≤1: çentiksiz, en çok 30)
	 */
	public static void ciz(Ciz c, Vec3 tepe, float uzun, float kalin, float oran, int rgb, int centik) {
		ciz(c, tepe, uzun, kalin, oran, rgb, centik, Ek.YOK);
	}

	/**
	 * Can çubuğunun ekleri (Ar-Ge 23 A6), oranlar çubuğun boyuna göre (0..1): {@code iz} canın hemen ardından geriden eriyen
	 * açık şerit, {@code kalkan}/{@code buyu}/{@code fiziksel} kalkan parçaları (beyaz / mor / turuncu), {@code infaz} çizgi
	 * (0 = yok). Can + kalkan en yüksek canı aşarsa çağıran oranları toplama böler (LoL).
	 */
	public record Ek(float iz, float kalkan, float buyu, float fiziksel, float infaz) {
		public static final Ek YOK = new Ek(0, 0, 0, 0, 0);
	}

	public static final int IZ = 0xF2E6CF, KALKAN = 0xF0F0F0, BUYU_KALKANI = 0xB070FF, FIZIKSEL_KALKAN = 0xFF9A30, INFAZ = 0xFFFFFF;

	/**
	 * Çubuk + ekler. Parçalar yine üst üste binmez: iç kısım kesim noktalarına bölünür, her aralığın rengi bir kez seçilir
	 * (çentik ve infaz çizgisi kendi dilimini alır); infaz çizgisi çerçevenin üstüne/altına taşan ayrı dörtgenlerle uzar.
	 */
	public static void ciz(Ciz c, Vec3 tepe, float uzun, float kalin, float oran, int rgb, int centik, Ek ek) {
		// Ekrana hizalı (Ar-Ge 27 tur 2): çubuk yazıyla aynı eksende, yukarıdan/aşağıdan bakınca çapraz dönmez
		Vec3 sag = CanCubugu.ekranSag(c), ust = CanCubugu.ekranUst(c);
		var rt = ustte("beyaz");
		int koyu = renk(ZEMIN, alfa, false), dolu = renk(rgb, alfa, false);
		double yarim = uzun / 2.0, y = kalin / 2.0, kenar = kalin * 0.3;
		oran = Math.max(0, Math.min(1, oran));
		double ince = Math.max(0.012, tepe.distanceTo(c.kamera) * 0.0012) / 2;
		double infazX = ek.infaz() > 0 && ek.infaz() < 1 ? uzun * ek.infaz() : -1;
		double infazYari = ince * 1.6, tas = kalin * 0.45;
		// Çerçeve: üst, alt (köşeler dahil), sol, sağ; infaz çizgisi çerçevenin dışına ayrı dörtgenlerle taşar
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, yarim + kenar, y, y + kenar, koyu);
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, yarim + kenar, -y - kenar, -y, koyu);
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, -yarim, -y, y, koyu);
		c.dortgen(rt, tepe, sag, ust, yarim, yarim + kenar, -y, y, koyu);
		int beyaz = renk(INFAZ, alfa, false);
		if (infazX >= 0) {
			c.dortgen(rt, tepe, sag, ust, infazX - infazYari - yarim, infazX + infazYari - yarim, y + kenar, y + kenar + tas, beyaz);
			c.dortgen(rt, tepe, sag, ust, infazX - infazYari - yarim, infazX + infazYari - yarim, -y - kenar - tas, -y - kenar, beyaz);
		}
		// Temel parçalar: dolu | iz | kalkan | büyü kalkanı | fiziksel kalkan | boş
		double bitis = uzun * oran;
		double[] sinir = new double[5];
		float[] eko = {ek.iz(), ek.kalkan(), ek.buyu(), ek.fiziksel()};
		int[] ekRenk = {renk(IZ, alfa, false), renk(KALKAN, alfa, false), renk(BUYU_KALKANI, alfa, false), renk(FIZIKSEL_KALKAN, alfa, false)};
		double x = bitis;
		sinir[0] = x;
		for (int i = 0; i < 4; i++) {
			x = Math.min(uzun, x + uzun * Math.max(0, eko[i]));
			sinir[i + 1] = x;
		}
		// Kesim noktaları: parça sınırları, çentikler (yalnız dolu kısımda), infaz çizgisi
		java.util.TreeSet<Double> kes = new java.util.TreeSet<>();
		kes.add(0.0);
		kes.add((double) uzun);
		for (double v : sinir) kes.add(v);
		int parca = Math.min(30, centik);
		List<double[]> ozel = new ArrayList<>(); // {x0, x1, renk}
		for (int i = 1; i < parca; i++) {
			double cx = uzun * i / (double) parca;
			if (cx + ince < bitis) ozel.add(new double[] {cx - ince, cx + ince, koyu});
		}
		if (infazX >= 0) ozel.add(new double[] {Math.max(0, infazX - infazYari), Math.min(uzun, infazX + infazYari), beyaz});
		for (double[] o : ozel) {
			kes.add(o[0]);
			kes.add(o[1]);
		}
		double onceki = -1, basla = 0;
		int sonRenk = 0;
		boolean acik = false;
		for (double k : kes) {
			if (onceki >= 0 && k - onceki > 1.0E-6) {
				double orta = (onceki + k) / 2;
				int r = koyu;
				if (orta < sinir[0]) {
					r = dolu;
				} else {
					for (int i = 0; i < 4; i++) {
						if (orta < sinir[i + 1]) {
							r = ekRenk[i];
							break;
						}
					}
				}
				for (int i = ozel.size() - 1; i >= 0; i--) {
					double[] o = ozel.get(i);
					if (orta > o[0] && orta < o[1]) {
						r = (int) o[2];
						break;
					}
				}
				if (!acik || r != sonRenk) {
					if (acik) c.dortgen(rt, tepe, sag, ust, basla - yarim, onceki - yarim, -y, y, sonRenk);
					basla = onceki;
					sonRenk = r;
					acik = true;
				}
			}
			onceki = k;
		}
		if (acik) c.dortgen(rt, tepe, sag, ust, basla - yarim, uzun - yarim, -y, y, sonRenk);
	}

	// --- Birim çubuğu (A6): sunucunun görünüm verisiyle ----------------------------------------------------------------

	/** Geriden eriyen şerit: varlık kimliği → {iz oranı, önceki oran, son düşüş zamanı, son kare zamanı}. */
	private static final java.util.Map<Integer, float[]> IZLER = new java.util.HashMap<>();
	private static final float IZ_GECIKME = 6;
	private static final float ERIME = com.kuzencraft.sampiyonlar.stat.BirimGorunumu.ayar().get("erimeSuresiTick").getAsFloat();

	static void erimeSifirla() {
		IZLER.clear();
	}

	/** Testler için: birimin şu anki iz oranı (yoksa -1). */
	public static float izOrani(int kimlik) {
		float[] z = IZLER.get(kimlik);
		return z == null ? -1 : z[0];
	}

	/**
	 * Eriyen iz (A6): can düşünce eski oran {@link #IZ_GECIKME} tick durur, sonra {@code gorunum.json → erimeSuresiTick}'te
	 * (tam çubuk) yeni orana erir; can artınca iz hemen yeni orana gelir.
	 */
	static float iz(int kimlik, float oran, float simdi) {
		float[] z = IZLER.get(kimlik);
		if (z == null || simdi < z[3]) {
			IZLER.put(kimlik, new float[] {oran, oran, -1000, simdi});
			return oran;
		}
		if (oran < z[1] - 1.0E-4F) {
			if (z[0] < z[1]) z[0] = z[1];
			z[2] = simdi;
		}
		if (oran > z[0]) z[0] = oran;
		float dt = simdi - z[3];
		if (simdi - z[2] > IZ_GECIKME && z[0] > oran) z[0] = Math.max(oran, z[0] - dt / ERIME);
		z[1] = oran;
		z[3] = simdi;
		if (IZLER.size() > 512) IZLER.values().removeIf(v -> simdi - v[3] > 100); // çizilmeyen (uzak, ölen) birimler
		return z[0];
	}

	/**
	 * Birimin can çubuğu: eriyen iz, kalkan türleri, izleyenin infaz eşiği (sunucudan), Ağır Yara simgesi (sağda) ve KK
	 * çubuğu (altta, {@link KkCubugu}). Görünüm verisi yoksa iz ve (istemcideki) emilim kalkanı eklenir.
	 * @param kaynak altında kaynak çubuğu çizildi mi (KK çubuğu onun altına iner) @param kkYaziK KK durum adının yazı ölçeği
	 * (0 = yalnız süre çubuğu, ad yazılmaz: minyon)
	 */
	public static void birimCiz(Ciz c, LivingEntity e, Vec3 tepe, float uzun, float kalin, float oran, int rgb, int centik, boolean kaynak,
			float kkYaziK) {
		var s = Gorunum.satir(e);
		float max = Math.max(1, e.getMaxHealth()), can = oran * max;
		float kalkan = s != null ? s.kalkan() : Math.max(0, e.getAbsorptionAmount());
		float buyu = s != null ? s.buyuKalkani() : 0, fiz = s != null ? s.fizikselKalkan() : 0;
		float toplam = Math.max(max, can + kalkan + buyu + fiz);
		float iz = iz(e.getId(), oran, c.zaman);
		Ek ek = new Ek(Math.max(0, iz - oran) * max / toplam, kalkan / toplam, buyu / toplam, fiz / toplam,
				s == null ? 0 : s.infaz() / 1000F * max / toplam);
		ciz(c, tepe, uzun, kalin, can / toplam, rgb, centik <= 1 ? 0 : Math.round(centik * toplam / max), ek);
		KatmanAnahtari.cubuk(c, tepe, uzun, kalin); // testler: ekrandaki çubuk dikdörtgeni (salt okunur)
		if (s != null && s.var(com.kuzencraft.sampiyonlar.network.GorunumPayload.AGIR_YARA)) agirYara(c, tepe, uzun, kalin);
		if (s != null) KkCubugu.ciz(c, s, tepe, uzun, kalin, kaynak, kkYaziK);
	}

	/** Testler için: çizilen Ağır Yara simgesi sayısı (birikir). */
	public static volatile int agirYaraCizilen;

	/** Ağır Yara (A6): çubuğun sağında koyu kırmızı kalp (LoL'deki kırık kalp simgesinin özgün karşılığı). */
	static void agirYara(Ciz c, Vec3 tepe, float uzun, float kalin) {
		// Ekrana hizalı (Ar-Ge 27 tur 2): çubuk yazıyla aynı eksende, yukarıdan/aşağıdan bakınca çapraz dönmez
		Vec3 sag = CanCubugu.ekranSag(c), ust = CanCubugu.ekranUst(c);
		double boy = kalin * 1.9, x0 = uzun / 2.0 + kalin * 0.55;
		c.dortgen(ustte("kalp"), tepe, sag, ust, x0, x0 + boy, -boy / 2, boy / 2, renk(0xC81E1E, alfa, false));
		agirYaraCizilen++;
	}

	/**
	 * Kaynak çubuğu ({@link KaynakCubugu}: mana / enerji / akış / pasif yük): {@link #ciz} ile çizilmiş can çubuğunun hemen
	 * altında, aynı boyda; can çubuğunun alt çerçevesi ikisinin arasındaki çizgidir. Parçalar üst üste binmez (sol, sağ, alt
	 * çerçeve; dolu; boş). Dolu ve parlayan türde (akış: kalkan hazır) çerçeve beyaz olur.
	 * @param tepe, uzun, kalin can çubuğununkiler @param oran kalan kaynak (0..1) @param rgb dolgu rengi @param parla dolu parıltısı
	 */
	public static void kaynakCiz(Ciz c, Vec3 tepe, float uzun, float kalin, float oran, int rgb, boolean parla) {
		// Ekrana hizalı (Ar-Ge 27 tur 2): çubuk yazıyla aynı eksende, yukarıdan/aşağıdan bakınca çapraz dönmez
		Vec3 sag = CanCubugu.ekranSag(c), ust = CanCubugu.ekranUst(c);
		var rt = ustte("beyaz");
		// Dolu ve parlayan: dolgu türün açık tonu (beyaza yarı yolda), çerçeve beyaz
		int acik = parla ? ((((rgb >> 16 & 0xFF) + 0xFF) / 2) << 16) | ((((rgb >> 8 & 0xFF) + 0xFF) / 2) << 8) | (((rgb & 0xFF) + 0xFF) / 2) : rgb;
		int koyu = renk(ZEMIN, alfa, false), dolu = renk(acik, alfa, false);
		int cerceve = parla ? renk(0xF4F8FF, alfa, false) : koyu;
		double yarim = uzun / 2.0, kenar = kalin * 0.3;
		double y1 = -kalin / 2.0 - kenar, y0 = y1 - kalin * KAYNAK_ORAN;
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, yarim + kenar, y0 - kenar, y0, cerceve);
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, -yarim, y0, y1, cerceve);
		c.dortgen(rt, tepe, sag, ust, yarim, yarim + kenar, y0, y1, cerceve);
		oran = Math.max(0, Math.min(1, oran));
		double bitis = uzun * oran;
		if (bitis > 0) c.dortgen(rt, tepe, sag, ust, -yarim, bitis - yarim, y0, y1, dolu);
		if (bitis < uzun) c.dortgen(rt, tepe, sag, ust, bitis - yarim, yarim, y0, y1, koyu);
	}

	/** Can + kaynak çubuğunun ortadan aşağı uzanımı (blok, dış çerçeve dahil): seviye kutusu ve vurgu şeridi buna göre. */
	public static double altKenar(float kalin, boolean kaynak) {
		double kenar = kalin * 0.3;
		return kalin / 2.0 + kenar + (kaynak ? kalin * KAYNAK_ORAN + kenar : 0);
	}
}
