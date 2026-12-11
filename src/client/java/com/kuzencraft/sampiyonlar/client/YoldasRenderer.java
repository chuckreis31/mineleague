package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.champion.Yoldas;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.animal.polarbear.PolarBearModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.endermite.EndermiteModel;
import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.PolarBearRenderState;
import net.minecraft.resources.Identifier;

/**
 * Çağrılmış yoldaşlar (champion/Yoldas). Görünüş türüne ({@link Yoldas#gorunus}) göre:
 * <ul>
 *   <li>0 – Kor Kız'ın Ateş Ayısı: Minecraft'ın kutup ayısı modeli kor turuncusuna boyanır (Riot görseli yok), saldırırken
 *       ayağa kalkar; öfkeliyken daha kızıl. Alevler efekt motorundan ({@code STIL_KZ_AURA}, {@code STIL_KZ_OFKE}).</li>
 *   <li>{@link Yoldas#TUR_ORUMCEK} – Örümcek Kraliçe'nin yavruları (Parti 21): Minecraft'ın örümcek modeli koyu mora boyanır;
 *       boyutu sunucudaki ölçek özniteliğinden (küçük yavru).</li>
 *   <li>{@link Yoldas#TUR_HICLIK} – Hiçlik Kâhini'nin Hiçlik yaratıkları (Parti 22): Minecraft'ın endermit modeli koyu
 *       eflatuna boyanır; boyutu ölçek özniteliğinden. Parıltı efekt motorundan.</li>
 * </ul>
 * Modeller tek bir modelin kökünde ayrı dallardır; her karede yalnız yoldaşın türünün dalı görünür.
 */
public class YoldasRenderer extends MobRenderer<Yoldas, YoldasRenderer.Durum, YoldasRenderer.Birlesik> {
	private static final Identifier AYI = Identifier.withDefaultNamespace("textures/entity/bear/polarbear.png");
	private static final Identifier ORUMCEK = Identifier.withDefaultNamespace("textures/entity/spider/spider.png");
	private static final Identifier HICLIK = Identifier.withDefaultNamespace("textures/entity/endermite/endermite.png");

	public YoldasRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Birlesik(new PolarBearModel(ctx.bakeLayer(ModelLayers.POLAR_BEAR)), new SpiderModel(ctx.bakeLayer(ModelLayers.SPIDER)),
				new EndermiteModel(ctx.bakeLayer(ModelLayers.ENDERMITE))), 1.0F);
	}

	/** Ayı ve örümcek dalları; görünüşe göre biri görünür ve kendi modelinin pozunu kurar. */
	public static final class Birlesik extends EntityModel<Durum> {
		private final PolarBearModel ayi;
		private final SpiderModel orumcek;
		private final EndermiteModel hiclik;

		Birlesik(PolarBearModel ayi, SpiderModel orumcek, EndermiteModel hiclik) {
			super(new ModelPart(List.of(), Map.of("ayi", ayi.root(), "orumcek", orumcek.root(), "hiclik", hiclik.root())));
			this.ayi = ayi;
			this.orumcek = orumcek;
			this.hiclik = hiclik;
		}

		@Override
		public void setupAnim(Durum s) {
			super.setupAnim(s);
			boolean orumcekMi = s.gorunus == Yoldas.TUR_ORUMCEK, hiclikMi = s.gorunus == Yoldas.TUR_HICLIK;
			ayi.root().visible = !orumcekMi && !hiclikMi;
			orumcek.root().visible = orumcekMi;
			hiclik.root().visible = hiclikMi;
			if (orumcekMi) orumcek.setupAnim(s);
			else if (hiclikMi) hiclik.setupAnim(s);
			else ayi.setupAnim(s);
		}
	}

	@Override
	public Durum createRenderState() {
		return new Durum();
	}

	public static class Durum extends PolarBearRenderState {
		boolean ofkeli;
		int gorunus;
	}

	@Override
	public void extractRenderState(Yoldas e, Durum s, float kesir) {
		super.extractRenderState(e, s, kesir);
		s.standScale = e.saldiriOrani();
		s.isBaby = false;
		s.ofkeli = e.ofkeliGorunur();
		s.gorunus = e.gorunus();
	}

	@Override
	public Identifier getTextureLocation(Durum s) {
		return s.gorunus == Yoldas.TUR_ORUMCEK ? ORUMCEK : s.gorunus == Yoldas.TUR_HICLIK ? HICLIK : AYI;
	}

	@Override
	protected int getModelTint(Durum s) {
		if (s.gorunus == Yoldas.TUR_ORUMCEK) return s.ofkeli ? 0xFFD070FF : 0xFFA060D0;
		if (s.gorunus == Yoldas.TUR_HICLIK) return s.ofkeli ? 0xFFFF70E0 : 0xFFB050F0;
		return s.ofkeli ? 0xFFFF5A2A : 0xFFFF9A50;
	}
}
