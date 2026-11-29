package com.kuzencraft.sampiyonlar.test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Testin katmanı: {@link TumTestler} hangi koşuda çalıştıracağını buradan okur. Not konmamış test {@link #ORTA} sayılır.
 *
 * <ul>
 *   <li>{@code -Ptest=@hizli}: yalnız {@link #HIZLI} (~5 dk; her değişiklikten sonra)</li>
 *   <li>{@code -Ptest=@orta}: {@link #HIZLI} + {@link #ORTA} (~20 dk; birleştirmeden önce)</li>
 *   <li>{@code -Ptest=@gece} ya da {@code -Ptest} yok: {@link #HIZLI} + {@link #ORTA} + {@link #GECE} (hepsi; kurulumdan önce)</li>
 *   <li>{@link #ELLE} ve {@link #DENEME} hiçbir katmana girmez: yalnız adıyla ({@code -Ptest=BotOlcumTest}) ya da
 *       {@code -Ptest=@elle} / {@code @deneme} ile koşar.</li>
 * </ul>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Katman {
	String HIZLI = "hizli";
	String ORTA = "orta";
	/** Uzun ya da makineye bağlı eşikli testler (performans, botlar, görsel efekt dökümü). */
	String GECE = "gece";
	/** Ölçüm/araç testleri: bir sistemi ayarlarken elle koşulur (BotOlcumTest, MinyonDengeTest...). */
	String ELLE = "elle";
	/** Koşucunun kendisini sınayan testler (bilerek düşen sahte test). */
	String DENEME = "deneme";

	String value();
}
