package com.abomination;

import net.minecraft.world.entity.player.Player;

/** Skull of the Horde combined with the Orb of the Horde: 5 elite allied zombies, 45 second cooldown. */
public class UpgradedHordeSkull extends HordeSkull {
    @Override
    protected int cooldownTicks() { return 900; } // 45 seconds

    @Override
    protected void summon(Player player) {
        AllyZombie.summon(player, AbominationMod.ELITE_ALLY_ZOMBIE.get(), 5);
    }
}
