package com.aamoreadditions.mixin;

import com.aamoreadditions.client.P2PGearButton;
import com.aamoreadditions.client.P2PModeButton;
import com.aamoreadditions.p2p.ItemRelayP2P;
import de.ellpeck.actuallyadditions.mod.inventory.ContainerLaserRelayItemWhitelist;
import de.ellpeck.actuallyadditions.mod.inventory.gui.AAScreen;
import de.ellpeck.actuallyadditions.mod.inventory.gui.GuiLaserRelayItemWhitelist;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItemAdvanced;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds only the P2P toggle and the (disabled) P2P settings gear to AA's original advanced item-relay GUI (P2P off). */
@Mixin(value = GuiLaserRelayItemWhitelist.class, remap = false)
public abstract class GuiLaserRelayItemWhitelistMixin extends AAScreen<ContainerLaserRelayItemWhitelist> {
    @Shadow private TileEntityLaserRelayItemAdvanced tile;

    public GuiLaserRelayItemWhitelistMixin(ContainerLaserRelayItemWhitelist container, Inventory inventory, Component title) {
        super(container, inventory, title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void aamoreadditions$addP2PButton(CallbackInfo ci) {
        // P2P is always off on this GUI, so the gear is shown but disabled.
        this.addRenderableWidget(new P2PGearButton(
                this.leftPos + P2PGearButton.X, this.topPos + P2PGearButton.Y, this.tile, null));
        this.addRenderableWidget(new P2PModeButton(
                this.leftPos + ItemRelayP2P.BUTTON_X,
                this.topPos + ItemRelayP2P.BUTTON_Y,
                this.tile));
    }
}
