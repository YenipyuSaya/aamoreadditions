package com.aamoreadditions.laser;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class LaserConnectionOrderDataTest {
    private static final HolderLookup.Provider PROVIDER = RegistryAccess.EMPTY;

    @Test
    void keyIsCanonicalRegardlessOfArgumentOrder() {
        BlockPos a = new BlockPos(1, 64, -3);
        BlockPos b = new BlockPos(-7, 70, 2);
        assertEquals(LaserConnections.key(a, b), LaserConnections.key(b, a));
        assertNotEquals(LaserConnections.key(a, b), LaserConnections.key(a, new BlockPos(-7, 70, 3)));
    }

    @Test
    void recordIfAbsentKeepsFirstSequence() {
        LaserConnectionOrderData d = new LaserConnectionOrderData();
        assertTrue(d.recordIfAbsent("a"));
        assertTrue(d.recordIfAbsent("b"));
        assertEquals(1L, d.sequence("a"));
        assertEquals(2L, d.sequence("b"));
        assertFalse(d.recordIfAbsent("a")); // rebuild re-add
        assertEquals(1L, d.sequence("a"));
        assertEquals(0L, d.sequence("missing"));
    }

    @Test
    void forgetAllowsFreshSequenceLater() {
        LaserConnectionOrderData d = new LaserConnectionOrderData();
        d.recordIfAbsent("a");
        assertTrue(d.forget("a"));
        assertFalse(d.forget("a"));
        assertEquals(0L, d.sequence("a"));
        d.recordIfAbsent("a");
        assertEquals(2L, d.sequence("a"));
    }

    @Test
    void nbtRoundTripPreservesOrderAndNextSeq() {
        LaserConnectionOrderData d = new LaserConnectionOrderData();
        d.recordIfAbsent("0,64,0|1,64,0");
        d.recordIfAbsent("0,64,0|2,64,0");
        d.recordIfAbsent("0,64,0|3,64,0");
        d.forget("0,64,0|2,64,0");
        CompoundTag tag = d.save(new CompoundTag(), PROVIDER);
        LaserConnectionOrderData loaded = LaserConnectionOrderData.load(tag, PROVIDER);
        assertEquals(1L, loaded.sequence("0,64,0|1,64,0"));
        assertEquals(0L, loaded.sequence("0,64,0|2,64,0"));
        assertEquals(3L, loaded.sequence("0,64,0|3,64,0"));
        assertEquals(4L, loaded.nextSeq());
        loaded.recordIfAbsent("0,64,0|4,64,0");
        assertEquals(4L, loaded.sequence("0,64,0|4,64,0"));
        assertEquals(3, loaded.size());
    }

    @Test
    void loadRepairsNextSeqWhenMissing() {
        LaserConnectionOrderData d = new LaserConnectionOrderData();
        d.recordIfAbsent("x");
        d.recordIfAbsent("y");
        CompoundTag tag = d.save(new CompoundTag(), PROVIDER);
        tag.remove("NextSeq");
        LaserConnectionOrderData loaded = LaserConnectionOrderData.load(tag, PROVIDER);
        loaded.recordIfAbsent("z");
        assertEquals(3L, loaded.sequence("z"));
    }
}
