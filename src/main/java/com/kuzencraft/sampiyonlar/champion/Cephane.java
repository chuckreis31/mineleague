package com.kuzencraft.sampiyonlar.champion;

/**
 * Normal vuruşun şarjörü (LoL "ammo": Dört Kurşun'un 4 kurşunu, Saçma Haydut'un 2 fişeği; Parti 17). Şampiyon kendi oyuncu
 * verisinde bir {@code Cephane} tutar ve {@link Champion#cephane} ile bildirir; {@link com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri}
 * mermi yokken ya da dolum sürerken vuruşu başlatmaz, her vuruşta bir mermi harcar ({@link #harca}). Durum zamana göre
 * tembel güncellenir (tick gerekmez):
 * <ul>
 *   <li>şarjör boşalınca {@code bosDolum} tick sonra tam dolar;</li>
 *   <li>kısmen boşken {@code bekleme} tick vuruş yapılmazsa dolum başlar, {@code kismiDolum} tick sürer (0: bekleme bitince
 *       hemen dolar); dolum sırasında vuruş (mermi varken) dolumu keser;</li>
 *   <li>{@link #ekle} yetenekle mermi verir (Saçma Haydut'un atılması bir fişek doldurur).</li>
 * </ul>
 * Süreler her sorguda şampiyondan güncellenebilir ({@link #sureler}; saldırı hızına bağlı dolum). Maçtan bağımsızdır:
 * şampiyon seçilince yeni veriyle dolu başlar.
 */
public final class Cephane {
	private int kapasite;
	private int kalan;
	private int bosDolum;
	private int bekleme;
	private int kismiDolum;
	/** Dolumun biteceği tick (-1: dolum yok). */
	private long dolumBitis = -1;
	/** Süren dolumun toplam süresi (tick; HUD'daki dolan çubuk). */
	private int dolumSuresi;
	/** Son vuruş tick'i (kısmi dolum beklemesi buradan sayılır). */
	private long sonAtis = Long.MIN_VALUE / 2;
	/** Bu şarjörden atılan son merminin sırası (1 = ilk; {@link #harca} sonrası okunur). */
	private int sonSira;

	/**
	 * @param kapasite   şarjör (mermi sayısı)
	 * @param bosDolum   boş şarjörün dolma süresi (tick)
	 * @param bekleme    kısmen boşken dolumun başlaması için vuruşsuz geçmesi gereken süre (tick; ≤ 0: kısmi dolum yok)
	 * @param kismiDolum kısmi dolumun süresi (tick)
	 */
	public Cephane(int kapasite, int bosDolum, int bekleme, int kismiDolum) {
		this.kapasite = Math.max(1, kapasite);
		this.kalan = this.kapasite;
		sureler(bosDolum, bekleme, kismiDolum);
	}

	/** Süreleri günceller (başlamış dolumun bitişi değişmez). */
	public Cephane sureler(int bosDolum, int bekleme, int kismiDolum) {
		this.bosDolum = Math.max(1, bosDolum);
		this.bekleme = bekleme;
		this.kismiDolum = Math.max(0, kismiDolum);
		return this;
	}

	private void guncelle(long simdi) {
		if (dolumBitis >= 0 && simdi >= dolumBitis) {
			kalan = kapasite;
			dolumBitis = -1;
		}
		if (dolumBitis < 0 && kalan <= 0) {
			dolumBitis = sonAtis + bosDolum <= simdi ? simdi : sonAtis + bosDolum;
			dolumSuresi = bosDolum;
		}
		if (dolumBitis < 0 && kalan < kapasite && bekleme > 0 && simdi - sonAtis >= bekleme) {
			dolumBitis = sonAtis + bekleme + kismiDolum;
			dolumSuresi = kismiDolum;
			if (simdi >= dolumBitis) {
				kalan = kapasite;
				dolumBitis = -1;
			}
		}
	}

	/** Şu an vuruş yapılabilir mi (mermi var)? */
	public boolean atabilir(long simdi) {
		guncelle(simdi);
		return kalan > 0;
	}

	/**
	 * Bir mermi harcar (vuruş başladı). Süren kısmi dolum kesilir. @return bu merminin şarjördeki sırası (1..kapasite);
	 * mermi yoksa 0
	 */
	public int harca(long simdi) {
		guncelle(simdi);
		if (kalan <= 0) return 0;
		sonSira = kapasite - kalan + 1;
		kalan--;
		sonAtis = simdi;
		dolumBitis = -1;
		if (kalan <= 0) {
			dolumBitis = simdi + bosDolum;
			dolumSuresi = bosDolum;
		}
		return sonSira;
	}

	/** Yetenekle {@code n} mermi doldurur (en çok kapasite; dolum sürüyorsa ve şarjör dolarsa dolum biter). */
	public void ekle(int n, long simdi) {
		guncelle(simdi);
		kalan = Math.min(kapasite, kalan + n);
		if (kalan > 0) dolumBitis = -1; // mermi geldi: süren dolum biter, vuruş açılır (kısmi dolum beklemesi yeniden sayar)
		sonAtis = simdi;
	}

	private long kalanTickIc(long simdi) {
		return dolumBitis < 0 ? 0 : Math.max(0, dolumBitis - simdi);
	}

	/** Şarjörü anında doldurur. */
	public void doldur() {
		kalan = kapasite;
		dolumBitis = -1;
	}

	public int kalan(long simdi) {
		guncelle(simdi);
		return kalan;
	}

	public int kapasite() {
		return kapasite;
	}

	/** Bir sonraki mermi kaçıncı olur (1..kapasite; şarjör boşken 1). */
	public int siradaki(long simdi) {
		guncelle(simdi);
		return kalan <= 0 ? 1 : kapasite - kalan + 1;
	}

	/** Son {@link #harca}'nın sırası. */
	public int sonSira() {
		return sonSira;
	}

	/** Dolum sürüyor mu? */
	public boolean doluyor(long simdi) {
		guncelle(simdi);
		return dolumBitis >= 0 && dolumBitis > simdi;
	}

	/** Süren dolumun toplam süresi (tick; dolum yoksa 0; HUD'daki dolan çubuk). */
	public int dolumToplam(long simdi) {
		return doluyor(simdi) ? Math.max(1, dolumSuresi) : 0;
	}

	/** Dolumun bitmesine kalan tick (dolum yoksa 0; HUD). */
	public int dolumKalan(long simdi) {
		guncelle(simdi);
		return (int) kalanTickIc(simdi);
	}
}
