package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.jspecify.annotations.Nullable;

/**
 * Görünüş bayrağına bağlı parça ({@link ModelKurucu#gizle} / {@link ModelKurucu#goster}): sunucunun eşitlediği bit
 * ({@code champion/ModelBayraklari}) açıkken parça gizlenir (ya da yalnız o zaman görünür). Model kendi kodunda aynı
 * parçanın görünürlüğünü ayarlıyorsa (klibe bağlı {@code MinikModel#eldeGoster}) ikisi birleşir: her çizimde parça önce
 * görünür yapılır ({@link #sifirla}), sonra modelin kodu, en son kural ({@link #uygula}; yalnız kapatır).
 */
final class GorunusKurali {
	private final ModelPart parca;
	private final int maske;
	private final boolean gizle;

	private GorunusKurali(ModelPart parca, int bit, boolean gizle) {
		this.parca = parca;
		this.maske = 1 << bit;
		this.gizle = gizle;
	}

	/** Tanımı çözer: parça adı ağaçta (genişlik öncelikli ilk eşleşme) ya da {@code "govde/sancak"} gibi yol. */
	static GorunusKurali coz(String sampiyon, ModelPart kok, String ad, int bit, boolean gizle) {
		ModelPart p = bul(kok, ad);
		if (p == null) throw new IllegalStateException(sampiyon + " modeli: görünüş bayrağının parçası '" + ad + "' modelde yok");
		return new GorunusKurali(p, bit, gizle);
	}

	private static @Nullable ModelPart bul(ModelPart kok, String ad) {
		if (!ad.contains("/")) {
			Function<String, @Nullable ModelPart> f = kok.createPartLookup();
			return f.apply(ad);
		}
		ModelPart p = kok;
		for (String parca : ad.split("/")) {
			if (!p.hasChild(parca)) return null;
			p = p.getChild(parca);
		}
		return p;
	}

	int maske() {
		return maske;
	}

	/** Çizimden önce (modelin kendi kodundan önce): parça görünür. */
	static void sifirla(GorunusKurali @Nullable [] kurallar) {
		if (kurallar == null) return;
		for (GorunusKurali k : kurallar) k.parca.visible = true;
	}

	/** Modelin kodundan sonra: bayrağa göre kapatır (açmaz; modelin kapattığı kapalı kalır). */
	static void uygula(GorunusKurali @Nullable [] kurallar, AvatarRenderState s) {
		if (kurallar == null) return;
		int bayraklar = ((SampiyonRenderState) s).sampiyonlar$bayraklar();
		for (GorunusKurali k : kurallar) {
			boolean acik = (bayraklar & k.maske) != 0;
			if (acik == k.gizle) k.parca.visible = false;
		}
	}
}
