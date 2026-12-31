package com.aamoreadditions.chainsaw;

import com.aamoreadditions.AAMoreAdditions;
import de.ellpeck.actuallyadditions.mod.components.ActuallyComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.aamoreadditions.power.ToolEnergy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid=AAMoreAdditions.MODID,bus=EventBusSubscriber.Bus.MOD)
public final class ChainsawRegistration {
    public static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID,"chainsaw_light_blue");
    public static final ResourceLocation CORE_ID=ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID,"chainsaw_core");
    public static java.util.List<ResourceLocation> colorIds(){
        return ChainsawColors.allColors().keySet().stream()
                .map(path -> ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID,path)).toList();
    }
    @SubscribeEvent public static void register(RegisterEvent e){
        for(var id:colorIds())e.register(Registries.ITEM,id,ChainsawItem::new);
        e.register(Registries.ITEM,CORE_ID,()->new Item(new Item.Properties()));
    }
    @SubscribeEvent public static void energy(RegisterCapabilitiesEvent e){
        e.registerItem(Capabilities.EnergyStorage.ITEM,(stack,ctx)->ToolEnergy.storage(
            (MutableDataComponentHolder)(Object)stack,ActuallyComponents.ENERGY_STORAGE.get(),ChainsawStats.CAPACITY,ChainsawStats.TRANSFER),
            colorIds().stream().map(BuiltInRegistries.ITEM::get).toArray(Item[]::new));
    }
    @SubscribeEvent public static void tab(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey().equals(AAMoreAdditions.TAB.getKey())){
            e.accept(BuiltInRegistries.ITEM.get(CORE_ID));
            // Exactly like AA's creative tab: ordinary entries followed by
            // fully charged copies of the same item IDs (not new registry items).
            for(var id:colorIds())e.accept(new ItemStack(BuiltInRegistries.ITEM.get(id)));
            for(var id:colorIds()){
                var charged=new ItemStack(BuiltInRegistries.ITEM.get(id));
                charged.set(ActuallyComponents.ENERGY_STORAGE.get(),ChainsawStats.CAPACITY);
                e.accept(charged);
            }
        }
    }
    private ChainsawRegistration(){}
}
