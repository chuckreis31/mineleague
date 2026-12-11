package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.PaketTarama;
import com.kuzencraft.sampiyonlar.champion.YerlesikBirim;
import com.kuzencraft.sampiyonlar.client.model.birim.BirimModeli;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/**
 * Yerleşik birimlerin ({@link YerlesikBirim}: taret, bitki) çizicisi. Bütün türlerin modelleri ({@link BirimModeli},
 * paket taraması) tek bir modelin kökünde ayrı dallardır; her karede yalnız birimin türünün dalı görünür ve kendi dokusuyla
 * çizilir. Türü bilinmeyen birim (modeli olmayan içerik) çizilmez; can çubuğu ve efektler yine çizilir.
 */
public class YerlesikBirimRenderer extends MobRenderer<YerlesikBirim, YerlesikBirimRenderer.Durum, YerlesikBirimRenderer.Birlesik> {
	private static final String PAKET = "com.kuzencraft.sampiyonlar.client.model.birim";
	private static Map<String, BirimModeli> modeller;

	public static class Durum extends LivingEntityRenderState {
		public String tur = "";
		/** Saldırı oranı (1 = ateş anı, söner). */
		public float saldiri;
		public boolean uykuda, ofkeli;
		public int gosterge;
	}

	/** Bütün türlerin dallarını taşıyan model. */
	public static final class Birlesik extends EntityModel<Durum> {
		final Map<String, ModelPart> dallar;

		Birlesik(Map<String, ModelPart> dallar) {
			super(new ModelPart(List.of(), dallar));
			this.dallar = dallar;
		}

		@Override
		public void setupAnim(Durum s) {
			super.setupAnim(s);
			for (var e : dallar.entrySet()) {
				boolean bu = e.getKey().equals(s.tur);
				e.getValue().visible = bu;
				if (bu) modeller.get(e.getKey()).poz(e.getValue(), s);
			}
		}
	}

	/** Bu paketteki modeller (bir kez taranır). */
	public static synchronized Map<String, BirimModeli> modeller() {
		if (modeller != null) return modeller;
		Map<String, BirimModeli> m = new LinkedHashMap<>();
		for (Class<?> c : PaketTarama.siniflar(PAKET, YerlesikBirimRenderer.class.getClassLoader())) {
			if (!BirimModeli.class.isAssignableFrom(c) || Modifier.isAbstract(c.getModifiers())) continue;
			try {
				BirimModeli b = (BirimModeli) c.getDeclaredConstructor().newInstance();
				if (m.put(b.tur(), b) != null) throw new IllegalStateException("Aynı türe iki birim modeli: " + b.tur());
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("Birim modeli kurulamadı: " + c.getSimpleName(), e);
			}
		}
		modeller = m;
		Sampiyonlar.LOGGER.info("Yerleşik birim modelleri: {}", m.keySet());
		return m;
	}

	public YerlesikBirimRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, birlesik(), 0.4F);
	}

	private static Birlesik birlesik() {
		Map<String, ModelPart> dallar = new HashMap<>();
		for (var e : modeller().entrySet()) dallar.put(e.getKey(), e.getValue().tanim().bakeRoot());
		return new Birlesik(dallar);
	}

	@Override
	public Durum createRenderState() {
		return new Durum();
	}

	@Override
	public void extractRenderState(YerlesikBirim e, Durum s, float kesir) {
		super.extractRenderState(e, s, kesir);
		s.tur = e.tur();
		s.saldiri = e.saldiriOrani();
		s.uykuda = e.uykuda();
		s.ofkeli = e.ofkeliGorunur();
		s.gosterge = e.gosterge();
	}

	@Override
	protected boolean shouldShowName(YerlesikBirim e, double mesafe) {
		return false;
	}

	@Override
	public Identifier getTextureLocation(Durum s) {
		BirimModeli m = modeller.get(s.tur);
		return m == null ? Identifier.withDefaultNamespace("textures/misc/white.png") : m.doku();
	}

	@Override
	protected net.minecraft.client.renderer.rendertype.RenderType getRenderType(Durum s, boolean gorunur, boolean saydam, boolean parlak) {
		if (!modeller.containsKey(s.tur)) return null;
		return super.getRenderType(s, gorunur, saydam, parlak);
	}

	@Override
	protected int getModelTint(Durum s) {
		return s.uykuda ? 0xFF9A9A9A : -1;
	}
}
