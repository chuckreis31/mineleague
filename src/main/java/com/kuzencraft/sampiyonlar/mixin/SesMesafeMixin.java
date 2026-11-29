package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.Sesler;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Konumlu seslerin duyulma mesafesi ({@link Sesler#mesafe()}): {@code ServerLevel.playSeededSound} (konuma ya da varlığa
 * bağlı; {@code level.playSound}, varlık sesleri, adım/acı/ölüm sesleri hep buradan geçer) düzeyi en çok mesafe/16'ya kısar
 * (Minecraft'ta düzey &gt; 1 yalnız duyulma mesafesini büyütür) ve {@code PlayerList.broadcast} yarıçapını mesafeyle sınırlar.
 * Yalnız maç dünyasında ({@link Sesler#macDunyasi}); başka dünyalarda vanilya mesafesi değişmez.
 * Sis süzgeci ayrıca {@code SisSesMixin}'de.
 */
@Mixin(ServerLevel.class)
public abstract class SesMesafeMixin {
	private static final String KONUM = "playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V";
	private static final String VARLIK = "playSeededSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V";
	private static final String YAYIN = "Lnet/minecraft/server/players/PlayerList;broadcast(Lnet/minecraft/world/entity/player/Player;DDDDLnet/minecraft/resources/ResourceKey;Lnet/minecraft/network/protocol/Packet;)V";

	@ModifyVariable(method = {KONUM, VARLIK}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float sampiyonlar$duzey(float duzey) {
		return Sesler.duzey((ServerLevel) (Object) this, duzey);
	}

	@ModifyArg(method = {KONUM, VARLIK}, at = @At(value = "INVOKE", target = YAYIN), index = 4)
	private double sampiyonlar$menzil(double menzil) {
		return Sesler.menzil((ServerLevel) (Object) this, menzil);
	}
}
