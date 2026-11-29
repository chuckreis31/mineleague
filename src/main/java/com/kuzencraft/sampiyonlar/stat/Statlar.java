package com.kuzencraft.sampiyonlar.stat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Bir şampiyon oyuncusunun LoL istatistikleri: seviye, TP, yetenek dereceleri, mana ve bonuslar.
 * Maç dışında "kum havuzu": seviye 18, bütün yetenekler en üst derecede. Maçta seviye 1'den başlar.
 */
public final class Statlar {
	public final LolVeri.Sampiyon veri;
	public int seviye = 18;
	public int tp;
	public int puan;
	public final int[] derece = new int[4];
	public double mana;
	/** Bir sonraki otomatik saldırının yapılabileceği oyun tick'i. */
	public long sonrakiSaldiri;

	/** Kalıcı bonuslar (ör. Kara Büyücü'nün Gücü → "ap", Zincir Bekçisi'nin ruhları → "zirh"), adlarıyla. */
	private final Map<String, Map<String, Double>> kalici = new HashMap<>();
	/** Süreli bonuslar. */
	private final List<Gecici> gecici = new ArrayList<>();

	private record Gecici(String stat, double miktar, long bitis, String anahtar) {}

	public Statlar(LolVeri.Sampiyon veri) {
		this.veri = veri;
		kumHavuzu();
	}

	/** Maç dışı: seviye 18, dereceler en üstte. */
	public void kumHavuzu() {
		seviye = 18;
		tp = 0;
		puan = 0;
		for (int i = 0; i < 4; i++) derece[i] = enFazlaDerece(i);
		mana = maxMana();
	}

	/** Maç başı: seviye 1, 1 yetenek puanı, hiçbir yetenek öğrenilmemiş. */
	public void macBasi() {
		seviye = 1;
		tp = 0;
		puan = 1;
		java.util.Arrays.fill(derece, 0);
		mana = maxMana();
	}

	public int enFazlaDerece(int slot) {
		return slot == 3 ? 3 : 5;
	}

	/** Bu seviyede bu yuva bir derece daha artırılabilir mi? (LoL: temel yetenek derece r için seviye 2r-1; ulti 6/11/16) */
	public boolean artirilabilir(int slot) {
		if (puan <= 0 || derece[slot] >= enFazlaDerece(slot)) return false;
		int sonraki = derece[slot] + 1;
		int gerekli = slot == 3 ? new int[] {6, 11, 16}[sonraki - 1] : 2 * sonraki - 1;
		return seviye >= gerekli;
	}

	/** @return seviye atlandıysa kaç seviye */
	public int tpEkle(int miktar) {
		if (seviye >= 18) return 0;
		tp += miktar;
		int atlanan = 0;
		while (seviye < 18 && tp >= LolVeri.sonrakiTp(seviye)) {
			tp -= LolVeri.sonrakiTp(seviye);
			seviye++;
			puan++;
			atlanan++;
		}
		if (seviye >= 18) tp = 0;
		return atlanan;
	}

	// --- Bonuslar -------------------------------------------------------------------------------

	public void kaliciAyarla(String stat, String anahtar, double miktar) {
		kalici.computeIfAbsent(stat, k -> new HashMap<>()).put(anahtar, miktar);
	}

	/** Süreli bonus; aynı anahtar varsa yenilenir. @param tick süre (tick) @param simdi oyun zamanı */
	public void geciciEkle(String stat, String anahtar, double miktar, int tick, long simdi) {
		gecici.removeIf(g -> g.anahtar.equals(anahtar));
		gecici.add(new Gecici(stat, miktar, simdi + tick, anahtar));
	}

	/** Bir kalıcı bonusun tek kaynaktan gelen payı (yoksa 0). */
	public double kalici(String stat, String anahtar) {
		Map<String, Double> k = kalici.get(stat);
		Double v = k == null ? null : k.get(anahtar);
		return v == null ? 0 : v;
	}

	public void geciciKaldir(String anahtar) {
		gecici.removeIf(g -> g.anahtar.equals(anahtar));
	}

	public void geciciTemizle(long simdi) {
		Iterator<Gecici> it = gecici.iterator();
		while (it.hasNext()) {
			if (it.next().bitis <= simdi) it.remove();
		}
	}

	public double bonus(String stat) {
		double t = 0;
		Map<String, Double> k = kalici.get(stat);
		if (k != null) for (double v : k.values()) t += v;
		for (Gecici g : gecici) {
			if (g.stat.equals(stat)) t += g.miktar;
		}
		return t;
	}

	/** Bir istatistiğin bütün kaynaklarını çarpımsal birleştirir: 1 − Π(1 − x). */
	private double carpimsal(String stat) {
		double kalan = 1;
		Map<String, Double> k = kalici.get(stat);
		if (k != null) for (double v : k.values()) kalan *= 1 - Math.max(0, Math.min(1, v));
		for (Gecici g : gecici) {
			if (g.stat.equals(stat)) kalan *= 1 - Math.max(0, Math.min(1, g.miktar));
		}
		return 1 - kalan;
	}

	// --- Hesaplanan istatistikler ------------------------------------------------------------------

	/**
	 * Sebat (LoL "tenacity", 0..1): kitle kontrol süresini bu oranda kısaltır ({@code KitleKontrol.sebatli}).
	 * LoL'deki gibi üç grup: grup içinde çarpımsal, gruplar toplanır, en fazla %100.
	 * <ul>
	 *   <li>{@code "sebat"} (A): eşyalar (Cıva Çizmeleri, Akıl Sınırı...)</li>
	 *   <li>{@code "sebatB"} (B): Arındırma ve benzeri kısa süreli etkiler</li>
	 *   <li>{@code "sebatC"} (C): rün/şampiyon pasifleri</li>
	 * </ul>
	 * Yeni kaynak: {@code geciciEkle("sebatB", anahtar, oran, tick, simdi)} ya da {@code kaliciAyarla("sebat", ...)}.
	 */
	public double sebat() {
		return Math.min(1, carpimsal("sebat") + carpimsal("sebatB") + carpimsal("sebatC"));
	}

	/** Yetenek hızı (LoL "Ability Haste"; istatistik kutusundaki genel değer, ulti/temel yeteneğe özel ekler hariç). */
	public double yetenekHizi() {
		return bonus("yetenekHizi");
	}

	/** Sihirdar büyüsü hızı (Berrak Çizmeler +10): büyü beklemesi × 100 / (100 + hız). */
	public double sihirdarBuyuHizi() {
		return bonus("sihirdarBuyuHizi");
	}

	public double maxCan() {
		return veri.stat("can", seviye) + bonus("can");
	}

	public double bonusCan() {
		return bonus("can");
	}

	public double maxMana() {
		if (veri.kaynak == LolVeri.Kaynak.YOK || veri.kaynak == LolVeri.Kaynak.CAN) return 0;
		// Enerji eşyalardan artmaz (LoL: Gölge Ustası 200 enerji)
		return veri.stat("mana", seviye) + (veri.kaynak == LolVeri.Kaynak.ENERJI ? 0 : bonus("mana"));
	}

	public double canYenileme() {
		return veri.stat("canYenileme", seviye) * (1 + bonus("canYenilemeYuzde")) + bonus("canYenilemeDuz");
	}

	public double manaYenileme() {
		if (veri.kaynak == LolVeri.Kaynak.ENERJI) return veri.stat("manaYenileme", seviye); // enerji: 5 sn'de 50, eşyasız
		return veri.stat("manaYenileme", seviye) * (1 + bonus("manaYenilemeYuzde"));
	}

	public double ad() {
		return veri.stat("saldiriGucu", seviye) + bonusAd();
	}

	public double bonusAd() {
		return bonus("ad") + fazlaKritikAd();
	}

	/** Ham kritik şansı × şampiyonun kritik çarpanı (json "kritikCarpani"; Rüzgar Kılıcı ×2), sınırsız. */
	private double hamKritik() {
		return bonus("kritik") * (veri.var("kritikCarpani") ? veri.sayi("kritikCarpani") : 1);
	}

	/** %100'ü aşan kritik şansı bonus SG'ye döner (json "fazlaKritikAd": %100 fazla başına SG; Rüzgar Kılıcı 50). */
	public double fazlaKritikAd() {
		if (!veri.var("fazlaKritikAd")) return 0;
		return Math.max(0, hamKritik() - 1) * veri.sayi("fazlaKritikAd");
	}

	/** Şampiyonun kritik hasarı çarpanı (json "kritikHasarCarpani"; Rüzgar Kılıcı 0.95). */
	public double kritikHasarCarpani() {
		return veri.var("kritikHasarCarpani") ? veri.sayi("kritikHasarCarpani") : 1;
	}

	/** Yetenek gücü; Büyücü Şapkası gibi eşyalar toplamı yüzdeyle artırır ("apCarpan"). */
	public double ap() {
		return bonus("ap") * (1 + bonus("apCarpan"));
	}

	/** Zırh; zırh azaltma (Kara Satır'ın Oyması) pozitif zırhı yüzdeyle düşürür. */
	public double zirh() {
		double z = veri.stat("zirh", seviye) + bonus("zirh");
		return z > 0 ? z * (1 - Math.min(1, bonus("zirhAzaltma"))) : z;
	}

	public double bonusZirh() {
		return bonus("zirh");
	}

	/** Büyü direnci; büyü direnci azaltma (Ağıt Hortlağı'nın Acı Duvarı, Ak Melek'in Işık Patlaması) pozitif direnci yüzdeyle düşürür. */
	public double buyuDirenci() {
		double b = veri.stat("buyuDirenci", seviye) + bonus("buyuDirenci");
		return b > 0 ? b * (1 - Math.min(1, bonus("buyuDirenciAzaltma"))) : b;
	}

	/** Bonus saldırı hızı (seviye artışı + eşyalar/etkiler), oran olarak (0,5 = %50). */
	public double bonusSaldiriHizi() {
		return seviyeSaldiriHizi() + bonus("saldiriHizi");
	}

	/** Seviye artışından gelen bonus saldırı hızı (oran). */
	public double seviyeSaldiriHizi() {
		int n = seviye - 1;
		return veri.sayi("saldiriHiziArtisi") * n * (0.7025 + 0.0175 * n) / 100.0;
	}

	/** Saldırı/saniye (LoL: taban + oran × bonus%; en fazla 2.5). */
	public double saldiriHizi() {
		// json "sabitSaldiriHizi": eşya/etki saldırı hızı ve sakatlama işlemez, yalnız seviye artışı (Dört Kurşun; bonus
		// saldırı hızını şampiyon başka bir stata çevirir)
		boolean sabit = veri.var("sabitSaldiriHizi");
		double hiz = veri.sayi("saldiriHizi") + veri.sayi("saldiriHiziOrani") * (sabit ? seviyeSaldiriHizi() : bonusSaldiriHizi());
		if (sabit) return hiz;
		// Saldırı hızı sakatlama (Buz Yürek): toplam hız yüzdeyle düşer
		hiz *= 1 - Math.min(0.9, bonus("saldiriHiziAzaltma"));
		// Kılıç Yağmuru (rün) süre boyunca sınırı aşabilir ("saldiriHiziSiniri")
		return Math.max(0.2, Math.min(2.5 + bonus("saldiriHiziSiniri"), hiz));
	}

	/** Temel saldırı gücü (seviyeye göre, eşyasız). */
	public double temelAd() {
		return veri.stat("saldiriGucu", seviye);
	}

	/** Kritik vuruş şansı (0..1). */
	public double kritik() {
		return Math.max(0, Math.min(1, hamKritik()));
	}

	/** Hareket hızı (LoL birimi/sn). */
	public double hareketHizi() {
		return (veri.sayi("hareketHizi") + bonus("hareketDuz")) * (1 + bonus("hareket"));
	}

	/** Otomatik saldırı menzili (blok). */
	public double menzilBlok() {
		return LolVeri.blok(veri.sayi("menzil") + bonus("menzil"));
	}
}
