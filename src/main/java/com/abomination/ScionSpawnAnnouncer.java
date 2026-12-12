package com.abomination;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Announces Scion spawns to every player, including the exact coordinates. */
@Mod.EventBusSubscriber(modid = AbominationMod.ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ScionSpawnAnnouncer {
    private static final String ANNOUNCED_TAG = "abomination_scion_spawn_announced";

    private ScionSpawnAnnouncer() {}

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getEntity() instanceof ScionEntity scion)) return;

        // EntityJoinLevelEvent can also occur when saved entities are loaded again.
        // Persist this marker so each Scion only announces once during its lifetime.
        if (scion.getPersistentData().getBoolean(ANNOUNCED_TAG)) return;
        scion.getPersistentData().putBoolean(ANNOUNCED_TAG, true);

        String message = "A Scion has Mutated — X: " + scion.getBlockX()
                + ", Y: " + scion.getBlockY() + ", Z: " + scion.getBlockZ();
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.literal(message).withStyle(ChatFormatting.RED), false);
    }
}
