package com.abomination;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.EnumSet;

/**
 * Scion of the Brute. It has the Abomination's ground slam (stomp) and its grab, with the same damage,
 * wind-ups and durations but half the cooldowns.
 */
public class ScionBrute extends ScionEntity {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(AbominationMod.ID, "textures/entity/abomination_scion_brute.png");

    // Boss values (phase I) -> Scion values. Cooldowns are halved.
    private static final int STOMP_WINDUP = 16;
    private static final int STOMP_COOLDOWN = 35;     // boss: 70
    private static final int GRAB_COOLDOWN = 200;     // boss: 400
    private static final int GRAB_DURATION = 50;
    private static final int AFTER_GRAB_COOLDOWN = 20; // boss: 40
    /** The boss deals +25% on all of its attacks; the Scion copies that so the hits match. */
    private static final float DAMAGE_SCALE = 1.25F;

    private int cooldown;
    private int windup;
    private int grabTicks;
    private int grabCooldown = 50; // boss starts at 100
    private ServerPlayer held;

    public ScionBrute(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return scionAttributes(1000, 0.26)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    public ResourceLocation model() {
        return new ResourceLocation(AbominationMod.ID, "geo/entity/abomination_scion_brute.geo.json");
    }

    @Override
    public ResourceLocation texture() { return TEXTURE; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            protected void checkAndPerformAttack(LivingEntity enemy, double distanceSqr) {
                // Only chases. The damage comes from the slam and the grab (see customServerAiStep).
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!isAlive()) return;
        if (grabTicks > 0) {
            tickGrab();
            return;
        }
        if (grabCooldown > 0) grabCooldown--;
        if (cooldown > 0) cooldown--;
        if (windup > 0) {
            if (--windup == 0) stomp();
            return;
        }
        LivingEntity target = getTarget();
        if (grabCooldown == 0 && cooldown == 0 && target instanceof ServerPlayer player && player.isAlive()
                && !player.isCreative() && !player.isSpectator() && distanceToSqr(player) < 36) {
            held = player;
            player.stopRiding();
            grabTicks = GRAB_DURATION;
            grabCooldown = GRAB_COOLDOWN;
            triggerAnim("attack", "grab");
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.5F, 0.8F);
            return;
        }
        if (cooldown == 0 && target != null && target.isAlive() && distanceToSqr(target) < 45) {
            windup = STOMP_WINDUP;
            cooldown = STOMP_COOLDOWN;
            triggerAnim("attack", "stomp");
            playSound(SoundEvents.WARDEN_ROAR, 1.5F, 0.9F);
        }
    }

    private void stomp() {
        playSound(AbominationMod.sound("execute"), 1.2F, 0.8F);
        // Include summoned allied zombies in the Brute's stomp radius.
        for (LivingEntity victim : level().getEntitiesOfClass(
                LivingEntity.class, getBoundingBox().inflate(7),
                e -> e instanceof Player || e instanceof AllyZombie)) {
            if (victim instanceof Player player
                    && (player.isCreative() || player.isSpectator())) continue;
            if (deal(victim, 18)) {
                victim.push(0, 0.8, 0);
                victim.hurtMarked = true;
            }
        }
    }

    private boolean deal(LivingEntity victim, float base) {
        return victim.hurt(damageSources().mobAttack(this), base * DAMAGE_SCALE);
    }

    private void holdStill() {
        getNavigation().stop();
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
    }

    private void releaseGrab() {
        held = null;
        grabTicks = 0;
    }

    private void tickGrab() {
        if (held == null || !held.isAlive() || held.hasDisconnected() || held.isCreative()
                || held.isSpectator() || held.level() != level()) {
            releaseGrab();
            return;
        }
        holdStill();
        grabTicks--;
        double yaw = Math.toRadians(yBodyRot);
        held.connection.teleport(getX() - Math.sin(yaw) * 2.6, getY() + 2.6, getZ() + Math.cos(yaw) * 2.6,
                held.getYRot(), held.getXRot(), EnumSet.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT));
        held.fallDistance = 0;
        if (grabTicks == 15) {
            triggerAnim("attack", "execute");
            playSound(AbominationMod.sound("roar"), 2F, 1.0F);
        }
        if (grabTicks == 0) {
            deal(held, 20);
            held.push(-Math.sin(yaw) * 1.5, 0.6, Math.cos(yaw) * 1.5);
            held.hurtMarked = true;
            playSound(AbominationMod.sound("execute"), 1.5F, 0.7F);
            cooldown = AFTER_GRAB_COOLDOWN;
            releaseGrab();
        }
    }

    @Override
    public void die(DamageSource source) {
        releaseGrab(); // never leave a player hanging in mid-air
        super.die(source);
    }
}
