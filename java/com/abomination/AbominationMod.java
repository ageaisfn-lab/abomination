package com.abomination;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(AbominationMod.ID)
public class AbominationMod {
    public static final String ID = "abomination";
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    public static final RegistryObject<EntityType<AbominationEntity>> ABOMINATION = ENTITIES.register(ID,
            () -> EntityType.Builder.of(AbominationEntity::new, MobCategory.MONSTER)
                    .sized(1.8F, 3.5F).clientTrackingRange(14).build(ID));

    public static final RegistryObject<Item> SPAWN_EGG = ITEMS.register("abomination_spawn_egg",
            () -> new ForgeSpawnEggItem(ABOMINATION, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    public static final RegistryObject<Item> TOTEM = ITEMS.register("totem_of_the_undying", TotemOfTheUndying::new);

    public static final RegistryObject<EntityType<AllyZombie>> ALLY_ZOMBIE = ENTITIES.register("ally_zombie",
            () -> EntityType.Builder.of(AllyZombie::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("ally_zombie"));

    public static final RegistryObject<EntityType<EliteAllyZombie>> ELITE_ALLY_ZOMBIE = ENTITIES.register("elite_ally_zombie",
            () -> EntityType.Builder.of(EliteAllyZombie::new, MobCategory.CREATURE)
                    .sized(0.66F, 2.15F).clientTrackingRange(8).build("elite_ally_zombie"));
    public static final RegistryObject<Item> UPGRADED_HORDE_SKULL =
            ITEMS.register("upgraded_horde_skull", UpgradedHordeSkull::new);

    public static final RegistryObject<Item> SHIELD = ITEMS.register("abomination_shield", AbominationShield::new);

    public static final RegistryObject<Item> PICKAXE = ITEMS.register("blast_pickaxe", BlastPickaxe::new);

    public static final RegistryObject<Item> CHESTPLATE = ITEMS.register("rotten_chestplate", RottenChestplate::new);

    public static final RegistryObject<Item> SPITTER_SWORD = ITEMS.register("spitter_sword", SpitterSword::new);
    public static final RegistryObject<Item> UPGRADED_SPITTER_SWORD =
            ITEMS.register("upgraded_spitter_sword", UpgradedSpitterSword::new);
    public static final RegistryObject<Item> HORDE_SKULL = ITEMS.register("horde_skull", HordeSkull::new);
    public static final RegistryObject<Item> BRUTE_HAMMER = ITEMS.register("brute_hammer", BruteHammer::new);
    public static final RegistryObject<Item> UPGRADED_BRUTE_HAMMER =
            ITEMS.register("upgraded_brute_hammer", UpgradedBruteHammer::new);

    // Upgrade orbs: dropped by the Abomination, combined with the matching weapon to upgrade it.
    public static final RegistryObject<Item> HORDE_ORB = ITEMS.register("horde_orb", () -> orb());
    public static final RegistryObject<Item> BRUTE_ORB = ITEMS.register("brute_orb", () -> orb());
    public static final RegistryObject<Item> SPITTER_ORB = ITEMS.register("spitter_orb", () -> orb());

    private static Item orb() {
        return new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)) {
            @Override
            public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
                return true;
            }
        };
    }

    public static final RegistryObject<EntityType<AbominationBolt>> BOLT = ENTITIES.register("abomination_bolt",
            () -> EntityType.Builder.<AbominationBolt>of(AbominationBolt::new, MobCategory.MISC)
                    .sized(0.6F, 0.6F).clientTrackingRange(10).updateInterval(1).noSave().fireImmune()
                    .build("abomination_bolt"));

    public static final RegistryObject<EntityType<ScionSpitter>> SCION_SPITTER = ENTITIES.register("scion_of_the_spitter",
            () -> EntityType.Builder.of(ScionSpitter::new, MobCategory.MONSTER)
                    .sized(1.8F, 3.6F).clientTrackingRange(10).build("scion_of_the_spitter"));
    public static final RegistryObject<EntityType<ScionBrute>> SCION_BRUTE = ENTITIES.register("scion_of_the_brute",
            () -> EntityType.Builder.of(ScionBrute::new, MobCategory.MONSTER)
                    .sized(1.8F, 3.6F).clientTrackingRange(10).build("scion_of_the_brute"));
    public static final RegistryObject<EntityType<ScionHorde>> SCION_HORDE = ENTITIES.register("scion_of_the_horde",
            () -> EntityType.Builder.of(ScionHorde::new, MobCategory.MONSTER)
                    .sized(1.8F, 3.6F).clientTrackingRange(10).build("scion_of_the_horde"));

    public static final RegistryObject<Item> SCION_SPITTER_EGG = ITEMS.register("scion_of_the_spitter_spawn_egg",
            () -> new ForgeSpawnEggItem(SCION_SPITTER, 0x2E7D32, 0x76FF03, new Item.Properties()));
    public static final RegistryObject<Item> SCION_BRUTE_EGG = ITEMS.register("scion_of_the_brute_spawn_egg",
            () -> new ForgeSpawnEggItem(SCION_BRUTE, 0x7F1D1D, 0xFF5252, new Item.Properties()));
    public static final RegistryObject<Item> SCION_HORDE_EGG = ITEMS.register("scion_of_the_horde_spawn_egg",
            () -> new ForgeSpawnEggItem(SCION_HORDE, 0x4A2C7A, 0xB388FF, new Item.Properties()));

    // The original vanilla sounds (Warden, Ravager and explosion sounds).
    public static SoundEvent sound(String name) {
        return switch (name) {
            case "step" -> SoundEvents.RAVAGER_STEP;
            case "idle" -> SoundEvents.WARDEN_AMBIENT;
            case "attack" -> SoundEvents.WARDEN_ATTACK_IMPACT;
            case "hurt" -> SoundEvents.WARDEN_HURT;
            case "execute" -> SoundEvents.GENERIC_EXPLODE;
            case "death" -> SoundEvents.WARDEN_DEATH;
            default -> SoundEvents.WARDEN_ROAR; // roar, transform
        };
    }

    public AbominationMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(ABOMINATION.get(), AbominationEntity.attributes().build());
            e.put(ALLY_ZOMBIE.get(), AllyZombie.attributes().build());
            e.put(ELITE_ALLY_ZOMBIE.get(), EliteAllyZombie.eliteAttributes().build());
            e.put(SCION_SPITTER.get(), ScionSpitter.attributes().build());
            e.put(SCION_BRUTE.get(), ScionBrute.attributes().build());
            e.put(SCION_HORDE.get(), ScionHorde.attributes().build());
        });
        bus.addListener((SpawnPlacementRegisterEvent e) -> {
            e.register(SCION_SPITTER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    ScionEntity::checkScionSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
            e.register(SCION_BRUTE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    ScionEntity::checkScionSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
            e.register(SCION_HORDE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    ScionEntity::checkScionSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        });
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                e.accept(SPAWN_EGG.get());
                e.accept(SCION_SPITTER_EGG.get());
                e.accept(SCION_BRUTE_EGG.get());
                e.accept(SCION_HORDE_EGG.get());
                e.accept(CHESTPLATE.get());
                e.accept(TOTEM.get());
                e.accept(SHIELD.get());
                e.accept(PICKAXE.get());
                e.accept(SPITTER_SWORD.get());
                e.accept(UPGRADED_SPITTER_SWORD.get());
                e.accept(HORDE_SKULL.get());
                e.accept(UPGRADED_HORDE_SKULL.get());
                e.accept(BRUTE_HAMMER.get());
                e.accept(UPGRADED_BRUTE_HAMMER.get());
                e.accept(HORDE_ORB.get());
                e.accept(BRUTE_ORB.get());
                e.accept(SPITTER_ORB.get());
            }
            if (e.getTabKey() == CreativeModeTabs.COMBAT) {
                e.accept(SPITTER_SWORD.get());
                e.accept(UPGRADED_SPITTER_SWORD.get());
                e.accept(HORDE_SKULL.get());
                e.accept(UPGRADED_HORDE_SKULL.get());
                e.accept(BRUTE_HAMMER.get());
                e.accept(UPGRADED_BRUTE_HAMMER.get());
                e.accept(CHESTPLATE.get());
                e.accept(TOTEM.get());
                e.accept(SHIELD.get());
                e.accept(HORDE_ORB.get());
                e.accept(BRUTE_ORB.get());
                e.accept(SPITTER_ORB.get());
            }
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(PICKAXE.get());
        });
    }
}
