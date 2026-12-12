package com.abomination;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Scion of the Horde. It has the Abomination's "summon zombies" ability: up to 30 zombies per cast,
 * every 15 seconds while it has a target, but never more than 120 of its zombies alive at once.
 */
public class ScionHorde extends ScionEntity {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(AbominationMod.ID, "textures/entity/abomination_scion_horde.png");
    private static final int SUMMON_COOLDOWN = 300; // 15 seconds (boss: 60 seconds)
    private static final int ZOMBIES_PER_CAST = 30; // same as the boss
    private static final int ZOMBIE_CAP = 120;
    private static final int RETRY_DELAY = 40;      // if nothing could be spawned, try again after 2 seconds

    private int summonTicks;
    private int meleeAttackCooldown;
    private static final int MELEE_ATTACK_COOLDOWN = 100; // 5 seconds at 20 ticks per second
    private static final double MELEE_ATTACK_RANGE_SQR = 3.5D * 3.5D;

    public ScionHorde(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return scionAttributes(700, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 12.0D);
    }

    @Override
    public ResourceLocation model() {
        return new ResourceLocation(AbominationMod.ID, "geo/entity/abomination_scion_horde.geo.json");
    }

    @Override
    public ResourceLocation texture() { return TEXTURE; }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            protected void checkAndPerformAttack(LivingEntity enemy, double distanceSqr) {
                // Only walks toward its target. Its power is the zombies it summons.
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (meleeAttackCooldown > 0) meleeAttackCooldown--;
        LivingEntity target = getTarget();
        if (isAlive() && target != null && target.isAlive()
                && distanceToSqr(target) <= MELEE_ATTACK_RANGE_SQR && meleeAttackCooldown <= 0) {
            swing(InteractionHand.MAIN_HAND);
            doHurtTarget(target); // 12 damage from this Scion's ATTACK_DAMAGE attribute
            meleeAttackCooldown = MELEE_ATTACK_COOLDOWN;
        }
        if (!isAlive() || getTarget() == null) return;
        if (summonTicks < SUMMON_COOLDOWN) summonTicks++;
        if (summonTicks >= SUMMON_COOLDOWN) {
            // At the cap (or no room) the timer stays ready and it tries again shortly.
            summonTicks = summonHorde() ? 0 : SUMMON_COOLDOWN - RETRY_DELAY;
        }
    }

    /** Every zombie this Scion summons carries this tag, so they can be counted for the cap. */
    private String minionTag() { return "scion_horde_" + getUUID(); }

    private int countMinions(ServerLevel server) {
        String tag = minionTag();
        return server.getEntitiesOfClass(Zombie.class, getBoundingBox().inflate(160), z -> z.isAlive() && z.getTags().contains(tag)).size();
    }

    /** Returns true if at least one zombie was summoned. */
    private boolean summonHorde() {
        ServerLevel server = (ServerLevel) level();
        int toSpawn = Math.min(ZOMBIES_PER_CAST, ZOMBIE_CAP - countMinions(server));
        if (toSpawn <= 0) return false;
        String tag = minionTag();
        int spawned = 0;
        for (int attempt = 0; attempt < toSpawn * 10 && spawned < toSpawn; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = 3 + Math.sqrt(random.nextDouble()) * 37; // same ring as the boss: 3 to 40 blocks
            BlockPos start = BlockPos.containing(getX() + Math.cos(angle) * radius, getBlockY() + 4,
                    getZ() + Math.sin(angle) * radius);
            if (!server.isLoaded(start)) continue;
            for (int down = 0; down < 12; down++) {
                BlockPos pos = start.below(down);
                if (server.getBlockState(pos.below()).isFaceSturdy(server, pos.below(), Direction.UP)
                        && server.getBlockState(pos).getCollisionShape(server, pos).isEmpty()
                        && server.getBlockState(pos.above()).getCollisionShape(server, pos.above()).isEmpty()
                        && server.getFluidState(pos).isEmpty()) {
                    Zombie zombie = EntityType.ZOMBIE.spawn(server, pos, MobSpawnType.MOB_SUMMONED);
                    if (zombie != null) {
                        zombie.addTag(tag);
                        spawned++;
                    }
                    break;
                }
            }
        }
        if (spawned > 0) {
            triggerAnim("attack", "soulwave");
            playSound(AbominationMod.sound("roar"), 3F, 1.1F);
        }
        return spawned > 0;
    }
}
