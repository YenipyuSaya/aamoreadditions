package com.aamoreadditions.client.screen;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.client.LaserGearButton;
import com.aamoreadditions.client.LaserSettingsPanel;
import com.aamoreadditions.menu.EnergyLaserRelayMenu;
import de.ellpeck.actuallyadditions.mod.inventory.gui.AAScreen;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.util.AssetUtil;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import javax.annotation.Nonnull;

/**
 * Energy laser-relay GUI: 44×44 square (half of the 88-wide item-relay head), centred and
 * flush on the player inventory (square y=49; inventory at topPos+93). Texture includes a
 * 3px open T-junction strip, so blit height is 47. One gear on the square opens settings.
 */
public class EnergyLaserRelayScreen extends AAScreen<EnergyLaserRelayMenu> {
    private static final ResourceLocation HEAD = ResourceLocation.fromNamespaceAndPath(
            AAMoreAdditions.MODID, "textures/gui/gui_energy_relay.png");
    /** Side of the square = half of the 88-wide item relay head. */
    public static final int SQUARE = 44;
    /** Centred in the 176-wide window: (176 - 44) / 2. */
    public static final int SQUARE_X = 66;
    /** Flush above the inventory at y=93: 93 - 44 = 49. */
    public static final int SQUARE_Y = 49;
    /** Body 44 + 3px inventory T-junction overlap. */
    public static final int HEAD_BLIT_H = SQUARE + 3;

    private final TileEntityLaserRelayEnergy tile;
    private final LaserSettingsPanel settingsPanel;

    public LaserSettingsPanel aamoreadditions$laserSettingsPanel() {
        return this.settingsPanel;
    }

    public EnergyLaserRelayScreen(EnergyLaserRelayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.tile = menu.tile;
        this.settingsPanel = new LaserSettingsPanel(this, this.tile);
        this.imageWidth = 176;
        this.imageHeight = 93 + 86;
    }

    @Override
    protected void init() {
        super.init();
        int gearX = this.leftPos + SQUARE_X + (SQUARE - LaserGearButton.SIZE) / 2;
        int gearY = this.topPos + SQUARE_Y + (SQUARE - LaserGearButton.SIZE) / 2;
        this.addRenderableWidget(new LaserGearButton(gearX, gearY, this.settingsPanel::toggle));
    }

    @Override
    public void removed() {
        this.settingsPanel.commitText();
        super.removed();
    }

    @Override
    protected void renderBg(@Nonnull GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        graphics.blit(AssetUtil.GUI_INVENTORY_LOCATION, this.leftPos, this.topPos + 96, 0, 3, 176, 83);
        graphics.blit(HEAD, this.leftPos + SQUARE_X, this.topPos + SQUARE_Y, 0, 0, SQUARE, HEAD_BLIT_H);
        // Full-width 176x3 T-junction strip (stored at v=100) drawn over the inventory top,
        // exactly like the item relay head texture's bottom rows.
        graphics.blit(HEAD, this.leftPos, this.topPos + 93, 0, 100, 176, 3);
    }

    @Override
    public void renderLabels(@Nonnull GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.settingsPanel.render(graphics, mouseX, mouseY);
        if (this.settingsPanel.isOver(mouseX, mouseY)) {
            this.settingsPanel.renderTooltip(graphics, mouseX, mouseY);
            return;
        }
        this.renderTooltip(graphics, mouseX, mouseY);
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
}
