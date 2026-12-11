package com.abomination;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.model.DefaultedItemGeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = AbominationMod.ID)
public class RottenChestplate extends ArmorItem implements GeoItem {
    private static final int COOLDOWN_TICKS = 1200; // 60 seconds
    private static final int MAX_ALLIES = 12;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public RottenChestplate() {
        super(new Material(), ArmorItem.Type.CHESTPLATE, new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    }

    /** While worn, getting hit by something summons 2 allied zombies (60 second cooldown). */
    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0
                || event.getSource().getEntity() == null) return;
        Item chestplate = AbominationMod.CHESTPLATE.get();
        if (!player.getItemBySlot(EquipmentSlot.CHEST).is(chestplate)) return;
        if (player.getCooldowns().isOnCooldown(chestplate) || AllyZombie.countOwned(player) >= MAX_ALLIES) return;
        player.getCooldowns().addCooldown(chestplate, COOLDOWN_TICKS);
        AllyZombie.summon(player, 2);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private GeoArmorRenderer<RottenChestplate> renderer;

            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack,
                    EquipmentSlot slot, HumanoidModel<?> original) {
                if (renderer == null) {
                    renderer = new GeoArmorRenderer<>(new DefaultedItemGeoModel<>(
                            new ResourceLocation(AbominationMod.ID, "armor/rotten_chestplate")));
                }
                renderer.prepForRender(wearer, stack, slot, original);
                return renderer;
            }
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) { }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    private static class Material implements ArmorMaterial {
        // Zero durability means the item can never be damaged.
        @Override public int getDurabilityForType(ArmorItem.Type type) { return 0; }
        @Override public int getDefenseForType(ArmorItem.Type type) { return 11; }
        @Override public int getEnchantmentValue() { return 15; }
        @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
        @Override public String getName() { return "abomination:rotten"; }
        @Override public float getToughness() { return 4; }
        @Override public float getKnockbackResistance() { return 0; }
    }
}
