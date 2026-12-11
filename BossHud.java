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
    // For each boss bar: the phase it was last drawn in, and when that phase started (for the flash).
    private static final Map<UUID, long[]> PHASE_SINCE = new HashMap<>();

    @SubscribeEvent
    public static void draw(CustomizeGuiOverlayEvent.BossEventProgress event) {
        String name = event.getBossEvent().getName().getString();
        if (!name.startsWith("THE ABOMINATION")) return;
        event.setCanceled(true);
        int phase = name.endsWith("PHASE IV") ? 4 : name.endsWith("PHASE III") ? 3 : 2;
        long now = System.currentTimeMillis();
        boolean flash = false;
        if (phase > 2) {
            long[] seen = PHASE_SINCE.get(event.getBossEvent().getId());
            if (seen == null || seen[0] != phase) {
                seen = new long[] { phase, now };
                PHASE_SINCE.put(event.getBossEvent().getId(), seen);
            }
            flash = now - seen[1] < 3000 && (now / 150) % 2 == 0;
        }
        GuiGraphics g = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int mid = g.guiWidth() / 2, left = mid - 110, top = event.getY();
        float progress = event.getBossEvent().getProgress();
        String label = phase == 4 ? "PHASE IV" : phase == 3 ? "PHASE III" : "PHASE II";
        int titleColor = phase == 4 ? 0xFF2020 : phase == 3 ? 0xD070FF : 0xFF5555;
        int barColor = phase == 4 ? 0xFFE01010 : phase == 3 ? 0xFF7A1FA8 : 0xFFA81818;
        g.drawCenteredString(font, "THE ABOMINATION  -  " + label, mid, top - 9, titleColor);
        g.fill(left - 2, top + 1, left + 222, top + 15, flash ? 0xFFFFFFFF : 0xFF100808);
        g.fill(left, top + 3, left + 220, top + 13, 0xFF2A1A1A);
        g.fill(left, top + 3, left + (int) (220 * progress), top + 13, barColor);
        g.drawCenteredString(font, Math.round(progress * 2500) + " / 2500", mid, top + 4, 0xFFFFFF);
        event.setIncrement(28);
    }
}
