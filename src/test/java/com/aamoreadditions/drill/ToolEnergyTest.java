package com.aamoreadditions.drill;

import com.aamoreadditions.power.ToolEnergy;
import com.aamoreadditions.chainsaw.ChainsawStats;
import net.minecraft.core.component.*;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class ToolEnergyTest {
    /** Real NeoForge ComponentEnergyStorage with an isolated energy component holder. */
    private static final class Holder implements MutableDataComponentHolder {
        int energy;
        Holder(int energy){this.energy=energy;}
        public DataComponentMap getComponents(){throw new UnsupportedOperationException();}
        @SuppressWarnings("unchecked") public <T> T get(DataComponentType<? extends T> type){return (T)Integer.valueOf(energy);}
        @SuppressWarnings("unchecked") public <T> T getOrDefault(DataComponentType<? extends T> type,T fallback){return (T)Integer.valueOf(energy);}
        @SuppressWarnings("unchecked") public <T> T set(DataComponentType<? super T> type,T value){int old=energy;energy=(Integer)value;return (T)Integer.valueOf(old);}
        public <T> T remove(DataComponentType<? extends T> type){throw new UnsupportedOperationException();}
        public void applyComponents(DataComponentPatch patch){throw new UnsupportedOperationException();}
        public void applyComponents(DataComponentMap map){throw new UnsupportedOperationException();}
    }
    @Test void acceptsFiveThousandAndSimulatesWithoutChangingStoredEnergy(){
        var holder=new Holder(0);
        var storage=ToolEnergy.storage(holder,null,ChainsawStats.CAPACITY,ChainsawStats.TRANSFER);
        assertEquals(5000,storage.receiveEnergy(50000,true));assertEquals(0,holder.energy);
        assertEquals(5000,storage.receiveEnergy(50000,false));assertEquals(5000,holder.energy);
        assertEquals(1200,storage.receiveEnergy(1200,false));assertEquals(6200,holder.energy);
    }
    @Test void capacityAndExtractionRemainUnchanged(){
        var holder=new Holder(249997);
        var cap=ToolEnergy.storage(holder,null,250000,1000);
        assertEquals(250000,cap.getMaxEnergyStored());
        assertEquals(3,cap.receiveEnergy(5000,false));assertEquals(250000,holder.energy);
        assertEquals(0,cap.receiveEnergy(5000,false));
        assertEquals(1000,cap.extractEnergy(5000,false));assertEquals(249000,holder.energy);
        assertEquals(50,cap.extractEnergy(50,false));assertEquals(248950,holder.energy);
    }
    @Test void fiftyChargeTicksFromEmptyWithSufficientSupplyAndRecreatedWrappers(){
        var holder=new Holder(0);int source=250000;
        for(int t=0;t<50;t++){
            var cap=ToolEnergy.storage(holder,null,250000,1000);
            int n=cap.receiveEnergy(source,false);assertEquals(5000,n);source-=n;
        }
        assertEquals(0,source);assertEquals(250000,holder.energy);
    }
    @Test void onlyDrillProviderIsReplacedAndAllChainsawVariantsUseSameStorage()throws Exception{
        var main=Path.of("src/main/java/com/aamoreadditions");
        var mixin=Files.readString(main.resolve("mixin/ActuallyItemsToolEnergyMixin.java"));
        assertTrue(mixin.contains("items[0].asItem() instanceof DrillItem drill"));
        assertTrue(mixin.contains("drill.maxPower,drill.transfer"));
        assertTrue(mixin.contains("event.registerItem(capability,original,items)"));
        assertTrue(Files.readString(Path.of("src/main/resources/aamoreadditions.mixins.json")).contains("ActuallyItemsToolEnergyMixin"));
        var saw=Files.readString(main.resolve("chainsaw/ChainsawRegistration.java"));
        assertTrue(saw.contains("ToolEnergy.storage("));
        assertTrue(saw.contains("ChainsawStats.CAPACITY,ChainsawStats.TRANSFER"));
        assertTrue(saw.contains("charged.set(ActuallyComponents.ENERGY_STORAGE.get(),ChainsawStats.CAPACITY)"));
        assertEquals(250000,ChainsawStats.CAPACITY);assertEquals(1000,ChainsawStats.TRANSFER);
    }
}
