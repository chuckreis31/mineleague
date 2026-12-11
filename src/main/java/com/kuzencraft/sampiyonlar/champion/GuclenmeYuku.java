package com.kuzencraft.sampiyonlar.champion;

/**
 * Kendine biriken "güçlenme yükü" (LoL: Pantheon'un Fani Dirayeti gibi "her N yetenek / vuruşta sonraki yetenek güçlenir"):
 * vuruş ve yetenekler {@link #ekle} ile yük koyar, yük {@code azami}'ye varınca {@link #dolu}; güçlenen yetenek
 * {@link #harca} ile yükleri boşaltır. Süresizdir (yük kaybı yok); {@link #doldur} maç başı / diriliş / geri çağırma gibi
 * "hemen hazır" anlar için. Oyuncu başı şampiyon verisinde ({@code Champion.yeniVeri}) bir alan olarak tutulur; statik durum
 * yoktur (sıfırlama defteri gerekmez).
 * <p>Hedefe biriken yükler (Ezici Darbeler gibi) bu sınıfın işi değildir: onlar hedef başına sayılır.
 */
public final class GuclenmeYuku {
	private final int azami;
	private int yuk;

	/** @param azami dolu sayılan yük; {@code basta} yüklerle başlar (LoL'de çoğu "oyun başında hazır"). */
	public GuclenmeYuku(int azami, int basta) {
		this.azami = Math.max(1, azami);
		this.yuk = Math.max(0, Math.min(this.azami, basta));
	}

	public int yuk() {
		return yuk;
	}

	public int azami() {
		return azami;
	}

	public boolean dolu() {
		return yuk >= azami;
	}

	/** {@code n} yük ekler (azamiyi aşmaz). @return bu eklemeyle doldu mu (önceden dolu değildi, şimdi dolu) */
	public boolean ekle(int n) {
		boolean once = dolu();
		yuk = Math.min(azami, yuk + Math.max(0, n));
		return !once && dolu();
	}

	/** Doluysa boşaltır. @return dolu muydu (yetenek güçlenir) */
	public boolean harca() {
		if (!dolu()) return false;
		yuk = 0;
		return true;
	}

	public void doldur() {
		yuk = azami;
	}

	public void sifirla() {
		yuk = 0;
	}
}
