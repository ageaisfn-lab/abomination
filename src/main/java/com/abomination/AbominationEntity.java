package com.abomination;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.MobSpawnType;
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
import net.minecraft.world.phys.Vec3;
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
    private static final EntityDataAccessor<Boolean> MUTATED =
            SynchedEntityData.defineId(AbominationEntity.class, EntityDataSerializers.BOOLEAN);
    private String attack = "swipe";
    private int leapTicks;
    private int hordeTicks;
    private int hurtAnimCooldown;
    private ServerPlayer held;
    private int grabTicks;
    private int grabCooldown = 100;
    private int transformTicks;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(Component.literal("THE ABOMINATION"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private int cooldown;
    private int windup;
    private int boltCooldown;

    public AbominationEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 2000;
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
        if (!entityData.get(PHASE3) && getHealth() <= getMaxHealth() * 0.4F) startPhase3();
        if (transformTicks > 0) {
            if (--transformTicks == 30) entityData.set(MUTATED, true);
            holdStill();
            return;
        }
        if (getTarget() != null && transformTicks == 0 && ++hordeTicks >= 1200) {
            hordeTicks = 0;
            summonHorde();
        }
        if (hurtAnimCooldown > 0) hurtAnimCooldown--;
        if (leapTicks > 0) {
            if (--leapTicks < 32 && onGround() || leapTicks == 0) {
                leapTicks = 0;
                playSound(AbominationMod.sound("execute"), 2F, 0.8F);
                areaHit(4, 16, false);
            }
            return;
        }
        if (grabTicks > 0) {
            tickGrab();
            return;
        }
        if (grabCooldown > 0) grabCooldown--;
        if (cooldown > 0) cooldown--;
        if (boltCooldown > 0) boltCooldown--;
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
        if (cooldown == 0 && target != null && target.isAlive()) {
            double d = distanceToSqr(target);
            boolean p3 = entityData.get(PHASE3);
            if (boltCooldown == 0 && d > 64 && d < 3600 && !playerWithin(8) && hasLineOfSight(target)) {
                boltCooldown = 200; // 10 second cooldown
                begin("bolt", 14, 40);
            } else if (p3 && d > 36 && d < 400 && onGround()) {
                double dx = target.getX() - getX(), dz = target.getZ() - getZ();
                setDeltaMovement(dx * 0.11, 0.8, dz * 0.11);
                hasImpulse = true;
                leapTicks = 40;
                cooldown = 100;
                triggerAnim("attack", "leap");
                playSound(AbominationMod.sound("roar"), 2F, 1.2F);
            } else if (p3 && d < 100 && random.nextInt(3) == 0) {
                begin("soulwave", 24, 90);
            } else if (d < 8 && random.nextBoolean()) {
                begin("bite", 7, 30);
            } else if (d < 20) {
                if (random.nextInt(3) == 0) begin("stomp", 16, 70);
                else begin("swipe", 8, 35);
            }
        }
    }

    private void begin(String name, int delay, int wait) {
        attack = name;
        windup = delay;
        cooldown = entityData.get(PHASE3) ? wait * 2 / 3 : wait;
        triggerAnim("attack", name);
        playSound(name.equals("stomp") ? SoundEvents.WARDEN_ROAR : SoundEvents.WARDEN_ATTACK_IMPACT, 2F, 0.7F);
    }

    private boolean playerWithin(double radius) {
        for (Player p : level().players()) {
            if (!p.isSpectator() && p.isAlive() && distanceToSqr(p) < radius * radius) return true;
        }
        return false;
    }

    private void fireBolt() {
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || playerWithin(8)) return;
        AbominationBolt bolt = new AbominationBolt(AbominationMod.BOLT.get(), level());
        bolt.setOwner(this);
        bolt.setDamage(entityData.get(PHASE3) ? 20F : 15F);
        double sx = getX(), sy = getY() + 2.8, sz = getZ();
        bolt.setPos(sx, sy, sz);
        bolt.shoot(target.getX() - sx, target.getY(0.5) - sy, target.getZ() - sz, 3.5F, 0F);
        level().addFreshEntity(bolt);
        playSound(SoundEvents.WITHER_SHOOT, 3F, 0.6F);
    }

    private void areaHit(double radius, float damage, boolean jumpable) {
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius))) {
            if (jumpable && !p.onGround()) continue;
            if (deal(p, damage)) {
                p.push(0, 0.8, 0);
                p.hurtMarked = true;
            }
        }
    }

    private boolean deal(LivingEntity victim, float base) {
        // +25% on all attacks, and another +25% on top of that in phase III.
        float scale = entityData.get(PHASE3) ? 1.25F * 1.25F : 1.25F;
        return victim.hurt(damageSources().mobAttack(this), base * scale);
    }

    private void summonHorde() {
        ServerLevel server = (ServerLevel) level();
        int spawned = 0;
        for (int attempt = 0; attempt < 300 && spawned < 30; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = 3 + Math.sqrt(random.nextDouble()) * 37;
            BlockPos start = BlockPos.containing(getX() + Math.cos(angle) * radius, getY() + 8,
                    getZ() + Math.sin(angle) * radius);
            if (!server.isLoaded(start)) continue;
            for (int down = 0; down < 20; down++) {
                BlockPos pos = start.below(down);
                if (server.getBlockState(pos.below()).isFaceSturdy(server, pos.below(), Direction.UP)
                        && server.getBlockState(pos).getCollisionShape(server, pos).isEmpty()
                        && server.getBlockState(pos.above()).getCollisionShape(server, pos.above()).isEmpty()
                        && server.getFluidState(pos).isEmpty()) {
                    if (EntityType.ZOMBIE.spawn(server, pos, MobSpawnType.MOB_SUMMONED) != null) spawned++;
                    break;
                }
            }
        }
        playSound(AbominationMod.sound("roar"), 4F, 0.7F);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        spawnAtLocation(AbominationMod.CHESTPLATE.get());
    }

    private void holdStill() {
        getNavigation().stop();
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
    }

    private void startPhase3() {
        entityData.set(PHASE3, true);
        releaseGrab();
        windup = 0;
        leapTicks = 0;
        transformTicks = 60;
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.36);
        updateBar();
        triggerAnim("attack", "transform");
        playSound(AbominationMod.sound("transform"), 4F, 0.5F);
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
            playSound(AbominationMod.sound("roar"), 3F, 0.8F);
        }
        if (grabTicks == 0) {
            deal(held, 20);
            held.push(-Math.sin(yaw) * 1.5, 0.6, Math.cos(yaw) * 1.5);
            held.hurtMarked = true;
            playSound(AbominationMod.sound("execute"), 2F, 0.5F);
            cooldown = 40;
            releaseGrab();
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE3, false);
        entityData.define(MUTATED, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Phase3", entityData.get(PHASE3));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (transformTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide() && isAlive() && hurtAnimCooldown == 0) {
            triggerAnim("hurt", "flinch");
            hurtAnimCooldown = 15;
        }
        return hurt;
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= 60 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    private void strike() {
        ServerLevel server = (ServerLevel) level();
        if (attack.equals("stomp")) {
            playSound(AbominationMod.sound("execute"), 1.5F, 0.6F);
            areaHit(5, 18, false);
        } else if (attack.equals("soulwave")) {
            playSound(AbominationMod.sound("roar"), 3F, 0.8F);
            for (int i = 0; i < 90; i++) {
                double angle = Math.PI * 2 * i / 90;
                for (int r = 3; r <= 9; r += 3) {
                    server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(angle) * r,
                            getY() + 0.2, getZ() + Math.sin(angle) * r, 1, 0, 0, 0, 0);
                }
            }
            areaHit(9, 14, true);
        } else if (attack.equals("bolt")) {
            fireBolt();
        } else {
            LivingEntity target = getTarget();
            if (target != null && distanceToSqr(target) < 24) {
                deal(target, attack.equals("bite") ? 10 : 14);
            }
        }
    }

    @Override
    public void travel(Vec3 input) {
        super.travel(input);
        // Water normally slows land mobs to a crawl. Add back enough push to match his speed on land.
        if (isInWater() && !level().isClientSide() && isAlive() && transformTicks == 0) {
            float extra = getSpeed() * 0.44F - 0.02F;
            if (extra > 0) moveRelative(extra, input);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    public boolean isMutated() { return entityData.get(MUTATED); }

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
        entityData.set(MUTATED, tag.getBoolean("Phase3"));
        updateBar();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(AbominationMod.sound("step"), 1.5F, 0.6F);
    }

    @Override
    protected SoundEvent getAmbientSound() { return AbominationMod.sound("idle"); }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return AbominationMod.sound("hurt"); }

    @Override
    protected SoundEvent getDeathSound() { return AbominationMod.sound("death"); }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5,
                state -> state.setAndContinue(isDeadOrDying() ? DEATH
                        : !state.isMoving() ? IDLE : entityData.get(PHASE3) ? RUN : WALK)));
        controllers.add(new AnimationController<>(this, "hurt", 1, state -> PlayState.STOP)
                .triggerableAnim("flinch", RawAnimation.begin().thenPlay("flinch")));
        controllers.add(new AnimationController<>(this, "extra", 5, state -> isMutated() && isAlive()
                ? state.setAndContinue(RawAnimation.begin().thenLoop("writhe")) : PlayState.STOP));
        controllers.add(new AnimationController<>(this, "attack", 2, state -> PlayState.STOP)
                .triggerableAnim("swipe", SWIPE)
                .triggerableAnim("bite", RawAnimation.begin().thenPlay("bite"))
                .triggerableAnim("soulwave", RawAnimation.begin().thenPlay("soulwave"))
                .triggerableAnim("bolt", RawAnimation.begin().thenPlay("soulwave"))
                .triggerableAnim("leap", RawAnimation.begin().thenPlay("leap"))
                .triggerableAnim("stomp", STOMP)
                .triggerableAnim("grab", RawAnimation.begin().thenPlayAndHold("grab"))
                .triggerableAnim("execute", RawAnimation.begin().thenPlay("execute"))
                .triggerableAnim("transform", RawAnimation.begin().thenPlay("transform")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
