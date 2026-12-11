package com.abomination;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Works like the vanilla Totem of Undying (hold it in either hand and it saves you from death),
 * and also summons ten allied zombies.
 */
@Mod.EventBusSubscriber(modid = AbominationMod.ID)
public class TotemOfTheUndying extends Item {
    private static final int ALLIES = 10;

    public TotemOfTheUndying() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) return;
        // Same exception as the vanilla totem: /kill and the void still kill you.
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        ItemStack totem = ItemStack.EMPTY;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(AbominationMod.TOTEM.get())) { totem = stack; break; }
        }
        if (totem.isEmpty()) return;

        totem.shrink(1);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.awardStat(Stats.ITEM_USED.get(AbominationMod.TOTEM.get()));
        }
        // Exactly what the vanilla totem does.
        player.setHealth(1.0F);
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0));
        player.level().broadcastEntityEvent(player, (byte) 35);
        event.setCanceled(true);

        summonAllies(player);
    }

    private static void summonAllies(Player player) {
        ServerLevel level = (ServerLevel) player.level();
        for (int i = 0; i < ALLIES; i++) {
            AllyZombie zombie = AbominationMod.ALLY_ZOMBIE.get().create(level);
            if (zombie == null) continue;
            double angle = Math.PI * 2 * i / ALLIES;
            zombie.moveTo(player.getX() + Math.cos(angle) * 2.5, player.getY(), player.getZ() + Math.sin(angle) * 2.5,
                    level.random.nextFloat() * 360F, 0F);
            if (!level.noCollision(zombie)) { // no room in that spot, so spawn on top of the player instead
                zombie.moveTo(player.getX(), player.getY(), player.getZ(), level.random.nextFloat() * 360F, 0F);
            }
            zombie.setTame(true);
            zombie.setOwnerUUID(player.getUUID());
            zombie.setPersistenceRequired();
            level.addFreshEntity(zombie);
            level.sendParticles(ParticleTypes.SOUL, zombie.getX(), zombie.getY() + 1, zombie.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
        }
    }
}
