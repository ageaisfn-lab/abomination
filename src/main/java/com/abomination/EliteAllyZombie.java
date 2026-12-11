package com.abomination;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** A stronger allied zombie. Behaves exactly like AllyZombie, with 40 health and 8 base damage. */
public class EliteAllyZombie extends AllyZombie {
    public EliteAllyZombie(EntityType<? extends EliteAllyZombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder eliteAttributes() {
        return AllyZombie.attributes()
                .add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.ATTACK_DAMAGE, 8);
    }
}
