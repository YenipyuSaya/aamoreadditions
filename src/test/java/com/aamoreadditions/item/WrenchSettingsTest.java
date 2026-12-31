package com.aamoreadditions.item;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WrenchSettingsTest {
    @Test void stripRemovesExcludedKeepsSettingsAndNestedFilterItems() {
        CompoundTag src = new CompoundTag();
        src.putInt("Energy", 12345);
        src.putBoolean("OnlyOres", true);
        src.putBoolean("IsPulseMode", true);
        src.putBoolean("Redstone", true);
        src.putBoolean("StopDrop", true);
        src.putInt("TicksElapsed", 99);
        src.putInt("CheckX", 1);
        src.put("Items", new CompoundTag());
        src.put("Fluid", new CompoundTag());
        src.putInt("Cache", 3);
        src.putInt("Amount", 7);
        src.put("AAMAExtra", new CompoundTag());
        src.putBoolean("AAMAMode", true);
        src.putBoolean("aamoreadditions_farmer_memory_mode", true);
        src.put("aamoreadditions_farmer_memory", new CompoundTag());
        src.put("aamoreadditions_farmer_growth_ring", new CompoundTag());
        src.put("aamoreadditions_digger_fillers", new CompoundTag());
        src.putInt("aamoreadditions_p2p_poll_pointer", 4);
        src.putBoolean("aamoreadditions_p2p", true);
        CompoundTag filter = new CompoundTag();
        filter.put("Items", new CompoundTag());
        filter.putBoolean("Whitelist", true);
        src.put("aamoreadditions_p2p_filter", filter);
        src.putInt("Priority", 2);
        src.put("neoforge:attachments", new CompoundTag());

        CompoundTag out = WrenchSettings.strip(src);

        assertFalse(out.contains("Energy"));
        assertFalse(out.contains("Items"));
        assertFalse(out.contains("Fluid"));
        assertFalse(out.contains("Redstone"));
        assertFalse(out.contains("StopDrop"));
        assertFalse(out.contains("TicksElapsed"));
        assertFalse(out.contains("CheckX"));
        assertFalse(out.contains("Cache"));
        assertFalse(out.contains("Amount"));
        assertFalse(out.contains("AAMAExtra"));
        assertFalse(out.contains("aamoreadditions_farmer_memory"));
        assertFalse(out.contains("aamoreadditions_farmer_growth_ring"));
        assertFalse(out.contains("aamoreadditions_digger_fillers"));
        assertFalse(out.contains("aamoreadditions_p2p_poll_pointer"));
        assertFalse(out.contains("neoforge:attachments"));

        assertTrue(out.getBoolean("OnlyOres"));
        assertTrue(out.getBoolean("IsPulseMode"));
        assertTrue(out.getBoolean("AAMAMode"));
        assertTrue(out.getBoolean("aamoreadditions_farmer_memory_mode"));
        assertTrue(out.getBoolean("aamoreadditions_p2p"));
        assertEquals(2, out.getInt("Priority"));
        assertTrue(out.contains("aamoreadditions_p2p_filter"));
        assertTrue(out.getCompound("aamoreadditions_p2p_filter").contains("Items"),
                "filter ghost items are settings and stay nested");
    }

    @Test void modeOrderWraps() {
        assertEquals(WrenchMode.SETTINGS, WrenchMode.RELAY.next());
        assertEquals(WrenchMode.UPGRADES, WrenchMode.SETTINGS.next());
        assertEquals(WrenchMode.DISMANTLE, WrenchMode.UPGRADES.next());
        assertEquals(WrenchMode.RELAY, WrenchMode.DISMANTLE.next());
        assertEquals(WrenchMode.DISMANTLE, WrenchMode.RELAY.previous());
    }
}
