package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.animal.chicken.AdultChickenModel;
import net.minecraft.client.model.animal.frog.FrogModel;
import net.minecraft.client.model.animal.golem.IronGolemModel;
import net.minecraft.client.model.animal.turtle.AdultTurtleModel;
import net.minecraft.client.model.animal.wolf.AdultWolfModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.hoglin.HoglinModel;
import net.minecraft.client.model.monster.ravager.RavagerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.entity.state.FrogRenderState;
import net.minecraft.client.renderer.entity.state.HoglinRenderState;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.RavagerRenderState;
import net.minecraft.client.renderer.entity.state.TurtleRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.resources.Identifier;

/**
 * Orman canavarları Minecraft'ın kendi yaratık modelleriyle, kendi renk tonlarıyla çizilir (Riot görseli yok):
 * Mavi Bekçi demir golem (mavi), Kızıl Dikenli yağmacı (kızıl), Kurbağa dev kurbağa, kurtlar koyu kurt, yırtıcılar kızıl
 * tavuk, kayalar zoglin (taş rengi), nehir yengeci mor-mavi kaplumbağa. Boy farkı sunucudaki SCALE özniteliğinden gelir.
 */
public class CanavarRenderer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends MobRenderer<OrmanCanavari, S, M> {
	private final Supplier<S> durum;
	private final Identifier doku;
	private final int renk;

	public CanavarRenderer(EntityRendererProvider.Context ctx, M model, float golge, Supplier<S> durum, String doku, int renk) {
		super(ctx, model, golge);
		this.durum = durum;
		this.doku = Identifier.withDefaultNamespace(doku);
		this.renk = renk;
	}

	@Override
	public S createRenderState() {
		return durum.get();
	}

	@Override
	public Identifier getTextureLocation(S s) {
		return doku;
	}

	@Override
	protected int getModelTint(S s) {
		return renk;
	}

	public static void kaydet() {
		EntityRendererRegistry.register(Sampiyonlar.ORMAN_GOLEM, c -> new CanavarRenderer<>(c, new IronGolemModel(c.bakeLayer(ModelLayers.IRON_GOLEM)),
				0.8F, IronGolemRenderState::new, "textures/entity/iron_golem/iron_golem.png", 0xFF6F9BFF));
		EntityRendererRegistry.register(Sampiyonlar.ORMAN_RAVAGER, c -> new CanavarRenderer<>(c, new RavagerModel(c.bakeLayer(ModelLayers.RAVAGER)),
				1.0F, RavagerRenderState::new, "textures/entity/illager/ravager.png", 0xFFFF7060));
		EntityRendererRegistry.register(Sampiyonlar.ORMAN_KURBAGA, c -> new CanavarRenderer<>(c, new FrogModel(c.bakeLayer(ModelLayers.FROG)),
				0.9F, FrogRenderState::new, "textures/entity/frog/frog_temperate.png", 0xFFB8E070));
		EntityRendererRegistry.register(Sampiyonlar.ORMAN_KURT, c -> new CanavarRenderer<>(c, new AdultWolfModel(c.bakeLayer(ModelLayers.WOLF)),
				0.5F, WolfRenderState::new, "textures/entity/wolf/wolf_angry.png", 0xFF7A6E92));
		EntityRendererRegistry.register(Sampiyonlar.ORMAN_TAVUK, c -> new CanavarRenderer<>(c, new AdultChickenModel(c.bakeLayer(ModelLayers.CHICKEN)),
				0.4F, ChickenRenderState::new, "textures/entity/chicken/chicken_temperate.png", 0xFFFF6A5A));
		EntityRendererRegistry.register(Sampiyonlar.ORMAN_KAYA, c -> new CanavarRenderer<>(c, new HoglinModel(c.bakeLayer(ModelLayers.ZOGLIN)),
				0.9F, HoglinRenderState::new, "textures/entity/hoglin/zoglin.png", 0xFFB4A890));
		EntityRendererRegistry.register(Sampiyonlar.NEHIR_YENGECI, c -> new CanavarRenderer<TurtleRenderState, AdultTurtleModel>(c,
				new AdultTurtleModel(c.bakeLayer(ModelLayers.TURTLE)), 0.7F, TurtleRenderState::new, "textures/entity/turtle/turtle.png", 0xFFB0A8FF) {
			@Override
			public void extractRenderState(OrmanCanavari e, TurtleRenderState s, float kesir) {
				super.extractRenderState(e, s, kesir);
				s.isOnLand = true; // nehir camının üstünde yürür, yüzme pozu değil
			}
		});
	}
}
