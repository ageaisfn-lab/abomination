package com.abomination;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * Brute Hammer combined with the Orb of the Brute. Right click sets off the Abomination's blue
 * soul fire explosion: 25 damage to every mob within 5 blocks, 60 second cooldown.
 * Players, allies and pets are never hit. Melee damage and unbreakability match the Brute Hammer.
 */
public class UpgradedBruteHammer extends BruteHammer {
    private static final double RADIUS = 5;
    private static final float DAMAGE = 25F;

    @Override
    protected int cooldownTicks() { return 1200; } // 60 seconds

    @Override
    protected void slam(Player player, ServerLevel level) {
        double x = player.getX(), y = player.getY(), z = player.getZ();
        level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2.0F, 0.6F);
        level.playSound(null, x, y, z, SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 1.0F, 0.8F);
        for (int i = 0; i < 60; i++) {
            double angle = Math.PI * 2 * i / 60;
            for (double r = 1.5; r <= RADIUS; r += 1.75) {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(angle) * r, y + 0.2,
                        z + Math.sin(angle) * r, 1, 0, 0, 0, 0);
            }
        }
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 1, z, 150, 0.5, 0.5, 0.5, 0.25);
        level.sendParticles(ParticleTypes.SOUL, x, y + 0.5, z, 30, 2, 0.5, 2, 0.05);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RADIUS),
                m -> m.isAlive() && !isProtected(player, m))) {
            if (mob.distanceToSqr(player) > RADIUS * RADIUS) continue;
            if (mob.hurt(level.damageSources().playerAttack(player), DAMAGE)) {
                mob.push(0, 0.8, 0);
                mob.hurtMarked = true;
            }
        }
    }
}
