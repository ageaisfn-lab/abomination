package com.abomination;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/** Right click to call 10 allied zombies. 60 second cooldown, and the skull is not used up. */
public class HordeSkull extends Item {
    private static final int ALLIES = 10;
    private static final int COOLDOWN_TICKS = 1200; // 60 seconds

    public HordeSkull() {
        super(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
    }

    protected int cooldownTicks() { return COOLDOWN_TICKS; }

    protected void summon(Player player) { AllyZombie.summon(player, ALLIES); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        if (!level.isClientSide()) {
            player.getCooldowns().addCooldown(this, cooldownTicks());
            summon(player);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_ROAR,
                    SoundSource.PLAYERS, 1.0F, 1.3F);
            if (player instanceof ServerPlayer serverPlayer) serverPlayer.awardStat(Stats.ITEM_USED.get(this));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
