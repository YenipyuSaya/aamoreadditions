package com.aamoreadditions.laser;

import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Coordinate lock for energy relays applies only between two BOTH relays on bidirectional storages. */
public class EnergyBothRuleTest {
    private record Cap(boolean extract, boolean receive) implements IEnergyStorage {
        @Override public int receiveEnergy(int maxReceive, boolean simulate) { return 0; }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return 0; }
        @Override public int getMaxEnergyStored() { return 0; }
        @Override public boolean canExtract() { return extract; }
        @Override public boolean canReceive() { return receive; }
    }

    private static final IEnergyStorage GENERATOR = new Cap(true, false);
    private static final IEnergyStorage MACHINE = new Cap(false, true);
    private static final IEnergyStorage BATTERY = new Cap(true, true);

    private static final BlockPos SMALL = new BlockPos(0, 1, 0);
    private static final BlockPos LARGE = new BlockPos(0, 5, 0);

    private static boolean send(Mode om, IEnergyStorage oc, BlockPos op, Mode rm, IEnergyStorage rc, BlockPos rp) {
        return EnergyTransfer.canSendTo(om, oc, op, rm, rc, rp);
    }

    @Test
    void bothGeneratorAtLargerRankSendsToBothMachineAtSmallerRank() {
        assertTrue(send(Mode.BOTH, GENERATOR, LARGE, Mode.BOTH, MACHINE, SMALL));
        assertTrue(send(Mode.BOTH, GENERATOR, SMALL, Mode.BOTH, MACHINE, LARGE));
    }

    @Test
    void bothBatteryAtLargerRankSendsToBothMachineAtSmallerRank() {
        assertTrue(send(Mode.BOTH, BATTERY, LARGE, Mode.BOTH, MACHINE, SMALL));
        assertTrue(send(Mode.BOTH, MACHINE, LARGE, Mode.BOTH, BATTERY, SMALL));
    }

    @Test
    void severalBothMachinesEachDecidedIndependently() {
        // Origin battery at a middle rank; earlier and later machines are both allowed receivers.
        BlockPos origin = new BlockPos(0, 3, 0);
        assertTrue(send(Mode.BOTH, BATTERY, origin, Mode.BOTH, MACHINE, SMALL));
        assertTrue(send(Mode.BOTH, BATTERY, origin, Mode.BOTH, MACHINE, LARGE));
        // A machine origin never extracts, but nothing about other demand blocks it as receiver.
        assertTrue(send(Mode.BOTH, GENERATOR, LARGE, Mode.BOTH, MACHINE, origin));
    }

    @Test
    void bothBatteriesLockByRank() {
        assertTrue(send(Mode.BOTH, BATTERY, SMALL, Mode.BOTH, BATTERY, LARGE));
        assertFalse(send(Mode.BOTH, BATTERY, LARGE, Mode.BOTH, BATTERY, SMALL));
        // Tie-break Z then X.
        assertTrue(send(Mode.BOTH, BATTERY, new BlockPos(9, 2, 1), Mode.BOTH, BATTERY, new BlockPos(0, 2, 2)));
        assertFalse(send(Mode.BOTH, BATTERY, new BlockPos(0, 2, 2), Mode.BOTH, BATTERY, new BlockPos(9, 2, 1)));
        assertTrue(send(Mode.BOTH, BATTERY, new BlockPos(1, 2, 2), Mode.BOTH, BATTERY, new BlockPos(2, 2, 2)));
        assertFalse(send(Mode.BOTH, BATTERY, new BlockPos(2, 2, 2), Mode.BOTH, BATTERY, new BlockPos(1, 2, 2)));
    }

    @Test
    void inputOrOutputModeWithBatteryIgnoresRank() {
        assertTrue(send(Mode.INPUT_ONLY, BATTERY, LARGE, Mode.BOTH, BATTERY, SMALL));
        assertTrue(send(Mode.BOTH, BATTERY, LARGE, Mode.OUTPUT_ONLY, BATTERY, SMALL));
        assertTrue(send(Mode.INPUT_ONLY, BATTERY, LARGE, Mode.OUTPUT_ONLY, BATTERY, SMALL));
        assertTrue(send(Mode.BOTH, BATTERY, LARGE, Mode.BOTH, null, SMALL));
    }
}
