package com.aamoreadditions.client;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.network.ModNetwork;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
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
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;

/**
 * Blank, draggable 88×90 P2P settings panel drawn over the relay GUI.
 *
 * <p>Position: stored as an offset from the GUI's (leftPos, topPos). Default (4, 0): top edges
 * aligned, left edges 4px apart. Both relay GUIs are 176×179 at the same leftPos/topPos, so one
 * remembered offset puts the panel at the same screen spot on both. The offset is shared by
 * every relay (global), kept in memory and in
 * {@code config/aamoreadditions-p2p-settings-panel.properties} keyed by the player's UUID, so it
 * survives reopening the GUI and restarting the game. On screen it is clamped so the whole panel
 * stays inside the window.
 *
 * <p>Layering: {@link #render} is called from the screen's {@code render} <em>after</em>
 * {@code super.render}, so the panel is drawn above the background, slots, items, labels and
 * filter widgets (WH/MO/…), and still below later tooltips. Widget/slot hover under the panel
 * is suppressed in {@code AbstractContainerScreenMixin}.
 */
public final class P2PSettingsPanel {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/gui_p2p_settings.png");
    public static final int WIDTH = 88;
    public static final int HEIGHT = 118;
    public static final int DEFAULT_X = 4;
    public static final int DEFAULT_Y = 0;
    private static final String FILE = "aamoreadditions-p2p-settings-panel.properties";

    // Buttons, local to the panel's top-left corner.
    /** Redstone control: 20×20 square, top-left. */
    public static final int RS_X = 6, RS_Y = 6, RS_W = 20, RS_H = 20;
    /** Distribution mode: 54×20, 2px right of the redstone button, 6px right margin. */
    public static final int DIST_X = 62, DIST_Y = 6, DIST_W = 20, DIST_H = 20;
    /** I/O mode: 20×20, centred between the other two (8px gaps, 6px side margins). */
    public static final int IO_X = 34, IO_Y = 6, IO_W = 20, IO_H = 20;
    private static final int NONE = -1;
    /** Text fields: labels (0x404040, no shadow) above 14px-high boxes. Split amount / cooldown rows (height 118). */
    public static final int AMOUNT_LABEL_X = 6, AMOUNT_LABEL_Y = 31;
    /** Box + trailing unit together equal channel width 76. */
    public static final int FIELD_ROW_W = 76;
    public static final int AMOUNT_X = 6, AMOUNT_Y = 41, AMOUNT_W = 54, AMOUNT_H = 14;
    public static final int AMOUNT_UNIT_X = AMOUNT_X + AMOUNT_W + 2, AMOUNT_UNIT_Y = 44;
    public static final int COOLDOWN_LABEL_X = 6, COOLDOWN_LABEL_Y = 59;
    public static final int RATE_X = 6, RATE_Y = 69, RATE_W = 54, RATE_H = 14;
    public static final int RATE_UNIT_X = RATE_X + RATE_W + 2, RATE_UNIT_Y = 72;
    /** Text inset inside a box frame (1px frame + 2px padding). */
    private static final int PAD_X = 3;
    public static final int CHANNEL_LABEL_X = 6, CHANNEL_LABEL_Y = 87;
    public static final int CHANNEL_X = 6, CHANNEL_Y = 97, CHANNEL_W = 76, CHANNEL_H = 14;
    private static final int LABEL_COLOR = 0x404040;
    private static final int TEXT_OK = 0xE0E0E0, TEXT_BAD = 0xFF5555;
    private static final int BORDER = 0xFFA0A0A0, BORDER_FOCUS = 0xFFFFFFFF, BORDER_BAD = 0xFFFF5555;
    /** Channel not in effect: grey frame, grey inside, grey text, not editable. */
    private static final int BORDER_OFF = 0xFF6F6F6F, FILL_OFF = 0xFF3A3A3A, TEXT_OFF = 0x8B8B8B;
    /** Typing buffer: longer than the 16-char limit so overlong input shows red instead of being cut. */
    private static final int TEXT_BUFFER = 32;

    private static final ResourceLocation SPRITE = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation SPRITE_HOVER = ResourceLocation.withDefaultNamespace("widget/button_highlighted");
    private static final ResourceLocation[] RS_ICONS = {
            ResourceLocation.withDefaultNamespace("textures/item/barrier.png"),
            ResourceLocation.withDefaultNamespace("textures/block/redstone_torch.png"),
            ResourceLocation.withDefaultNamespace("textures/block/redstone_torch_off.png"),
    };

    /** Implemented by screens that host a settings panel. */
    public interface Host {
        P2PSettingsPanel aamoreadditions$settingsPanel();
    }

    private static boolean loaded;
    private static String loadedKey;
    private static int offsetX = DEFAULT_X;
    private static int offsetY = DEFAULT_Y;
    /** Remembered by the gear button, per player UUID; closing the relay GUI does not change it. */
    private static boolean rememberedOpen;

    private final AbstractContainerScreen<?> screen;
    private final TileEntityLaserRelayItem tile;
    private boolean dragging;
    private double grabX, grabY;
    private final EditBox amountBox;
    private final EditBox rateBox;
    private final EditBox channelBox;
    /** Last server values copied into the boxes; a change while unfocused refreshes the box. */
    private int seenRate;
    private int seenAmount;
    private String seenChannel;

    public P2PSettingsPanel(AbstractContainerScreen<?> screen, TileEntityLaserRelayItem tile) {
        this.screen = screen;
        this.tile = tile;
        Font font = Minecraft.getInstance().font;
        this.amountBox = new EditBox(font, 0, 0, AMOUNT_W - 2 * PAD_X, 8, Component.translatable("gui.aamoreadditions.p2p.extract_amount"));
        this.rateBox = new EditBox(font, 0, 0, RATE_W - 2 * PAD_X, 8, Component.translatable("gui.aamoreadditions.p2p.extract_rate"));
        this.channelBox = new EditBox(font, 0, 0, CHANNEL_W - 2 * PAD_X, 8, Component.translatable("gui.aamoreadditions.p2p.channel"));
        for (EditBox b : boxes()) {
            b.setBordered(false);
            b.setMaxLength(TEXT_BUFFER);
            b.setCanLoseFocus(true);
            b.setFocused(false);
        }
        resetFields();
        load();
    }

    /** Shown only when this player left the panel open and this relay is in P2P mode. */
    public boolean isOpen() {
        load();
        return rememberedOpen && ItemRelayP2P.isEnabled(this.tile);
    }

    /** Gear button: flip the remembered open state and save it for this player. */
    public void toggle() {
        load();
        if (rememberedOpen) {
            close();
            rememberedOpen = false;
        } else {
            resetFields();
            rememberedOpen = true;
        }
        save();
    }

    /**
     * The panel or the relay GUI is going away: save valid edits (invalid ones are dropped) and a
     * drag in progress. The remembered open state is kept, so the next P2P relay shows the panel again.
     */
    public void close() {
        if (this.dragging) {
            this.dragging = false;
            save();
        }
        for (EditBox b : boxes()) unfocus(b);
    }

    // ---- text fields ------------------------------------------------------------------------

    private EditBox[] boxes() {
        return new EditBox[]{this.amountBox, this.rateBox, this.channelBox};
    }

    private void resetFields() {
        this.seenAmount = ItemRelayP2P.extractAmount(this.tile);
        this.seenRate = ItemRelayP2P.extractRate(this.tile);
        this.seenChannel = ItemRelayP2P.channel(this.tile);
        this.amountBox.setValue(Integer.toString(this.seenAmount));
        this.rateBox.setValue(Integer.toString(this.seenRate));
        this.channelBox.setValue(this.seenChannel);
        for (EditBox b : boxes()) b.setFocused(false);
    }

    private boolean valid(EditBox b) {
        if (b == this.amountBox) return ItemRelayP2P.parseExtractAmount(b.getValue()) >= 0;
        if (b == this.rateBox) return ItemRelayP2P.parseExtractRate(b.getValue()) >= 1;
        return ItemRelayP2P.isValidChannel(b.getValue());
    }

    /** Send a valid, changed value to the server; an invalid value is kept on screen (red) but never sent. */
    private void commit(EditBox b) {
        if (!valid(b)) return;
        String v = b.getValue();
        if (b == this.amountBox) {
            if (ItemRelayP2P.parseExtractAmount(v) == ItemRelayP2P.extractAmount(this.tile)) return;
            PacketDistributor.sendToServer(new ModNetwork.P2PTextPayload(this.tile.getBlockPos(), ItemRelayP2P.TEXT_EXTRACT_AMOUNT, v));
        } else if (b == this.rateBox) {
            if (ItemRelayP2P.parseExtractRate(v) == ItemRelayP2P.extractRate(this.tile)) return;
            PacketDistributor.sendToServer(new ModNetwork.P2PTextPayload(this.tile.getBlockPos(), ItemRelayP2P.TEXT_EXTRACT_RATE, v));
        } else {
            if (v.equals(ItemRelayP2P.channel(this.tile))) return;
            PacketDistributor.sendToServer(new ModNetwork.P2PTextPayload(this.tile.getBlockPos(), ItemRelayP2P.TEXT_CHANNEL, v));
        }
    }

    private void unfocus(EditBox b) {
        if (b.isFocused()) {
            commit(b);
            b.setFocused(false);
        }
    }

    private EditBox focused() {
        for (EditBox b : boxes()) if (b.isFocused()) return b;
        return null;
    }

    public boolean isEditing() { return isOpen() && focused() != null; }

    private boolean channelActive() {
        return ItemRelayP2P.isGoverning(this.tile);
    }

    /** Absolute positions follow the (draggable) panel; server-side changes refresh unfocused boxes. */
    private void layout() {
        boolean active = channelActive();
        if (!active && this.channelBox.isFocused()) unfocus(this.channelBox);
        this.channelBox.setEditable(active);
        int x = x(), y = y();
        this.amountBox.setPosition(x + AMOUNT_X + PAD_X, y + AMOUNT_Y + 3);
        this.rateBox.setPosition(x + RATE_X + PAD_X, y + RATE_Y + 3);
        this.channelBox.setPosition(x + CHANNEL_X + PAD_X, y + CHANNEL_Y + 3);
        int amount = ItemRelayP2P.extractAmount(this.tile);
        if (amount != this.seenAmount) {
            this.seenAmount = amount;
            if (!this.amountBox.isFocused()) this.amountBox.setValue(Integer.toString(amount));
        }
        int rate = ItemRelayP2P.extractRate(this.tile);
        if (rate != this.seenRate) {
            this.seenRate = rate;
            if (!this.rateBox.isFocused()) this.rateBox.setValue(Integer.toString(rate));
        }
        String ch = ItemRelayP2P.channel(this.tile);
        if (!ch.equals(this.seenChannel)) {
            this.seenChannel = ch;
            if (!this.channelBox.isFocused()) this.channelBox.setValue(ch);
        }
    }

    private static boolean in(double lx, double ly, int x, int y, int w, int h) {
        return lx >= x && lx < x + w && ly >= y && ly < y + h;
    }

    /** Keys while a box is focused: Enter commits, Esc closes the GUI, everything else types (incl. E / hotbar keys). */
    public boolean keyPressed(int key, int scan, int mods) {
        EditBox b = isEditing() ? focused() : null;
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
        EditBox b = isEditing() ? focused() : null;
        if (b == null) return false;
        b.charTyped(c, mods);
        return true;
    }

    public int x() {
        int max = Math.max(0, this.screen.width - WIDTH);
        return Math.max(0, Math.min(max, this.screen.getGuiLeft() + offsetX));
    }

    public int y() {
        int max = Math.max(0, this.screen.height - HEIGHT);
        return Math.max(0, Math.min(max, this.screen.getGuiTop() + offsetY));
    }

    public boolean isOver(double mx, double my) {
        if (!isOpen()) return false;
        int x = x(), y = y();
        return mx >= x && mx < x + WIDTH && my >= y && my < y + HEIGHT;
    }

    /** Which panel button is under the mouse: {@link ItemRelayP2P#SETTING_REDSTONE}, {@link ItemRelayP2P#SETTING_DIST_MODE} or -1. */
    private int buttonAt(double mx, double my) {
        if (!isOver(mx, my)) return NONE;
        double lx = mx - x(), ly = my - y();
        if (lx >= RS_X && lx < RS_X + RS_W && ly >= RS_Y && ly < RS_Y + RS_H) return ItemRelayP2P.SETTING_REDSTONE;
        if (lx >= IO_X && lx < IO_X + IO_W && ly >= IO_Y && ly < IO_Y + IO_H) return ItemRelayP2P.SETTING_IO_MODE;
        if (lx >= DIST_X && lx < DIST_X + DIST_W && ly >= DIST_Y && ly < DIST_Y + DIST_H) return ItemRelayP2P.SETTING_DIST_MODE;
        return NONE;
    }

    /**
     * Called after the screen's normal render, when the pose is in absolute screen coordinates.
     * Everything is drawn at the absolute {@link #x()}/{@link #y()} that hit testing and dragging
     * also use, so the drawn panel and the interactive area cannot drift apart. Only z is lifted
     * to 300: above item models (z=150) and the barrier-ghost overlay (z=250), below tooltips (z=400).
     */
    public void render(GuiGraphics g, int mouseX, int mouseY) {
        if (!isOpen()) return;
        // Commit text/fills queued earlier (e.g. AA filter button labels) so they end up underneath.
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        int px = x();
        int py = y();
        int hover = this.dragging ? NONE : buttonAt(mouseX, mouseY);
        RenderSystem.enableBlend();
        g.blit(TEXTURE, px, py, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);

        // Redstone control: vanilla button + 16×16 vanilla icon centred.
        g.blitSprite(hover == ItemRelayP2P.SETTING_REDSTONE ? SPRITE_HOVER : SPRITE, px + RS_X, py + RS_Y, RS_W, RS_H);
        int rs = ItemRelayP2P.redstoneMode(this.tile).ordinal();
        g.blit(RS_ICONS[rs], px + RS_X + 2, py + RS_Y + 2, 0, 0, 16, 16, 16, 16);

        // Distribution mode: vanilla button + placeholder label.
        Font font = Minecraft.getInstance().font;
        // I/O mode: vanilla button + placeholder label.
        g.blitSprite(hover == ItemRelayP2P.SETTING_IO_MODE ? SPRITE_HOVER : SPRITE, px + IO_X, py + IO_Y, IO_W, IO_H);
        String io = ItemRelayP2P.ioMode(this.tile).placeholder;
        g.drawString(font, io, px + IO_X + (IO_W - font.width(io) + 1) / 2, py + IO_Y + (IO_H - 8) / 2, 0xFFFFFF, true);

        g.blitSprite(hover == ItemRelayP2P.SETTING_DIST_MODE ? SPRITE_HOVER : SPRITE, px + DIST_X, py + DIST_Y, DIST_W, DIST_H);
        String label = ItemRelayP2P.distMode(this.tile).placeholder;
        // Not in effect: label red (the saved selection is kept).
        int labelColor = ItemRelayP2P.isDistModeInEffect(this.tile) ? 0xFFFFFF : 0xFF5555;
        g.drawString(font, label, px + DIST_X + (DIST_W - font.width(label) + 1) / 2, py + DIST_Y + (DIST_H - 8) / 2, labelColor, true);
        RenderSystem.disableBlend();

        // Text fields: amount, cooldown, channel (split rows; box+unit width = channel width).
        layout();
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.extract_amount"), px + AMOUNT_LABEL_X, py + AMOUNT_LABEL_Y, LABEL_COLOR, false);
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.unit.item"), px + AMOUNT_UNIT_X, py + AMOUNT_UNIT_Y, LABEL_COLOR, false);
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.extract_cooldown"), px + COOLDOWN_LABEL_X, py + COOLDOWN_LABEL_Y, LABEL_COLOR, false);
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.extract_rate.unit"), px + RATE_UNIT_X, py + RATE_UNIT_Y, LABEL_COLOR, false);
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.channel"), px + CHANNEL_LABEL_X, py + CHANNEL_LABEL_Y, LABEL_COLOR, false);
        drawField(g, this.amountBox, px + AMOUNT_X, py + AMOUNT_Y, AMOUNT_W, AMOUNT_H, mouseX, mouseY);
        drawField(g, this.rateBox, px + RATE_X, py + RATE_Y, RATE_W, RATE_H, mouseX, mouseY);
        drawField(g, this.channelBox, px + CHANNEL_X, py + CHANNEL_Y, CHANNEL_W, CHANNEL_H, mouseX, mouseY);
        g.pose().popPose();
        g.flush();
    }

    private void drawField(GuiGraphics g, EditBox b, int lx, int ly, int w, int h, int mouseX, int mouseY) {
        if (b == this.channelBox && !channelActive()) {
            g.fill(lx, ly, lx + w, ly + h, BORDER_OFF);
            g.fill(lx + 1, ly + 1, lx + w - 1, ly + h - 1, FILL_OFF);
            b.setTextColorUneditable(TEXT_OFF);
            b.render(g, mouseX, mouseY, 0);
            return;
        }
        boolean ok = valid(b);
        g.fill(lx, ly, lx + w, ly + h, !ok ? BORDER_BAD : b.isFocused() ? BORDER_FOCUS : BORDER);
        g.fill(lx + 1, ly + 1, lx + w - 1, ly + h - 1, 0xFF000000);
        b.setTextColor(ok ? TEXT_OK : TEXT_BAD);
        // The box is positioned at absolute screen coordinates, same as the panel body.
        b.render(g, mouseX, mouseY, 0);
    }

    /** Tooltip for a panel button; call after the screen's normal render (drawn above everything). */
    public void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (this.dragging) return;
        if (in(mouseX - x(), mouseY - y(), AMOUNT_X, AMOUNT_Y, AMOUNT_W, AMOUNT_H)) {
            g.renderTooltip(Minecraft.getInstance().font,
                    Component.translatable("gui.aamoreadditions.p2p.extract_amount.tooltip"), mouseX, mouseY);
            return;
        }
        int b = buttonAt(mouseX, mouseY);
        if (b == ItemRelayP2P.SETTING_REDSTONE) {
            g.renderTooltip(Minecraft.getInstance().font,
                    Component.translatable(ItemRelayP2P.redstoneMode(this.tile).langKey), mouseX, mouseY);
        } else if (b == ItemRelayP2P.SETTING_IO_MODE) {
            g.renderTooltip(Minecraft.getInstance().font,
                    Component.translatable(ItemRelayP2P.ioMode(this.tile).langKey), mouseX, mouseY);
        } else if (b == ItemRelayP2P.SETTING_DIST_MODE) {
            g.renderTooltip(Minecraft.getInstance().font,
                    Component.translatable(ItemRelayP2P.distMode(this.tile).langKey), mouseX, mouseY);
        }
    }

    /**
     * @return true if the click was on the panel (consumed). A click on a button changes that
     * setting (left = next, right = previous) and never starts a drag; a left-click anywhere
     * else on the panel starts dragging.
     */
    public boolean mouseClicked(double mx, double my, int button) {
        if (!isOver(mx, my)) {
            for (EditBox b : boxes()) unfocus(b);
            return false;
        }
        layout();
        double lx = mx - x(), ly = my - y();
        EditBox target = in(lx, ly, AMOUNT_X, AMOUNT_Y, AMOUNT_W, AMOUNT_H) ? this.amountBox
                : in(lx, ly, RATE_X, RATE_Y, RATE_W, RATE_H) ? this.rateBox
                : in(lx, ly, CHANNEL_X, CHANNEL_Y, CHANNEL_W, CHANNEL_H) ? this.channelBox : null;
        if (target == this.channelBox && !channelActive()) {
            // Greyed-out channel box: not editable, and clicking it does not drag the panel.
            for (EditBox b : boxes()) unfocus(b);
            return true;
        }
        if (target != null) {
            for (EditBox other : boxes()) if (other != target) unfocus(other);
            if (!target.isFocused()) target.setFocused(true);
            if (button == 0) target.onClick(mx, my);
            return true;
        }
        for (EditBox b : boxes()) unfocus(b);
        int hit = buttonAt(mx, my);
        if (hit != NONE) {
            if (button == 0 || button == 1) {
                PacketDistributor.sendToServer(new ModNetwork.P2PSettingPayload(this.tile.getBlockPos(), hit, button == 0 ? 1 : -1));
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            return true;
        }
        if (button == 0) {
            this.dragging = true;
            this.grabX = mx - x();
            this.grabY = my - y();
        }
        return true;
    }

    public boolean mouseDragged(double mx, double my, int button) {
        if (!this.dragging) return isOver(mx, my);
        int maxX = Math.max(0, this.screen.width - WIDTH);
        int maxY = Math.max(0, this.screen.height - HEIGHT);
        int nx = (int) Math.round(Math.max(0, Math.min(maxX, mx - this.grabX)));
        int ny = (int) Math.round(Math.max(0, Math.min(maxY, my - this.grabY)));
        offsetX = nx - this.screen.getGuiLeft();
        offsetY = ny - this.screen.getGuiTop();
        return true;
    }

    public boolean mouseReleased(double mx, double my, int button) {
        if (this.dragging && button == 0) {
            this.dragging = false;
            save();
            return true;
        }
        return isOver(mx, my);
    }

    // ---- persistence ------------------------------------------------------------------------

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE);
    }

    private static String key() {
        UUID id = Minecraft.getInstance().getUser().getProfileId();
        return id == null ? "default" : id.toString();
    }

    private static void load() {
        String k = key();
        if (loaded && k.equals(loadedKey)) return;
        loaded = true;
        loadedKey = k;
        offsetX = DEFAULT_X;
        offsetY = DEFAULT_Y;
        rememberedOpen = false;
        Path path = file();
        if (!Files.isRegularFile(path)) return;
        Properties props = new Properties();
        try (Reader r = Files.newBufferedReader(path)) {
            props.load(r);
            offsetX = Integer.parseInt(props.getProperty(k + ".x", String.valueOf(DEFAULT_X)));
            offsetY = Integer.parseInt(props.getProperty(k + ".y", String.valueOf(DEFAULT_Y)));
            rememberedOpen = Boolean.parseBoolean(props.getProperty(k + ".open", "false"));
        } catch (IOException | NumberFormatException e) {
            AAMoreAdditions.LOGGER.warn("Could not read {}: {}", path, e.toString());
            offsetX = DEFAULT_X;
            offsetY = DEFAULT_Y;
            rememberedOpen = false;
        }
    }

    private static void save() {
        Path path = file();
        Properties props = new Properties();
        try {
            if (Files.isRegularFile(path)) {
                try (Reader r = Files.newBufferedReader(path)) { props.load(r); }
            }
            String k = key();
            props.setProperty(k + ".x", String.valueOf(offsetX));
            props.setProperty(k + ".y", String.valueOf(offsetY));
            props.setProperty(k + ".open", Boolean.toString(rememberedOpen));
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path)) {
                props.store(w, "AAMA P2P settings panel per player: offset from the relay GUI's top-left corner, and open state");
            }
        } catch (IOException e) {
            AAMoreAdditions.LOGGER.warn("Could not save {}: {}", path, e.toString());
        }
    }
}
