package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.client.model.ModelKaydi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import org.jspecify.annotations.Nullable;

/**
 * AvatarRenderState'e mixin ile eklenen alanlar: taklanın açısı ve ekseni; şampiyonun 3B modeli ve o an oynayan klibi
 * ({@code client/model/ModelCizimi} durum çıkarılırken yazar, modeller çizimde okur).
 */
public interface SampiyonRenderState {
	float sampiyonlar$taklaAci();

	float sampiyonlar$eksenX();

	float sampiyonlar$eksenZ();

	void sampiyonlar$takla(float aci, float eksenX, float eksenZ);

	/** Şampiyonun model kaydı; şampiyon yoksa ya da modeli yoksa null. */
	@Nullable ModelKaydi sampiyonlar$model();

	void sampiyonlar$model(@Nullable ModelKaydi kayit);

	/** Oynayan klip (yoksa null), yazım çizelgesindeki anı (sn) ve ayna (silah sol elde). */
	@Nullable Klip sampiyonlar$klip();

	float sampiyonlar$klipSaniye();

	boolean sampiyonlar$klipAyna();

	void sampiyonlar$klip(@Nullable Klip klip, float saniye, boolean ayna);

	/** Modelin görünüş bayrakları ({@code champion/ModelBayraklari}; biçim değiştiren yetenekler): bit alanı. */
	int sampiyonlar$bayraklar();

	void sampiyonlar$bayraklar(int bayraklar);
}
