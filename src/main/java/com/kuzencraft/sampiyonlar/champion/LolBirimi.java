package com.kuzencraft.sampiyonlar.champion;

/**
 * Oyuncu olmayan ama LoL ölçeğinde (yüzlerce can, zırh, büyü direnci) yaşayan birim: minyonlar, ileride orman canavarları.
 * {@link com.kuzencraft.sampiyonlar.stat.Hasar} bunlara giden hasarı vanilla ölçeğine bölmez, direnç formülünü uygular.
 * Yapılardan ({@link Yapi}) farkı: yeteneklerin hedefi olurlar, kitle kontrolden etkilenirler.
 */
public interface LolBirimi {
	double zirh();

	double buyuDirenci();

	/** Saldırı gücü (istatistik kutusunda gösterilir; bilinmiyorsa NaN). */
	default double sg() {
		return Double.NaN;
	}
}
