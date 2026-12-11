package com.abomination;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;

import java.util.EnumSet;

/**
 * A zombie summoned by the Totem of the Undying. It behaves like a tamed wolf: it follows its owner,
 * attacks whatever the owner attacks or is attacked by, and teleports to the owner when 30 blocks away.
 * It never despawns, and once killed it is gone for good.
 */
public class AllyZombie extends TamableAnimal {
    private static final double TELEPORT_DISTANCE = 30;

    public AllyZombie(EntityType<? extends AllyZombie> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    /** Spawns allied zombies in a ring around the owner. */
    public static void summon(Player owner, int count) {
        summon(owner, AbominationMod.ALLY_ZOMBIE.get(), count);
    }

    /** Same, for any kind of allied zombie. */
    public static void summon(Player owner, EntityType<? extends AllyZombie> type, int count) {
        ServerLevel level = (ServerLevel) owner.level();
        double offset = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            AllyZombie zombie = type.create(level);
            if (zombie == null) continue;
            double angle = offset + Math.PI * 2 * i / count;
            zombie.moveTo(owner.getX() + Math.cos(angle) * 2.5, owner.getY(), owner.getZ() + Math.sin(angle) * 2.5,
                    level.random.nextFloat() * 360F, 0F);
            if (!level.noCollision(zombie)) { // no room in that spot, so spawn on top of the owner instead
                zombie.moveTo(owner.getX(), owner.getY(), owner.getZ(), level.random.nextFloat() * 360F, 0F);
            }
            zombie.setTame(true);
            zombie.setOwnerUUID(owner.getUUID());
            zombie.setPersistenceRequired();
            level.addFreshEntity(zombie);
            level.sendParticles(ParticleTypes.SOUL, zombie.getX(), zombie.getY() + 1, zombie.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
        }
    }

    /** How many allied zombies belonging to this player are nearby. */
    public static int countOwned(ServerPlayer owner) {
        return owner.serverLevel().getEntities(AbominationMod.ALLY_ZOMBIE.get(), owner.getBoundingBox().inflate(128),
                z -> owner.getUUID().equals(z.getOwnerUUID())).size();
    }

    /** Same numbers as a normal zombie, except health, which is 20. */
    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 3)
                .add(Attributes.ARMOR, 2)
                .add(Attributes.FOLLOW_RANGE, 35);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(3, new FollowOwnerGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
    }

    private boolean sameTeam(LivingEntity other) {
        if (other == null) return false;
        if (other.getUUID().equals(getOwnerUUID())) return true;
        return other instanceof TamableAnimal pet && pet.isTame() && getOwnerUUID() != null
                && getOwnerUUID().equals(pet.getOwnerUUID());
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (sameTeam(target)) return false;
        return !(target instanceof Player other && owner instanceof Player me && !me.canHarmPlayer(other));
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (sameTeam(target)) return; // never turn on the owner or the owner's other pets
        super.setTarget(target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide() && tickCount % 10 == 0) {
            LivingEntity owner = getOwner();
            if (owner != null && owner.level() == level() && distanceToSqr(owner) >= TELEPORT_DISTANCE * TELEPORT_DISTANCE) {
                teleportToOwner(owner);
            }
        }
    }

    private void teleportToOwner(LivingEntity owner) {
        for (int i = 0; i < 12; i++) {
            int x = owner.getBlockX() + random.nextIntBetweenInclusive(-3, 3);
            int y = owner.getBlockY() + random.nextIntBetweenInclusive(-1, 1);
            int z = owner.getBlockZ() + random.nextIntBetweenInclusive(-3, 3);
            if (Math.abs(x - owner.getBlockX()) < 2 && Math.abs(z - owner.getBlockZ()) < 2) continue;
            BlockPos below = new BlockPos(x, y - 1, z);
            if (!level().getBlockState(below).isFaceSturdy(level(), below, Direction.UP)) continue;
            double px = x + 0.5, pz = z + 0.5;
            if (!level().noCollision(this, getBoundingBox().move(px - getX(), y - getY(), pz - getZ()))) continue;
            moveTo(px, y, pz, getYRot(), getXRot());
            getNavigation().stop();
            setTarget(null);
            return;
        }
        moveTo(owner.getX(), owner.getY(), owner.getZ(), getYRot(), getXRot());
        getNavigation().stop();
    }

    /** Runs toward the owner whenever he is more than 6 blocks away, and stops at 3. */
    private static class FollowOwnerGoal extends Goal {
        private final AllyZombie zombie;
        private int recalc;

        FollowOwnerGoal(AllyZombie zombie) {
            this.zombie = zombie;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity owner = zombie.getOwner();
            return owner != null && !owner.isSpectator() && zombie.distanceToSqr(owner) > 36;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity owner = zombie.getOwner();
            return owner != null && !owner.isSpectator() && zombie.distanceToSqr(owner) > 9;
        }

        @Override
        public void start() { recalc = 0; }

        @Override
        public void stop() { zombie.getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity owner = zombie.getOwner();
            if (owner == null) return;
            zombie.getLookControl().setLookAt(owner, 10, zombie.getMaxHeadXRot());
            if (--recalc <= 0) {
                recalc = adjustedTickDelay(10);
                zombie.getNavigation().moveTo(owner, 1.2);
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public boolean isFood(net.minecraft.world.item.ItemStack stack) { return false; }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return null; }

    @Override
    public MobType getMobType() { return MobType.UNDEAD; }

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
}
