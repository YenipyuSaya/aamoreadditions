package com.aamoreadditions.client.screen;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.menu.UniversalPhantomfaceMenu;
import com.aamoreadditions.network.ModNetwork;
import com.aamoreadditions.phantomface.UniversalPhantomfaceBlockEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Standalone 88x93 Universal Phantomface panel: four interface icons and four beacon-style on/off buttons. */
public class UniversalPhantomfaceScreen extends AbstractContainerScreen<UniversalPhantomfaceMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/gui_universal_phantomface.png");
    private static final ResourceLocation BUTTON = ResourceLocation.withDefaultNamespace("container/beacon/button");
    private static final ResourceLocation BUTTON_HIGHLIGHTED = ResourceLocation.withDefaultNamespace("container/beacon/button_highlighted");
    private static final ResourceLocation CONFIRM = ResourceLocation.withDefaultNamespace("container/beacon/confirm");
    private static final ResourceLocation CANCEL = ResourceLocation.withDefaultNamespace("container/beacon/cancel");

    /** Rows top to bottom: item, fluid, energy, redstone. */
    private static final String[] ICONS = {
            "actuallyadditions:phantom_itemface",
            "actuallyadditions:phantom_liquiface",
            "actuallyadditions:phantom_energyface",
            "actuallyadditions:phantom_redstoneface"
    };
    private static final int ICON_X = 16;
    private static final int BUTTON_X = 52;
    private static final int BUTTON_SIZE = 18;

    private final UniversalPhantomfaceBlockEntity tile;

    public UniversalPhantomfaceScreen(UniversalPhantomfaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.tile = menu.tile;
        this.imageWidth = 88;
        this.imageHeight = 93;
    }

    private static int rowY(int row) {
        return 7 + row * 20;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, this.imageWidth, this.imageHeight);
        for (int row = 0; row < UniversalPhantomfaceBlockEntity.CHANNELS; row++) {
            int ry = rowY(row);
            graphics.renderItem(icon(row), this.leftPos + ICON_X, this.topPos + ry + 2);
            int bx = this.leftPos + BUTTON_X;
            int by = this.topPos + ry + 1;
            boolean hover = isOverButton(row, mouseX, mouseY);
            graphics.blitSprite(hover ? BUTTON_HIGHLIGHTED : BUTTON, bx, by, BUTTON_SIZE, BUTTON_SIZE);
            if (tile.isChannelEnabled(row)) {
                // confirm.png art sits 1px left and 1px low inside its 18x18 sprite: shift right and up to centre it.
                graphics.blitSprite(CONFIRM, bx + 1, by - 1, BUTTON_SIZE, BUTTON_SIZE);
            } else {
                graphics.blitSprite(CANCEL, bx, by, BUTTON_SIZE, BUTTON_SIZE);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Standalone panel without title or inventory labels.
    }

    private static ItemStack icon(int row) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(ICONS[row])));
    }

    private boolean isOverButton(int row, double mx, double my) {
        int bx = this.leftPos + BUTTON_X;
        int by = this.topPos + rowY(row) + 1;
        return mx >= bx && mx < bx + BUTTON_SIZE && my >= by && my < by + BUTTON_SIZE;
    }

    private boolean isOverIcon(int row, double mx, double my) {
        int ix = this.leftPos + ICON_X;
        int iy = this.topPos + rowY(row) + 2;
        return mx >= ix && mx < ix + 16 && my >= iy && my < iy + 16;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (int row = 0; row < UniversalPhantomfaceBlockEntity.CHANNELS; row++) {
            if (isOverButton(row, mouseX, mouseY) || isOverIcon(row, mouseX, mouseY)) {
                boolean on = tile.isChannelEnabled(row);
                Component state = Component.translatable(on
                        ? "gui.aamoreadditions.phantomface_universal.on"
                        : "gui.aamoreadditions.phantomface_universal.off")
                        .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
                graphics.renderComponentTooltip(this.font, List.of(icon(row).getHoverName(), state), mouseX, mouseY);
                break;
            }
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (int row = 0; row < UniversalPhantomfaceBlockEntity.CHANNELS; row++) {
                if (isOverButton(row, mx, my)) {
                    PacketDistributor.sendToServer(new ModNetwork.PhantomfaceTogglePayload(tile.getBlockPos(), row));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }
}
