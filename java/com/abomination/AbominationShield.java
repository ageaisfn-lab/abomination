package com.abomination;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.function.Consumer;

/**
 * A shield that releases the Abomination's soul explosion whenever it blocks a hit (20 second cooldown).
 * Unlike the boss's soul wave, it hits targets that are in the air too.
 */
@Mod.EventBusSubscriber(modid = AbominationMod.ID)
public class AbominationShield extends ShieldItem {
    private static final int COOLDOWN_TICKS = 400;
    private static final double RADIUS = 8;
    private static final float DAMAGE = 15F;
    private static final String READY_AT = "abomination_shield_ready_at";

    public AbominationShield() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    // Unbreakable: never takes damage from blocking.
    @Override public boolean canBeDepleted() { return false; }
    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public int getMaxDamage(ItemStack stack) { return 0; }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private ShieldRenderer renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new ShieldRenderer();
                return renderer;
            }
        });
    }

    @SubscribeEvent
    public static void onBlock(ShieldBlockEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) return;
        if (!player.getUseItem().is(AbominationMod.SHIELD.get())) return;
        long now = player.level().getGameTime();
        long readyAt = player.getPersistentData().getLong(READY_AT);
        if (now < readyAt && readyAt - now <= COOLDOWN_TICKS) return; // still on cooldown
        player.getPersistentData().putLong(READY_AT, now + COOLDOWN_TICKS);
        blast(player);
    }

    private static void blast(Player player) {
        ServerLevel level = (ServerLevel) player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE,
                SoundSource.PLAYERS, 2F, 0.8F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_SONIC_BOOM,
                SoundSource.PLAYERS, 1.5F, 1.0F);
        for (int i = 0; i < 90; i++) {
            double angle = Math.PI * 2 * i / 90;
            for (int r = 2; r <= 8; r += 2) {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX() + Math.cos(angle) * r,
                        player.getY() + 0.2, player.getZ() + Math.sin(angle) * r, 1, 0, 0, 0, 0);
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 1, player.getZ(), 6, 1, 0.5, 1, 0);

        DamageSource source = level.damageSources().playerAttack(player);
        for (Entity e : level.getEntities(player, player.getBoundingBox().inflate(RADIUS), t -> !t.isSpectator())) {
            if (e.distanceToSqr(player) > RADIUS * RADIUS || e.isAlliedTo(player)) continue;
            if (e instanceof Player other && !player.canHarmPlayer(other)) continue;
            if (e instanceof LivingEntity living) living.hurt(source, DAMAGE);
            throwAway(player, e);
        }
    }

    /** Launches the entity out of the blast radius. Closer targets are thrown a little farther. */
    private static void throwAway(Player player, Entity e) {
        double dx = e.getX() - player.getX(), dz = e.getZ() - player.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < 0.01) { // directly on top of the player: pick a random direction
            double a = player.getRandom().nextDouble() * Math.PI * 2;
            dx = Math.cos(a); dz = Math.sin(a); dist = 1;
        }
        double wanted = Math.max(RADIUS - dist, 0) + 2;                 // blocks needed to land outside the radius
        double speed = Math.min(wanted / 7.0, 1.5);                       // ~7 blocks of travel per 1.0 of speed
        double resist = e instanceof LivingEntity le ? 1 - Math.min(1, le.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)) : 1;
        e.setDeltaMovement(dx / dist * speed * resist, 0.45 * resist, dz / dist * speed * resist);
        e.hurtMarked = true;
        e.fallDistance = 0;
    }
}
