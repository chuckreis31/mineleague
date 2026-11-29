package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.champion.Champion;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * {@code client/efekt/stil/} altındaki bir {@link StilCizici}'nin hangi şampiyon(lar)ın stillerini çizdiği. Kimlik
 * aralığı şampiyon sınıfının {@code @StilAraligi}'sinden okunur (sayı tek yerde yazılır); kayıt {@link Stiller}'de,
 * liste dosyası yok.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface StilSahibi {
	Class<? extends Champion>[] value();
}
