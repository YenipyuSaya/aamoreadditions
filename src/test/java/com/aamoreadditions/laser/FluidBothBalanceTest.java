package com.aamoreadditions.laser;

import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** BOTH-to-BOTH fluid transfer is capped by the amount difference so two tanks cannot ping-pong. */
public class FluidBothBalanceTest {
    private static final int FREE = Integer.MAX_VALUE;

    private static int cap(Mode om, Mode rm, int src, int sink, boolean srcBack, boolean sinkBack) {
        return FluidTransfer.balanceCap(om, rm, src, sink, srcBack, sinkBack);
    }

    @Test
    void bothTanksLevelOutAndStop() {
        int moved = cap(Mode.BOTH, Mode.BOTH, 1000, 0, true, true);
        assertEquals(500, moved);
        int a = 1000 - moved, b = 0 + moved;
        assertEquals(500, a);
        assertEquals(500, b);
        assertEquals(0, cap(Mode.BOTH, Mode.BOTH, a, b, true, true));
        assertEquals(0, cap(Mode.BOTH, Mode.BOTH, b, a, true, true));
    }

    @Test
    void oneMbDifferenceDoesNotBounce() {
        int moved = cap(Mode.BOTH, Mode.BOTH, 1001, 0, true, true);
        assertEquals(500, moved);
        int a = 1001 - moved, b = moved;
        assertEquals(501, a);
        assertEquals(500, b);
        assertEquals(0, cap(Mode.BOTH, Mode.BOTH, a, b, true, true));
        assertEquals(0, cap(Mode.BOTH, Mode.BOTH, b, a, true, true));
    }

    @Test
    void lessDoesNotFlowToMore() {
        assertEquals(0, cap(Mode.BOTH, Mode.BOTH, 500, 800, true, true));
    }

    @Test
    void bothConsumerSinkIsNotLimited() {
        assertEquals(FREE, cap(Mode.BOTH, Mode.BOTH, 1000, 2000, true, false));
    }

    @Test
    void bothProducerSourceIsNotLimited() {
        assertEquals(FREE, cap(Mode.BOTH, Mode.BOTH, 1000, 0, false, true));
        assertEquals(FREE, cap(Mode.BOTH, Mode.BOTH, 100, 900, false, true));
    }

    @Test
    void inputOrOutputModeIsNotLimited() {
        for (Mode om : Mode.values()) {
            for (Mode rm : Mode.values()) {
                if (om == Mode.BOTH && rm == Mode.BOTH) continue;
                assertEquals(FREE, cap(om, rm, 500, 800, true, true), om + " -> " + rm);
                assertEquals(FREE, cap(om, rm, 100, 0, true, true), om + " -> " + rm);
            }
        }
    }
}
