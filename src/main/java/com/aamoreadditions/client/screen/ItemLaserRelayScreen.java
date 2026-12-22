package com.aamoreadditions.client.screen;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.client.P2PGearButton;
import com.aamoreadditions.client.P2PModeButton;
import com.aamoreadditions.client.P2PSettingsPanel;
import com.aamoreadditions.menu.ItemLaserRelayMenu;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ellpeck.actuallyadditions.mod.inventory.gui.AAScreen;
import de.ellpeck.actuallyadditions.mod.inventory.gui.FilterSettingsGui;
import de.ellpeck.actuallyadditions.mod.network.PacketHelperClient;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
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
 * Regular item laser relay. The inventory is 176 wide; the 88-wide head is centred at x=44.
 * Filter widgets only appear in P2P mode. The menu stays open across a toggle; widgets are rebuilt when the synced flag changes.
 */
public class ItemLaserRelayScreen extends AAScreen<ItemLaserRelayMenu> implements P2PSettingsPanel.Host {
    private static final ResourceLocation HEAD_OFF = ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/gui_item_relay.png");
    private static final ResourceLocation HEAD_ON = ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/gui_item_relay_p2p.png");
    private static final Component FILTER_LABEL = Component.translatable("gui.aamoreadditions.p2p.filter_slots");

    private final TileEntityLaserRelayItem tile;
    private FilterSettingsGui filterGui;
    private Button buttonSmart;
    private Boolean shownP2p;
    private final P2PSettingsPanel settingsPanel;

    public ItemLaserRelayScreen(ItemLaserRelayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.tile = menu.tile;
        this.settingsPanel = new P2PSettingsPanel(this, this.tile);
        this.imageWidth = 176;
        this.imageHeight = 93 + 86;
    }

    public boolean isP2P() {
        return ItemRelayP2P.isEnabled(this.tile);
    }

    @Override
    public void init() {
        super.init();
        int panelLeft = this.leftPos + ItemRelayP2P.REGULAR_HEAD_X;
        // Gear first so the P2P button (drawn after it) owns the shared 1px border column.
        this.addRenderableWidget(new P2PGearButton(
                panelLeft + P2PGearButton.X, this.topPos + P2PGearButton.Y,
                this.tile, this.settingsPanel::toggle));
        this.addRenderableWidget(new P2PModeButton(
                panelLeft + ItemRelayP2P.BUTTON_X,
                this.topPos + ItemRelayP2P.BUTTON_Y,
                this.tile));
        this.filterGui = null;
        this.buttonSmart = null;
        boolean on = isP2P();
        this.shownP2p = on;
        if (!on) {
            this.settingsPanel.close();
            return;
        }
        FilterSettings filter = ItemRelayP2P.p2pFilter(this.tile);
        this.filterGui = new FilterSettingsGui(filter, panelLeft + 3, this.topPos + 6, true,
                this::addRenderableWidget, id -> PacketHelperClient.sendButtonPacket(this.tile, id), 0);
        this.buttonSmart = this.addRenderableWidget(Button.builder(
                Component.literal("S"),
                b -> PacketHelperClient.sendButtonPacket(this.tile, 8))
                .bounds(panelLeft + 3, this.topPos + 79, 16, 16)
                .build());
    }

    @Override
    public void containerTick() {
        super.containerTick();
        boolean on = isP2P();
        if (this.shownP2p == null || this.shownP2p != on) {
            this.shownP2p = on;
            this.rebuildWidgets();
            return;
        }
        if (this.filterGui != null) this.filterGui.tick();
    }

    @Override
    public void render(@Nonnull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        // After widgets: panel above the whole relay GUI (filter button text and barrier ghosts).
        if (isP2P()) this.settingsPanel.render(guiGraphics, mouseX, mouseY);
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
        // Title and "过滤槽" are centred on the 88-wide head, not the 176 inventory.
        int left = ItemRelayP2P.REGULAR_HEAD_X;
        int width = ItemRelayP2P.REGULAR_HEAD_WIDTH;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(left, 0, 0);
        AssetUtil.displayNameString(guiGraphics, this.font, width, -10, this.title.getString());
        if (isP2P()) {
            guiGraphics.drawString(this.font, FILTER_LABEL,
                    width / 2 - this.font.width(FILTER_LABEL) / 2, 80, 0x404040, false);
        }
        guiGraphics.pose().popPose();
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
        // Skip the inventory texture's own 3px top border (rounded-corner pixels), same as the fluid relay.
        guiGraphics.blit(AssetUtil.GUI_INVENTORY_LOCATION, this.leftPos, this.topPos + 96, 0, 3, 176, 83);
        // 176-wide sheet: 88 head at x=44, open T-junction strip on rows 93-95 drawn over the inventory top.
        ResourceLocation head = isP2P() ? HEAD_ON : HEAD_OFF;
        guiGraphics.blit(head, this.leftPos, this.topPos, 0, 0, 176, 96);
    }
}
