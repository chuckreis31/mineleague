package com.kuzencraft.sampiyonlar.champion;

/**
 * Bir yeteneğin nasıl nişan alındığı (istemcideki menzil göstergesi için).
 * @param menzil   blok
 * @param genislik çizgi genişliği ya da alan yarıçapı (blok)
 * @param haritaMenzil harita boyu çizginin gerçek menzili: nişan alırken minimapte yolu çizilir (0 = çizilmez)
 */
public record Nisan(Tur tur, double menzil, double genislik, boolean duvarAsar, double haritaMenzil) {
	/** @param duvarAsar atılma duvarın ardına geçebilir ({@link DuvarAsimi}; istemcide basılı tutunca duvar önizlemesi) */
	public Nisan(Tur tur, double menzil, double genislik) {
		this(tur, menzil, genislik, false, 0);
	}

	/** Bu nişanın duvar aşan hâli (YON atılmaları/ışınlanmaları: {@link Hareket#atilDuvarAsar}). */
	public Nisan duvarAsan() {
		return new Nisan(tur, menzil, genislik, true, haritaMenzil);
	}

	/** Harita boyu çizgi (Mega Roket): {@code menzil} yerdeki göstergenin boyu, {@code gercek} merminin gittiği yol. */
	public Nisan haritada(double gercek) {
		return new Nisan(tur, menzil, genislik, duvarAsar, gercek);
	}

	public enum Tur {
		/** Göstergesiz, basınca hemen atılır (kendine güçlendirme, pasif). */
		YOK,
		/** Baktığın yöne düz çizgi (mermi, ışın). */
		CIZGI,
		/** Baktığın yerde zemin alanı (genislik = yarıçap). */
		ALAN,
		/** Nişangahtaki düşman (menzil çemberi + hedef işareti). */
		HEDEF,
		/** Nişangahtaki takım arkadaşı (menzil çemberi + yeşil hedef işareti). */
		DOST,
		/** WASD yönüne atılma / ışınlanma (menzil = mesafe). */
		YON,
		/** Kendi etrafında daire (genislik = yarıçap). */
		CEVRE,
		/** Önünde, bakışa dik duvar (menzil = uzaklık, genislik = duvar boyu). */
		DUVAR
	}

	public static final Nisan YOK = new Nisan(Tur.YOK, 0, 0);

	public static Nisan cizgi(double menzil, double genislik) {
		return new Nisan(Tur.CIZGI, menzil, genislik);
	}

	public static Nisan alan(double menzil, double yaricap) {
		return new Nisan(Tur.ALAN, menzil, yaricap);
	}

	public static Nisan hedef(double menzil) {
		return new Nisan(Tur.HEDEF, menzil, 0);
	}

	public static Nisan dost(double menzil) {
		return new Nisan(Tur.DOST, menzil, 0);
	}

	public static Nisan yon(double mesafe) {
		return new Nisan(Tur.YON, mesafe, 1);
	}

	public static Nisan cevre(double yaricap) {
		return new Nisan(Tur.CEVRE, 0, yaricap);
	}

	public static Nisan duvar(double uzaklik, double boy) {
		return new Nisan(Tur.DUVAR, uzaklik, boy);
	}
}
