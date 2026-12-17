package com.aamoreadditions.client;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.laser.EnergyRelay;
import com.aamoreadditions.laser.FluidDistMode;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.laser.LaserRelayCommon;
import com.aamoreadditions.laser.LaserRelayConfig;
import com.aamoreadditions.laser.LaserRelayKind;
import com.aamoreadditions.network.ModNetwork;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Draggable settings panel for energy/fluid laser relays (height 118).
 * Layout matches the item-relay P2P settings panel: amount, cooldown, channel rows;
 * box + trailing unit width equals the channel box (76).
 * Energy: redstone + Bo/Ep/Ex at the three-button centre (x=34). No dist button.
 * Fluid: redstone + mode + dist.
 */
public final class LaserSettingsPanel {
    public static final ResourceLocation TEXTURE = P2PSettingsPanel.TEXTURE;
    public static final int WIDTH = P2PSettingsPanel.WIDTH;
    public static final int HEIGHT = P2PSettingsPanel.HEIGHT;
    public static final int DEFAULT_X = P2PSettingsPanel.DEFAULT_X;
    public static final int DEFAULT_Y = P2PSettingsPanel.DEFAULT_Y;
    private static final String FILE = "aamoreadditions-laser-settings-panel.properties";

    public static final int RS_X = P2PSettingsPanel.RS_X, RS_Y = P2PSettingsPanel.RS_Y;
    public static final int RS_W = P2PSettingsPanel.RS_W, RS_H = P2PSettingsPanel.RS_H;
    public static final int MODE_X = P2PSettingsPanel.IO_X, MODE_Y = P2PSettingsPanel.IO_Y;
    public static final int MODE_W = P2PSettingsPanel.IO_W, MODE_H = P2PSettingsPanel.IO_H;
    public static final int DIST_X = P2PSettingsPanel.DIST_X, DIST_Y = P2PSettingsPanel.DIST_Y;
    public static final int DIST_W = P2PSettingsPanel.DIST_W, DIST_H = P2PSettingsPanel.DIST_H;

    public static final int AMOUNT_LABEL_X = P2PSettingsPanel.AMOUNT_LABEL_X;
    public static final int AMOUNT_LABEL_Y = P2PSettingsPanel.AMOUNT_LABEL_Y;
    public static final int AMOUNT_X = P2PSettingsPanel.AMOUNT_X, AMOUNT_Y = P2PSettingsPanel.AMOUNT_Y;
    public static final int AMOUNT_W = P2PSettingsPanel.AMOUNT_W, AMOUNT_H = P2PSettingsPanel.AMOUNT_H;
    public static final int AMOUNT_UNIT_X = P2PSettingsPanel.AMOUNT_UNIT_X, AMOUNT_UNIT_Y = P2PSettingsPanel.AMOUNT_UNIT_Y;
    public static final int COOLDOWN_LABEL_X = P2PSettingsPanel.COOLDOWN_LABEL_X;
    public static final int COOLDOWN_LABEL_Y = P2PSettingsPanel.COOLDOWN_LABEL_Y;
    public static final int RATE_X = P2PSettingsPanel.RATE_X, RATE_Y = P2PSettingsPanel.RATE_Y;
    public static final int RATE_W = P2PSettingsPanel.RATE_W, RATE_H = P2PSettingsPanel.RATE_H;
    public static final int RATE_UNIT_X = P2PSettingsPanel.RATE_UNIT_X, RATE_UNIT_Y = P2PSettingsPanel.RATE_UNIT_Y;
    private static final int PAD_X = 3;
    public static final int CHANNEL_LABEL_X = P2PSettingsPanel.CHANNEL_LABEL_X;
    public static final int CHANNEL_LABEL_Y = P2PSettingsPanel.CHANNEL_LABEL_Y;
    public static final int CHANNEL_X = P2PSettingsPanel.CHANNEL_X, CHANNEL_Y = P2PSettingsPanel.CHANNEL_Y;
    public static final int CHANNEL_W = P2PSettingsPanel.CHANNEL_W, CHANNEL_H = P2PSettingsPanel.CHANNEL_H;

    private static final int LABEL_COLOR = 0x404040;
    private static final int TEXT_OK = 0xE0E0E0, TEXT_BAD = 0xFF5555;
    private static final int BORDER = 0xFFA0A0A0, BORDER_FOCUS = 0xFFFFFFFF, BORDER_BAD = 0xFFFF5555;
    private static final int NONE = -1;
    private static final int TEXT_BUFFER = 32;

    private static final ResourceLocation SPRITE = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation SPRITE_HOVER = ResourceLocation.withDefaultNamespace("widget/button_highlighted");
    private static final ResourceLocation[] RS_ICONS = {
            ResourceLocation.withDefaultNamespace("textures/item/barrier.png"),
            ResourceLocation.withDefaultNamespace("textures/block/redstone_torch.png"),
            ResourceLocation.withDefaultNamespace("textures/block/redstone_torch_off.png"),
    };

    private static boolean loaded;
    private static String loadedKey;
    private static int offsetX = DEFAULT_X;
    private static int offsetY = DEFAULT_Y;
    private static boolean rememberedOpen;

    private final AbstractContainerScreen<?> screen;
    private final boolean fluid;
    private final TileEntityLaserRelayEnergy energyTile;
    private final TileEntityLaserRelayFluids fluidTile;
    private boolean dragging;
    private double grabX, grabY;
    private final EditBox amountBox;
    private final EditBox rateBox;
    private final EditBox channelBox;
    private int seenAmount = Integer.MIN_VALUE;
    private int seenRate = Integer.MIN_VALUE;
    private String seenChannel = "";

    public LaserSettingsPanel(AbstractContainerScreen<?> screen, TileEntityLaserRelayEnergy tile) {
        this.screen = screen;
        this.fluid = false;
        this.energyTile = tile;
        this.fluidTile = null;
        Font font = Minecraft.getInstance().font;
        this.amountBox = new EditBox(font, 0, 0, AMOUNT_W - 2 * PAD_X, 8, Component.empty());
        this.rateBox = new EditBox(font, 0, 0, RATE_W - 2 * PAD_X, 8, Component.empty());
        this.channelBox = new EditBox(font, 0, 0, CHANNEL_W - 2 * PAD_X, 8, Component.empty());
        initBoxes();
    }

    public LaserSettingsPanel(AbstractContainerScreen<?> screen, TileEntityLaserRelayFluids tile) {
        this.screen = screen;
        this.fluid = true;
        this.energyTile = null;
        this.fluidTile = tile;
        Font font = Minecraft.getInstance().font;
        this.amountBox = new EditBox(font, 0, 0, AMOUNT_W - 2 * PAD_X, 8, Component.empty());
        this.rateBox = new EditBox(font, 0, 0, RATE_W - 2 * PAD_X, 8, Component.empty());
        this.channelBox = new EditBox(font, 0, 0, CHANNEL_W - 2 * PAD_X, 8, Component.empty());
        initBoxes();
    }

    private void initBoxes() {
        load();
        for (EditBox b : boxes()) {
            b.setBordered(false);
            b.setMaxLength(TEXT_BUFFER);
            b.setTextColor(TEXT_OK);
        }
        syncFromTile(true);
    }

    private EditBox[] boxes() {
        return new EditBox[]{this.amountBox, this.rateBox, this.channelBox};
    }

    public void toggle() {
        load();
        if (rememberedOpen) {
            // Closing with the gear: save valid edits first (same as item-relay P2P panel).
            commitText();
            rememberedOpen = false;
        } else {
            rememberedOpen = true;
        }
        save();
    }

    public boolean isOpen() {
        load();
        return rememberedOpen;
    }

    public void commitText() {
        for (EditBox b : boxes()) unfocus(b);
    }

    private void syncFromTile(boolean force) {
        int amount = fluid ? FluidRelay.state(fluidTile).aamoreadditions$extractAmount()
                : EnergyRelay.state(energyTile).aamoreadditions$extractAmount();
        int rate = fluid ? FluidRelay.state(fluidTile).aamoreadditions$extractRate()
                : EnergyRelay.state(energyTile).aamoreadditions$extractRate();
        String channel = fluid ? FluidRelay.channel(fluidTile) : EnergyRelay.channel(energyTile);
        if (force || amount != seenAmount) {
            seenAmount = amount;
            if (!amountBox.isFocused()) amountBox.setValue(Integer.toString(amount));
        }
        if (force || rate != seenRate) {
            seenRate = rate;
            if (!rateBox.isFocused()) rateBox.setValue(Integer.toString(rate));
        }
        if (force || !channel.equals(seenChannel)) {
            seenChannel = channel;
            if (!channelBox.isFocused()) channelBox.setValue(channel);
        }
    }

    private boolean validAmount() {
        int amount = LaserRelayCommon.parseExtractAmount(amountBox.getValue());
        if (amount < 0) return false;
        if (!fluid) {
            int cap = LaserRelayConfig.extractCap(LaserRelayKind.of(energyTile));
            if (cap != Integer.MAX_VALUE && amount > cap) return false;
        }
        return true;
    }

    private boolean validRate() {
        return LaserRelayCommon.parseExtractRate(rateBox.getValue()) >= 1;
    }

    private boolean validChannel() {
        return LaserRelayCommon.isValidChannel(channelBox.getValue());
    }

    private void unfocus(EditBox b) {
        if (!b.isFocused()) return;
        b.setFocused(false);
        if (b == amountBox && validAmount()) {
            String v = b.getValue();
            sendText(LaserRelayCommon.TEXT_EXTRACT_AMOUNT, v);
            seenAmount = LaserRelayCommon.parseExtractAmount(v);
        } else if (b == rateBox && validRate()) {
            String v = b.getValue();
            sendText(LaserRelayCommon.TEXT_EXTRACT_RATE, v);
            seenRate = LaserRelayCommon.parseExtractRate(v);
        } else if (b == channelBox && validChannel()) {
            String v = b.getValue();
            sendText(LaserRelayCommon.TEXT_CHANNEL, v);
            seenChannel = v;
        }
    }

    private void sendText(int field, String value) {
        var pos = fluid ? fluidTile.getBlockPos() : energyTile.getBlockPos();
        PacketDistributor.sendToServer(new ModNetwork.LaserTextPayload(pos, field, value, fluid ? 1 : 0));
    }

    private void click(int setting, int step) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        var pos = fluid ? fluidTile.getBlockPos() : energyTile.getBlockPos();
        PacketDistributor.sendToServer(new ModNetwork.LaserSettingPayload(pos, setting, step, fluid ? 1 : 0));
    }

    private void layout() {
        syncFromTile(false);
        int x = x(), y = y();
        amountBox.setPosition(x + AMOUNT_X + PAD_X, y + AMOUNT_Y + 3);
        rateBox.setPosition(x + RATE_X + PAD_X, y + RATE_Y + 3);
        channelBox.setPosition(x + CHANNEL_X + PAD_X, y + CHANNEL_Y + 3);
        amountBox.setTextColor(validAmount() ? TEXT_OK : TEXT_BAD);
        rateBox.setTextColor(validRate() ? TEXT_OK : TEXT_BAD);
        channelBox.setTextColor(validChannel() ? TEXT_OK : TEXT_BAD);
    }

    public int x() {
        int max = Math.max(0, screen.width - WIDTH);
        return Math.max(0, Math.min(max, screen.getGuiLeft() + offsetX));
    }

    public int y() {
        int max = Math.max(0, screen.height - HEIGHT);
        return Math.max(0, Math.min(max, screen.getGuiTop() + offsetY));
    }

    public boolean isOver(double mx, double my) {
        if (!isOpen()) return false;
        int x = x(), y = y();
        return mx >= x && mx < x + WIDTH && my >= y && my < y + HEIGHT;
    }

    private int buttonAt(double mx, double my) {
        if (!isOver(mx, my)) return NONE;
        double lx = mx - x(), ly = my - y();
        if (lx >= RS_X && lx < RS_X + RS_W && ly >= RS_Y && ly < RS_Y + RS_H) return LaserRelayCommon.SETTING_REDSTONE;
        if (lx >= MODE_X && lx < MODE_X + MODE_W && ly >= MODE_Y && ly < MODE_Y + MODE_H) return LaserRelayCommon.SETTING_MODE;
        if (fluid && lx >= DIST_X && lx < DIST_X + DIST_W && ly >= DIST_Y && ly < DIST_Y + DIST_H) {
            return LaserRelayCommon.SETTING_DIST_MODE;
        }
        return NONE;
    }

    public void render(GuiGraphics g, int mouseX, int mouseY) {
        if (!isOpen()) return;
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        int px = x(), py = y();
        int hover = dragging ? NONE : buttonAt(mouseX, mouseY);
        RenderSystem.enableBlend();
        g.blit(TEXTURE, px, py, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);

        g.blitSprite(hover == LaserRelayCommon.SETTING_REDSTONE ? SPRITE_HOVER : SPRITE, px + RS_X, py + RS_Y, RS_W, RS_H);
        int rs = rsMode().ordinal();
        g.blit(RS_ICONS[rs], px + RS_X + 2, py + RS_Y + 2, 0, 0, 16, 16, 16, 16);

        Font font = Minecraft.getInstance().font;
        g.blitSprite(hover == LaserRelayCommon.SETTING_MODE ? SPRITE_HOVER : SPRITE, px + MODE_X, py + MODE_Y, MODE_W, MODE_H);
        String modeLabel = modePlaceholder();
        g.drawString(font, modeLabel, px + MODE_X + (MODE_W - font.width(modeLabel) + 1) / 2,
                py + MODE_Y + (MODE_H - 8) / 2, 0xFFFFFF, true);

        if (fluid) {
            boolean bad = !FluidRelay.isDistModeInEffect(fluidTile);
            g.blitSprite(hover == LaserRelayCommon.SETTING_DIST_MODE ? SPRITE_HOVER : SPRITE, px + DIST_X, py + DIST_Y, DIST_W, DIST_H);
            String dist = FluidRelay.distMode(fluidTile).placeholder;
            g.drawString(font, dist, px + DIST_X + (DIST_W - font.width(dist) + 1) / 2,
                    py + DIST_Y + (DIST_H - 8) / 2, bad ? 0xFF5555 : 0xFFFFFF, true);
        }
        RenderSystem.disableBlend();

        layout();
        String amountUnit = fluid ? "gui.aamoreadditions.p2p.unit.mb" : "gui.aamoreadditions.p2p.unit.fe";
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.extract_amount"),
                px + AMOUNT_LABEL_X, py + AMOUNT_LABEL_Y, LABEL_COLOR, false);
        g.drawString(font, Component.translatable(amountUnit), px + AMOUNT_UNIT_X, py + AMOUNT_UNIT_Y, LABEL_COLOR, false);
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.extract_cooldown"),
                px + COOLDOWN_LABEL_X, py + COOLDOWN_LABEL_Y, LABEL_COLOR, false);
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.extract_rate.unit"),
                px + RATE_UNIT_X, py + RATE_UNIT_Y, LABEL_COLOR, false);
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.channel"),
                px + CHANNEL_LABEL_X, py + CHANNEL_LABEL_Y, LABEL_COLOR, false);
        drawField(g, amountBox, px + AMOUNT_X, py + AMOUNT_Y, AMOUNT_W, AMOUNT_H, mouseX, mouseY, validAmount());
        drawField(g, rateBox, px + RATE_X, py + RATE_Y, RATE_W, RATE_H, mouseX, mouseY, validRate());
        drawField(g, channelBox, px + CHANNEL_X, py + CHANNEL_Y, CHANNEL_W, CHANNEL_H, mouseX, mouseY, validChannel());
        g.pose().popPose();
        g.flush();
    }

    private static void drawField(GuiGraphics g, EditBox b, int lx, int ly, int w, int h,
                                  int mouseX, int mouseY, boolean ok) {
        g.fill(lx, ly, lx + w, ly + h, !ok ? BORDER_BAD : b.isFocused() ? BORDER_FOCUS : BORDER);
        g.fill(lx + 1, ly + 1, lx + w - 1, ly + h - 1, 0xFF000000);
        b.render(g, mouseX, mouseY, 0);
    }

    public void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (dragging) return;
        Font font = Minecraft.getInstance().font;
        if (in(mouseX - x(), mouseY - y(), AMOUNT_X, AMOUNT_Y, AMOUNT_W, AMOUNT_H)) {
            if (fluid) {
                g.renderTooltip(font, Component.translatable("gui.aamoreadditions.laser.extract_amount.tooltip.fluid"), mouseX, mouseY);
            } else {
                LaserRelayKind kind = LaserRelayKind.of(energyTile);
                g.renderTooltip(font, Component.translatable(kind != null && kind.hasExtractCap()
                        ? "gui.aamoreadditions.laser.extract_amount.tooltip.energy_capped"
                        : "gui.aamoreadditions.laser.extract_amount.tooltip.energy"), mouseX, mouseY);
            }
            return;
        }
        int b = buttonAt(mouseX, mouseY);
        if (b == LaserRelayCommon.SETTING_REDSTONE) {
            g.renderTooltip(font, Component.translatable(rsMode().langKey), mouseX, mouseY);
        } else if (b == LaserRelayCommon.SETTING_MODE) {
            g.renderTooltip(font, LaserRelayCommon.modeText(mode()), mouseX, mouseY);
        } else if (fluid && b == LaserRelayCommon.SETTING_DIST_MODE) {
            g.renderTooltip(font, Component.translatable(FluidRelay.distMode(fluidTile).langKey), mouseX, mouseY);
        }
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (!isOpen()) return false;
        // Click outside the panel finishes input (item-relay behaviour).
        if (!isOver(mx, my)) {
            for (EditBox box : boxes()) unfocus(box);
            return false;
        }
        if (button != 0 && button != 1) return false;
        layout();
        double lx = mx - x(), ly = my - y();
        int step = button == 0 ? 1 : -1;
        int setting = buttonAt(mx, my);
        if (setting != NONE) {
            for (EditBox box : boxes()) unfocus(box);
            click(setting, step);
            return true;
        }
        EditBox target = in(lx, ly, AMOUNT_X, AMOUNT_Y, AMOUNT_W, AMOUNT_H) ? amountBox
                : in(lx, ly, RATE_X, RATE_Y, RATE_W, RATE_H) ? rateBox
                : in(lx, ly, CHANNEL_X, CHANNEL_Y, CHANNEL_W, CHANNEL_H) ? channelBox : null;
        for (EditBox box : boxes()) {
            if (box != target) unfocus(box);
        }
        if (target != null) {
            target.setFocused(true);
            return true;
        }
        dragging = true;
        grabX = mx - x();
        grabY = my - y();
        return true;
    }

    public boolean mouseReleased(double mx, double my, int button) {
        if (!dragging) return false;
        dragging = false;
        offsetX = x() - screen.getGuiLeft();
        offsetY = y() - screen.getGuiTop();
        save();
        return true;
    }

    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!dragging) return false;
        offsetX = (int) Math.round(mx - grabX) - screen.getGuiLeft();
        offsetY = (int) Math.round(my - grabY) - screen.getGuiTop();
        int maxX = Math.max(0, screen.width - WIDTH);
        int maxY = Math.max(0, screen.height - HEIGHT);
        offsetX = Math.max(-screen.getGuiLeft(), Math.min(maxX - screen.getGuiLeft(), offsetX));
        offsetY = Math.max(-screen.getGuiTop(), Math.min(maxY - screen.getGuiTop(), offsetY));
        return true;
    }

    public boolean keyPressed(int key, int scan, int mods) {
        EditBox b = focused();
        if (b == null) return false;
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) return false;
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
            unfocus(b);
            return true;
        }
        b.keyPressed(key, scan, mods);
        return true;
    }

    public boolean charTyped(char c, int mods) {
        EditBox b = focused();
        if (b == null) return false;
        b.charTyped(c, mods);
        return true;
    }

    private EditBox focused() {
        for (EditBox b : boxes()) if (b.isFocused()) return b;
        return null;
    }

    public boolean isEditing() {
        return focused() != null;
    }

    private P2PRedstoneMode rsMode() {
        return fluid ? FluidRelay.redstoneMode(fluidTile) : EnergyRelay.redstoneMode(energyTile);
    }

    private Mode mode() {
        return fluid ? FluidRelay.mode(fluidTile) : EnergyRelay.mode(energyTile);
    }

    private String modePlaceholder() {
        return switch (mode()) {
            case BOTH -> "Bo";
            case OUTPUT_ONLY -> "Ep";
            case INPUT_ONLY -> "Ex";
        };
    }

    private static boolean in(double lx, double ly, int x, int y, int w, int h) {
        return lx >= x && lx < x + w && ly >= y && ly < y + h;
    }

    private static String key() {
        var id = Minecraft.getInstance().getUser().getProfileId();
        return id == null ? "default" : id.toString();
    }

    private static java.nio.file.Path file() {
        return net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve(FILE);
    }

    private static void load() {
        String k = key();
        if (loaded && k.equals(loadedKey)) return;
        loaded = true;
        loadedKey = k;
        offsetX = DEFAULT_X;
        offsetY = DEFAULT_Y;
        rememberedOpen = false;
        java.nio.file.Path path = file();
        if (!java.nio.file.Files.isRegularFile(path)) return;
        java.util.Properties props = new java.util.Properties();
        try (java.io.Reader r = java.nio.file.Files.newBufferedReader(path)) {
            props.load(r);
            offsetX = Integer.parseInt(props.getProperty(k + ".x", String.valueOf(DEFAULT_X)));
            offsetY = Integer.parseInt(props.getProperty(k + ".y", String.valueOf(DEFAULT_Y)));
            rememberedOpen = Boolean.parseBoolean(props.getProperty(k + ".open", "false"));
        } catch (Exception e) {
            AAMoreAdditions.LOGGER.warn("Could not read {}: {}", path, e.toString());
            offsetX = DEFAULT_X;
            offsetY = DEFAULT_Y;
            rememberedOpen = false;
        }
    }

    private static void save() {
        java.nio.file.Path path = file();
        java.util.Properties props = new java.util.Properties();
        try {
            if (java.nio.file.Files.isRegularFile(path)) {
                try (java.io.Reader r = java.nio.file.Files.newBufferedReader(path)) { props.load(r); }
            }
            String k = key();
            props.setProperty(k + ".x", String.valueOf(offsetX));
            props.setProperty(k + ".y", String.valueOf(offsetY));
            props.setProperty(k + ".open", Boolean.toString(rememberedOpen));
            java.nio.file.Files.createDirectories(path.getParent());
            try (java.io.Writer w = java.nio.file.Files.newBufferedWriter(path)) {
                props.store(w, "AAMA laser relay settings panel per player");
            }
        } catch (Exception e) {
            AAMoreAdditions.LOGGER.warn("Could not save {}: {}", path, e.toString());
        }
    }
}
