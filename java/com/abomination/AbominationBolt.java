package com.abomination;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * Fast bolt fired by the Abomination. It is drawn with particles, so it needs no model.
 * Normal bolts are green. The phase IV bolts are red and home in on their target.
 */
public class AbominationBolt extends Projectile {
    private static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.2F, 1.0F, 0.25F), 2.5F);
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0F, 0.08F, 0.08F), 2.5F);
    private static final EntityDataAccessor<Boolean> HOMING =
            SynchedEntityData.defineId(AbominationBolt.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RED_STRAIGHT =
            SynchedEntityData.defineId(AbominationBolt.class, EntityDataSerializers.BOOLEAN);
    private static final int HOMING_LIFETIME = 140;

    private float damage = 15F;
    private UUID targetId;

    public AbominationBolt(EntityType<? extends AbominationBolt> type, Level level) {
        super(type, level);
    }

    public void setDamage(float damage) { this.damage = damage; }

    /** Makes this a red phase IV bolt that steers toward the given target. */
    public void setHoming(LivingEntity target) {
        entityData.set(HOMING, true);
        targetId = target.getUUID();
    }

    public boolean isHoming() { return entityData.get(HOMING); }

    /** A red bolt that flies straight, fired by the Upgraded Spitter Sword. */
    public void setRed() { entityData.set(RED_STRAIGHT, true); }

    private boolean isRed() { return isHoming() || entityData.get(RED_STRAIGHT); }

    @Override
    protected void defineSynchedData() {
        entityData.define(HOMING, false);
        entityData.define(RED_STRAIGHT, false);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        Entity owner = getOwner();
        if (owner instanceof Player shooter) {
            // Fired from the Spitter Sword: hits mobs, but never the shooter, their allies or pets.
            if (!super.canHitEntity(entity) || entity == shooter || entity.isAlliedTo(shooter)) return false;
            if (entity instanceof TamableAnimal pet && pet.isTame()) return false;
            return !(entity instanceof Player other) || shooter.canHarmPlayer(other);
        }
        // Passes through his own zombies and other monsters, hits players and everything else.
        return super.canHitEntity(entity) && !(entity instanceof Monster);
    }

    private void steer() {
        if (targetId == null || !(level() instanceof ServerLevel server)) return;
        Entity target = server.getEntity(targetId);
        if (target == null || !target.isAlive()) return;
        Vec3 motion = getDeltaMovement();
        double speed = Math.max(motion.length(), 0.1);
        Vec3 want = target.getBoundingBox().getCenter().subtract(position()).normalize();
        Vec3 turned = motion.normalize().scale(0.75).add(want.scale(0.25)).normalize().scale(speed);
        setDeltaMovement(turned);
        hasImpulse = true;
    }

    @Override
    public void tick() {
        super.tick();
        boolean homing = isHoming();
        DustParticleOptions dust = isRed() ? RED : GREEN;
        if (!level().isClientSide() && homing) steer();
        Vec3 motion = getDeltaMovement();
        if (level().isClientSide()) {
            for (int i = 0; i < 6; i++) {
                double t = i / 6.0;
                level().addParticle(dust, getX() - motion.x * t, getY() - motion.y * t, getZ() - motion.z * t, 0, 0, 0);
            }
            level().addParticle(isRed() ? ParticleTypes.FLAME : ParticleTypes.HAPPY_VILLAGER, getX(), getY(), getZ(), 0, 0, 0);
        } else {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) onHit(hit);
            if (isRemoved()) return;
            if (tickCount > (homing ? HOMING_LIFETIME : 40)) { discard(); return; }
        }
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity owner = getOwner();
        // Both twin bolts must count: without this, hit immunity swallows the second one.
        if (entityData.get(RED_STRAIGHT)) result.getEntity().invulnerableTime = 0;
        result.getEntity().hurt(owner instanceof Player shooter ? damageSources().thrown(this, shooter)
                : damageSources().mobProjectile(this, owner instanceof LivingEntity le ? le : null), damage);
        impact();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        impact();
    }

    private void impact() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(isRed() ? ParticleTypes.FLAME : ParticleTypes.HAPPY_VILLAGER,
                    getX(), getY(), getZ(), 40, 0.6, 0.6, 0.6, 0.2);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.5F, 0.6F);
        }
        discard();
    }
}
