package com.aamoreadditions.client.screen;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.client.P2PGearButton;
import com.aamoreadditions.client.P2PModeButton;
import com.aamoreadditions.client.P2PSettingsPanel;
import com.aamoreadditions.menu.AdvancedItemLaserRelayMenu;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ellpeck.actuallyadditions.mod.inventory.gui.AAScreen;
import de.ellpeck.actuallyadditions.mod.inventory.gui.FilterSettingsGui;
import de.ellpeck.actuallyadditions.mod.network.PacketHelperClient;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItemAdvanced;
import de.ellpeck.actuallyadditions.mod.util.AssetUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;

/**
 * P2P-on GUI for the advanced item laser relay. Window size, inventory origin and P2P button
 * position match AA's whitelist GUI so a seamless menu swap does not jump.
 */
public class AdvancedItemLaserRelayScreen extends AAScreen<AdvancedItemLaserRelayMenu> implements P2PSettingsPanel.Host {
    private static final ResourceLocation HEAD = ResourceLocation.fromNamespaceAndPath(
            AAMoreAdditions.MODID, "textures/gui/gui_item_relay_advanced_p2p.png");
    private static final Component FILTER_LABEL = Component.translatable("gui.aamoreadditions.p2p.filter_slots");

    private final TileEntityLaserRelayItemAdvanced tile;
    private FilterSettingsGui filterGui;
    private Button buttonSmart;
    private final P2PSettingsPanel settingsPanel;

    public AdvancedItemLaserRelayScreen(AdvancedItemLaserRelayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.tile = menu.tile;
        this.settingsPanel = new P2PSettingsPanel(this, this.tile);
        this.imageWidth = 176;
        this.imageHeight = 93 + 86;
    }

    @Override
    public void init() {
        super.init();
        // Gear first so the P2P button (drawn after it) owns the shared 1px border column.
        this.addRenderableWidget(new P2PGearButton(
                this.leftPos + P2PGearButton.X, this.topPos + P2PGearButton.Y,
                this.tile, this.settingsPanel::toggle));
        this.addRenderableWidget(new P2PModeButton(
                this.leftPos + ItemRelayP2P.BUTTON_X,
                this.topPos + ItemRelayP2P.BUTTON_Y,
                this.tile));
        this.filterGui = new FilterSettingsGui(ItemRelayP2P.p2pFilter(this.tile),
                this.leftPos + 3, this.topPos + 6, true,
                this::addRenderableWidget, id -> PacketHelperClient.sendButtonPacket(this.tile, id), 0);
        this.buttonSmart = this.addRenderableWidget(Button.builder(
                Component.literal("S"),
                b -> PacketHelperClient.sendButtonPacket(this.tile, 8))
                .bounds(this.leftPos + 3, this.topPos + 79, 16, 16)
                .build());
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.filterGui != null) this.filterGui.tick();
    }

    @Override
    public void render(@Nonnull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        // After widgets (WH/MO/…, barrier ghosts are in labels): panel must sit above the whole relay GUI.
        this.settingsPanel.render(guiGraphics, mouseX, mouseY);
        if (this.settingsPanel.isOver(mouseX, mouseY)) {
            this.settingsPanel.renderTooltip(guiGraphics, mouseX, mouseY);
            return;
        }
        if (this.filterGui != null) this.filterGui.drawHover(guiGraphics, mouseX, mouseY);
        if (this.buttonSmart != null && this.buttonSmart.isMouseOver(mouseX, mouseY)) {
            List<FormattedCharSequence> list = new ArrayList<>();
            list.add(Component.translatable("info.actuallyadditions.gui.smart").withStyle(ChatFormatting.BOLD).getVisualOrderText());
            list.addAll(this.font.split(Component.translatable("info.actuallyadditions.gui.smartInfo"), 200));
            guiGraphics.renderTooltip(this.font, list, mouseX, mouseY);
        }
    }

    @Override
    public void renderLabels(@Nonnull GuiGraphics guiGraphics, int x, int y) {
        AssetUtil.displayNameString(guiGraphics, this.font, this.imageWidth, -10, this.title.getString());
        guiGraphics.drawString(this.font, FILTER_LABEL,
                this.imageWidth / 2 - this.font.width(FILTER_LABEL) / 2, 80, 0x404040, false);
        com.aamoreadditions.client.P2PFilterGhosts.render(guiGraphics, this.menu, this.tile);
    }

    @Override
    public P2PSettingsPanel aamoreadditions$settingsPanel() {
        return this.settingsPanel;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (this.settingsPanel.mouseClicked(mx, my, button)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (this.settingsPanel.mouseDragged(mx, my, button)) return true;
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (this.settingsPanel.mouseReleased(mx, my, button)) return true;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (this.settingsPanel.isOver(mx, my)) return true;
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (this.settingsPanel.keyPressed(key, scan, mods)) return true;
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (this.settingsPanel.charTyped(c, mods)) return true;
        return super.charTyped(c, mods);
    }

    @Override
    public void removed() {
        this.settingsPanel.close();
        super.removed();
    }

    @Override
    public void renderBg(GuiGraphics guiGraphics, float f, int x, int y) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        guiGraphics.blit(AssetUtil.GUI_INVENTORY_LOCATION, this.leftPos, this.topPos + 93, 0, 0, 176, 86);
        guiGraphics.blit(HEAD, this.leftPos, this.topPos, 0, 0, 176, 93);
    }
}
