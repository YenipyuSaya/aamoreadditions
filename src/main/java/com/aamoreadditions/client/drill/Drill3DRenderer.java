package com.aamoreadditions.client.drill;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.drill.DrillColorPalette;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Pure NeoForge 1.21.1 3D renderer for the remodeled AA Drill.
 * Binds our procedural atlas for non-diamond parts and vanilla minecraft:textures/block/diamond_block.png
 * directly for the diamond-plated front tiers (zero Mojang textures bundled in our JAR).
 */
public final class Drill3DRenderer {
    public static final ResourceLocation ATLAS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/item/drill_3d_atlas.png");
    public static final ResourceLocation DIAMOND_BLOCK_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/block/diamond_block.png");

    private Drill3DRenderer() {}

    /**
     * Renders the 3D drill in standard item display contexts (GUI, hotbar, ground, item frame, third-person).
     */
    public static void renderItemContext(
            ItemStack stack,
            ItemDisplayContext ctx,
            boolean leftHand,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay
    ) {
        int tintRgb = DrillColorPalette.colorFor(stack);
        poseStack.pushPose();

        // Center model around its visual midpoint (8, 8, 9) in model units -> (0.5, 0.5, 0.5625) blocks
        switch (ctx) {
            case GUI -> {
                poseStack.translate(0.02f, -0.02f, 0.0f);
                poseStack.scale(0.68f, 0.68f, 0.68f);
                poseStack.mulPose(Axis.XP.rotationDegrees(26.0f));
                poseStack.mulPose(Axis.YP.rotationDegrees(-135.0f));
            }
            case GROUND -> {
                poseStack.translate(0.0f, 0.12f, 0.0f);
                poseStack.scale(0.45f, 0.45f, 0.45f);
            }
            case FIXED -> {
                poseStack.scale(0.58f, 0.58f, 0.58f);
                poseStack.mulPose(Axis.YP.rotationDegrees(-90.0f));
            }
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                float sign = leftHand ? -1.0f : 1.0f;
                poseStack.translate(0.0f, 0.06f, 0.08f);
                poseStack.scale(0.65f, 0.65f, 0.65f);
                poseStack.mulPose(Axis.XP.rotationDegrees(15.0f));
                poseStack.mulPose(Axis.YP.rotationDegrees(sign * 4.0f));
            }
            case HEAD -> {
                poseStack.translate(0.0f, 0.25f, 0.0f);
                poseStack.scale(0.65f, 0.65f, 0.65f);
            }
            default -> {
                poseStack.scale(0.60f, 0.60f, 0.60f);
            }
        }

        // Shift model so (8, 8, 9) sits at the transform origin
        poseStack.translate(-8.0f / 16.0f, -8.0f / 16.0f, -9.0f / 16.0f);
        renderDrillModel(poseStack, buffers, packedLight, packedOverlay, tintRgb, 0f, 0f, 0f);
        poseStack.popPose();
    }

    /**
     * Renders the complete articulated 3D drill in model space (0..16 units mapped to 0..1 blocks).
     */
    public static void renderDrillModel(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay,
            int tintRgb,
            float spinDeg,
            float hatchDeg,
            float coreLiftPx
    ) {
        float tr = ((tintRgb >> 16) & 0xFF) / 255.0f;
        float tg = ((tintRgb >> 8) & 0xFF) / 255.0f;
        float tb = (tintRgb & 0xFF) / 255.0f;

        // 1. Static body + handles + tinted panels + glowing energy core (atlas)
        VertexConsumer atlasVc = buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS_TEXTURE));
        PoseStack.Pose bodyPose = poseStack.last();
        renderAtlasCubes(bodyPose, atlasVc, Drill3DGeometry.STATIC_BODY, 1f, 1f, 1f, packedLight, packedOverlay);
        renderAtlasCubes(bodyPose, atlasVc, Drill3DGeometry.TINTED_PARTS, tr, tg, tb, packedLight, packedOverlay);
        renderAtlasCubes(bodyPose, atlasVc, Drill3DGeometry.ENERGY_GLOW, 1f, 1f, 1f, LightTexture.FULL_BRIGHT, packedOverlay);

        // 2. Upgrade hatch (rotates around rear hinge (8, 11, 14) by +hatchDeg: flips UP & BACK)
        poseStack.pushPose();
        if (Math.abs(hatchDeg) > 0.001f) {
            poseStack.translate(Drill3DGeometry.HATCH_PIVOT_X / 16f, Drill3DGeometry.HATCH_PIVOT_Y / 16f, Drill3DGeometry.HATCH_PIVOT_Z / 16f);
            poseStack.mulPose(Axis.XP.rotationDegrees(hatchDeg));
            poseStack.translate(-Drill3DGeometry.HATCH_PIVOT_X / 16f, -Drill3DGeometry.HATCH_PIVOT_Y / 16f, -Drill3DGeometry.HATCH_PIVOT_Z / 16f);
        }
        renderAtlasCubes(poseStack.last(), atlasVc, Drill3DGeometry.UPGRADE_HATCH, 1f, 1f, 1f, packedLight, packedOverlay);
        poseStack.popPose();

        // 3. Upgrade core (framed cartridge; slides vertically out of the hollow pocket, lower plate remains seated)
        poseStack.pushPose();
        if (Math.abs(coreLiftPx) > 0.001f) {
            poseStack.translate(0f, coreLiftPx / 16f, 0f);
        }
        PoseStack.Pose corePose = poseStack.last();
        renderAtlasCubes(corePose, atlasVc, Drill3DGeometry.UPGRADE_CORE_BODY, 1f, 1f, 1f, packedLight, packedOverlay);
        renderAtlasCubes(corePose, atlasVc, Drill3DGeometry.UPGRADE_CORE_GLOW, 1f, 1f, 1f, LightTexture.FULL_BRIGHT, packedOverlay);
        poseStack.popPose();

        // 4. Spinning drill head (atlas tiers: chuck, base, t2, t3, t4 gradient)
        poseStack.pushPose();
        if (Math.abs(spinDeg) > 0.001f) {
            poseStack.translate(Drill3DGeometry.DRILL_HEAD_PIVOT_X / 16f, Drill3DGeometry.DRILL_HEAD_PIVOT_Y / 16f, Drill3DGeometry.DRILL_HEAD_PIVOT_Z / 16f);
            poseStack.mulPose(Axis.ZP.rotationDegrees(spinDeg));
            poseStack.translate(-Drill3DGeometry.DRILL_HEAD_PIVOT_X / 16f, -Drill3DGeometry.DRILL_HEAD_PIVOT_Y / 16f, -Drill3DGeometry.DRILL_HEAD_PIVOT_Z / 16f);
        }
        PoseStack.Pose headPose = poseStack.last();
        renderAtlasCubes(headPose, atlasVc, Drill3DGeometry.DRILL_HEAD_ATLAS, 1f, 1f, 1f, packedLight, packedOverlay);

        // 5. Spinning drill head diamond front tiers (vanilla minecraft:textures/block/diamond_block.png)
        VertexConsumer diamondVc = buffers.getBuffer(RenderType.entityCutoutNoCull(DIAMOND_BLOCK_TEXTURE));
        renderDiamondCubes(headPose, diamondVc, Drill3DGeometry.DRILL_HEAD_DIAMOND, 1.0f, packedLight, packedOverlay);
        renderDiamondCubes(headPose, diamondVc, Drill3DGeometry.DRILL_HEAD_DIAMOND_GROOVE, 0.62f, packedLight, packedOverlay);
        poseStack.popPose();
    }

    public static void renderAtlasCubes(
            PoseStack.Pose pose,
            VertexConsumer vc,
            List<Drill3DGeometry.Cube> cubes,
            float r, float g, float b,
            int light, int overlay
    ) {
        for (Drill3DGeometry.Cube c : cubes) {
            float x0 = c.x0() / 16f, y0 = c.y0() / 16f, z0 = c.z0() / 16f;
            float x1 = c.x1() / 16f, y1 = c.y1() / 16f, z1 = c.z1() / 16f;

            if (c.tile() == Drill3DGeometry.Tile.GRAD_FULL && c.gradGrooveIndex() < 0) {
                emitGradFullCube(pose, vc, x0, y0, z0, x1, y1, z1, r, g, b, light, overlay);
                continue;
            }

            float tx, ty;
            if (c.gradGrooveIndex() >= 0) {
                tx = c.gradGrooveIndex() * 16.0f;
                ty = 96.0f;
            } else {
                tx = c.tile().tx;
                ty = c.tile().ty;
            }
            float u0 = (tx + 0.1f) / Drill3DGeometry.ATLAS_W;
            float v0 = (ty + 0.1f) / Drill3DGeometry.ATLAS_H;
            float u1 = (tx + 15.9f) / Drill3DGeometry.ATLAS_W;
            float v1 = (ty + 15.9f) / Drill3DGeometry.ATLAS_H;

            emitUniformCube(pose, vc, x0, y0, z0, x1, y1, z1, u0, v0, u1, v1, r, g, b, light, overlay);
        }
    }

    public static void renderDiamondCubes(
            PoseStack.Pose pose,
            VertexConsumer vc,
            List<Drill3DGeometry.Cube> cubes,
            float shade,
            int light, int overlay
    ) {
        for (Drill3DGeometry.Cube c : cubes) {
            float x0 = c.x0() / 16f, y0 = c.y0() / 16f, z0 = c.z0() / 16f;
            float x1 = c.x1() / 16f, y1 = c.y1() / 16f, z1 = c.z1() / 16f;
            emitUniformCube(pose, vc, x0, y0, z0, x1, y1, z1, 0.02f, 0.02f, 0.98f, 0.98f, shade, shade, shade, light, overlay);
        }
    }

    private static void emitGradFullCube(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float r, float g, float b, int light, int overlay
    ) {
        // Row 80 = front diamond cyan (-Z), Row 96 = rear steel (+Z)
        float u0 = 0.1f / Drill3DGeometry.ATLAS_W;
        float u1 = 15.9f / Drill3DGeometry.ATLAS_W;
        float vFront = 80.1f / Drill3DGeometry.ATLAS_H;
        float vRear = 95.9f / Drill3DGeometry.ATLAS_H;

        // North (-Z, front rim: uniform cyan)
        quad(pose, vc,
                x1, y1, z0, u0, vFront,
                x1, y0, z0, u0, vFront,
                x0, y0, z0, u1, vFront,
                x0, y1, z0, u1, vFront,
                0, 0, -1, r, g, b, light, overlay);
        // South (+Z, rear rim: uniform steel)
        quad(pose, vc,
                x0, y1, z1, u0, vRear,
                x0, y0, z1, u0, vRear,
                x1, y0, z1, u1, vRear,
                x1, y1, z1, u1, vRear,
                0, 0, 1, r, g, b, light, overlay);
        // West (-X: z0 front cyan -> z1 rear steel)
        quad(pose, vc,
                x0, y1, z0, u0, vFront,
                x0, y0, z0, u1, vFront,
                x0, y0, z1, u1, vRear,
                x0, y1, z1, u0, vRear,
                -1, 0, 0, r, g, b, light, overlay);
        // East (+X: z0 front cyan -> z1 rear steel)
        quad(pose, vc,
                x1, y1, z1, u0, vRear,
                x1, y0, z1, u1, vRear,
                x1, y0, z0, u1, vFront,
                x1, y1, z0, u0, vFront,
                1, 0, 0, r, g, b, light, overlay);
        // Up (+Y: z0 front cyan -> z1 rear steel)
        quad(pose, vc,
                x0, y1, z0, u0, vFront,
                x0, y1, z1, u0, vRear,
                x1, y1, z1, u1, vRear,
                x1, y1, z0, u1, vFront,
                0, 1, 0, r, g, b, light, overlay);
        // Down (-Y: z0 front cyan -> z1 rear steel)
        quad(pose, vc,
                x0, y0, z1, u0, vRear,
                x0, y0, z0, u0, vFront,
                x1, y0, z0, u1, vFront,
                x1, y0, z1, u1, vRear,
                0, -1, 0, r, g, b, light, overlay);
    }

    private static void emitUniformCube(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, int light, int overlay
    ) {
        // North (-Z)
        quad(pose, vc,
                x1, y1, z0, u0, v0,
                x1, y0, z0, u0, v1,
                x0, y0, z0, u1, v1,
                x0, y1, z0, u1, v0,
                0, 0, -1, r, g, b, light, overlay);
        // South (+Z)
        quad(pose, vc,
                x0, y1, z1, u0, v0,
                x0, y0, z1, u0, v1,
                x1, y0, z1, u1, v1,
                x1, y1, z1, u1, v0,
                0, 0, 1, r, g, b, light, overlay);
        // West (-X)
        quad(pose, vc,
                x0, y1, z0, u0, v0,
                x0, y0, z0, u0, v1,
                x0, y0, z1, u1, v1,
                x0, y1, z1, u1, v0,
                -1, 0, 0, r, g, b, light, overlay);
        // East (+X)
        quad(pose, vc,
                x1, y1, z1, u0, v0,
                x1, y0, z1, u0, v1,
                x1, y0, z0, u1, v1,
                x1, y1, z0, u1, v0,
                1, 0, 0, r, g, b, light, overlay);
        // Up (+Y)
        quad(pose, vc,
                x0, y1, z0, u0, v0,
                x0, y1, z1, u0, v1,
                x1, y1, z1, u1, v1,
                x1, y1, z0, u1, v0,
                0, 1, 0, r, g, b, light, overlay);
        // Down (-Y)
        quad(pose, vc,
                x0, y0, z1, u0, v0,
                x0, y0, z0, u0, v1,
                x1, y0, z0, u1, v1,
                x1, y0, z1, u1, v0,
                0, -1, 0, r, g, b, light, overlay);
    }

    private static void quad(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            float nx, float ny, float nz,
            float r, float g, float b,
            int light, int overlay
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, 1.0f).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, 1.0f).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, 1.0f).setUv(u2, v2).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, 1.0f).setUv(u3, v3).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
