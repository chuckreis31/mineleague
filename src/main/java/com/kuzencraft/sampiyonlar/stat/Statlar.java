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
	public int seviye;
	/** Seviye sınırı: olağan {@link LolVeri#seviyeTavani()} (18), Üst rol görevi tamamlanınca 20. */
	public int azamiSeviye;
	public int tp;
	public int puan;
	public final int[] derece = new int[4];
	public double mana;
	/** Bir sonraki otomatik saldırının yapılabileceği oyun tick'i. */
	public long sonrakiSaldiri;
	/**
	 * Formun otomatik saldırı menzili (LoL birimi; Parti 21 {@code champion/Donusum}: Çekiç Mucit'in çekici 125, topu 500);
	 * NaN = json {@code "menzil"}. Yakın / uzak dövüşçü kuralları ({@link #yakin}) da buna bakar.
	 */
	public double formMenzili = Double.NaN;

	/** Kalıcı bonuslar (ör. Kara Büyücü'nün Gücü → "ap", Zincir Bekçisi'nin ruhları → "zirh"), adlarıyla. */
	private final Map<String, Map<String, Double>> kalici = new HashMap<>();
	/** Süreli bonuslar. */
	private final List<Gecici> gecici = new ArrayList<>();
	/**
	 * Çatalsa ({@link #catalla}) asıl statlar; değilse null. Çatalda yetenek puanı ve ulti derecesi sahibine işler; temel
	 * yetenek dereceleri değiştirilemez (ödünç kitin dereceleri kaynağından gelir).
	 */
	public Statlar catalSahibi;
	/** Yetenekler mana / enerji harcamaz (ödünç kit; {@code StatMotoru.manaBedeli}). */
	public boolean bedelsiz;

	/** {@code misafir}: çatalda ödünç kitin kendi kodunun yazdığı bonus ({@link #misafirEtiketi}); çataldan dönüşte alınmaz. */
	private record Gecici(String stat, double miktar, long bitis, String anahtar, boolean misafir) {}

	/**
	 * Yalnız çatalda ({@code champion/KitOdunc} kurar): süreli bonusu şu an ödünç şampiyonun kodu mu yazıyor? Öyleyse bonus
	 * işaretlenir ve ödünç bitince hemen düşer (LoL: ele geçirilen şampiyonun yeteneklerinden gelen etkiler anında kalkar);
	 * sahibin kendi kiti, eşyalar ve rünlerden gelenler kalır. Null: işaretleme yok.
	 */
	public java.util.function.BooleanSupplier misafirEtiketi;

	/** Okuma (Ar-Ge 23 A1, {@code stat/EtkiListesi}): süreli bonusun görünümü; {@code kalan} tick. */
	public record GeciciGorunum(String stat, String anahtar, double miktar, long kalan) {}

	/** Okuma: şu an süren süreli bonuslar ({@code simdi} = oyun zamanı, {@link #geciciEkle} ile aynı saat). */
	public List<GeciciGorunum> geciciler(long simdi) {
		List<GeciciGorunum> l = new ArrayList<>(gecici.size());
		for (Gecici g : gecici) if (g.bitis > simdi) l.add(new GeciciGorunum(g.stat, g.anahtar, g.miktar, g.bitis - simdi));
		return l;
	}

	public Statlar(LolVeri.Sampiyon veri) {
		this.veri = veri;
		kumHavuzu();
	}

	/**
	 * Çatal (ödünç kit, {@code champion/KitOdunc}): başka bir şampiyonun taban istatistikleriyle ({@code yeniVeri}) bu statların
	 * kopyası. Seviye, TP, puan, saldırı sırası ve bütün bonuslar (eşya, rün, güçlendirme; kalıcı + süreli) kopyalanır; yetenek
	 * dereceleri ve kaynak çağırana kalır. Çatal ayrı nesnedir: ona yazılan hiçbir bonus bu nesneye dokunmaz; süre bitince
	 * {@link #catalDon} ile yalnız seçilmiş alanlar geri alınır. Yetenek puanı çatalda tutulmaz: {@link #puanVer} ve ulti
	 * derecesi ({@code StatMotoru.dereceArtir}) {@link #catalSahibi} üzerinden bu nesneye işler.
	 */
	public Statlar catalla(LolVeri.Sampiyon yeniVeri) {
		Statlar c = new Statlar(yeniVeri);
		c.catalSahibi = this;
		c.seviye = seviye;
		c.azamiSeviye = azamiSeviye;
		c.tp = tp;
		c.puan = puan;
		c.sonrakiSaldiri = sonrakiSaldiri;
		for (Map.Entry<String, Map<String, Double>> e : kalici.entrySet()) c.kalici.put(e.getKey(), new HashMap<>(e.getValue()));
		c.gecici.addAll(gecici);
		return c;
	}

	/** Çatalın seviye / TP'sini sahibine yazar, sahibin puanını çatala (HUD) alır; her tick çağrılabilir. Çatal değilse etkisiz. */
	public void catalEsitle() {
		Statlar a = catalSahibi;
		if (a == null) return;
		a.seviye = seviye;
		a.azamiSeviye = azamiSeviye;
		a.tp = tp;
		puan = a.puan;
	}

	/**
	 * Çataldan dönüş: seviye / TP / azami seviye / saldırı sırası çataldaki son hâliyle, <b>bu nesnede zaten olan</b> kalıcı
	 * bonus kaynakları (rün yükleri, eşya yığınları...) çataldaki güncel değerle, ödünç kitin kendi yazdıkları dışındaki süreli
	 * bonuslar ({@link #misafirEtiketi}; kendiliğinden biter) geri alınır. Çatalda doğan yeni kalıcı kaynaklar (ödünç kitin kendi bonusları) <b>alınmaz</b>: ödünç kit bu
	 * statlarda kalıcı iz bırakamaz. Periyodik yazan motor kaynakları (ejder, baron, eşya) sonraki yazışta kendiliğinden gelir.
	 */
	public void catalDon(Statlar c) {
		seviye = Math.max(seviye, c.seviye);
		azamiSeviye = Math.max(azamiSeviye, c.azamiSeviye);
		tp = c.tp;
		sonrakiSaldiri = c.sonrakiSaldiri;
		for (Map.Entry<String, Map<String, Double>> e : kalici.entrySet()) {
			Map<String, Double> cm = c.kalici.get(e.getKey());
			if (cm == null) continue;
			for (Map.Entry<String, Double> k : e.getValue().entrySet()) {
				Double v = cm.get(k.getKey());
				if (v != null) k.setValue(v);
			}
		}
		gecici.clear();
		for (Gecici g : c.gecici) if (!g.misafir) gecici.add(g);
		c.catalSahibi = null;
		c.misafirEtiketi = null;
	}

	/** Maç dışı: seviye 18, dereceler en üstte. */
	public void kumHavuzu() {
		seviye = LolVeri.seviyeTavani();
		azamiSeviye = LolVeri.seviyeTavani();
		tp = 0;
		puan = 0;
		for (int i = 0; i < 4; i++) derece[i] = enFazlaDerece(i);
		mana = maxMana();
	}

	/**
	 * Ultisi puan almayan şampiyon (json {@code "ultiPuansiz": true}; Çekiç Mucit: dönüşüm seviyeyle güçlenir, temel yetenekler
	 * 6 derece): ulti derecesi seviyeden ({@code ultiSeviyeleri}). Her tick çağrılır ({@code StatMotoru.tick}); değilse dokunmaz.
	 */
	public void puansizUltiyiAyarla() {
		if (!veri.var("ultiPuansiz") || seviye <= 0) return;
		int d = 0;
		for (int esik : ultiSeviyeleri(veri)) if (seviye >= esik) d++;
		derece[3] = d;
	}

	/** Temel yeteneklerin derece sayısı: json {@code "temelDereceSayisi"} (Çekiç Mucit 6), yoksa 5. İstemci HUD'u da okur. */
	public static int temelDereceSayisi(LolVeri.Sampiyon veri) {
		return veri != null && veri.var("temelDereceSayisi") ? (int) veri.sayi("temelDereceSayisi") : 5;
	}

	/** Ulti puanla mı artar ({@code "ultiPuansiz"} değilse)? */
	public static boolean ultiPuanli(LolVeri.Sampiyon veri) {
		return veri == null || !veri.var("ultiPuansiz");
	}

	/** Maç başı: seviye 1, 1 yetenek puanı, hiçbir yetenek öğrenilmemiş. */
	public void macBasi() {
		seviye = 1;
		azamiSeviye = LolVeri.seviyeTavani();
		tp = 0;
		puan = 1;
		java.util.Arrays.fill(derece, 0);
		// Ultisi 1. seviyede başlayan şampiyon (Mantra Bilgesi) ilk dereceyi puansız alır (LoL)
		if (ultiSeviyeleri(veri)[0] <= 1) derece[3] = 1;
		puansizUltiyiAyarla();
		mana = maxMana();
	}

	private static final int[] ULTI_SEVIYELERI = {6, 11, 16};

	/**
	 * Ultinin derece seviyeleri: json {@code "ultiSeviyeleri"} (ör. [1, 6, 11, 16]: 1. seviyede bedava ilk derece, 4 derece;
	 * Parti 18), yoksa LoL'ün olağan 6/11/16'sı. İstemci HUD'u da bunu okur.
	 */
	public static int[] ultiSeviyeleri(LolVeri.Sampiyon veri) {
		if (veri == null || !veri.var("ultiSeviyeleri")) return ULTI_SEVIYELERI;
		var a = veri.dizi("ultiSeviyeleri");
		int[] s = new int[a.size()];
		for (int i = 0; i < s.length; i++) s[i] = a.get(i).getAsInt();
		return s.length == 0 ? ULTI_SEVIYELERI : s;
	}

	public int enFazlaDerece(int slot) {
		return slot == 3 ? ultiSeviyeleri(veri).length : temelDereceSayisi(veri);
	}

	/** Bu seviyede bu yuva bir derece daha artırılabilir mi? (LoL: temel yetenek derece r için seviye 2r-1; ulti 6/11/16) */
	public boolean artirilabilir(int slot) {
		if (puan <= 0 || derece[slot] >= enFazlaDerece(slot)) return false;
		if (slot == 3 && !ultiPuanli(veri)) return false;
		int sonraki = derece[slot] + 1;
		int gerekli = slot == 3 ? ultiSeviyeleri(veri)[sonraki - 1] : 2 * sonraki - 1;
		return seviye >= gerekli;
	}

	/** Puanla artırılabilecek kalan derece sayısı (puansız ulti sayılmaz). */
	public int kalanDerece() {
		int t = 0;
		for (int i = 0; i < 4; i++) {
			if (i == 3 && !ultiPuanli(veri)) continue;
			t += Math.max(0, enFazlaDerece(i) - derece[i]);
		}
		return t;
	}

	/**
	 * Harcanabilecek derece kaldıysa bir yetenek puanı verir. LoL'de seviye atlamaktan en çok 18 puan gelir (wiki Champion
	 * ability: "a maximum of 18 possible from leveling up"): Üst rol görevinin 19–20. seviyeleri yalnız stat büyütür, puan
	 * vermez; erken puan veren etkiler (iksir, Zamansız) de toplamı aşamaz. Harcanamayan puan birikmez (HUD'da kalıcı "+").
	 * @return puan verildiyse true
	 */
	public boolean puanVer() {
		if (catalSahibi != null) { // çatal (ödünç kit): puan sahibinin; onun dereceleriyle ölçülür
			boolean verildi = catalSahibi.puanVer();
			puan = catalSahibi.puan;
			return verildi;
		}
		if (puan >= kalanDerece()) return false;
		puan++;
		return true;
	}

	/** @return seviye atlandıysa kaç seviye */
	public int tpEkle(int miktar) {
		if (seviye >= azamiSeviye) return 0;
		tp += miktar;
		int atlanan = 0;
		while (seviye < azamiSeviye && tp >= LolVeri.sonrakiTp(seviye, azamiSeviye)) {
			tp -= LolVeri.sonrakiTp(seviye, azamiSeviye);
			seviye++;
			puanVer();
			atlanan++;
		}
		if (seviye >= azamiSeviye) tp = 0;
		return atlanan;
	}

	// --- Bonuslar -------------------------------------------------------------------------------

	public void kaliciAyarla(String stat, String anahtar, double miktar) {
		kalici.computeIfAbsent(stat, k -> new HashMap<>()).put(anahtar, miktar);
	}

	/** Süreli bonus; aynı anahtar varsa yenilenir. @param tick süre (tick) @param simdi oyun zamanı */
	public void geciciEkle(String stat, String anahtar, double miktar, int tick, long simdi) {
		gecici.removeIf(g -> g.anahtar.equals(anahtar));
		gecici.add(new Gecici(stat, miktar, simdi + tick, anahtar, misafirEtiketi != null && misafirEtiketi.getAsBoolean()));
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
		// Enerji eşyalardan artmaz (LoL: Zed 200 enerji); yetenekle geçici artabilir ("maksEnerji": Akali'nin Alacakaranlık Örtüsü)
		return veri.stat("mana", seviye) + (veri.kaynak == LolVeri.Kaynak.ENERJI ? bonus("maksEnerji") : bonus("mana"));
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
		return (bonus("ad") + fazlaKritikAd()) * (1 + bonus("bonusAdCarpan"));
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
		return LolVeri.blok(menzil() + bonus("menzil"));
	}

	/** Temel otomatik saldırı menzili (LoL birimi, bonussuz): formun menzili ya da json. */
	public double menzil() {
		return Double.isNaN(formMenzili) ? veri.sayi("menzil") : formMenzili;
	}

	/** Yakın dövüşçü mü (menzil ≤ 250; dönüşümlüde şu anki forma göre)? Eşya/rün "yakın / uzak" kuralları bunu sorar. */
	public boolean yakin() {
		return menzil() <= 250;
	}
}
