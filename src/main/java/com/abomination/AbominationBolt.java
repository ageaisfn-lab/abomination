package com.abomination;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Fast green bolt fired by the Abomination. It is drawn with particles, so it needs no model. */
public class AbominationBolt extends Projectile {
    private static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.2F, 1.0F, 0.25F), 2.5F);
    private float damage = 15F;

    public AbominationBolt(EntityType<? extends AbominationBolt> type, Level level) {
        super(type, level);
    }

    public void setDamage(float damage) { this.damage = damage; }

    @Override
    protected void defineSynchedData() { }

    @Override
    protected boolean canHitEntity(Entity entity) {
        // Passes through his own zombies and other monsters, hits players and everything else.
        return super.canHitEntity(entity) && !(entity instanceof Monster);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        if (level().isClientSide()) {
            for (int i = 0; i < 6; i++) {
                double t = i / 6.0;
                level().addParticle(GREEN, getX() - motion.x * t, getY() - motion.y * t, getZ() - motion.z * t, 0, 0, 0);
            }
            level().addParticle(ParticleTypes.HAPPY_VILLAGER, getX(), getY(), getZ(), 0, 0, 0);
        } else {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) onHit(hit);
            if (isRemoved()) return;
            if (tickCount > 40) { discard(); return; }
        }
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity owner = getOwner();
        result.getEntity().hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity le ? le : null), damage);
        impact();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        impact();
    }

    private void impact() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(), getZ(), 40, 0.6, 0.6, 0.6, 0.2);
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.5F, 0.6F);
        }
        discard();
    }
}
