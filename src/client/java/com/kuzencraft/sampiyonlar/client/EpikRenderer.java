package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.EpikCanavar;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.phantom.PhantomModel;
import net.minecraft.client.model.monster.wither.WitherBossModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.PhantomRenderState;
import net.minecraft.client.renderer.entity.state.WitherRenderState;
import net.minecraft.resources.Identifier;

/**
 * Epik canavarlar vanilla modellerle, kendi renkleriyle: ejderha phantom (türünün rengi: cehennem turuncu, okyanus mavi...),
 * Baron wither (mor). Riot görseli yok.
 */
public final class EpikRenderer {
	private EpikRenderer() {}

	public static class EjderDurum extends PhantomRenderState {
		public int renk = 0xFFFFFFFF;
	}

	public static class BaronDurum extends WitherRenderState {}

	static class Ejder extends MobRenderer<EpikCanavar, EjderDurum, PhantomModel> {
		private static final Identifier DOKU = Identifier.withDefaultNamespace("textures/entity/phantom/phantom.png");

		Ejder(EntityRendererProvider.Context c) {
			super(c, new PhantomModel(c.bakeLayer(ModelLayers.PHANTOM)), 1.5F);
		}

		@Override
		public EjderDurum createRenderState() {
			return new EjderDurum();
		}

		@Override
		public void extractRenderState(EpikCanavar e, EjderDurum s, float kesir) {
			super.extractRenderState(e, s, kesir);
			s.renk = e.renk();
			s.flapTime = s.ageInTicks * 0.6F;
		}

		/** Vanilla phantom çizicisindeki gibi: model kendi merkezine kaydırılır, başa göre eğilir. */
		@Override
		protected void scale(EjderDurum s, com.mojang.blaze3d.vertex.PoseStack poz) {
			poz.translate(0.0F, 1.3125F, 0.1875F);
		}

		@Override
		protected void setupRotations(EjderDurum s, com.mojang.blaze3d.vertex.PoseStack poz, float govde, float olcek) {
			super.setupRotations(s, poz, govde, olcek);
			poz.rotateDegrees(com.mojang.math.Axis.XP, s.xRot);
		}

		@Override
		public Identifier getTextureLocation(EjderDurum s) {
			return DOKU;
		}

		@Override
		protected int getModelTint(EjderDurum s) {
			return s.renk;
		}
	}

	static class Baron extends MobRenderer<EpikCanavar, BaronDurum, WitherBossModel> {
		private static final Identifier DOKU = Identifier.withDefaultNamespace("textures/entity/wither/wither.png");

		Baron(EntityRendererProvider.Context c) {
			super(c, new WitherBossModel(c.bakeLayer(ModelLayers.WITHER)), 1.5F);
		}

		@Override
		public BaronDurum createRenderState() {
			return new BaronDurum();
		}

		@Override
		public Identifier getTextureLocation(BaronDurum s) {
			return DOKU;
		}

		@Override
		protected int getModelTint(BaronDurum s) {
			return 0xFFB070FF;
		}
	}

	/** Tek renk tonlu vanilla model (larva gümüşçün, kıymık endermit, Gözcü koklayıcı). */
	static class Tonlu<T extends net.minecraft.world.entity.Mob, S extends net.minecraft.client.renderer.entity.state.LivingEntityRenderState,
			M extends net.minecraft.client.model.EntityModel<? super S>> extends MobRenderer<T, S, M> {
		private final java.util.function.Supplier<S> durum;
		private final Identifier doku;
		private final int renk;

		Tonlu(EntityRendererProvider.Context c, M model, float golge, java.util.function.Supplier<S> durum, String doku, int renk) {
			super(c, model, golge);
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
	}

	public static void kaydet() {
		EntityRendererRegistry.register(Sampiyonlar.EPIK_EJDER, Ejder::new);
		EntityRendererRegistry.register(Sampiyonlar.EPIK_BARON, Baron::new);
		EntityRendererRegistry.register(Sampiyonlar.EPIK_LARVA, c -> new Tonlu<EpikCanavar, net.minecraft.client.renderer.entity.state.LivingEntityRenderState,
				net.minecraft.client.model.monster.silverfish.SilverfishModel>(c, new net.minecraft.client.model.monster.silverfish.SilverfishModel(
				c.bakeLayer(ModelLayers.SILVERFISH)), 0.6F, net.minecraft.client.renderer.entity.state.LivingEntityRenderState::new,
				"textures/entity/silverfish/silverfish.png", 0xFFC080FF));
		EntityRendererRegistry.register(Sampiyonlar.EPIK_KIYMIK, c -> new Tonlu<EpikCanavar, net.minecraft.client.renderer.entity.state.LivingEntityRenderState,
				net.minecraft.client.model.monster.endermite.EndermiteModel>(c, new net.minecraft.client.model.monster.endermite.EndermiteModel(
				c.bakeLayer(ModelLayers.ENDERMITE)), 0.3F, net.minecraft.client.renderer.entity.state.LivingEntityRenderState::new,
				"textures/entity/endermite/endermite.png", 0xFFD0A0FF));
		EntityRendererRegistry.register(Sampiyonlar.LARVA_KIYMIGI, c -> new Tonlu<com.kuzencraft.sampiyonlar.mac.SaldiriKiymigi,
				net.minecraft.client.renderer.entity.state.LivingEntityRenderState, net.minecraft.client.model.monster.endermite.EndermiteModel>(c,
				new net.minecraft.client.model.monster.endermite.EndermiteModel(c.bakeLayer(ModelLayers.ENDERMITE)), 0.3F,
				net.minecraft.client.renderer.entity.state.LivingEntityRenderState::new, "textures/entity/endermite/endermite.png", 0xFFFFC0FF));
		EntityRendererRegistry.register(Sampiyonlar.EPIK_GOZCU, c -> new Tonlu<EpikCanavar, net.minecraft.client.renderer.entity.state.SnifferRenderState,
				net.minecraft.client.model.animal.sniffer.SnifferModel>(c, new net.minecraft.client.model.animal.sniffer.SnifferModel(
				c.bakeLayer(ModelLayers.SNIFFER)), 1.1F, net.minecraft.client.renderer.entity.state.SnifferRenderState::new,
				"textures/entity/sniffer/sniffer.png", 0xFFB090FF));
		EntityRendererRegistry.register(Sampiyonlar.PARALI_GOZCU, c -> new Tonlu<com.kuzencraft.sampiyonlar.mac.GozcuParali,
				net.minecraft.client.renderer.entity.state.SnifferRenderState, net.minecraft.client.model.animal.sniffer.SnifferModel>(c,
				new net.minecraft.client.model.animal.sniffer.SnifferModel(c.bakeLayer(ModelLayers.SNIFFER)), 1.0F,
				net.minecraft.client.renderer.entity.state.SnifferRenderState::new, "textures/entity/sniffer/sniffer.png", 0xFFE0B0FF));
	}
}
