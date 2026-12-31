package com.aamoreadditions.client;

import com.aamoreadditions.laser.EnergyRelay;
import com.aamoreadditions.laser.FluidDistMode;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.laser.LaserRelayCommon;
import com.aamoreadditions.laser.LaserRelayConfig;
import com.aamoreadditions.laser.LaserRelayKind;
import com.aamoreadditions.network.ModNetwork;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared energy/fluid laser-relay settings widgets drawn in the 88-wide head
 * (buttons on top, extract amount/interval and channel below).
 */
public final class LaserRelaySettingsGui {
    public interface Host {
        <T extends GuiEventListener & net.minecraft.client.gui.components.Renderable & NarratableEntry> T addLaserWidget(T widget);
    }

    public static final int RS_X = 6, RS_Y = 6, RS_W = 20, RS_H = 20;
    public static final int MODE_X = 34, MODE_Y = 6, MODE_W = 20, MODE_H = 20;
    public static final int DIST_X = 62, DIST_Y = 6, DIST_W = 20, DIST_H = 20;
    /** Energy (2 buttons): redstone at 6, mode centred-right at 48. */
    public static final int ENERGY_MODE_X = 48;

    public static final int AMOUNT_X = 6, AMOUNT_Y = 41, AMOUNT_W = 24, AMOUNT_H = 14;
    public static final int RATE_X = 39, RATE_Y = 41, RATE_W = 22, RATE_H = 14;
    public static final int CHANNEL_X = 6, CHANNEL_Y = 69, CHANNEL_W = 76, CHANNEL_H = 14;
    private static final int PAD_X = 3;
    private static final int LABEL_COLOR = 0x404040;
    private static final int TEXT_OK = 0xE0E0E0, TEXT_BAD = 0xFF5555;
    private static final int BORDER = 0xFFA0A0A0, BORDER_FOCUS = 0xFFFFFFFF, BORDER_BAD = 0xFFFF5555;

    public final boolean fluid;
    private final TileEntityLaserRelayEnergy energyTile;
    private final TileEntityLaserRelayFluids fluidTile;
    private EditBox amountBox, rateBox, channelBox;
    private String lastAmount = "", lastRate = "", lastChannel = "";

    public LaserRelaySettingsGui(TileEntityLaserRelayEnergy tile) {
        this.fluid = false;
        this.energyTile = tile;
        this.fluidTile = null;
    }

    public LaserRelaySettingsGui(TileEntityLaserRelayFluids tile) {
        this.fluid = true;
        this.energyTile = null;
        this.fluidTile = tile;
    }

    private final boolean[] amountOk = {true};
    private final boolean[] rateOk = {true};
    private final boolean[] channelOk = {true};

    public void init(Host host, Font font, int headLeft, int headTop) {
        amountBox = new EditBox(font, headLeft + AMOUNT_X + PAD_X, headTop + AMOUNT_Y + 3, AMOUNT_W - PAD_X * 2, AMOUNT_H - 4, Component.empty());
        rateBox = new EditBox(font, headLeft + RATE_X + PAD_X, headTop + RATE_Y + 3, RATE_W - PAD_X * 2, RATE_H - 4, Component.empty());
        channelBox = new EditBox(font, headLeft + CHANNEL_X + PAD_X, headTop + CHANNEL_Y + 3, CHANNEL_W - PAD_X * 2, CHANNEL_H - 4, Component.empty());
        for (EditBox b : List.of(amountBox, rateBox, channelBox)) {
            b.setBordered(false);
            b.setTextColor(TEXT_OK);
            b.setMaxLength(32);
            host.addLaserWidget(b);
        }
        syncFromTile(true);
    }

    public void syncFromTile(boolean force) {
        String amount = String.valueOf(fluid ? FluidRelay.state(fluidTile).aamoreadditions$extractAmount()
                : EnergyRelay.state(energyTile).aamoreadditions$extractAmount());
        String rate = String.valueOf(fluid ? FluidRelay.state(fluidTile).aamoreadditions$extractRate()
                : EnergyRelay.state(energyTile).aamoreadditions$extractRate());
        String channel = fluid ? FluidRelay.channel(fluidTile) : EnergyRelay.channel(energyTile);
        if (force || (!amountBox.isFocused() && !amount.equals(lastAmount))) {
            amountBox.setValue(amount);
            lastAmount = amount;
        }
        if (force || (!rateBox.isFocused() && !rate.equals(lastRate))) {
            rateBox.setValue(rate);
            lastRate = rate;
        }
        if (force || (!channelBox.isFocused() && !channel.equals(lastChannel))) {
            channelBox.setValue(channel);
            lastChannel = channel;
        }
        validateColors();
    }

    private void validateColors() {
        int amount = LaserRelayCommon.parseExtractAmount(amountBox.getValue());
        boolean amountOkFlag = amount >= 0;
        if (!fluid && amountOkFlag) {
            int cap = LaserRelayConfig.extractCap(LaserRelayKind.of(energyTile));
            if (cap != Integer.MAX_VALUE && amount > cap) amountOkFlag = false;
        }
        this.amountOk[0] = amountOkFlag;
        amountBox.setTextColor(amountOkFlag ? TEXT_OK : TEXT_BAD);
        this.rateOk[0] = LaserRelayCommon.parseExtractRate(rateBox.getValue()) >= 1;
        rateBox.setTextColor(this.rateOk[0] ? TEXT_OK : TEXT_BAD);
        this.channelOk[0] = LaserRelayCommon.isValidChannel(channelBox.getValue());
        channelBox.setTextColor(this.channelOk[0] ? TEXT_OK : TEXT_BAD);
    }

    public void tick() {
        syncFromTile(false);
        validateColors();
    }

    public void render(GuiGraphics g, Font font, int headLeft, int headTop, int mouseX, int mouseY) {
        // Labels
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.extract_rate"),
                headLeft + 6, headTop + 31, LABEL_COLOR, false);
        g.drawString(font, "/", headLeft + 32, headTop + 44, LABEL_COLOR, false);
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.extract_rate.unit"),
                headLeft + 65, headTop + 44, LABEL_COLOR, false);
        g.drawString(font, Component.translatable("gui.aamoreadditions.p2p.channel"),
                headLeft + 6, headTop + 59, LABEL_COLOR, false);

        drawBox(g, headLeft + AMOUNT_X, headTop + AMOUNT_Y, AMOUNT_W, AMOUNT_H, amountBox, !amountOk[0]);
        drawBox(g, headLeft + RATE_X, headTop + RATE_Y, RATE_W, RATE_H, rateBox, !rateOk[0]);
        drawBox(g, headLeft + CHANNEL_X, headTop + CHANNEL_Y, CHANNEL_W, CHANNEL_H, channelBox, !channelOk[0]);

        // Buttons
        drawRedstoneButton(g, headLeft + RS_X, headTop + RS_Y, mouseX, mouseY);
        int modeX = fluid ? MODE_X : ENERGY_MODE_X;
        drawButton(g, font, headLeft + modeX, headTop + MODE_Y, MODE_W, MODE_H, modeLabel(), false,
                mouseX, mouseY);
        if (fluid) {
            boolean bad = !FluidRelay.isDistModeInEffect(fluidTile);
            drawButton(g, font, headLeft + DIST_X, headTop + DIST_Y, DIST_W, DIST_H, distLabel(), bad,
                    mouseX, mouseY);
        }

        // Unit hint FE / mB
        String unit = fluid ? "mB" : "FE";
        g.drawString(font, unit, headLeft + 6, headTop + 28, LABEL_COLOR, false);
    }

    public void renderTooltips(GuiGraphics g, Font font, int headLeft, int headTop, int mouseX, int mouseY) {
        List<Component> tip = new ArrayList<>();
        if (hit(mouseX, mouseY, headLeft + RS_X, headTop + RS_Y, RS_W, RS_H)) {
            tip.add(Component.translatable(rsMode().langKey));
        }
        int modeX = fluid ? MODE_X : ENERGY_MODE_X;
        if (hit(mouseX, mouseY, headLeft + modeX, headTop + MODE_Y, MODE_W, MODE_H)) {
            tip.add(modeText());
        }
        if (fluid && hit(mouseX, mouseY, headLeft + DIST_X, headTop + DIST_Y, DIST_W, DIST_H)) {
            tip.add(Component.translatable(FluidRelay.distMode(fluidTile).langKey));
        }
        if (hit(mouseX, mouseY, headLeft + AMOUNT_X, headTop + AMOUNT_Y, AMOUNT_W, AMOUNT_H)) {
            if (fluid) {
                tip.add(Component.translatable("gui.aamoreadditions.laser.extract_amount.tooltip.fluid"));
            } else {
                LaserRelayKind kind = LaserRelayKind.of(energyTile);
                tip.add(Component.translatable(kind != null && kind.hasExtractCap()
                        ? "gui.aamoreadditions.laser.extract_amount.tooltip.energy_capped"
                        : "gui.aamoreadditions.laser.extract_amount.tooltip.energy"));
            }
        }
        if (!tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
    }

    public boolean mouseClicked(int headLeft, int headTop, double mouseX, double mouseY, int button) {
        if (button != 0 && button != 1) return false;
        int step = button == 0 ? 1 : -1;
        if (hit(mouseX, mouseY, headLeft + RS_X, headTop + RS_Y, RS_W, RS_H)) {
            click(LaserRelayCommon.SETTING_REDSTONE, step);
            return true;
        }
        int modeX = fluid ? MODE_X : ENERGY_MODE_X;
        if (hit(mouseX, mouseY, headLeft + modeX, headTop + MODE_Y, MODE_W, MODE_H)) {
            click(LaserRelayCommon.SETTING_MODE, step);
            return true;
        }
        if (fluid && hit(mouseX, mouseY, headLeft + DIST_X, headTop + DIST_Y, DIST_W, DIST_H)) {
            click(LaserRelayCommon.SETTING_DIST_MODE, step);
            return true;
        }
        return false;
    }

    public void commitText() {
        sendText(LaserRelayCommon.TEXT_EXTRACT_AMOUNT, amountBox.getValue());
        sendText(LaserRelayCommon.TEXT_EXTRACT_RATE, rateBox.getValue());
        sendText(LaserRelayCommon.TEXT_CHANNEL, channelBox.getValue());
    }

    private void click(int setting, int step) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        var pos = fluid ? fluidTile.getBlockPos() : energyTile.getBlockPos();
        PacketDistributor.sendToServer(new ModNetwork.LaserSettingPayload(pos, setting, step, fluid ? 1 : 0));
    }

    private void sendText(int field, String value) {
        var pos = fluid ? fluidTile.getBlockPos() : energyTile.getBlockPos();
        PacketDistributor.sendToServer(new ModNetwork.LaserTextPayload(pos, field, value, fluid ? 1 : 0));
    }

    private P2PRedstoneMode rsMode() {
        return fluid ? FluidRelay.redstoneMode(fluidTile) : EnergyRelay.redstoneMode(energyTile);
    }

    private Mode mode() {
        return fluid ? FluidRelay.mode(fluidTile) : EnergyRelay.mode(energyTile);
    }

    private String rsLabel() {
        return switch (rsMode()) {
            case ALWAYS -> "A";
            case WITH_SIGNAL -> "R+";
            case WITHOUT_SIGNAL -> "R-";
        };
    }

    /** Same wording as the item relay: OUTPUT_ONLY puts into the adjacent block (输出), INPUT_ONLY pulls from it (抽取). */
    private Component modeText() {
        return LaserRelayCommon.modeText(mode());
    }

    private String modeLabel() {
        return switch (mode()) {
            case BOTH -> "Bo";
            case OUTPUT_ONLY -> "Ep";
            case INPUT_ONLY -> "Ex";
        };
    }

    private String distLabel() {
        return FluidRelay.distMode(fluidTile).placeholder;
    }

    private static boolean hit(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }


    private static final ResourceLocation[] RS_ICONS = {
            ResourceLocation.withDefaultNamespace("textures/item/barrier.png"),
            ResourceLocation.withDefaultNamespace("textures/block/redstone_torch.png"),
            ResourceLocation.withDefaultNamespace("textures/block/redstone_torch_off.png")
    };

    private void drawRedstoneButton(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
        boolean hover = hit(mouseX, mouseY, x, y, RS_W, RS_H);
        g.fill(x, y, x + RS_W, y + RS_H, hover ? 0xFF808080 : 0xFF606060);
        g.renderOutline(x, y, RS_W, RS_H, 0xFF000000);
        int rs = rsMode().ordinal();
        g.blit(RS_ICONS[rs], x + 2, y + 2, 0, 0, 16, 16, 16, 16);
    }

    private static void drawBox(GuiGraphics g, int x, int y, int w, int h, EditBox box, boolean bad) {
        int border = bad ? BORDER_BAD : (box.isFocused() ? BORDER_FOCUS : BORDER);
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF303030);
        g.renderOutline(x, y, w, h, border);
    }

    private static void drawButton(GuiGraphics g, Font font, int x, int y, int w, int h, String label,
                                   boolean red, int mouseX, int mouseY) {
        boolean hover = hit(mouseX, mouseY, x, y, w, h);
        int bg = red ? (hover ? 0xFFAA5555 : 0xFF883333) : (hover ? 0xFF808080 : 0xFF606060);
        g.fill(x, y, x + w, y + h, bg);
        g.renderOutline(x, y, w, h, 0xFF000000);
        int tw = font.width(label);
        g.drawString(font, label, x + (w - tw) / 2, y + (h - 8) / 2, 0xFFFFFF, false);
    }
}
