package com.aamoreadditions.client;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.item.UpgradeWrenchItem;
import com.aamoreadditions.item.WrenchMode;
import com.aamoreadditions.item.WrenchModeText;
import com.aamoreadditions.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sneak + scroll (main-hand Advanced Wrench only) cycles modes and shows a 5-second fading tip
 * above the hotbar. Scroll is cancelled so the selected hotbar slot does not change.
 */
@EventBusSubscriber(modid = AAMoreAdditions.MODID, value = Dist.CLIENT)
public final class WrenchModeClient {
    private static final int SHOW_TICKS = 100; // 5 seconds
    private static final int FADE_TICKS = 20;

    private static Component overlay;
    private static long overlayUntil;

    private WrenchModeClient() {}

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        if (!mc.player.isShiftKeyDown()) return;
        ItemStack held = mc.player.getMainHandItem();
        if (!(held.getItem() instanceof UpgradeWrenchItem)) return;
        double dy = event.getScrollDeltaY();
        if (dy == 0) return;
        event.setCanceled(true);
        int direction = dy < 0 ? -1 : 1; // down = next, up = previous
        // Optimistic local update so rapid scrolls stay in sync before the server ack arrives.
        WrenchMode predicted = UpgradeWrenchItem.cycle(held, direction);
        show(WrenchModeText.line(predicted));
        PacketDistributor.sendToServer(new ModNetwork.WrenchModePayload(predicted.id()));
    }

    public static void show(Component text) {
        overlay = text;
        overlayUntil = Minecraft.getInstance().level == null
                ? System.currentTimeMillis() + SHOW_TICKS * 50L
                : Minecraft.getInstance().level.getGameTime() + SHOW_TICKS;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (overlay == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { overlay = null; return; }
        long now = mc.level.getGameTime();
        long left = overlayUntil - now;
        if (left <= 0) { overlay = null; return; }
        // Font.drawInBatch uses the color int's alpha; GuiGraphics.setColor does not fade text.
        float alpha = left >= FADE_TICKS ? 1f : Math.max(0f, left / (float) FADE_TICKS);
        int a = Math.max(1, Math.round(alpha * 255));
        int color = (a << 24) | 0xFFFFFF;
        GuiGraphics g = event.getGuiGraphics();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        int textWidth = mc.font.width(overlay);
        int x = (width - textWidth) / 2;
        int y = height - 68; // above the hotbar, same band as the action bar
        g.drawString(mc.font, overlay, x, y, color);
    }
}
