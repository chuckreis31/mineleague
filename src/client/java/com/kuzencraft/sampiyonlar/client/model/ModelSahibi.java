package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.champion.Champion;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * {@code client/model/sampiyon/} altındaki bir {@link ModelTanimi}'nın hangi şampiyonun modeli olduğu. Kayıt
 * {@link Modeller}'de (paket taraması), liste dosyası yok: yeni şampiyon modeli = o pakette yeni bir sınıf.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ModelSahibi {
	Class<? extends Champion> value();
}
