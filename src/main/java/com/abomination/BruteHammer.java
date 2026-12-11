package com.abomination;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Axe-based hammer: 16 damage (1 base + 4 netherite tier + 11) at netherite axe swing speed.
 * Right click does the Abomination's ground slam (radius 5, 18 damage, thrown upward) around you.
 * It only hurts mobs: players, your allied zombies and other tamed animals are never hit. 30 second cooldown.
 */
public class BruteHammer extends AxeItem {
    private static final int COOLDOWN_TICKS = 600; // 30 seconds
    private static final double RADIUS = 5;        // the boss's stomp radius
    private static final float DAMAGE = 18F;       // the boss's stomp damage

    public BruteHammer() {
        super(Tiers.NETHERITE, 11, -3.0F, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
    }

    // Unbreakable, like the rest of the Abomination gear.
    @Override public boolean canBeDepleted() { return false; }
    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public int getMaxDamage(ItemStack stack) { return 0; }

    /** No log stripping, so right click always slams. */
    @Override
    public InteractionResult useOn(UseOnContext context) { return InteractionResult.PASS; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (!level.isClientSide()) {
            player.getCooldowns().addCooldown(this, cooldownTicks());
            slam(player, (ServerLevel) level);
        }
        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    protected int cooldownTicks() { return COOLDOWN_TICKS; }

    protected void slam(Player player, ServerLevel level) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE,
                SoundSource.PLAYERS, 1.5F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 0.3, player.getZ(), 6, 1.5, 0.2, 1.5, 0);
        for (int i = 0; i < 60; i++) {
            double angle = Math.PI * 2 * i / 60;
            for (int r = 2; r <= 5; r += 3) {
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX() + Math.cos(angle) * r,
                        player.getY() + 0.2, player.getZ() + Math.sin(angle) * r, 1, 0, 0, 0, 0.01);
            }
        }
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RADIUS),
                m -> m.isAlive() && !isProtected(player, m))) {
            if (mob.distanceToSqr(player) > RADIUS * RADIUS) continue;
            if (mob.hurt(level.damageSources().playerAttack(player), DAMAGE)) {
                mob.push(0, 0.8, 0);
                mob.hurtMarked = true;
            }
        }
    }

    /** Pets and allies are never slammed. */
    protected static boolean isProtected(Player player, LivingEntity entity) {
        return entity.isAlliedTo(player) || (entity instanceof TamableAnimal pet && pet.isTame());
    }
}
