package com.aamoreadditions.client.screen;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.block.UniversalLaserRelayBlockEntity;
import com.aamoreadditions.client.LaserGearButton;
import com.aamoreadditions.client.LaserSettingsPanel;
import com.aamoreadditions.client.P2PFilterGhosts;
import com.aamoreadditions.client.P2PGearButton;
import com.aamoreadditions.client.P2PModeButton;
import com.aamoreadditions.client.P2PSettingsPanel;
import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.menu.UniversalLaserRelayMenu;
import com.aamoreadditions.network.ModNetwork;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ellpeck.actuallyadditions.mod.blocks.ActuallyBlocks;
import de.ellpeck.actuallyadditions.mod.inventory.gui.AAScreen;
import de.ellpeck.actuallyadditions.mod.inventory.gui.FilterSettingsGui;
import de.ellpeck.actuallyadditions.mod.network.PacketHelperClient;
import de.ellpeck.actuallyadditions.mod.util.AssetUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;

/**
 * Universal Laser Relay GUI (Plan A): unified 176x93 top panel + 86px inventory across three
 * Pipez-style top tabs (Energy / Fluid / Item) with vanilla relay item icons.
 */
public class UniversalLaserRelayScreen extends AAScreen<UniversalLaserRelayMenu> implements P2PSettingsPanel.Host {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(
            AAMoreAdditions.MODID, "textures/gui/gui_universal_relay.png");
    private static final ResourceLocation HEAD_ITEM_P2P = ResourceLocation.fromNamespaceAndPath(
            AAMoreAdditions.MODID, "textures/gui/gui_item_relay_advanced_p2p.png");
    private static final ResourceLocation HEAD_ITEM_VANILLA = ResourceLocation.fromNamespaceAndPath(
            "actuallyadditions", "textures/gui/gui_laser_relay_item_whitelist.png");

    private static final Component FILTER_LABEL = Component.translatable("gui.aamoreadditions.p2p.filter_slots");
    private static final Component INBOUND_LABEL = Component.translatable("info.actuallyadditions.gui.inbound");
    private static final Component OUTBOUND_LABEL = Component.translatable("info.actuallyadditions.gui.outbound");

    private static final Component[] TAB_TIPS = {
            Component.translatable("gui.aamoreadditions.ulr.tab.energy"),
            Component.translatable("gui.aamoreadditions.ulr.tab.fluid"),
            Component.translatable("gui.aamoreadditions.ulr.tab.item")
    };

    public static final int TAB_X0 = 5;
    public static final int TAB_STEP = 25;
    public static final int TAB_Y = -23;
    public static final int TAB_W = 24;
    public static final int TAB_H = 26;

    private final UniversalLaserRelayBlockEntity tile;
    private final LaserSettingsPanel energyPanel;
    private final LaserSettingsPanel fluidPanel;
    private final P2PSettingsPanel itemPanel;
    private final ItemStack[] tabIcons;

    private boolean lastItemP2P;

    // Fluid tab widgets
    private Button fluidWh, fluidSt, fluidMo, fluidSmart;
    // Item tab widgets
    private FilterSettingsGui itemP2PGui, itemLeftGui, itemRightGui;
    private Button itemSmartLeft, itemSmartRight;

    public UniversalLaserRelayScreen(UniversalLaserRelayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.tile = menu.tile;
        this.energyPanel = new LaserSettingsPanel(this, this.tile, false);
        this.fluidPanel = new LaserSettingsPanel(this, this.tile, true);
        this.itemPanel = new P2PSettingsPanel(this, this.tile);
        this.tabIcons = new ItemStack[]{
                new ItemStack(ActuallyBlocks.LASER_RELAY_EXTREME.getItem()),
                new ItemStack(ActuallyBlocks.LASER_RELAY_FLUIDS.getItem()),
                new ItemStack(ActuallyBlocks.LASER_RELAY_ITEM_ADVANCED.getItem())
        };
        this.imageWidth = 176;
        this.imageHeight = 93 + 86;
    }

    @Override
    public P2PSettingsPanel aamoreadditions$settingsPanel() {
        return this.itemPanel;
    }

    public LaserSettingsPanel aamoreadditions$laserSettingsPanel() {
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_ENERGY) return this.energyPanel;
        if (tab == UniversalLaserRelayMenu.TAB_FLUID) return this.fluidPanel;
        return null;
    }

    @Override
    protected void init() {
        super.init();
        rebuildTabWidgets();
    }

    private void rebuildTabWidgets() {
        this.clearWidgets();
        this.fluidWh = this.fluidSt = this.fluidMo = this.fluidSmart = null;
        this.itemP2PGui = this.itemLeftGui = this.itemRightGui = null;
        this.itemSmartLeft = this.itemSmartRight = null;

        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_ENERGY) {
            int gearX = this.leftPos + (176 - LaserGearButton.SIZE) / 2;
            int gearY = this.topPos + (93 - LaserGearButton.SIZE) / 2;
            this.addRenderableWidget(new LaserGearButton(gearX, gearY, this.energyPanel::toggle));
        } else if (tab == UniversalLaserRelayMenu.TAB_FLUID) {
            this.addRenderableWidget(new LaserGearButton(
                    this.leftPos - 21, this.topPos + 1, this.fluidPanel::toggle));
            this.fluidWh = this.addRenderableWidget(Button.builder(Component.literal("WH"),
                    b -> PacketHelperClient.sendButtonPacket(this.tile, UniversalLaserRelayBlockEntity.BTN_FLUID_WHITELIST))
                    .bounds(this.leftPos + 3, this.topPos + 6, 16, 12).build());
            this.fluidSt = this.addRenderableWidget(Button.builder(Component.literal("ST"),
                    b -> PacketHelperClient.sendButtonPacket(this.tile, UniversalLaserRelayBlockEntity.BTN_FLUID_STRICT))
                    .bounds(this.leftPos + 3, this.topPos + 20, 16, 12).build());
            this.fluidMo = this.addRenderableWidget(Button.builder(Component.literal("MO"),
                    b -> PacketHelperClient.sendButtonPacket(this.tile, UniversalLaserRelayBlockEntity.BTN_FLUID_MOD))
                    .bounds(this.leftPos + 3, this.topPos + 34, 16, 12).build());
            this.fluidSmart = this.addRenderableWidget(Button.builder(Component.literal("S"),
                    b -> PacketHelperClient.sendButtonPacket(this.tile, UniversalLaserRelayBlockEntity.BTN_FLUID_SMART))
                    .bounds(this.leftPos + 3, this.topPos + 79, 16, 16).build());
            updateFluidButtonColors();
        } else if (tab == UniversalLaserRelayMenu.TAB_ITEM) {
            this.lastItemP2P = ItemRelayP2P.isEnabled(this.tile);
            this.addRenderableWidget(new P2PGearButton(
                    this.leftPos + P2PGearButton.X, this.topPos + P2PGearButton.Y,
                    this.tile, this.itemPanel::toggle));
            this.addRenderableWidget(new P2PModeButton(
                    this.leftPos + ItemRelayP2P.BUTTON_X,
                    this.topPos + ItemRelayP2P.BUTTON_Y,
                    this.tile));
            if (this.lastItemP2P) {
                this.itemP2PGui = new FilterSettingsGui(ItemRelayP2P.p2pFilter(this.tile),
                        this.leftPos + 3, this.topPos + 6, true,
                        this::addRenderableWidget, id -> PacketHelperClient.sendButtonPacket(this.tile, id), 0);
                this.itemSmartLeft = this.addRenderableWidget(Button.builder(Component.literal("S"),
                        b -> PacketHelperClient.sendButtonPacket(this.tile, 8))
                        .bounds(this.leftPos + 3, this.topPos + 79, 16, 16).build());
            } else {
                this.itemLeftGui = new FilterSettingsGui(this.tile.leftFilter,
                        this.leftPos + 3, this.topPos + 6, true,
                        this::addRenderableWidget, id -> PacketHelperClient.sendButtonPacket(this.tile, id), 0);
                this.itemRightGui = new FilterSettingsGui(this.tile.rightFilter,
                        this.leftPos + 157, this.topPos + 6, true,
                        this::addRenderableWidget, id -> PacketHelperClient.sendButtonPacket(this.tile, id), 4);
                this.itemSmartLeft = this.addRenderableWidget(Button.builder(Component.literal("S"),
                        b -> PacketHelperClient.sendButtonPacket(this.tile, 8))
                        .bounds(this.leftPos + 3, this.topPos + 79, 16, 16).build());
                this.itemSmartRight = this.addRenderableWidget(Button.builder(Component.literal("S"),
                        b -> PacketHelperClient.sendButtonPacket(this.tile, 9))
                        .bounds(this.leftPos + 157, this.topPos + 79, 16, 16).build());
            }
        }
    }

    private void switchTab(int nextTab) {
        if (nextTab == this.menu.getActiveTab()) return;
        commitActivePanel();
        this.menu.setActiveTab(nextTab);
        PacketDistributor.sendToServer(new ModNetwork.UniversalRelayTabPayload(this.tile.getBlockPos(), nextTab));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        rebuildTabWidgets();
    }

    private void commitActivePanel() {
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_ENERGY) this.energyPanel.commitText();
        else if (tab == UniversalLaserRelayMenu.TAB_FLUID) this.fluidPanel.commitText();
        else if (tab == UniversalLaserRelayMenu.TAB_ITEM) this.itemPanel.close();
    }

    private void updateFluidButtonColors() {
        if (this.fluidWh == null) return;
        FluidFilter f = FluidRelay.fluidFilter(this.tile);
        this.fluidWh.setMessage(Component.literal("WH").withStyle(f.whitelist ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
        this.fluidSt.setMessage(Component.literal("ST").withStyle(f.strictTags ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
        this.fluidMo.setMessage(Component.literal("MO").withStyle(f.respectMod ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
    }

    @Override
    public void containerTick() {
        super.containerTick();
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_FLUID) {
            updateFluidButtonColors();
        } else if (tab == UniversalLaserRelayMenu.TAB_ITEM) {
            boolean p2p = ItemRelayP2P.isEnabled(this.tile);
            if (p2p != this.lastItemP2P) {
                if (!p2p) this.itemPanel.close();
                rebuildTabWidgets();
                return;
            }
            if (this.itemP2PGui != null) this.itemP2PGui.tick();
            if (this.itemLeftGui != null) this.itemLeftGui.tick();
            if (this.itemRightGui != null) this.itemRightGui.tick();
        }
    }

    @Override
    public void removed() {
        commitActivePanel();
        super.removed();
    }

    /** True when clicking the protruding top tabs or left-side gear/P2P buttons (never drops carried items). */
    public boolean isInsideExtraControls(double mx, double my) {
        if (tabAt(mx, my) >= 0) return true;
        int tab = this.menu.getActiveTab();
        double relX = mx - this.leftPos;
        double relY = my - this.topPos;
        if (tab == UniversalLaserRelayMenu.TAB_FLUID) {
            return relX >= -21 && relX < -21 + LaserGearButton.SIZE
                    && relY >= 1 && relY < 1 + LaserGearButton.SIZE;
        }
        if (tab == UniversalLaserRelayMenu.TAB_ITEM) {
            return P2PModeButton.containsRelative(relX, relY, 0)
                    || P2PGearButton.containsRelative(relX, relY, 0);
        }
        return false;
    }

    private int tabAt(double mx, double my) {
        for (int i = 0; i < 3; i++) {
            int tx = this.leftPos + TAB_X0 + TAB_STEP * i;
            int ty = this.topPos + TAB_Y;
            if (mx >= tx && mx < tx + TAB_W && my >= ty && my < ty + 23) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void renderBg(@Nonnull GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        int selected = this.menu.getActiveTab();

        // Unselected top tabs behind the panel
        for (int i = 0; i < 3; i++) {
            if (i == selected) continue;
            int tx = this.leftPos + TAB_X0 + TAB_STEP * i;
            int ty = this.topPos + TAB_Y;
            graphics.blit(TEX, tx, ty, 208, 0, TAB_W, TAB_H);
            graphics.renderItem(this.tabIcons[i], tx + 4, ty + 6);
        }

        // Full-width inventory, same seamless join as the advanced item relay.
        graphics.blit(AssetUtil.GUI_INVENTORY_LOCATION, this.leftPos, this.topPos + 93, 0, 0, 176, 86);
        if (selected == UniversalLaserRelayMenu.TAB_ENERGY) {
            graphics.blit(TEX, this.leftPos, this.topPos, 0, 0, 176, 93);
        } else if (selected == UniversalLaserRelayMenu.TAB_FLUID) {
            graphics.blit(TEX, this.leftPos, this.topPos, 0, 100, 176, 93);
        } else if (ItemRelayP2P.isEnabled(this.tile)) {
            graphics.blit(HEAD_ITEM_P2P, this.leftPos, this.topPos, 0, 0, 176, 93);
        } else {
            graphics.blit(HEAD_ITEM_VANILLA, this.leftPos, this.topPos, 0, 0, 176, 93);
        }

        // Selected top tab drawn last so it overlaps the panel's top 3px border seamlessly
        int sx = this.leftPos + TAB_X0 + TAB_STEP * selected;
        int sy = this.topPos + TAB_Y;
        graphics.blit(TEX, sx, sy, 180, 0, TAB_W, TAB_H);
        graphics.renderItem(this.tabIcons[selected], sx + 4, sy + 4);
    }

    @Override
    public void renderLabels(@Nonnull GuiGraphics graphics, int mouseX, int mouseY) {
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_FLUID) {
            int midColCenterX = UniversalLaserRelayMenu.FLUID_ORIGIN_X + 18 + 8;
            graphics.drawString(this.font, FILTER_LABEL,
                    midColCenterX - this.font.width(FILTER_LABEL) / 2, 80, 0x404040, false);
        } else if (tab == UniversalLaserRelayMenu.TAB_ITEM) {
            if (ItemRelayP2P.isEnabled(this.tile)) {
                graphics.drawString(this.font, FILTER_LABEL,
                        88 - this.font.width(FILTER_LABEL) / 2, 80, 0x404040, false);
                P2PFilterGhosts.render(graphics, this.menu, this.tile);
            } else {
                graphics.drawString(this.font, INBOUND_LABEL,
                        46 - this.font.width(INBOUND_LABEL) / 2, 80, 0x404040, false);
                graphics.drawString(this.font, OUTBOUND_LABEL,
                        131 - this.font.width(OUTBOUND_LABEL) / 2, 80, 0x404040, false);
            }
        }
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        int tab = this.menu.getActiveTab();

        if (tab == UniversalLaserRelayMenu.TAB_ENERGY) {
            this.energyPanel.render(graphics, mouseX, mouseY);
            if (this.energyPanel.isOver(mouseX, mouseY)) {
                this.energyPanel.renderTooltip(graphics, mouseX, mouseY);
                return;
            }
        } else if (tab == UniversalLaserRelayMenu.TAB_FLUID) {
            this.fluidPanel.render(graphics, mouseX, mouseY);
            if (this.fluidPanel.isOver(mouseX, mouseY)) {
                this.fluidPanel.renderTooltip(graphics, mouseX, mouseY);
                return;
            }
            renderFluidTooltips(graphics, mouseX, mouseY);
        } else if (tab == UniversalLaserRelayMenu.TAB_ITEM) {
            this.itemPanel.render(graphics, mouseX, mouseY);
            if (this.itemPanel.isOver(mouseX, mouseY)) {
                this.itemPanel.renderTooltip(graphics, mouseX, mouseY);
                return;
            }
            if (this.itemP2PGui != null) this.itemP2PGui.drawHover(graphics, mouseX, mouseY);
            if (this.itemLeftGui != null) this.itemLeftGui.drawHover(graphics, mouseX, mouseY);
            if (this.itemRightGui != null) this.itemRightGui.drawHover(graphics, mouseX, mouseY);
            if ((this.itemSmartLeft != null && this.itemSmartLeft.isMouseOver(mouseX, mouseY))
                    || (this.itemSmartRight != null && this.itemSmartRight.isMouseOver(mouseX, mouseY))) {
                List<FormattedCharSequence> list = new ArrayList<>();
                list.add(Component.translatable("info.actuallyadditions.gui.smart").withStyle(ChatFormatting.BOLD).getVisualOrderText());
                list.addAll(this.font.split(Component.translatable("info.actuallyadditions.gui.smartInfo"), 200));
                graphics.renderTooltip(this.font, list, mouseX, mouseY);
                return;
            }
        }

        int hoveredTab = tabAt(mouseX, mouseY);
        if (hoveredTab >= 0) {
            graphics.renderTooltip(this.font, TAB_TIPS[hoveredTab], mouseX, mouseY);
            return;
        }
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    private void renderFluidTooltips(GuiGraphics g, int mx, int my) {
        if (this.fluidWh == null) return;
        FluidFilter f = FluidRelay.fluidFilter(this.tile);
        if (this.fluidWh.isMouseOver(mx, my)) {
            g.renderTooltip(this.font, Component.translatable(f.whitelist
                    ? "gui.aamoreadditions.laser.filter.whitelist"
                    : "gui.aamoreadditions.laser.filter.blacklist"), mx, my);
        } else if (this.fluidSt.isMouseOver(mx, my)) {
            g.renderTooltip(this.font, Component.translatable(f.strictTags
                    ? "gui.aamoreadditions.laser.filter.strict_tags"
                    : "gui.aamoreadditions.laser.filter.strict_tags.off"), mx, my);
        } else if (this.fluidMo.isMouseOver(mx, my)) {
            g.renderTooltip(this.font, Component.translatable("gui.aamoreadditions.laser.filter.mod"), mx, my);
        } else if (this.fluidSmart.isMouseOver(mx, my)) {
            g.renderTooltip(this.font, Component.translatable("gui.aamoreadditions.laser.filter.smart"), mx, my);
        }
    }

    @Override
    protected void renderTooltip(@Nonnull GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.menu.getCarried().isEmpty() && this.hoveredSlot != null) {
            if (!this.hoveredSlot.isActive()) return;
            if (this.hoveredSlot.index < UniversalLaserRelayMenu.FLUID_COUNT) {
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
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderSlot(@Nonnull GuiGraphics graphics, @Nonnull Slot slot) {
        if (!slot.isActive()) return;
        if (slot.index < UniversalLaserRelayMenu.FLUID_COUNT) {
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
        Fluid src = FluidFilter.source(fluid);
        FluidStack stack = new FluidStack(src, 1000);
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(src);
        ResourceLocation still = ext.getStillTexture(stack);
        if (still == null) return;
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(still);
        int tint = ext.getTintColor(stack);
        float a = FastColor.ARGB32.alpha(tint) / 255F;
        float r = FastColor.ARGB32.red(tint) / 255F;
        float g = FastColor.ARGB32.green(tint) / 255F;
        float b = FastColor.ARGB32.blue(tint) / 255F;
        RenderSystem.enableBlend();
        graphics.setColor(r, g, b, a <= 0F ? 1F : a);
        graphics.blit(x, y, 0, 16, 16, sprite);
        graphics.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_ENERGY && this.energyPanel.mouseClicked(mx, my, button)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_FLUID && this.fluidPanel.mouseClicked(mx, my, button)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_ITEM && this.itemPanel.mouseClicked(mx, my, button)) return true;
        if (button == 0) {
            int clickedTab = tabAt(mx, my);
            if (clickedTab >= 0) {
                switchTab(clickedTab);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_ENERGY && this.energyPanel.mouseDragged(mx, my, button, dx, dy)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_FLUID && this.fluidPanel.mouseDragged(mx, my, button, dx, dy)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_ITEM && this.itemPanel.mouseDragged(mx, my, button)) return true;
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_ENERGY && this.energyPanel.mouseReleased(mx, my, button)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_FLUID && this.fluidPanel.mouseReleased(mx, my, button)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_ITEM && this.itemPanel.mouseReleased(mx, my, button)) return true;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_ENERGY && this.energyPanel.isOver(mx, my)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_FLUID && this.fluidPanel.isOver(mx, my)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_ITEM && this.itemPanel.isOver(mx, my)) return true;
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_ENERGY && (this.energyPanel.keyPressed(key, scan, mods) || this.energyPanel.isEditing())) return true;
        if (tab == UniversalLaserRelayMenu.TAB_FLUID && (this.fluidPanel.keyPressed(key, scan, mods) || this.fluidPanel.isEditing())) return true;
        if (tab == UniversalLaserRelayMenu.TAB_ITEM && this.itemPanel.keyPressed(key, scan, mods)) return true;
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        int tab = this.menu.getActiveTab();
        if (tab == UniversalLaserRelayMenu.TAB_ENERGY && this.energyPanel.charTyped(c, mods)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_FLUID && this.fluidPanel.charTyped(c, mods)) return true;
        if (tab == UniversalLaserRelayMenu.TAB_ITEM && this.itemPanel.charTyped(c, mods)) return true;
        return super.charTyped(c, mods);
    }
}
