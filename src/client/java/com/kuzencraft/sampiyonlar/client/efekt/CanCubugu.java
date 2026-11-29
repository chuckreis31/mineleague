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
	public static final int DOST = 0x4E9BFF;
	public static final int RAKIP = 0xFF4E4E;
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
		Vec3 bakis = tepe.subtract(c.kamera);
		Vec3 sag = new Vec3(-bakis.z, 0, bakis.x);
		if (sag.lengthSqr() < 1.0E-6) return;
		sag = sag.normalize();
		// Ekranda dik: kameraya dönük düzlemin "yukarısı"
		Vec3 ust = sag.cross(bakis).normalize();
		if (ust.y < 0) ust = ust.scale(-1);
		var rt = ustte("beyaz");
		int koyu = renk(ZEMIN, 1, false), dolu = renk(rgb, 1, false);
		double yarim = uzun / 2.0, y = kalin / 2.0, kenar = kalin * 0.3;
		// Çerçeve: üst, alt (köşeler dahil), sol, sağ
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, yarim + kenar, y, y + kenar, koyu);
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, yarim + kenar, -y - kenar, -y, koyu);
		c.dortgen(rt, tepe, sag, ust, -yarim - kenar, -yarim, -y, y, koyu);
		c.dortgen(rt, tepe, sag, ust, yarim, yarim + kenar, -y, y, koyu);
		// İç: kesim noktalarıyla yan yana parçalar (dolu / çentik / boş)
		oran = Math.max(0, Math.min(1, oran));
		double bitis = uzun * oran;
		int parca = Math.min(30, centik);
		double ince = Math.max(0.012, bakis.length() * 0.0012) / 2;
		List<double[]> centikler = new ArrayList<>();
		for (int i = 1; i < parca; i++) {
			double x = uzun * i / (double) parca;
			if (x + ince < bitis) centikler.add(new double[] {x - ince, x + ince});
		}
		double x0 = 0;
		for (double[] n : centikler) {
			c.dortgen(rt, tepe, sag, ust, x0 - yarim, n[0] - yarim, -y, y, dolu);
			c.dortgen(rt, tepe, sag, ust, n[0] - yarim, n[1] - yarim, -y, y, koyu);
			x0 = n[1];
		}
		if (bitis > x0) c.dortgen(rt, tepe, sag, ust, x0 - yarim, bitis - yarim, -y, y, dolu);
		if (bitis < uzun) c.dortgen(rt, tepe, sag, ust, Math.max(x0, bitis) - yarim, yarim, -y, y, koyu);
	}

	/**
	 * Kaynak çubuğu ({@link KaynakCubugu}: mana / enerji / akış / pasif yük): {@link #ciz} ile çizilmiş can çubuğunun hemen
	 * altında, aynı boyda; can çubuğunun alt çerçevesi ikisinin arasındaki çizgidir. Parçalar üst üste binmez (sol, sağ, alt
	 * çerçeve; dolu; boş). Dolu ve parlayan türde (akış: kalkan hazır) çerçeve beyaz olur.
	 * @param tepe, uzun, kalin can çubuğununkiler @param oran kalan kaynak (0..1) @param rgb dolgu rengi @param parla dolu parıltısı
	 */
	public static void kaynakCiz(Ciz c, Vec3 tepe, float uzun, float kalin, float oran, int rgb, boolean parla) {
		Vec3 bakis = tepe.subtract(c.kamera);
		Vec3 sag = new Vec3(-bakis.z, 0, bakis.x);
		if (sag.lengthSqr() < 1.0E-6) return;
		sag = sag.normalize();
		Vec3 ust = sag.cross(bakis).normalize();
		if (ust.y < 0) ust = ust.scale(-1);
		var rt = ustte("beyaz");
		// Dolu ve parlayan: dolgu türün açık tonu (beyaza yarı yolda), çerçeve beyaz
		int acik = parla ? ((((rgb >> 16 & 0xFF) + 0xFF) / 2) << 16) | ((((rgb >> 8 & 0xFF) + 0xFF) / 2) << 8) | (((rgb & 0xFF) + 0xFF) / 2) : rgb;
		int koyu = renk(ZEMIN, 1, false), dolu = renk(acik, 1, false);
		int cerceve = parla ? renk(0xF4F8FF, 1, false) : koyu;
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
