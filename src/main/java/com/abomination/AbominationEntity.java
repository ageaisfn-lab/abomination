package com.abomination;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.RelativeMovement;
import java.util.EnumSet;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class AbominationEntity extends Monster implements GeoEntity {
    // Vanilla caps max health at 1024, so 1000 HP taking 40% damage equals 2500 effective HP.
    private static final float DAMAGE_TAKEN = 0.4F;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation SWIPE = RawAnimation.begin().thenPlay("swipe");
    private static final RawAnimation STOMP = RawAnimation.begin().thenPlay("stomp");

    private static final EntityDataAccessor<Boolean> PHASE3 =
            SynchedEntityData.defineId(AbominationEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private ServerPlayer held;
    private int grabTicks;
    private int grabCooldown = 100;
    private int transformTicks;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(Component.literal("THE ABOMINATION"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private int cooldown;
    private int windup;
    private boolean stomping;

    public AbominationEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 500;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            protected void checkAndPerformAttack(LivingEntity enemy, double distanceSqr) {
                // Damage is timed with the animations in customServerAiStep.
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        // 3 effective HP per second
        if (tickCount % 20 == 0 && isAlive()) heal(3 * DAMAGE_TAKEN);
        if (!isAlive()) return;
        if (!entityData.get(PHASE3) && getHealth() <= getMaxHealth() * 0.3F) startPhase3();
        if (transformTicks > 0) {
            transformTicks--;
            holdStill();
            return;
        }
        if (grabTicks > 0) {
            tickGrab();
            return;
        }
        if (grabCooldown > 0) grabCooldown--;
        if (cooldown > 0) cooldown--;
        if (windup > 0) {
            if (--windup == 0) strike();
            return;
        }
        LivingEntity target = getTarget();
        if (grabCooldown == 0 && cooldown == 0 && target instanceof ServerPlayer player && player.isAlive()
                && !player.isCreative() && !player.isSpectator() && distanceToSqr(player) < 16) {
            held = player;
            player.stopRiding();
            grabTicks = 50;
            grabCooldown = entityData.get(PHASE3) ? 240 : 400;
            triggerAnim("attack", "grab");
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2F, 0.6F);
            return;
        }
        if (cooldown == 0 && target != null && target.isAlive() && distanceToSqr(target) < 20) {
            stomping = random.nextInt(3) == 0;
            triggerAnim("attack", stomping ? "stomp" : "swipe");
            playSound(stomping ? SoundEvents.WARDEN_ROAR : SoundEvents.WARDEN_ATTACK_IMPACT, 2F, 0.7F);
            windup = stomping ? 16 : 8;
            cooldown = (stomping ? 70 : 35) * (entityData.get(PHASE3) ? 2 : 3) / 3;
        }
    }

    private void holdStill() {
        getNavigation().stop();
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
    }

    private void startPhase3() {
        entityData.set(PHASE3, true);
        releaseGrab();
        windup = 0;
        transformTicks = 60;
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.36);
        updateBar();
        triggerAnim("attack", "transform");
        playSound(SoundEvents.WARDEN_ROAR, 4F, 0.5F);
        ((ServerLevel) level()).sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2, getZ(), 150, 1.5, 2, 1.5, 0.1);
    }

    private void updateBar() {
        if (!entityData.get(PHASE3)) return;
        bar.setColor(BossEvent.BossBarColor.PURPLE);
        bar.setName(Component.literal("THE ABOMINATION - PHASE III"));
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
        held.connection.teleport(getX() - Math.sin(yaw) * 2.2, getY() + 1.8, getZ() + Math.cos(yaw) * 2.2,
                held.getYRot(), held.getXRot(), EnumSet.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT));
        held.fallDistance = 0;
        if (grabTicks == 15) {
            triggerAnim("attack", "execute");
            playSound(SoundEvents.WARDEN_ROAR, 3F, 0.8F);
        }
        if (grabTicks == 0) {
            held.hurt(damageSources().mobAttack(this), 20);
            held.push(-Math.sin(yaw) * 1.5, 0.6, Math.cos(yaw) * 1.5);
            held.hurtMarked = true;
            playSound(SoundEvents.GENERIC_EXPLODE, 2F, 0.5F);
            cooldown = 40;
            releaseGrab();
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE3, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Phase3", entityData.get(PHASE3));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (transformTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurt(source, amount);
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= 60 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    private void strike() {
        if (stomping) {
            playSound(SoundEvents.GENERIC_EXPLODE, 1.5F, 0.6F);
            for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(5))) {
                if (p.hurt(damageSources().mobAttack(this), 18)) {
                    p.push(0, 0.8, 0);
                    p.hurtMarked = true;
                }
            }
        } else {
            LivingEntity target = getTarget();
            if (target != null && distanceToSqr(target) < 24) doHurtTarget(target);
        }
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        super.actuallyHurt(source, amount * DAMAGE_TAKEN);
    }

    @Override
    public void checkDespawn() {
        boolean playerNear = level().players().stream()
                .anyMatch(p -> !p.isSpectator() && p.distanceToSqr(this) <= 200 * 200);
        if (!playerNear || level().getDifficulty() == Difficulty.PEACEFUL) discard();
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE3, tag.getBoolean("Phase3"));
        updateBar();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.RAVAGER_STEP, 1.5F, 0.6F);
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.WARDEN_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WARDEN_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.WARDEN_DEATH; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5,
                state -> state.setAndContinue(isDeadOrDying() ? DEATH
                        : !state.isMoving() ? IDLE : entityData.get(PHASE3) ? RUN : WALK)));
        controllers.add(new AnimationController<>(this, "attack", 2, state -> PlayState.STOP)
                .triggerableAnim("swipe", SWIPE)
                .triggerableAnim("stomp", STOMP)
                .triggerableAnim("grab", RawAnimation.begin().thenPlayAndHold("grab"))
                .triggerableAnim("execute", RawAnimation.begin().thenPlay("execute"))
                .triggerableAnim("transform", RawAnimation.begin().thenPlay("transform")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
