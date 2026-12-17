package com.aamoreadditions.client;

import com.aamoreadditions.AAMoreAdditions;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Always-on gear that toggles the energy/fluid laser settings panel. */
public final class LaserGearButton extends Button {
    public static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath(
            AAMoreAdditions.MODID, "textures/gui/p2p_gear.png");
    public static final int SIZE = 20;
    private static final int ICON_SIZE = 12;

    public LaserGearButton(int x, int y, Runnable onPress) {
        super(x, y, SIZE, SIZE, Component.empty(), b -> onPress.run(), DEFAULT_NARRATION);
        setTooltip(Tooltip.create(Component.translatable("gui.aamoreadditions.laser.settings")));
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        g.blitSprite(SPRITES.get(this.active, isHoveredOrFocused()), getX(), getY(), getWidth(), getHeight());
        int o = (SIZE - ICON_SIZE) / 2;
        g.blit(ICON, getX() + o, getY() + o, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
        RenderSystem.disableBlend();
    }
}
