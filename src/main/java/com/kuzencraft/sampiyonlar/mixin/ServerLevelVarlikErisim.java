package com.kuzencraft.sampiyonlar.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Vadi kurulumu için seviyenin varlık yöneticisi (varlık deposunu silmek, boşalmasını beklemek). */
@Mixin(ServerLevel.class)
public interface ServerLevelVarlikErisim {
	@Accessor("entityManager")
	PersistentEntitySectionManager<Entity> sampiyonlar$varlikYoneticisi();
}
