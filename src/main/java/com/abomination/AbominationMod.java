package com.abomination;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import java.util.HashMap;
import java.util.Map;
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

    public static final RegistryObject<Item> CHESTPLATE = ITEMS.register("rotten_chestplate", RottenChestplate::new);

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    private static final Map<String, RegistryObject<SoundEvent>> SOUND_MAP = new HashMap<>();
    static {
        for (String name : new String[]{"step", "idle", "roar", "attack", "hurt", "transform", "execute", "death"}) {
            SOUND_MAP.put(name, SOUNDS.register(name,
                    () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name))));
        }
    }

    public static SoundEvent sound(String name) { return SOUND_MAP.get(name).get(); }

    public AbominationMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(ABOMINATION.get(), AbominationEntity.attributes().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                e.accept(SPAWN_EGG.get());
                e.accept(CHESTPLATE.get());
            }
            if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(CHESTPLATE.get());
        });
    }
}
