package com.aamoreadditions.client;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/**
 * 20×20 P2P settings button left of the P2P toggle (x −64, y 1 relative to the top panel).
 * Its right column overlaps the P2P button's left column, so they share one black border.
 * P2P on: normal vanilla button, opens/closes the settings panel. P2P off: drawn with vanilla's
 * disabled sprite and a dimmed gear, and not clickable ({@code active = false}).
 */
public final class P2PGearButton extends Button {
    public static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/p2p_gear.png");
    public static final int X = ItemRelayP2P.BUTTON_X - 20 + 1; // -64
    public static final int Y = 1;
    public static final int SIZE = ItemRelayP2P.BUTTON_HEIGHT - 2; // 20
    private static final int ICON_SIZE = 12;
    /** Vanilla's inactive-text grey (0xA0A0A0). */
    private static final float DIM = 160F / 255F;

    private final TileEntityLaserRelayItem tile;
    private final boolean canOpen;
    private Boolean shownActive;

    /** @param onPress {@code null} for AA's P2P-off GUI, where the button is always disabled. */
    public P2PGearButton(int x, int y, TileEntityLaserRelayItem tile, @Nullable Runnable onPress) {
        super(x, y, SIZE, SIZE, Component.empty(), b -> { if (onPress != null) onPress.run(); }, DEFAULT_NARRATION);
        this.tile = tile;
        this.canOpen = onPress != null;
        syncState();
    }

    private void syncState() {
        boolean on = this.canOpen && ItemRelayP2P.isEnabled(this.tile);
        this.active = on;
        if (this.shownActive == null || this.shownActive != on) {
            this.shownActive = on;
            setTooltip(Tooltip.create(Component.translatable(on
                    ? "gui.aamoreadditions.p2p.settings"
                    : "gui.aamoreadditions.p2p.settings.disabled")));
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        syncState();
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        g.blitSprite(SPRITES.get(this.active, isHoveredOrFocused()), getX(), getY(), getWidth(), getHeight());
        int o = (SIZE - ICON_SIZE) / 2;
        if (!this.active) g.setColor(DIM, DIM, DIM, 1F);
        g.blit(ICON, getX() + o, getY() + o, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
        g.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }

    /** Click relative to leftPos/topPos; {@code panelLeft} is 0 (advanced) or 44 (regular). */
    public static boolean containsRelative(double relX, double relY, int panelLeft) {
        int bx = panelLeft + X;
        return relX >= bx && relX < bx + SIZE && relY >= Y && relY < Y + SIZE;
    }
}
