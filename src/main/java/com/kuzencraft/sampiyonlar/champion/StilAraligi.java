package com.kuzencraft.sampiyonlar.champion;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Şampiyonun görsel stil kimliklerinin ({@code STIL_*}) aralığı: {@code value} ile {@code value + boyut - 1} arası
 * (iki uç dahil). Şampiyon sınıfı {@code STIL_*} sabitlerini kendi içinde tanımlar; hepsi bu aralıkta olmalıdır.
 * Ortak liste dosyası yoktur (paralel dallar çakışmasın, Ar-Ge 8 D4): çakışmayı açılışta {@link StilDenetimi} yakalar.
 * <p>
 * Yeni şampiyonun aralığı: <b>parti × 1000 + parti içi sıra × 100</b> (Parti 17'nin 2. şampiyonu = 17200, kimlikleri
 * 17201, 17202...). Eski şampiyonların aralıkları tarihseldir (100, 200... 6700; Parti 10: 10000/10010/10020, onluk).
 * 1-99 ortak stillere ayrılmıştır ({@link GorselEfekt}). Kimlik ağ paketinde gider: var olan sabitin sayısı değişmez.
 * <p>
 * İstemcide çizimi {@code client/efekt/stil/} altındaki {@code @StilSahibi(Sinif.class)} taşıyan çizici yapar.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface StilAraligi {
	/** Aralığın ilk kimliği (en az 100). */
	int value();

	/** Aralıktaki kimlik sayısı. */
	int boyut() default 100;
}
