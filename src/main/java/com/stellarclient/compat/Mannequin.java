//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

// Mannequins (1.21.9+) for the game tests on older versions: no entity is one, and TYPE is no entity's type.
public abstract class Mannequin extends LivingEntity {
	public static final EntityType<?> TYPE = null;

	protected Mannequin(EntityType<? extends LivingEntity> type, Level level) {
		super(type, level);
	}
}
*///?}
