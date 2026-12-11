package com.aamoreadditions.client;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.client.screen.AdvancedItemLaserRelayScreen;
import com.aamoreadditions.client.screen.ItemLaserRelayScreen;
import com.aamoreadditions.network.ModNetwork;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ellpeck.actuallyadditions.mod.inventory.gui.GuiLaserRelayItemWhitelist;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 46x22 vanilla 9-slice button with the 40x14 P2P icon centred at (3, 4).
 * Off uses the player's P2P-NO asset (red beacon X); on uses P2P.png.
 */
public final class P2PModeButton extends Button {
    public static final ResourceLocation ICON_ON = ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/p2p.png");
    public static final ResourceLocation ICON_OFF = ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/p2p_off.png");

    private final TileEntityLaserRelayItem tile;
    private Boolean shown;

    public P2PModeButton(int x, int y, TileEntityLaserRelayItem tile) {
        super(x, y, ItemRelayP2P.BUTTON_WIDTH, ItemRelayP2P.BUTTON_HEIGHT, Component.empty(),
                b -> PacketDistributor.sendToServer(new ModNetwork.P2PTogglePayload(tile.getBlockPos())),
                DEFAULT_NARRATION);
        this.tile = tile;
        refreshTooltip(ItemRelayP2P.isEnabled(tile));
    }

    public static String tooltipKey(boolean on) {
        return on ? "gui.aamoreadditions.p2p.on" : "gui.aamoreadditions.p2p.off";
    }

    private void refreshTooltip(boolean on) {
        this.shown = on;
        setTooltip(Tooltip.create(Component.translatable(tooltipKey(on))));
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        boolean on = ItemRelayP2P.isEnabled(this.tile);
        if (this.shown == null || this.shown != on) refreshTooltip(on);
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        g.blitSprite(SPRITES.get(this.active, isHoveredOrFocused()), getX(), getY(), getWidth(), getHeight());
        g.blit(on ? ICON_ON : ICON_OFF, getX() + 3, getY() + 4, 0, 0, 40, 14, 40, 14);
        RenderSystem.disableBlend();
    }

    /**
     * Click coordinates relative to the screen's leftPos/topPos (as used by hasClickedOutside).
     * {@code panelLeft} is 0 for the advanced 176-wide head and 44 for the regular centred 88-wide head.
     */
    public static boolean containsRelative(double relX, double relY, int panelLeft) {
        int bx = panelLeft + ItemRelayP2P.BUTTON_X;
        int by = ItemRelayP2P.BUTTON_Y;
        return relX >= bx && relX < bx + ItemRelayP2P.BUTTON_WIDTH
                && relY >= by && relY < by + ItemRelayP2P.BUTTON_HEIGHT;
    }

    /** Top-panel x offset for relay screens that carry the P2P widgets, or -1 for other screens. */
    public static int panelLeftFor(AbstractContainerScreen<?> screen) {
        if (screen instanceof GuiLaserRelayItemWhitelist || screen instanceof AdvancedItemLaserRelayScreen) return 0;
        if (screen instanceof ItemLaserRelayScreen) return ItemRelayP2P.REGULAR_HEAD_X;
        return -1;
    }

    /** True if the click (relative to leftPos/topPos) is on this screen's P2P or gear button. */
    public static boolean isClickOnP2PButton(AbstractContainerScreen<?> screen, double relX, double relY) {
        int left = panelLeftFor(screen);
        if (left < 0) return false;
        return containsRelative(relX, relY, left) || P2PGearButton.containsRelative(relX, relY, left);
    }
}
