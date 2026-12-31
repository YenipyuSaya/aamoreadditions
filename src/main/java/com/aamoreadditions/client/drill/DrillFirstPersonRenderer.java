package com.aamoreadditions.client.drill;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.drill.DrillColorPalette;
import com.aamoreadditions.drill.DrillPower;
import com.aamoreadditions.drill.DrillCharge;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.ellpeck.actuallyadditions.mod.inventory.gui.GuiDrill;
import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * First-person animated 3D Drill renderer with native PlayerRenderer arms
 * and offhand conflict guard (zero third-arm bug).
 */
@EventBusSubscriber(modid = AAMoreAdditions.MODID, value = Dist.CLIENT)
public final class DrillFirstPersonRenderer {
    private static final DrillAnimationState STATE = new DrillAnimationState();

    // Scale from our preview camera-space pixel units (16 px = 1 block) into MC first-person camera space
    private static final float VIEW_SCALE = 1.0f / 16.0f;

    private DrillFirstPersonRenderer() {}

    public static DrillAnimationState state() {
        return STATE;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || DrillClientConfig.isClassicTools()) {
            STATE.resetImmediate();
            return;
        }

        ItemStack mainStack = player.getMainHandItem();
        boolean holdingMain = mainStack.getItem() instanceof DrillItem;
        if (!holdingMain) {
            STATE.tick(new DrillAnimationState.Inputs(false, -1, "", false, false, false, false, 0f, false, 0f));
            return;
        }

        String drillKey = BuiltInRegistries.ITEM.getKey(mainStack.getItem()).toString();
        boolean charging = DrillCharge.isActive(player) && DrillCharge.hasCharge(mainStack);
        boolean mining = charging || (mc.gameMode != null && mc.gameMode.isDestroying());
        boolean airborne = (!player.onGround() && !player.isInWater()) || player.getAbilities().flying;
        boolean upgradeOpen = mc.screen instanceof GuiDrill;
        boolean bobView = mc.options.bobView().get();
        float walkSpeed = (float) Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z) * 4.5f;
        float vy = (float) player.getDeltaMovement().y;

        STATE.tick(new DrillAnimationState.Inputs(
                true,
                player.getInventory().selected,
                drillKey,
                mining,
                airborne,
                upgradeOpen,
                bobView,
                walkSpeed,
                player.isSprinting(),
                vy,
                charging || DrillPower.isPowered(mainStack)
        ));
    }

    @SubscribeEvent
    public static void onAttackInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack() || DrillClientConfig.isClassicTools()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null) return;
        if (!(player.getMainHandItem().getItem() instanceof DrillItem) || DrillCharge.isActive(player)) return;
        // Trigger 25-tick outer-arc attack sweep when swinging (not while actively mining a block)
        boolean destroying = mc.gameMode != null && mc.gameMode.isDestroying();
        if (!destroying && STATE.getAttackTick() < 0) {
            STATE.triggerAttack();
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (DrillClientConfig.isClassicTools()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        ItemStack mainStack = player.getMainHandItem();
        ItemStack offStack = player.getOffhandItem();
        boolean mainIsDrill = mainStack.getItem() instanceof DrillItem;
        boolean offIsDrill = offStack.getItem() instanceof DrillItem;

        if (mainIsDrill) {
            if (event.getHand() == InteractionHand.OFF_HAND) {
                // Suppress vanilla empty-offhand pass so we never render a third arm;
                // if offhand holds an item (shield, torch, etc.), let vanilla render it normally!
                if (offStack.isEmpty()) {
                    event.setCanceled(true);
                }
                return;
            }

            // MAIN_HAND holds the AA Drill
            event.setCanceled(true);
            boolean twoHanded = offStack.isEmpty();
            boolean rightMain = player.getMainArm() == HumanoidArm.RIGHT;
            renderMainHandDrill(
                    player,
                    mainStack,
                    rightMain,
                    twoHanded,
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPackedLight(),
                    event.getPartialTick()
            );
            return;
        }

        if (offIsDrill && event.getHand() == InteractionHand.OFF_HAND) {
            // Offhand drill fallback: clean one-handed mirrored render
            event.setCanceled(true);
            boolean rightMain = player.getMainArm() == HumanoidArm.RIGHT;
            renderOffhandDrill(
                    player,
                    offStack,
                    !rightMain,
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPackedLight()
            );
        }
    }

    private static void renderMainHandDrill(
            AbstractClientPlayer player,
            ItemStack stack,
            boolean rightMain,
            boolean twoHanded,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            float partialTick
    ) {
        DrillAnimationState.Pose p = STATE.sample(partialTick);
        float sideSign = rightMain ? 1.0f : -1.0f;

        poseStack.pushPose();

        // Position in camera space matching locked v7/v8 placement (model pixel units * VIEW_SCALE)
        float tx = sideSign * (DrillAnimationState.BASE_X + p.dx()) * VIEW_SCALE;
        float ty = (DrillAnimationState.BASE_Y + p.dy()) * VIEW_SCALE;
        float tz = (DrillAnimationState.BASE_Z + p.dz()) * VIEW_SCALE;
        poseStack.translate(tx, ty, tz);

        // Apply animated rotation followed by locked v7 resting orientation around pivot (7, 8, 8)
        poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * p.yaw()));
        poseStack.mulPose(Axis.XP.rotationDegrees(p.pitch()));
        poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * p.roll()));

        poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * DrillAnimationState.BASE_YAW));
        poseStack.mulPose(Axis.XP.rotationDegrees(DrillAnimationState.BASE_PITCH));
        poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * DrillAnimationState.BASE_ROLL));
        // Local positive Z twist turns the physical left-side grip downward;
        // both arms share this transform, keeping both palms anchored.
        poseStack.mulPose(Axis.ZP.rotationDegrees(p.axialTwist()));

        // Pivot offset (-7, -8, -8) in model units
        poseStack.translate(-7.0f * VIEW_SCALE, -8.0f * VIEW_SCALE, -8.0f * VIEW_SCALE);

        // 1. Render articulated 3D Drill
        Drill3DRenderer.renderDrillModel(
                poseStack,
                buffers,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                DrillColorPalette.colorFor(stack),
                p.spinDeg(),
                p.hatchDeg(),
                p.coreLiftPx()
        );

        // 2. Render native player arms gripping the handles (respects player skin & slim/wide arms)
        if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer pr) {
            // Lock palms to the grip surfaces; animate the forearm roll as the drill tucks.
            float jumpWeight = p.jumpWeight();
            if (twoHanded) {
                renderGripArm(poseStack, buffers, packedLight, player, pr, !rightMain, true, jumpWeight);
            }
        }

        poseStack.popPose();
        // The supporting hand still rides the physical side handle, while
        // the rear hand is drawn from the shared camera root. Its shoulder
        // does not inherit the drill's swing transform.
        DrillRearArmRenderer.render(player, rightMain, p, poseStack, buffers, packedLight);
    }

    private static void renderOffhandDrill(
            AbstractClientPlayer player,
            ItemStack stack,
            boolean renderOnRight,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight
    ) {
        float sideSign = renderOnRight ? 1.0f : -1.0f;
        poseStack.pushPose();
        poseStack.translate(sideSign * DrillAnimationState.BASE_X * VIEW_SCALE,
                DrillAnimationState.BASE_Y * VIEW_SCALE,
                DrillAnimationState.BASE_Z * VIEW_SCALE);
        poseStack.mulPose(Axis.YP.rotationDegrees(sideSign * DrillAnimationState.BASE_YAW));
        poseStack.mulPose(Axis.XP.rotationDegrees(DrillAnimationState.BASE_PITCH));
        poseStack.translate(-7.0f * VIEW_SCALE, -8.0f * VIEW_SCALE, -8.0f * VIEW_SCALE);

        Drill3DRenderer.renderDrillModel(
                poseStack,
                buffers,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                DrillColorPalette.colorFor(stack),
                0f, 0f, 0f
        );

        if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer pr) {
            renderGripArm(poseStack, buffers, packedLight, player, pr, renderOnRight, false, 0f);
        }
        poseStack.popPose();
    }

    /**
     * Render the player's actual arm and sleeve with a deterministic local pose.
     * The vanilla renderRightHand/LeftHand call runs setupAnim, which can leave
     * item-dependent rotations/pivots on the arm. Removing them is necessary
     * for the hand anchor to remain attached in all drill poses.
     */
    private static void renderGripArm(
            PoseStack poseStack, MultiBufferSource buffers, int packedLight,
            AbstractClientPlayer player, PlayerRenderer pr, boolean isRightArm,
            boolean sideGrip, float jumpWeight
    ) {
        if (player.isSpectator() || player.isInvisible()) return;
        var skin = player.getSkin();
        var grip = DrillGripPose.of(isRightArm, sideGrip, skin.model() == PlayerSkin.Model.SLIM, jumpWeight);
        PlayerModel<AbstractClientPlayer> model = pr.getModel();
        ModelPart arm = isRightArm ? model.rightArm : model.leftArm;
        ModelPart sleeve = isRightArm ? model.rightSleeve : model.leftSleeve;

        poseStack.pushPose();
        try {
            poseStack.translate(grip.x() * VIEW_SCALE, grip.y() * VIEW_SCALE, grip.z() * VIEW_SCALE);
            poseStack.mulPose(Axis.YP.rotationDegrees(grip.rotY()));
            poseStack.mulPose(Axis.XP.rotationDegrees(grip.rotX()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(grip.rotZ()));
            poseStack.scale(DrillGripPose.ARM_SCALE, DrillGripPose.ARM_SCALE, DrillGripPose.ARM_SCALE);
            // With the model-part pivot at zero, invert the local hand centre.
            poseStack.translate(-grip.handLocalX() * VIEW_SCALE, -grip.handLocalY() * VIEW_SCALE, 0f);
            renderGripPart(arm, poseStack, buffers.getBuffer(RenderType.entitySolid(skin.texture())), packedLight);
            if (player.isModelPartShown(isRightArm ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
                renderGripPart(sleeve, poseStack, buffers.getBuffer(RenderType.entityTranslucent(skin.texture())), packedLight);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void renderGripPart(ModelPart part, PoseStack poseStack,
                                       com.mojang.blaze3d.vertex.VertexConsumer consumer, int packedLight) {
        PartPose saved = part.storePose();
        float sx = part.xScale, sy = part.yScale, sz = part.zScale;
        boolean visible = part.visible, skipDraw = part.skipDraw;
        try {
            part.setPos(0f, 0f, 0f);
            part.setRotation(0f, 0f, 0f);
            part.xScale = part.yScale = part.zScale = 1f;
            part.visible = true;
            part.skipDraw = false;
            part.render(poseStack, consumer, packedLight, OverlayTexture.NO_OVERLAY);
        } finally {
            part.loadPose(saved);
            part.xScale = sx;
            part.yScale = sy;
            part.zScale = sz;
            part.visible = visible;
            part.skipDraw = skipDraw;
        }
    }
}
