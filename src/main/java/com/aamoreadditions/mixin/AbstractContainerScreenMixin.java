package com.aamoreadditions.mixin;

import com.aamoreadditions.client.UpgradeStrip;
import com.aamoreadditions.upgrade.UpgradeMenus;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * For screens whose menu has upgrade slots: shift the GUI down by half the strip height so
 * GUI + strip stay centred (AA screens compute everything from topPos after super.init()),
 * and treat clicks on the strip as "inside" so items aren't thrown out.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Shadow protected int topPos;
    @Shadow protected int leftPos;
    @Shadow @Final protected AbstractContainerMenu menu;
    @Shadow protected net.minecraft.world.inventory.Slot hoveredSlot;

    @Inject(method = "init", at = @At("TAIL"))
    private void aamoreadditions$shiftForUpgrades(CallbackInfo ci) {
        if (UpgradeMenus.hasUpgradeSlots(menu)) topPos += UpgradeStrip.extraHeight(menu) / 2;
    }

    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$stripIsInside(double mx, double my, int guiLeft, int guiTop, int button, CallbackInfoReturnable<Boolean> cir) {
        if (UpgradeStrip.isOpen(menu) && UpgradeStrip.contains(menu, mx - leftPos, my - topPos)) cir.setReturnValue(false);
        if (com.aamoreadditions.client.digger.DiggerScreen.insidePanel((AbstractContainerScreen<?>) (Object) this, mx - leftPos, my - topPos)) cir.setReturnValue(false);
        if (com.aamoreadditions.client.P2PModeButton.isClickOnP2PButton((AbstractContainerScreen<?>) (Object) this, mx - leftPos, my - topPos)) cir.setReturnValue(false);
        if ((Object) this instanceof com.aamoreadditions.client.screen.UniversalLaserRelayScreen ulr
                && ulr.isInsideExtraControls(mx, my)) cir.setReturnValue(false);
        if (aamoreadditions$overSettingsPanel(mx, my)) cir.setReturnValue(false);
    }

    @org.spongepowered.asm.mixin.Unique
    private boolean aamoreadditions$overSettingsPanel(double mx, double my) {
        if (this instanceof com.aamoreadditions.client.P2PSettingsPanel.Host host
                && host.aamoreadditions$settingsPanel().isOver(mx, my)) {
            return true;
        }
        if ((Object) this instanceof com.aamoreadditions.client.screen.EnergyLaserRelayScreen energy
                && energy.aamoreadditions$laserSettingsPanel().isOver(mx, my)) {
            return true;
        }
        if ((Object) this instanceof com.aamoreadditions.client.screen.FluidLaserRelayScreen fluid
                && fluid.aamoreadditions$laserSettingsPanel().isOver(mx, my)) {
            return true;
        }
        if ((Object) this instanceof com.aamoreadditions.client.screen.UniversalLaserRelayScreen ulr) {
            var panel = ulr.aamoreadditions$laserSettingsPanel();
            if (panel != null && panel.isOver(mx, my)) return true;
        }
        return false;
    }

    /** No slot hover/highlight/tooltip/hotbar-swap target under the P2P settings panel. */
    @Inject(method = "isHovering(Lnet/minecraft/world/inventory/Slot;DD)Z", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$noSlotUnderPanel(net.minecraft.world.inventory.Slot slot, double mx, double my, CallbackInfoReturnable<Boolean> cir) {
        if (aamoreadditions$overSettingsPanel(mx, my)) cir.setReturnValue(false);
    }

    /** Widgets under the P2P settings panel get no hover state or tooltip. */
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "render",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/Renderable;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"))
    private void aamoreadditions$noWidgetHoverUnderPanel(net.minecraft.client.gui.components.Renderable renderable, GuiGraphics g,
                                                         int mx, int my, float pt,
                                                         com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
        if (aamoreadditions$overSettingsPanel(mx, my)) original.call(renderable, g, -10000, -10000, pt);
        else original.call(renderable, g, mx, my, pt);
    }

    /** Draw the sliding panel BEFORE the machine background so it appears to come out from behind it. */
    @Inject(method = "renderBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private void aamoreadditions$drawPanelBehind(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (UpgradeMenus.hasUpgradeSlots(menu)) UpgradeStrip.renderPanel((AbstractContainerScreen<?>) (Object) this, g, partialTick);
        com.aamoreadditions.client.digger.DiggerScreen.renderPanel((AbstractContainerScreen<?>) (Object) this, g, partialTick);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void aamoreadditions$rejectMessage(double mx, double my, int button, CallbackInfoReturnable<Boolean> cir) {
        if (UpgradeMenus.hasUpgradeSlots(menu)) UpgradeStrip.onClick((AbstractContainerScreen<?>) (Object) this, hoveredSlot);
    }
}
