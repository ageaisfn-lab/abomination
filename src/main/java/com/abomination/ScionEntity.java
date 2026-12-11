package com.abomination;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Shared base for the three Scions: smaller versions of the Abomination that reuse its animations (the Brute has its own model).
 * Each Scion is a Monster, so it spawns, targets players and despawns like a normal hostile mob.
 */
public abstract class ScionEntity extends Monster implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int hurtAnimCooldown;

    protected ScionEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 20;
    }

    /** The texture this Scion is drawn with (client side). */
    public abstract ResourceLocation texture();

    /** The geo model this Scion is drawn with. Scions without their own model borrow the boss's. */
    public ResourceLocation model() {
        return new ResourceLocation(AbominationMod.ID, "geo/entity/abomination.geo.json");
    }

    /** True if this Scion should play the fast "run" animation instead of "walk". */
    protected boolean running() { return false; }

    protected static AttributeSupplier.Builder scionAttributes(double health, double speed) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.FOLLOW_RANGE, 40);
    }

    /**
     * Natural spawn rules: the normal hostile mob rules (dark enough, solid ground, not Peaceful), but only at night,
     * and never on mushroom fields or in the deep dark (where zombies cannot spawn either).
     */
    public static boolean checkScionSpawn(EntityType<? extends Monster> type, ServerLevelAccessor level,
            MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (reason == MobSpawnType.NATURAL) {
            long time = level.dayTime() % 24000L;
            if (time < 12542L || time > 23459L) return false; // same window in which monsters spawn outdoors
            if (level.getBiome(pos).is(Biomes.MUSHROOM_FIELDS) || level.getBiome(pos).is(Biomes.DEEP_DARK)) return false;
        }
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (hurtAnimCooldown > 0) hurtAnimCooldown--;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide() && isAlive() && hurtAnimCooldown == 0) {
            triggerAnim("hurt", "flinch");
            hurtAnimCooldown = 15;
        }
        return hurt;
    }

    /** Lets the death animation play out (the Abomination does the same). */
    @Override
    protected void tickDeath() {
        if (++deathTime >= 60 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.ZOMBIE_STEP, 0.15F, 1.0F);
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.ZOMBIE_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ZOMBIE_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.ZOMBIE_DEATH; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5,
                state -> state.setAndContinue(isDeadOrDying() ? DEATH
                        : !state.isMoving() ? IDLE : running() ? RUN : WALK)));
        controllers.add(new AnimationController<>(this, "hurt", 1, state -> PlayState.STOP)
                .triggerableAnim("flinch", RawAnimation.begin().thenPlay("flinch")));
        controllers.add(new AnimationController<>(this, "attack", 2, state -> PlayState.STOP)
                .triggerableAnim("soulwave", RawAnimation.begin().thenPlay("soulwave"))
                .triggerableAnim("stomp", RawAnimation.begin().thenPlay("stomp"))
                .triggerableAnim("grab", RawAnimation.begin().thenPlayAndHold("grab"))
                .triggerableAnim("execute", RawAnimation.begin().thenPlay("execute")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
