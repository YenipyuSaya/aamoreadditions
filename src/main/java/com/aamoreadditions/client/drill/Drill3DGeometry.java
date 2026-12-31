package com.aamoreadditions.client.drill;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 3D AA Drill geometry; upgrade cartridge revised in V13.
 * Coordinates are in Blockbench / Minecraft model units (16 units = 1 block).
 */
public final class Drill3DGeometry {
    public static final float ATLAS_W = 256.0f;
    public static final float ATLAS_H = 128.0f;

    public enum Tile {
        SHELL(0, 0),
        FRAME(16, 0),
        DARK(32, 0),
        BLACK(48, 0),
        STEEL(0, 16),
        STEEL_L(16, 16),
        BIT(32, 16),
        BIT_D(48, 16),
        FLUTE(0, 32),
        ENERGY(16, 32),
        RUBBER(32, 32),
        LATCH(48, 32),
        SHELL_PANEL(0, 48),
        GRAD_FULL(0, 80),
        DIAMOND(0, 0),
        DIAMOND_GROOVE(0, 0);

        public final int tx;
        public final int ty;

        Tile(int tx, int ty) {
            this.tx = tx;
            this.ty = ty;
        }
    }

    public record Cube(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            Tile tile,
            int gradGrooveIndex // >= 0 for gradg_0..15, else -1
    ) {
        public static Cube of(double x0, double y0, double z0, double x1, double y1, double z1, Tile tile) {
            return new Cube((float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1, tile, -1);
        }

        public static Cube gradGroove(double x0, double y0, double z0, double x1, double y1, double z1, int gi) {
            return new Cube((float) x0, (float) y0, (float) z0, (float) x1, (float) y1, (float) z1, Tile.GRAD_FULL, gi);
        }
    }

    public static final List<Cube> STATIC_BODY;
    public static final List<Cube> TINTED_PARTS;
    public static final List<Cube> ENERGY_GLOW;
    public static final List<Cube> DRILL_HEAD_ATLAS;
    public static final List<Cube> DRILL_HEAD_DIAMOND;
    public static final List<Cube> DRILL_HEAD_DIAMOND_GROOVE;
    public static final List<Cube> UPGRADE_HATCH;
    public static final List<Cube> UPGRADE_CORE_BODY;
    public static final List<Cube> UPGRADE_CORE_GLOW;

    // Group pivots (model units)
    public static final float DRILL_HEAD_PIVOT_X = 8.0f;
    public static final float DRILL_HEAD_PIVOT_Y = 8.0f;
    public static final float DRILL_HEAD_PIVOT_Z = 8.0f;

    public static final float HATCH_PIVOT_X = 8.0f;
    public static final float HATCH_PIVOT_Y = 11.0f;
    public static final float HATCH_PIVOT_Z = 14.0f;

    // Interior pocket matches the hatch; the cartridge has 0.08 model-unit
    // clearance on each side, so it can move without clipping or coplanar faces.
    public static final float UPGRADE_POCKET_X0 = 6f, UPGRADE_POCKET_X1 = 10f;
    public static final float UPGRADE_POCKET_Z0 = 9f, UPGRADE_POCKET_Z1 = 14f;
    public static final float UPGRADE_POCKET_BOTTOM = 5.20f;
    public static final float UPGRADE_POCKET_TOP = 11f;

    static {
        List<Cube> body = new ArrayList<>();
        List<Cube> tinted = new ArrayList<>();
        List<Cube> glow = new ArrayList<>();
        List<Cube> headAtlas = new ArrayList<>();
        List<Cube> headDiamond = new ArrayList<>();
        List<Cube> headDiamondGroove = new ArrayList<>();
        List<Cube> hatch = new ArrayList<>();
        List<Cube> coreBody = new ArrayList<>();
        List<Cube> coreGlow = new ArrayList<>();

        // ===== body_frame (dark metal; top & left side solid dark metal, zero blue bleed) =====
        body.add(Cube.of(4.75, 4.75, 8, 11.25, 11.25, 9, Tile.FRAME));
        body.add(Cube.of(4.75, 4.75, 14, 11.25, 11.25, 15, Tile.FRAME));
        // Hollow upgrade bay: actual floor and two side walls instead of a solid
        // steel block intersecting the lift. Front/rear frame cubes close the ends.
        body.add(Cube.of(5, 5, 9, 11, UPGRADE_POCKET_BOTTOM, 14, Tile.STEEL));
        body.add(Cube.of(5, UPGRADE_POCKET_BOTTOM, 9, UPGRADE_POCKET_X0, 11, 14, Tile.STEEL));
        body.add(Cube.of(UPGRADE_POCKET_X1, UPGRADE_POCKET_BOTTOM, 9, 11, 11, 14, Tile.STEEL));
        double[][] corners = {{4.85, 4.85}, {10.15, 4.85}, {4.85, 10.15}, {10.15, 10.15}};
        for (double[] c : corners) {
            body.add(Cube.of(c[0], c[1], 9, c[0] + 1.0, c[1] + 1.0, 14, Tile.FRAME));
        }
        body.add(Cube.of(5.8, 11.0, 9, UPGRADE_POCKET_X0, 11.12, 14, Tile.FRAME));
        body.add(Cube.of(UPGRADE_POCKET_X1, 11.0, 9, 10.2, 11.12, 14, Tile.FRAME));
        for (double z0 : new double[]{9.4, 13.5}) {
            body.add(Cube.of(5.25, 11.0, z0, 5.6, 11.1, z0 + 0.35, Tile.STEEL_L));
            body.add(Cube.of(10.4, 11.0, z0, 10.75, 11.1, z0 + 0.35, Tile.STEEL_L));
        }
        // Left side plate & panel lines & rivets & vents
        body.add(Cube.of(4.86, 5.9, 9.4, 5.0, 10.1, 13.6, Tile.FRAME));
        body.add(Cube.of(4.82, 9.75, 9.7, 4.87, 9.9, 13.3, Tile.BLACK));
        body.add(Cube.of(4.82, 6.1, 9.7, 4.87, 6.25, 13.3, Tile.BLACK));
        body.add(Cube.of(4.82, 6.25, 13.15, 4.87, 9.75, 13.3, Tile.BLACK));
        double[][] leftRivets = {{9.35, 9.7}, {6.35, 9.7}, {9.35, 13.0}, {6.35, 13.0}};
        for (double[] r : leftRivets) {
            body.add(Cube.of(4.78, r[0], r[1], 4.87, r[0] + 0.3, r[1] + 0.3, Tile.STEEL_L));
        }
        for (int i = 0; i < 3; i++) {
            double z0 = 12.0 + i * 0.55;
            body.add(Cube.of(4.8, 8.9, z0, 4.87, 9.45, z0 + 0.3, Tile.BLACK));
        }
        body.add(Cube.of(6, 4.85, 10, 10, 5.0, 13.5, Tile.FRAME));
        // Rear hatch hinges (fixed on body_frame)
        body.add(Cube.of(6.2, 11.0, 14.0, 7.1, 11.75, 14.3, Tile.FRAME));
        body.add(Cube.of(8.9, 11.0, 14.0, 9.8, 11.75, 14.3, Tile.FRAME));

        // ===== Right-side vents & energy recess (untinted) =====
        for (int i = 0; i < 3; i++) {
            double z0 = 12.2 + i * 0.5;
            body.add(Cube.of(11.16, 9.25, z0, 11.24, 9.75, z0 + 0.28, Tile.BLACK));
        }
        body.add(Cube.of(11.16, 6.5, 9.8, 11.2, 7.7, 11.9, Tile.BLACK));
        glow.add(Cube.of(11.2, 6.75, 10.0, 11.28, 7.45, 11.7, Tile.ENERGY));

        // ===== TINTED PART #1: Right-side body panel ("screen") =====
        tinted.add(Cube.of(11.0, 5.9, 9.4, 11.16, 10.1, 13.6, Tile.SHELL));
        tinted.add(Cube.of(11.0, 10.1, 9.4, 11.1, 10.25, 13.6, Tile.SHELL_PANEL));
        tinted.add(Cube.of(11.0, 5.75, 9.4, 11.1, 5.9, 13.6, Tile.SHELL_PANEL));

        // ===== rear_handle (D-handle) =====
        body.add(Cube.of(6.5, 9.3, 15, 9.5, 11.0, 18.5, Tile.STEEL));
        body.add(Cube.of(6.5, 4.6, 17, 9.5, 9.3, 18.5, Tile.RUBBER));
        for (int i = 0; i < 3; i++) {
            double y0 = 5.3 + i * 1.3;
            body.add(Cube.of(6.4, y0, 16.92, 9.6, y0 + 0.35, 18.58, Tile.BLACK));
        }
        body.add(Cube.of(6.5, 3.4, 13.5, 9.5, 4.6, 18.5, Tile.STEEL));
        body.add(Cube.of(7.3, 8.1, 15.3, 8.7, 9.3, 16.1, Tile.LATCH));
        body.add(Cube.of(6.4, 9.3, 16.9, 9.6, 10.0, 18.6, Tile.FRAME));

        // ===== side_handle (left side perpendicular grip, axis-aligned cubes) =====
        body.add(Cube.of(4.3, 6.9, 8.9, 5.0, 9.1, 11.1, Tile.STEEL));
        body.add(Cube.of(4.0, 7.15, 9.15, 4.3, 8.85, 10.85, Tile.FRAME));
        body.add(Cube.of(0.8, 7.3, 9.3, 4.0, 8.7, 10.7, Tile.RUBBER));
        body.add(Cube.of(0.8, 7.1, 9.5, 4.0, 8.9, 10.5, Tile.RUBBER));
        body.add(Cube.of(0.8, 7.5, 9.1, 4.0, 8.5, 10.9, Tile.RUBBER));
        for (double x0 : new double[]{1.5, 2.3, 3.1}) {
            body.add(Cube.of(x0, 7.25, 9.25, x0 + 0.22, 8.75, 10.75, Tile.BLACK));
            body.add(Cube.of(x0, 7.05, 9.45, x0 + 0.22, 8.95, 10.55, Tile.BLACK));
            body.add(Cube.of(x0, 7.45, 9.05, x0 + 0.22, 8.55, 10.95, Tile.BLACK));
        }
        body.add(Cube.of(0.8, 7.2, 9.2, 0.95, 8.8, 10.8, Tile.STEEL));

        // ===== TINTED PART #2: Outer end cap of left side handle =====
        tinted.add(Cube.of(0.2, 7.1, 9.1, 0.8, 8.9, 10.9, Tile.SHELL));

        // ===== upgrade_hatch (hinged at rear (8, 11, 14), flips UP & BACK +112 deg) =====
        hatch.add(Cube.of(6, 11, 9, 10, 11.6, 14, Tile.STEEL));
        hatch.add(Cube.of(6.6, 11.55, 9.9, 9.4, 11.68, 12.9, Tile.DARK));
        hatch.add(Cube.of(7.25, 11.2, 8.8, 8.75, 11.7, 9.3, Tile.LATCH));

        // ===== upgrade cartridge: I profile across X, double framed window across Z =====
        // The two wide plates fill the mouth (with a small running clearance).
        // The middle is narrow only in X; its Z ends are flush with BOTH plates.
        final double capX0 = 6.08, capX1 = 9.92, capZ0 = 9.08, capZ1 = 13.92;
        coreBody.add(Cube.of(capX0, 5.20, capZ0, capX1, 5.82, capZ1, Tile.STEEL));
        coreBody.add(Cube.of(capX0, 10.28, capZ0, capX1, 10.90, capZ1, Tile.STEEL));

        final double webX0 = 6.90, webX1 = 9.10;
        final double frontInside = 9.63, rearInside = 13.37;
        // Two full-height end posts plus three crossbars outline the figure 8.
        coreBody.add(Cube.of(webX0, 5.82, capZ0, webX1, 10.28, frontInside, Tile.FRAME));
        coreBody.add(Cube.of(webX0, 5.82, rearInside, webX1, 10.28, capZ1, Tile.FRAME));
        coreBody.add(Cube.of(webX0, 5.82, frontInside, webX1, 6.22, rearInside, Tile.FRAME));
        coreBody.add(Cube.of(webX0, 7.82, frontInside, webX1, 8.28, rearInside, Tile.FRAME));
        coreBody.add(Cube.of(webX0, 9.88, frontInside, webX1, 10.28, rearInside, Tile.FRAME));

        // Separate blue inserts seated INSIDE the openings, recessed on both X
        // faces. No surface strips on the outside, top or bottom of the cartridge.
        coreGlow.add(Cube.of(7.14, 6.22, frontInside, 8.86, 7.82, rearInside, Tile.ENERGY));
        coreGlow.add(Cube.of(7.14, 8.28, frontInside, 8.86, 9.88, rearInside, Tile.ENERGY));

        // ===== drill_head (6-tier stepped cone + dual spiral grooves, pivot (8, 8, 8)) =====
        headAtlas.add(Cube.of(4.6, 4.6, 7, 11.4, 11.4, 8, Tile.DARK));
        double[][] jaws = {{4.55, 7.4}, {10.85, 7.4}, {7.4, 4.55}, {7.4, 10.85}};
        for (double[] j : jaws) {
            double x1 = j[0] != 7.4 ? j[0] + 0.6 : j[0] + 1.2;
            double y1 = j[1] != 7.4 ? j[1] + 0.6 : j[1] + 1.2;
            headAtlas.add(Cube.of(j[0], j[1], 7.15, x1, y1, 7.85, Tile.STEEL_L));
        }

        final double CX = 8.0, CY = 8.0;
        final double PITCH = 14.0;
        final double GROOVE_W = 0.85;
        final double GROOVE_D = 0.22;
        final int N_FLUTES = 2;
        final double STEP = 0.25; // crisp dual helix while keeping vertex count super light for 60+ FPS
        final double Z_BASE_BACK = 7.0;
        final int GRAD_N = 16;

        record Tier(String name, double h, double zf, double zb) {}
        Tier[] tiers = {
                new Tier("base", 4.00, 4.5, 7.0),
                new Tier("t2",   3.25, 2.0, 4.5),
                new Tier("t3",   2.50, 0.0, 2.0),
                new Tier("t4",   1.75, -1.8, 0.0),
                new Tier("tip",  1.00, -3.3, -1.8),
        };

        for (Tier tier : tiers) {
            double h = tier.h();
            double hc = h - GROOVE_D;
            double gw = Math.min(GROOVE_W, h * 0.9);
            boolean isTip = "tip".equals(tier.name());
            boolean isT4 = "t4".equals(tier.name());

            if (isTip) {
                headDiamondGroove.add(Cube.of(CX - hc, CY - hc, tier.zf(), CX + hc, CY + hc, tier.zb(), Tile.DIAMOND_GROOVE));
            } else {
                headAtlas.add(Cube.of(CX - hc, CY - hc, tier.zf(), CX + hc, CY + hc, tier.zb(), Tile.FLUTE));
            }

            // 4 land slabs
            double[][][] faces = {
                    {{CX + hc, CY - h, tier.zf()}, {CX + h, CY + h, tier.zb()}},
                    {{CX - h, CY - h, tier.zf()},  {CX - hc, CY + h, tier.zb()}},
                    {{CX - h, CY + hc, tier.zf()}, {CX + h, CY + h, tier.zb()}},
                    {{CX - h, CY - h, tier.zf()},  {CX + h, CY - hc, tier.zb()}},
            };
            for (double[][] ft : faces) {
                if (isTip) {
                    headDiamond.add(Cube.of(ft[0][0], ft[0][1], ft[0][2], ft[1][0], ft[1][1], ft[1][2], Tile.DIAMOND));
                } else if (isT4) {
                    headAtlas.add(Cube.of(ft[0][0], ft[0][1], ft[0][2], ft[1][0], ft[1][1], ft[1][2], Tile.GRAD_FULL));
                } else {
                    headAtlas.add(Cube.of(ft[0][0], ft[0][1], ft[0][2], ft[1][0], ft[1][1], ft[1][2], Tile.BIT));
                }
            }

            // Dual spiral groove flutes
            int n = Math.max(1, (int) Math.round((tier.zb() - tier.zf()) / STEP));
            double dz = (tier.zb() - tier.zf()) / n;
            for (int sN = 0; sN < n; sN++) {
                double z0 = tier.zf() + sN * dz;
                double z1 = z0 + dz;
                double zc = (z0 + z1) * 0.5;
                for (int k = 0; k < N_FLUTES; k++) {
                    double thDeg = 90.0 + 360.0 * (Z_BASE_BACK - zc) / PITCH + k * (360.0 / N_FLUTES);
                    double th = Math.toRadians(thDeg);
                    double c = Math.cos(th), sn = Math.sin(th);
                    int faceId;
                    if (Math.abs(c) >= Math.abs(sn)) {
                        faceId = c > 0 ? 0 : 1; // +x : -x
                    } else {
                        faceId = sn > 0 ? 2 : 3; // +y : -y
                    }
                    double t = (faceId < 2) ? (h * sn / c) : (h * c / sn);
                    double hw = gw * 0.5;
                    double t0 = Math.max(-h, t - hw);
                    double t1 = Math.min(h, t + hw);
                    if (t1 - t0 < 0.2) continue;

                    double fx0, fy0, fx1, fy1;
                    switch (faceId) {
                        case 0 -> { fx0 = CX + hc; fy0 = CY + t0; fx1 = CX + h + 0.03; fy1 = CY + t1; }
                        case 1 -> { fx0 = CX - h - 0.03; fy0 = CY + t0; fx1 = CX - hc; fy1 = CY + t1; }
                        case 2 -> { fx0 = CX + t0; fy0 = CY + hc; fx1 = CX + t1; fy1 = CY + h + 0.03; }
                        default -> { fx0 = CX + t0; fy0 = CY - h - 0.03; fx1 = CX + t1; fy1 = CY - hc; }
                    }

                    if (isTip) {
                        headDiamondGroove.add(Cube.of(fx0, fy0, z0, fx1, fy1, z1, Tile.DIAMOND_GROOVE));
                    } else if (isT4) {
                        double frac = (zc - tier.zf()) / (tier.zb() - tier.zf());
                        int gi = Math.max(0, Math.min(GRAD_N - 1, (int) Math.round(frac * (GRAD_N - 1))));
                        headAtlas.add(Cube.gradGroove(fx0, fy0, z0, fx1, fy1, z1, gi));
                    } else {
                        headAtlas.add(Cube.of(fx0, fy0, z0, fx1, fy1, z1, Tile.FLUTE));
                    }
                }
            }
        }

        // Front 1x1 diamond tip point
        headDiamond.add(Cube.of(7.5, 7.5, -3.8, 8.5, 8.5, -3.3, Tile.DIAMOND));

        STATIC_BODY = Collections.unmodifiableList(body);
        TINTED_PARTS = Collections.unmodifiableList(tinted);
        ENERGY_GLOW = Collections.unmodifiableList(glow);
        DRILL_HEAD_ATLAS = Collections.unmodifiableList(headAtlas);
        DRILL_HEAD_DIAMOND = Collections.unmodifiableList(headDiamond);
        DRILL_HEAD_DIAMOND_GROOVE = Collections.unmodifiableList(headDiamondGroove);
        UPGRADE_HATCH = Collections.unmodifiableList(hatch);
        UPGRADE_CORE_BODY = Collections.unmodifiableList(coreBody);
        UPGRADE_CORE_GLOW = Collections.unmodifiableList(coreGlow);
    }

    private Drill3DGeometry() {}
}
