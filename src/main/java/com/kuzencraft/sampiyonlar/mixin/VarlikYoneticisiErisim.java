package com.kuzencraft.sampiyonlar.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Varlık yöneticisinin kalıcı deposu ve hâlâ takip ettiği (yüklü/yüklenen/boşaltılmamış) parçalar. */
@Mixin(PersistentEntitySectionManager.class)
public interface VarlikYoneticisiErisim {
	@Accessor("permanentStorage")
	EntityPersistentStorage<?> sampiyonlar$kaliciDepo();

	@Accessor("chunkLoadStatuses")
	Long2ObjectMap<?> sampiyonlar$parcaDurumlari();
}
