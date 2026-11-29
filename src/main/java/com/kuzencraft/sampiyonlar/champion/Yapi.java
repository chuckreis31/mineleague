package com.kuzencraft.sampiyonlar.champion;

/**
 * Yapı işareti (nexus, kule, inhibitör). Yapılar yeteneklerin hedefi değildir:
 * {@link KitleKontrol#dusmanMi} onları dışarıda bırakır, mermiler içlerinden geçer. Sadece normal vuruşla hasar alırlar.
 */
public interface Yapi {
	/** Zırh (normal vuruşlara karşı; LoL kulesi 60). */
	default double zirh() {
		return 0;
	}

	default double buyuDirenci() {
		return 0;
	}

	/** Şu an hasar alamaz mı? (LoL: önündeki yapı yıkılmadan arkadakine vurulamaz) */
	default boolean korunuyor() {
		return false;
	}

	/**
	 * Nişangah bu kadar (blok, yatay) yakınındaki taşa çarpsa da yapı hedeftir: haritadaki taş yapı varlığın kutusundan
	 * taşabilir (istemcide {@code VurusHissi}).
	 */
	default double tasPayi() {
		return 1.5;
	}

	/** Kule mi? (yakın dövüş şampiyonları kulelere %20 fazla vurur) */
	default boolean kuleMi() {
		return false;
	}
}
