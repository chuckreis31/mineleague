package com.kuzencraft.sampiyonlar.mixin;

import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Varlık deposunun bölge dosyaları ({@code entities/r.x.z.mca}): Vadi kurulumu eski varlık kayıtlarını buradan siler. */
@Mixin(EntityStorage.class)
public interface EntityStorageErisim {
	@Accessor("simpleRegionStorage")
	SimpleRegionStorage sampiyonlar$bolgeDeposu();
}
