package com.kuzencraft.sampiyonlar.client.model;

/**
 * Bir şampiyonun 3B görünüşü: {@code client/model/sampiyon/<Ad>Modeli} sınıfı bunu genişletir, {@link ModelSahibi} ile
 * şampiyonunu bildirir ve {@link #kur}'da modelini, silahını ve kliplerini {@link ModelKurucu}'ya anlatır. Başka dosyaya
 * dokunulmaz ({@link Modeller} paketi tarar). Adım adım tarif: {@code docs/MODEL_REHBERI.md}.
 */
public abstract class ModelTanimi {
	public abstract void kur(ModelKurucu k);
}
