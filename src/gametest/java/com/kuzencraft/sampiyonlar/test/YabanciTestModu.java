package com.kuzencraft.sampiyonlar.test;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * Testlerin sahte "yabancı modu" ({@code kalkan_yabanci} ad alanı; yalnız test modunda yüklenir): Vadi kalkanı testleri
 * ({@code KalkanTest}, {@code KalkanBaglantiTest}, {@code VadiYerlesimTest}) bilinmeyen bir modun öznitelik, etki ve düşman
 * mobunu taklit eder. Oyuncu varsayılan özniteliklerine kendi özniteliğini ekler (statlarını oyuncuya ekleyen modlar gibi).
 * Basamağa oturtma modlarını da taklit eder ({@code KalkanBinmeTest}): boş elle basamağa sağ tıklayan oyuncu kendi görünmez
 * oturak varlığına ({@link #OTURAK}) bindirilir; her sunucu tarafı sağ tık blok etkileşimi {@link #etkilesim} sayılır.
 */
public final class YabanciTestModu implements ModInitializer {
	public static final String AD = "kalkan_yabanci";
	/** Modun kendi özniteliği (büyü gücü gibi): oyuncuda var, varsayılan 0. */
	public static Holder<Attribute> OZNITELIK;
	/** Modun kendi etkisi: saldırı gücüne kendi ad alanıyla değiştirici ekler. */
	public static Holder<MobEffect> ETKI;
	/** Modun kendi düşman mobu (zombi türevi). */
	public static EntityType<Zombie> ZOMBI;
	/** Modun oturak varlığı (görünmez zırh askısı türevi): basamağa sağ tıklayan oyuncu buna biner. */
	public static EntityType<ArmorStand> OTURAK;
	/** Modun blok etkileşimi dinleyicisinin sunucuda kaç kez çalıştığı (testler sıfırlar). */
	public static int etkilesim;
	/** Modun kendi bloğu: sağ tıklanınca (vanilya yolundan, bloğun kendi davranışı) {@link #dugmeKullanim} artar. */
	public static net.minecraft.world.level.block.Block DUGME;
	public static int dugmeKullanim;

	public static Identifier id(String yol) {
		return Identifier.fromNamespaceAndPath(AD, yol);
	}

	@Override
	public void onInitialize() {
		OZNITELIK = Registry.registerForHolder(BuiltInRegistries.ATTRIBUTE, id("buyu_gucu"),
				new RangedAttribute("attribute." + AD + ".buyu_gucu", 0.0, 0.0, 1024.0));
		FabricDefaultAttributeRegistry.register(EntityTypes.PLAYER, Player.createAttributes().add(OZNITELIK));
		ETKI = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, id("ofke"),
				new MobEffect(MobEffectCategory.BENEFICIAL, 0xAA3300) {}
						.addAttributeModifier(Attributes.ATTACK_DAMAGE, id("ofke_gucu"), 2.0, AttributeModifier.Operation.ADD_VALUE));
		ResourceKey<EntityType<?>> anahtar = ResourceKey.create(Registries.ENTITY_TYPE, id("zombi"));
		ZOMBI = Registry.register(BuiltInRegistries.ENTITY_TYPE, anahtar,
				EntityType.Builder.<Zombie>of(Zombie::new, MobCategory.MONSTER).sized(0.6F, 1.95F).build(anahtar));
		FabricDefaultAttributeRegistry.register(ZOMBI, Zombie.createAttributes());
		ResourceKey<EntityType<?>> oturak = ResourceKey.create(Registries.ENTITY_TYPE, id("oturak"));
		OTURAK = Registry.register(BuiltInRegistries.ENTITY_TYPE, oturak,
				EntityType.Builder.<ArmorStand>of(ArmorStand::new, MobCategory.MISC).sized(0.5F, 0.5F).build(oturak));
		FabricDefaultAttributeRegistry.register(OTURAK, ArmorStand.createAttributes());
		ResourceKey<net.minecraft.world.level.block.Block> dugme = ResourceKey.create(Registries.BLOCK, id("dugme"));
		DUGME = Registry.register(BuiltInRegistries.BLOCK, dugme, new net.minecraft.world.level.block.Block(
				net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().setId(dugme)) {
			@Override
			protected InteractionResult useWithoutItem(net.minecraft.world.level.block.state.BlockState st, net.minecraft.world.level.Level level,
					BlockPos pos, Player oyuncu, net.minecraft.world.phys.BlockHitResult isabet) {
				if (!level.isClientSide()) dugmeKullanim++;
				return InteractionResult.SUCCESS;
			}
		});
		// Basamağa oturtma: boş elle basamağa sağ tık → oturak doğar, oyuncu biner (gerçek oturma modlarının yaptığı gibi)
		UseBlockCallback.EVENT.register((oyuncu, level, el, isabet) -> {
			if (level.isClientSide() || el != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
			etkilesim++;
			BlockPos pos = isabet.getBlockPos();
			if (!level.getBlockState(pos).is(BlockTags.SLABS) || !oyuncu.getItemInHand(el).isEmpty() || oyuncu.isPassenger()) return InteractionResult.PASS;
			ArmorStand o = OTURAK.create(level, EntitySpawnReason.TRIGGERED);
			if (o == null) return InteractionResult.PASS;
			o.setInvisible(true);
			o.setNoGravity(true);
			o.snapTo(pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, oyuncu.getYRot(), 0);
			level.addFreshEntity(o);
			if (oyuncu.startRiding(o, true, true)) return InteractionResult.SUCCESS;
			o.discard();
			return InteractionResult.PASS;
		});
	}
}
