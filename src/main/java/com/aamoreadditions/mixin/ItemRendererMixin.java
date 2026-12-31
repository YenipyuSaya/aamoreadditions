package com.aamoreadditions.mixin;

import com.aamoreadditions.client.drill.Drill3DRenderer;
import com.aamoreadditions.client.drill.DrillClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla 2D AA Drill rendering in GUI/hotbar/ground/item-frame/third-person
 * with our 3D remodeled drill unless Classic Tools is enabled.
 */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    @Inject(
            method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void aama$render3DDrill(
            ItemStack itemStack,
            ItemDisplayContext displayContext,
            boolean leftHand,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int combinedLight,
            int combinedOverlay,
            BakedModel model,
            CallbackInfo ci
    ) {
        if (itemStack.getItem() instanceof com.aamoreadditions.chainsaw.ChainsawItem) {
            com.aamoreadditions.client.chainsaw.ChainsawRenderer.item(itemStack, poseStack, bufferSource, displayContext, leftHand, combinedLight, combinedOverlay);
            ci.cancel();
            return;
        }
        if (DrillClientConfig.isClassicTools()) return;
        if (!(itemStack.getItem() instanceof DrillItem)) return;
        Drill3DRenderer.renderItemContext(
                itemStack, displayContext, leftHand, poseStack, bufferSource, combinedLight, combinedOverlay
        );
        ci.cancel();
    }
}
