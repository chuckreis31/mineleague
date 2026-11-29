package com.kuzencraft.sampiyonlar.client;

/** EntityRenderState'e mixin ile eklenen alan: çalının önüne çizmek için kameraya yaklaştırma (blok; 0 = yok). */
public interface CaliOnuDurumu {
	float sampiyonlar$yaklasma();

	void sampiyonlar$yaklasma(float blok);
}
