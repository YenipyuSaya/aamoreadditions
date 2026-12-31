package com.aamoreadditions.mixin;

import com.aamoreadditions.power.ToolEnergy;
import de.ellpeck.actuallyadditions.mod.components.ActuallyComponents;
import de.ellpeck.actuallyadditions.mod.items.ActuallyItems;
import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Amend only AA's drill energy capability, preserving its normal provider
 * for every other energy item and keeping the original extraction limit. */
@Mixin(value=ActuallyItems.class,remap=false)
public abstract class ActuallyItemsToolEnergyMixin {
    @Redirect(method="registerCapabilities",
            at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/capabilities/RegisterCapabilitiesEvent;registerItem(Lnet/neoforged/neoforge/capabilities/ItemCapability;Lnet/neoforged/neoforge/capabilities/ICapabilityProvider;[Lnet/minecraft/world/level/ItemLike;)V"))
    private static void aama$chargeRate(RegisterCapabilitiesEvent event,
            ItemCapability<IEnergyStorage,Void> capability,
            ICapabilityProvider<ItemStack,Void,IEnergyStorage> original,ItemLike[] items){
        if(capability==Capabilities.EnergyStorage.ITEM && items.length==1 && items[0].asItem() instanceof DrillItem drill){
            event.registerItem(capability,(stack,ctx)->ToolEnergy.storage(
                    (MutableDataComponentHolder)(Object)stack,ActuallyComponents.ENERGY_STORAGE.get(),drill.maxPower,drill.transfer),items);
        }else{
            event.registerItem(capability,original,items);
        }
    }
}
