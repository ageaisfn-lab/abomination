package com.abomination;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = AbominationMod.ID, value = Dist.CLIENT)
public class BossHud {
    private static final Map<UUID, Long> PHASE3_SINCE = new HashMap<>();

    @SubscribeEvent
    public static void draw(CustomizeGuiOverlayEvent.BossEventProgress event) {
        String name = event.getBossEvent().getName().getString();
        if (!name.startsWith("THE ABOMINATION")) return;
        event.setCanceled(true);
        boolean p3 = name.endsWith("PHASE III");
        long now = System.currentTimeMillis();
        boolean flash = false;
        if (p3) {
            long since = PHASE3_SINCE.computeIfAbsent(event.getBossEvent().getId(), id -> now);
            flash = now - since < 3000 && (now / 150) % 2 == 0;
        }
        GuiGraphics g = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int mid = g.guiWidth() / 2, left = mid - 110, top = event.getY();
        float progress = event.getBossEvent().getProgress();
        g.drawCenteredString(font, "THE ABOMINATION  -  " + (p3 ? "PHASE III" : "PHASE II"),
                mid, top - 9, p3 ? 0xD070FF : 0xFF5555);
        g.fill(left - 2, top + 1, left + 222, top + 15, flash ? 0xFFFFFFFF : 0xFF100808);
        g.fill(left, top + 3, left + 220, top + 13, 0xFF2A1A1A);
        g.fill(left, top + 3, left + (int) (220 * progress), top + 13, p3 ? 0xFF7A1FA8 : 0xFFA81818);
        g.drawCenteredString(font, Math.round(progress * 2500) + " / 2500", mid, top + 4, 0xFFFFFF);
        event.setIncrement(28);
    }
}
