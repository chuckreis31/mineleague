package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.mac.Mac.Istatistik;
import com.kuzencraft.sampiyonlar.stat.LolVeri;

/**
 * Şampiyon altın ödülü (LoL "Champion gold bounties", V26.03; json {@code ekonomi.odul}). Öldürme/asist serileri V14.21'de
 * kalktı; ödül artık kazanılan altına göre birikir:
 * <ul>
 *   <li>Öldürme ve asist altınının 1/3'ü, minyon/canavar altınının (GV) 1/20'si (birikim eksideyse 1/7'si) birikime eklenir.
 *       Eşya/yetenek altını ve artıdayken kazanılan kapatma altını sayılmaz.</li>
 *   <li>Birikim artıya geçince ilk 100'ü tampondur; üstü "kapatma altını": şampiyonu öldüren tabana ek olarak alır
 *       (tek öldürmede en fazla taban + 700, fazlası sonraki ölüme kalır). Ölünce kapatma altını silinir.</li>
 *   <li>Kapatma altını yoksa ölüm birikimi düşürür: dağıtılan altının (öldüren + asist) 1/3.5'i. Ödül en az 50.</li>
 *   <li>Birikim şampiyonlarla savaşırken bekletilir; düşman şampiyonla 5 sn savaşmayınca işlenir.</li>
 *   <li>Bastırma: 6:00'dan sonra kurbanın takımı açıkça önde değilse kapatma altını %100/90/60/30 azalır (takım
 *       üstünlüğü = takımların eşya + altın değeri farkı / ortalama takım değeri; eşikler TAHMİN, json {@code bastirma}).</li>
 *   <li>Erken oyunda asist altını oyun süresine göre %50 → %100 (doğrusal, bitiş dakikası TAHMİN; json {@code asistAzaltma}).</li>
 * </ul>
 */
public final class Odul {
	private Odul() {}

	private static JsonObject v() {
		return LolVeri.ekonomi().getAsJsonObject("odul");
	}

	private static double d(String k) {
		return v().get(k).getAsDouble();
	}

	public static void macBasi(Istatistik s) {
		s.odulBirikim = 0;
		s.odulBekleyen = 0;
		s.sonSampiyonSavasi = Integer.MIN_VALUE / 2;
	}

	/** Kapatma altını (taban üstü, 700 sınırı uygulanmamış). */
	public static double kapatma(Istatistik s) {
		return Math.max(0, s.odulBirikim - d("tampon"));
	}

	/** Bu şampiyon şimdi ölürse öldürenin alacağı altın (ilk kan hariç). */
	public static int oldurmeOdulu(Istatistik s, int kurbanSeviye) {
		int taban = Dukkan.oldurmeAltini(kurbanSeviye);
		if (s.odulBirikim > 0) return (int) Math.round(taban + Math.min(kapatma(s), d("enFazlaEk")));
		return (int) Math.round(Math.max(d("enAz"), taban + s.odulBirikim));
	}

	/** Skor tablosunda görünen kapatma altını (50'ye yuvarlanır; 0 = ödül yok). */
	public static int tabloOdulu(Istatistik s) {
		double k = kapatma(s);
		return k <= 0 ? 0 : (int) (Math.round(k / 50.0) * 50);
	}

	/** Öldürme/asist altını kazanıldı ({@code kapatmaPayi}: bunun kapatma altınından gelen kısmı). */
	public static void oldurmeKazanci(Istatistik s, double altin, double kapatmaPayi) {
		double sayilan = s.odulBirikim > 0 ? altin - kapatmaPayi : altin;
		if (sayilan > 0) s.odulBekleyen += sayilan / d("oldurmeOrani");
	}

	/** Minyon/canavar altını (GV) kazanıldı (ARAM: {@code gvSayilir} false, birikime girmez). */
	public static void gvKazanci(Istatistik s, double altin) {
		if (altin <= 0 || v().has("gvSayilir") && !v().get("gvSayilir").getAsBoolean()) return;
		s.odulBekleyen += altin / (s.odulBirikim < 0 ? d("gvOraniEksi") : d("gvOrani"));
	}

	/** Şampiyon öldü: ödeme yapıldıktan sonra birikimi düşürür. {@code dagitilan}: öldürene + asistçilere giden altın. */
	public static void olum(Istatistik s, int kurbanSeviye, double dagitilan) {
		double k = kapatma(s);
		// ARAM (olumdeSilinir false): kapatma altını silinmez, dağıtılan altınla düşer (wiki ARAM: "−1 bounty gold : 4 gold distributed")
		if (k > 0 && !(v().has("olumdeSilinir") && !v().get("olumdeSilinir").getAsBoolean())) {
			// Kapatma altını silinir; 700'ü aşan kısım ("uzatılmış ödül") sonraki ölüme kalır
			double fazla = k - d("enFazlaEk");
			s.odulBirikim = fazla > 0 ? d("tampon") + fazla : 0;
			return;
		}
		s.odulBirikim -= dagitilan / d("olumOrani");
		double alt = d("enAz") - Dukkan.oldurmeAltini(kurbanSeviye);
		if (s.odulBirikim < alt) s.odulBirikim = alt;
	}

	/**
	 * Kapatma altını bastırma oranı (0 = tam ödenir, 1 = hiç ödenmez). Wiki (Champion gold bounties): 6:00'dan sonra bir takım
	 * açıkça kazanmıyorsa kapatma altını dengeye yakınken %30/60/90/100 azalır; üstünlük kazanan takımın kapatma altını geri
	 * gelir. Üstünlük ölçüsü ve eşikler wiki'de yok (TAHMİN): kurbanın takımının değer farkı / iki takımın ortalama değeri.
	 * @param kurbanTakimDegeri kurbanın takımının toplam değeri (altın + eşyalar) @param rakipDegeri öldürenin takımınınki
	 */
	public static double bastirma(int oyunTick, double kurbanTakimDegeri, double rakipDegeri) {
		JsonObject b = v().getAsJsonObject("bastirma");
		if (oyunTick < b.get("baslangic").getAsDouble() * 20) return 0;
		double ort = (kurbanTakimDegeri + rakipDegeri) / 2;
		double ustunluk = ort <= 0 ? 0 : (kurbanTakimDegeri - rakipDegeri) / ort;
		var esikler = b.getAsJsonArray("esikler");
		var oranlar = b.getAsJsonArray("oranlar");
		for (int i = 0; i < esikler.size(); i++) {
			if (ustunluk < esikler.get(i).getAsDouble()) return oranlar.get(i).getAsDouble();
		}
		return 0;
	}

	/** Erken oyun asist altını çarpanı: oyun süresine göre {@code baslangicOrani} → 1 (wiki: %50-100; eşikler TAHMİN). */
	public static double asistCarpani(int oyunTick) {
		JsonObject a = v().getAsJsonObject("asistAzaltma");
		double bitis = a.get("bitisDk").getAsDouble() * 60 * 20;
		double t = Math.min(1, Math.max(0, oyunTick / bitis));
		double bas = a.get("baslangicOrani").getAsDouble();
		return bas + (1 - bas) * t;
	}

	/** Düşman şampiyonla savaş (vurdu ya da vuruldu): birikim bekletilir. */
	public static void savas(Istatistik s, int tick) {
		s.sonSampiyonSavasi = tick;
	}

	/** Savaştan {@code savasDisi} sn sonra bekleyen birikimi işle (ARAM: {@code birikimTavani}nda durur, "up to 600 more than base"). */
	public static void tick(Istatistik s, int tick) {
		if (s.odulBekleyen == 0 || tick - s.sonSampiyonSavasi < d("savasDisi") * 20) return;
		s.odulBirikim += s.odulBekleyen;
		s.odulBekleyen = 0;
		if (v().has("birikimTavani")) s.odulBirikim = Math.min(s.odulBirikim, d("tampon") + d("birikimTavani"));
	}

	// --- ARAM ödül kuralları (aram.json → katman.ekonomi.odul; klasikte anahtarlar yok, çarpanlar 1) ---------------------------

	/**
	 * Öldürme ve asist ödülünün çarpanı: erken oyunda süreye göre ({@code zamanCarpani} [[sn, oran], ...]; wiki ARAM "All bounties
	 * are reduced to 50% – 100% (based on Game Time)") × ilk kanda {@code ilkKanCarpani} ("First Blood generates 50% more gold
	 * toward the kill and assist bounties"). Klasikte 1 (ilk kan orada {@code ekonomi.ilkKan} sabit eki).
	 */
	public static double aramCarpani(int oyunTick, boolean ilkKan) {
		double c = v().has("zamanCarpani") ? LolVeri.zamanTablosu(v().getAsJsonArray("zamanCarpani"), oyunTick / 20.0) : 1;
		if (ilkKan && v().has("ilkKanCarpani")) c *= d("ilkKanCarpani");
		return c;
	}

	/**
	 * Asistçilere bölünecek havuz. Klasik: ödülün {@code asistOrani}'ı, tabanın o kadarıyla sınırlı, erken oyunda
	 * {@link #asistCarpani}. ARAM ({@code asistHavuzu}): her zaman sabit havuz × {@link #aramCarpani} ("Assists always generate
	 * an additional 90, split among all assisting allies").
	 */
	public static double asistHavuzu(int odul, int taban, double asistOrani, int oyunTick, boolean ilkKan) {
		if (v().has("asistHavuzu")) return d("asistHavuzu") * aramCarpani(oyunTick, ilkKan);
		return Math.min(odul * asistOrani, taban * asistOrani) * asistCarpani(oyunTick);
	}
}
