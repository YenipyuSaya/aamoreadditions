package com.aamoreadditions.client.screen;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.client.LaserGearButton;
import com.aamoreadditions.client.LaserSettingsPanel;
import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.laser.LaserRelayCommon;
import com.aamoreadditions.menu.FluidLaserRelayMenu;
import de.ellpeck.actuallyadditions.mod.inventory.gui.AAScreen;
import de.ellpeck.actuallyadditions.mod.network.PacketHelperClient;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import de.ellpeck.actuallyadditions.mod.util.AssetUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.util.FastColor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import com.mojang.blaze3d.systems.RenderSystem;

import javax.annotation.Nonnull;

/**
 * Fluid laser-relay GUI: 3×4 fluid filter, WH/ST/MO + S, gear outside the panel top-left,
 * settings in a draggable panel (no P2P toggle).
 */
public class FluidLaserRelayScreen extends AAScreen<FluidLaserRelayMenu> {
    private static final ResourceLocation HEAD = ResourceLocation.fromNamespaceAndPath(
            AAMoreAdditions.MODID, "textures/gui/gui_fluid_relay.png");
    private static final Component FILTER_LABEL = Component.translatable("gui.aamoreadditions.p2p.filter_slots");

    /** Gray filter panel left edge (matches HEAD_X / texture). */
    public static final int PANEL_X = LaserRelayCommon.HEAD_X;
    /** Gear immediately outside top-left of the panel (~21px). */
    public static final int GEAR_X = PANEL_X - 21;
    public static final int GEAR_Y = 1;
    /** WH/ST/MO column left of the 3×4 slots. */
    public static final int BTN_X = 47;
    public static final int BTN_Y0 = 6;
    public static final int SMART_Y = 79;

    private final TileEntityLaserRelayFluids tile;
    private final LaserSettingsPanel settingsPanel;

    public LaserSettingsPanel aamoreadditions$laserSettingsPanel() {
        return this.settingsPanel;
    }
    private Button wh, st, mo, smart;

    public FluidLaserRelayScreen(FluidLaserRelayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.tile = menu.tile;
        this.settingsPanel = new LaserSettingsPanel(this, this.tile);
        this.imageWidth = 176;
        this.imageHeight = 93 + 86;
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(new LaserGearButton(
                this.leftPos + GEAR_X, this.topPos + GEAR_Y, this.settingsPanel::toggle));
        this.wh = this.addRenderableWidget(Button.builder(Component.literal("WH"),
                b -> PacketHelperClient.sendButtonPacket(this.tile, 0))
                .bounds(this.leftPos + BTN_X, this.topPos + BTN_Y0, 16, 12).build());
        this.st = this.addRenderableWidget(Button.builder(Component.literal("ST"),
                b -> PacketHelperClient.sendButtonPacket(this.tile, 1))
                .bounds(this.leftPos + BTN_X, this.topPos + BTN_Y0 + 14, 16, 12).build());
        this.mo = this.addRenderableWidget(Button.builder(Component.literal("MO"),
                b -> PacketHelperClient.sendButtonPacket(this.tile, 2))
                .bounds(this.leftPos + BTN_X, this.topPos + BTN_Y0 + 28, 16, 12).build());
        this.smart = this.addRenderableWidget(Button.builder(Component.literal("S"),
                b -> PacketHelperClient.sendButtonPacket(this.tile, 3))
                .bounds(this.leftPos + BTN_X, this.topPos + SMART_Y, 16, 16).build());
        refreshFilterButtons();
    }

    private void refreshFilterButtons() {
        FluidFilter f = FluidRelay.fluidFilter(this.tile);
        this.wh.setMessage(Component.literal("WH").withStyle(f.whitelist ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
        this.st.setMessage(Component.literal("ST").withStyle(f.strictTags ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
        this.mo.setMessage(Component.literal("MO").withStyle(f.respectMod ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshFilterButtons();
        this.menu.refreshGhosts();
    }

    @Override
    public void removed() {
        this.settingsPanel.commitText();
        super.removed();
    }

    @Override
    protected void renderBg(@Nonnull GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        graphics.blit(AssetUtil.GUI_INVENTORY_LOCATION, this.leftPos, this.topPos + 96, 0, 3, 176, 83);
        // 88×93 panel + 3px open T-junction over the inventory top (same as item relay).
        graphics.blit(HEAD, this.leftPos + PANEL_X, this.topPos, 0, 0, 88, 96);
        // Full-width 176x3 T-junction strip (stored at v=100), copied from gui_item_relay.png rows 93..95.
        graphics.blit(HEAD, this.leftPos, this.topPos + 93, 0, 100, 176, 3);
    }

    @Override
    public void renderLabels(@Nonnull GuiGraphics graphics, int mouseX, int mouseY) {
        // Centred on the middle filter slot column (col 1: x = SLOT_ORIGIN_X + 18, width 16 -> center +8).
        int midColCenterX = FluidLaserRelayMenu.SLOT_ORIGIN_X + 18 + 8;
        graphics.drawString(this.font, FILTER_LABEL,
                midColCenterX - this.font.width(FILTER_LABEL) / 2, 80, 0x404040, false);
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.settingsPanel.render(graphics, mouseX, mouseY);
        if (this.settingsPanel.isOver(mouseX, mouseY)) {
            this.settingsPanel.renderTooltip(graphics, mouseX, mouseY);
            return;
        }
        renderFilterTooltips(graphics, mouseX, mouseY);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    private void renderFilterTooltips(GuiGraphics g, int mx, int my) {
        FluidFilter f = FluidRelay.fluidFilter(this.tile);
        if (this.wh.isMouseOver(mx, my)) {
            g.renderTooltip(this.font, Component.translatable(f.whitelist
                    ? "gui.aamoreadditions.laser.filter.whitelist"
                    : "gui.aamoreadditions.laser.filter.blacklist"), mx, my);
        } else if (this.st.isMouseOver(mx, my)) {
            g.renderTooltip(this.font, Component.translatable(f.strictTags
                    ? "gui.aamoreadditions.laser.filter.strict_tags"
                    : "gui.aamoreadditions.laser.filter.strict_tags.off"), mx, my);
        } else if (this.mo.isMouseOver(mx, my)) {
            g.renderTooltip(this.font, Component.translatable("gui.aamoreadditions.laser.filter.mod"), mx, my);
        } else if (this.smart.isMouseOver(mx, my)) {
            g.renderTooltip(this.font, Component.translatable("gui.aamoreadditions.laser.filter.smart"), mx, my);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.settingsPanel.mouseClicked(mouseX, mouseY, button)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.settingsPanel.mouseReleased(mouseX, mouseY, button)) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.settingsPanel.mouseDragged(mouseX, mouseY, button, dragX, dragY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (this.settingsPanel.keyPressed(key, scan, mods)) return true;
        if (this.settingsPanel.isEditing()) return true;
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (this.settingsPanel.charTyped(c, mods)) return true;
        return super.charTyped(c, mods);
    }

    @Override
    protected void renderTooltip(@Nonnull GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.menu.getCarried().isEmpty() && this.hoveredSlot != null
                && this.hoveredSlot.index < FluidLaserRelayMenu.FILTER_SLOTS) {
            var id = FluidRelay.fluidFilter(this.tile).get(this.hoveredSlot.index);
            if (id != null) {
                var fluid = BuiltInRegistries.FLUID.getOptional(id).orElse(Fluids.EMPTY);
                if (!fluid.isSame(Fluids.EMPTY)) {
                    graphics.renderTooltip(this.font,
                            new FluidStack(FluidFilter.source(fluid), 1000).getHoverName(), mouseX, mouseY);
                    return;
                }
            }
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    /**
     * Draw the fluid's still texture with tint instead of the bucket icon, matching AA fluid slots.
     * The pose is already translated by (leftPos, topPos) here, so use the slot's local coordinates.
     * The hover tooltip shows the fluid name (see {@link #renderTooltip}).
     */
    @Override
    protected void renderSlot(@Nonnull GuiGraphics graphics, @Nonnull Slot slot) {
        if (slot.index < FluidLaserRelayMenu.FILTER_SLOTS) {
            var id = FluidRelay.fluidFilter(this.tile).get(slot.index);
            if (id != null) {
                BuiltInRegistries.FLUID.getOptional(id).ifPresent(fluid ->
                        drawFluid(graphics, slot.x, slot.y, fluid));
            }
            return;
        }
        super.renderSlot(graphics, slot);
    }

    private static void drawFluid(GuiGraphics graphics, int x, int y, Fluid fluid) {
        if (fluid == null || fluid.isSame(Fluids.EMPTY)) return;
        FluidStack stack = new FluidStack(FluidFilter.source(fluid), 1000);
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(stack.getFluid());
        ResourceLocation still = ext.getStillTexture(stack);
        if (still == null) return;
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still);
        if (sprite == null) return;
        int color = ext.getTintColor(stack);
        float r = FastColor.ARGB32.red(color) / 255f;
        float g = FastColor.ARGB32.green(color) / 255f;
        float b = FastColor.ARGB32.blue(color) / 255f;
        float a = FastColor.ARGB32.alpha(color) / 255f;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(r, g, b, a);
        graphics.blit(x, y, 0, 16, 16, sprite);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }
}
