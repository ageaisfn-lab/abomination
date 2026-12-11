package com.abomination;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.phys.Vec3;

/**
 * Sword that does 10 damage (1 base + 4 netherite tier + 5) and fires the Abomination's green bolt
 * whenever it is swung. The bolt does 10 damage and the sword can only fire it once every 8 seconds.
 */
public class SpitterSword extends SwordItem {
    private static final int COOLDOWN_TICKS = 160; // 8 seconds
    private static final float BOLT_DAMAGE = 10F;

    public SpitterSword() {
        super(Tiers.NETHERITE, 5, -2.4F, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
    }

    // Unbreakable, like the rest of the Abomination gear.
    @Override public boolean canBeDepleted() { return false; }
    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public int getMaxDamage(ItemStack stack) { return 0; }

    /** Called for every swing of this item, whether it hits something or only swings at the air. */
    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        if (entity instanceof Player player && !player.level().isClientSide()
                && !player.getCooldowns().isOnCooldown(this)) {
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
            shoot(player);
        }
        return false; // never cancel the swing itself
    }

    /** What a swing fires. The upgraded sword replaces this. */
    protected void shoot(Player player) {
        Vec3 look = player.getLookAngle();
        AbominationBolt bolt = new AbominationBolt(AbominationMod.BOLT.get(), player.level());
        bolt.setOwner(player);
        bolt.setPos(player.getX(), player.getEyeY() - 0.1, player.getZ());
        bolt.setDamage(BOLT_DAMAGE);
        bolt.shoot(look.x, look.y, look.z, 3.5F, 0F);
        player.level().addFreshEntity(bolt);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SHOOT,
                SoundSource.PLAYERS, 1.0F, 0.8F);
    }
}
