package com.kuzencraft.sampiyonlar.champion;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Şampiyonun {@link ChampionRegistry} sırası (kadro, bot seçimi, liste). {@code champion/champions/} altındaki her
 * şampiyon sınıfı bunu taşır; kayıt kendiliğinden bulunur, ortak liste dosyası yoktur. Yeni şampiyon = en büyük numara + 1;
 * iki dal aynı numarayı verirse çakışma olmaz, eşitlikte kimlik sırası geçer.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface KayitSirasi {
	int value();
}
