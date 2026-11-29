package com.kuzencraft.sampiyonlar.mixin;

import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vadi boyutunda vanilla canavar ve hayvan doğmaz. Hazır haritanın parçaları kendi biyomlarını (orman, bataklık...) taşır;
 * 0.34.1'de y=12'deki zemin "balçık parçası" kuralıyla balçık doğuruyordu (kullanıcı ekran görüntüsü, 14 Kasım 2026).
 * Modun kendi birimleri (minyon, canavar, kukla) {@code addFreshEntity} ile eklenir, buna takılmaz.
 * <p>
 * Gerçek dünyaya yerleştirilmiş Vadi'de (Ar-Ge 13) yalnız alan kutusuna değen parçalarda doğma kapalı; dünyanın geri kalanı
 * eskisi gibi.
 */
@Mixin(NaturalSpawner.class)
abstract class VadiDogmaMixin {
	@Inject(method = "spawnForChunk", at = @At("HEAD"), cancellable = true)
	private static void sampiyonlar$vadideDogmasin(ServerLevel level, LevelChunk chunk, NaturalSpawner.SpawnState state,
			List<MobCategory> kategoriler, CallbackInfo ci) {
		if (VadiAlani.ayriBoyut(level)) {
			ci.cancel();
			return;
		}
		BoundingBox alan = VadiAlani.alan(level);
		if (alan == null) return;
		ChunkPos c = chunk.getPos();
		if (c.getMaxBlockX() >= alan.minX() && c.getMinBlockX() <= alan.maxX() && c.getMaxBlockZ() >= alan.minZ()
				&& c.getMinBlockZ() <= alan.maxZ()) ci.cancel();
	}
}
