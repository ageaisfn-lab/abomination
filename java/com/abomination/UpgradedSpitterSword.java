package com.abomination;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Spitter Sword combined with the Orb of the Spitter. Same melee damage, cooldown and unbreakability,
 * but a swing fires the two red phase IV spits. They fly straight (no homing) and do 20 damage each.
 */
public class UpgradedSpitterSword extends SpitterSword {
    private static final float RED_DAMAGE = 20F;
    private static final double SPREAD = 0.4; // blocks to each side, close enough for both to hit one mob

    @Override
    protected void shoot(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 side = Vec3.directionFromRotation(0F, player.getYRot() + 90F).scale(SPREAD);
        for (int i = -1; i <= 1; i += 2) {
            AbominationBolt bolt = new AbominationBolt(AbominationMod.BOLT.get(), player.level());
            bolt.setOwner(player);
            bolt.setPos(player.getX() + side.x * i, player.getEyeY() - 0.2, player.getZ() + side.z * i);
            bolt.setDamage(RED_DAMAGE);
            bolt.setRed();
            bolt.shoot(look.x, look.y, look.z, 2.5F, 0F);
            player.level().addFreshEntity(bolt);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SHOOT,
                SoundSource.PLAYERS, 1.0F, 0.5F);
    }
}
