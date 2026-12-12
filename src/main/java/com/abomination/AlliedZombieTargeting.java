package com.abomination;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Makes ordinary hostile mobs acquire summoned allied zombies as targets.
 *
 * This is intentionally handled on the server during the living tick instead
 * of relying on each vanilla mob's built-in target goals: many of those goals
 * only look for players or selected vanilla entity types. Reasserting the
 * target also prevents a vanilla target goal from immediately clearing a
 * custom CREATURE-category zombie as an invalid target.
 */
@Mod.EventBusSubscriber(modid = AbominationMod.ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AlliedZombieTargeting {
    private AlliedZombieTargeting() {}

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof Monster hostile)
                || entity.level().isClientSide()
                || !hostile.isAlive()) {
            return;
        }

        // Leave the mod's boss/scion combat behavior untouched.
        if (hostile instanceof AbominationEntity || hostile instanceof ScionEntity) {
            return;
        }

        // Run every tick so vanilla target goals cannot continually clear the
        // custom entity target between checks.
        double followRange = hostile.getAttributeValue(Attributes.FOLLOW_RANGE);
        if (followRange <= 0.0D) followRange = 16.0D;
        double range = Math.min(followRange, 32.0D);

        AllyZombie nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (AllyZombie ally : hostile.level().getEntitiesOfClass(
                AllyZombie.class,
                hostile.getBoundingBox().inflate(range),
                AllyZombie::isAlive)) {
            // Do not use hostile.canAttack here: vanilla targetability checks
            // can reject custom CREATURE-category/tamed entities even though
            // they are valid and damageable combat targets.
            if (hostile.isAlliedTo(ally) || ally.isInvulnerable()) continue;

            double distance = hostile.distanceToSqr(ally);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = ally;
            }
        }

        if (nearest == null) return;

        LivingEntity currentTarget = hostile.getTarget();
        if (currentTarget == null
                || !currentTarget.isAlive()
                || currentTarget instanceof net.minecraft.world.entity.player.Player
                || nearestDistance < hostile.distanceToSqr(currentTarget)) {
            hostile.setTarget(nearest);
        }
    }
}
