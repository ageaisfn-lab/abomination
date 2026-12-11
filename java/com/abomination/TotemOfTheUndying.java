package com.abomination;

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

        AllyZombie.summon(player, ALLIES);
    }
}
