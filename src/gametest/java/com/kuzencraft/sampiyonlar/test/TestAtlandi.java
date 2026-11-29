package com.kuzencraft.sampiyonlar.test;

/**
 * Test koşamadı: {@link TumTestler} bunu "ATLANDI" yazar. {@code hata} ise (ör. harita paketi yok) koşu yine kırmızı biter;
 * {@code -PharitasizIzin} verilmişse harita eksikliği hata sayılmaz.
 */
public class TestAtlandi extends RuntimeException {
	final boolean hata;

	public TestAtlandi(String neden, boolean hata) {
		super(neden, null, false, false);
		this.hata = hata;
	}

	/** Yalnız bir modda anlamlı test (ör. -Pharita, -PvadiUret): o mod kapalıyken atlanır, hata değildir. */
	public static TestAtlandi mod(String neden) {
		return new TestAtlandi(neden, false);
	}
}
