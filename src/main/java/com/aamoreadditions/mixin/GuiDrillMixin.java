package com.aamoreadditions.mixin;

import com.aamoreadditions.client.drill.DrillGuiLayout;
import com.aamoreadditions.drill.DrillUpgradeSlots;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ellpeck.actuallyadditions.mod.inventory.ContainerDrill;
import de.ellpeck.actuallyadditions.mod.inventory.gui.AAScreen;
import de.ellpeck.actuallyadditions.mod.inventory.gui.GuiDrill;
import de.ellpeck.actuallyadditions.mod.util.AssetUtil;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The eight-slot menu is shared by both classic and 3D tools modes.
 * AA's inventory atlas supplies the exact slot colors and bottom panel. */
@Mixin(GuiDrill.class)
public abstract class GuiDrillMixin extends AAScreen<ContainerDrill> {
    protected GuiDrillMixin(ContainerDrill container, Inventory inventory, Component title) {
        super(container, inventory, title);
    }

    @Override
    protected void init() {
        this.imageWidth = DrillGuiLayout.IMAGE_WIDTH;
        this.imageHeight = DrillGuiLayout.IMAGE_HEIGHT;
        super.init();
        this.leftPos = DrillGuiLayout.computeLeftPos(this.width);
        this.topPos = DrillGuiLayout.computeTopPos(this.height);
        for (int i = 0; i < this.menu.slots.size(); ++i) {
            Slot slot = this.menu.slots.get(i);
            SlotPositionAccessor acc = (SlotPositionAccessor) slot;
            if (i < DrillUpgradeSlots.COUNT) {
                acc.aama$setX(DrillGuiLayout.upgradeSlotX(i));
                acc.aama$setY(DrillGuiLayout.upgradeSlotY(i));
            } else {
                int index = i - DrillUpgradeSlots.COUNT;
                acc.aama$setX(DrillGuiLayout.INV_SLOT_START_X + index % 9 * 18);
                acc.aama$setY(index < DrillUpgradeSlots.PLAYER_INVENTORY_COUNT
                        ? DrillGuiLayout.INV_SLOT_START_Y + index / 9 * 18 : DrillGuiLayout.HOTBAR_SLOT_Y);
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, DrillGuiLayout.SUBTLE_DIM_ARGB);
        this.renderBg(graphics, partialTick, mouseX, mouseY);
    }

    @Inject(method = "renderBg", at = @At("HEAD"), cancellable = true)
    private void aama$renderJoinedBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        RenderSystem.setShaderColor(1, 1, 1, 1);
        int x = this.leftPos, y = this.topPos, w = DrillGuiLayout.IMAGE_WIDTH, h = DrillGuiLayout.INV_Y;
        int uy = y + DrillGuiLayout.UPPER_HEIGHT;
        int ux = x + DrillGuiLayout.UPPER_X;
        int ur = ux + DrillGuiLayout.UPPER_WIDTH;

        // Narrow, centered upper housing. Keep the space beside it transparent.
        graphics.fill(ux, y + 3, ur, uy, 0xff000000);
        graphics.fill(ux + 3, y, ur - 3, y + 3, 0xff000000);
        graphics.fill(ux + 1, y + 1, ur - 1, uy, 0xffc6c6c6);
        graphics.fill(ux + 2, y + 1, ur - 2, y + 3, 0xffffffff);
        graphics.fill(ux + 1, y + 3, ux + 3, uy, 0xffffffff);
        graphics.fill(ur - 3, y + 3, ur - 1, uy, 0xff555555);

        // Widen into the inventory header, as the original AA drill does.
        // Only the exposed shoulders have a top border; the central joint
        // is filled continuously, without an artificial horizontal seam.
        graphics.fill(x, uy + 3, x + w, y + h, 0xff000000);
        graphics.fill(x + 3, uy, x + w - 3, uy + 3, 0xff000000);
        graphics.fill(x + 1, uy + 1, x + w - 1, y + h, 0xffc6c6c6);
        graphics.fill(x + 2, uy + 1, ux + 1, uy + 3, 0xffffffff);
        graphics.fill(ur - 1, uy + 1, x + w - 2, uy + 3, 0xffffffff);
        graphics.fill(x + 1, uy + 3, x + 3, y + h, 0xffffffff);
        graphics.fill(x + w - 3, uy + 3, x + w - 1, y + h, 0xff555555);
        graphics.fill(ux + 1, uy, ur - 1, uy + 3, 0xffc6c6c6);

        for (int i = 0; i < DrillUpgradeSlots.COUNT; ++i) {
            graphics.blit(AssetUtil.GUI_INVENTORY_LOCATION, x + DrillGuiLayout.upgradeSlotX(i) - 1,
                    y + DrillGuiLayout.upgradeSlotY(i) - 1, 7, 3, 18, 18);
        }
        // Same seamless top/bottom technique as the laser relay GUIs.
        graphics.blit(AssetUtil.GUI_INVENTORY_LOCATION, x, y + h, 0, 0, 176, 86);
        ci.cancel();
    }

    @Inject(method = "renderLabels", at = @At("HEAD"), cancellable = true)
    private void aama$renderJoinedLabels(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        Component heading = Component.translatable("gui.aamoreadditions.drill.upgrade_slots");
        int titleWidth = this.font.width(heading);
        // Center on the same axis as the upgrade grid; keep longer locales
        // within the narrow housing without clipping into the border.
        float scale = DrillGuiLayout.headingScale(titleWidth);
        graphics.pose().pushPose();
        graphics.pose().translate(DrillGuiLayout.headingLeft(titleWidth), 7f, 0f);
        graphics.pose().scale(scale, scale, 1f);
        graphics.drawString(this.font, heading, 0, 0, 0x404040, false);
        graphics.pose().popPose();
        graphics.drawString(this.font, this.playerInventoryTitle, 8, DrillGuiLayout.INV_Y - 10, 0x404040, false);
        ci.cancel();
    }
}
