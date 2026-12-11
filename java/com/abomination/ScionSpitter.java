package com.abomination;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Scion of the Spitter. Its only attack is the Abomination's green bolt (same damage and speed), fired every
 * 4 seconds while it runs away from the player.
 */
public class ScionSpitter extends ScionEntity {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(AbominationMod.ID, "textures/entity/abomination_scion_spitter.png");
    private static final int BOLT_COOLDOWN = 80; // 4 seconds
    private static final int WINDUP = 14;        // same wind-up as the boss's bolt
    private static final float BOLT_DAMAGE = 15F; // the boss's normal green bolt
    private static final double FLEE_DISTANCE = 14;
    private static final double SHOOT_RANGE = 40;

    private int boltCooldown;
    private int windup;

    public ScionSpitter(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return scionAttributes(500, 0.25);
    }

    @Override
    public ResourceLocation model() {
        return new ResourceLocation(AbominationMod.ID, "geo/entity/abomination_scion_spitter.geo.json");
    }

    @Override
    public ResourceLocation texture() { return TEXTURE; }

    @Override
    protected boolean running() { return true; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new KeepAwayGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!isAlive()) return;
        if (boltCooldown > 0) boltCooldown--;
        if (windup > 0) {
            if (--windup == 0) fireBolt();
            return;
        }
        LivingEntity target = getTarget();
        if (boltCooldown == 0 && target != null && target.isAlive()
                && distanceToSqr(target) < SHOOT_RANGE * SHOOT_RANGE && hasLineOfSight(target)) {
            boltCooldown = BOLT_COOLDOWN; // counted from the start of the cast, like the boss
            windup = WINDUP;
            triggerAnim("attack", "soulwave");
        }
    }

    private void fireBolt() {
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) return;
        double sx = getX(), sy = getEyeY() - 0.1, sz = getZ();
        Vec3 aim = new Vec3(target.getX() - sx, target.getY(0.5) - sy, target.getZ() - sz);
        AbominationBolt bolt = new AbominationBolt(AbominationMod.BOLT.get(), level());
        bolt.setOwner(this);
        bolt.setPos(sx, sy, sz);
        bolt.setDamage(BOLT_DAMAGE);
        bolt.shoot(aim.x, aim.y, aim.z, 3.5F, 0F);
        level().addFreshEntity(bolt);
        playSound(SoundEvents.WITHER_SHOOT, 1.5F, 0.6F);
    }

    /** Backs away when the target gets close, closes in when it is far, and otherwise holds its ground. */
    private static class KeepAwayGoal extends Goal {
        private final ScionSpitter mob;
        private int repath;

        KeepAwayGoal(ScionSpitter mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse() { return canUse(); }

        @Override
        public void start() { repath = 0; }

        @Override
        public void stop() { mob.getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            mob.getLookControl().setLookAt(target, 30, 30);
            if (--repath > 0) return;
            repath = 6;
            double distance = mob.distanceTo(target);
            if (distance < FLEE_DISTANCE) {
                Vec3 away = DefaultRandomPos.getPosAway(mob, 16, 7, target.position());
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.25);
                else mob.getNavigation().stop(); // cornered
            } else if (distance > 24) {
                mob.getNavigation().moveTo(target, 1.0);
            } else {
                mob.getNavigation().stop();
            }
        }
    }
}
