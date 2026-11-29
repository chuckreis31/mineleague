package com.kuzencraft.sampiyonlar.mac;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * İnhibitör (LoL): 4000 can, 20 zırh, saniyede 15 yenilenme. Yıkılınca 5 dk sonra yeniden doğar; o sürede rakip takım
 * o koridora süper minyon çıkarır. En az biri yıkılmadan nexus kuleleri (ve nexus) hasar almaz. Davranış {@link Yapilar}'da.
 */
public class Inhibitor extends VadiYapisi {
	public Inhibitor(EntityType<? extends Mob> type, Level level) {
		super(type, level);
	}
}
