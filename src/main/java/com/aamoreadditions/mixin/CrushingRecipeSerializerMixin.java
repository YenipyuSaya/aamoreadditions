package com.aamoreadditions.mixin;

import com.aamoreadditions.crusher.CrushingRecipeExt;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.ellpeck.actuallyadditions.mod.crafting.CrushingRecipe;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Relaxes AA's CrushingRecipe JSON codec from max 2 outputs to max 4 outputs,
 * and supports an optional "time_multiplier" field (default 1).
 */
@Mixin(value = CrushingRecipe.Serializer.class, remap = false)
public abstract class CrushingRecipeSerializerMixin {
    @Unique
    private static final Codec<CrushingRecipe.CrushingResult> AAMA$RESULT_CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    ItemStack.OPTIONAL_CODEC.fieldOf("result").forGetter(CrushingRecipe.CrushingResult::stack),
                    Codec.FLOAT.optionalFieldOf("chance", 1.0F).forGetter(CrushingRecipe.CrushingResult::chance)
            ).apply(instance, CrushingRecipe.CrushingResult::new)
    );

    @Unique
    private static final MapCodec<CrushingRecipe> AAMA$CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(CrushingRecipe::getInput),
                    AAMA$RESULT_CODEC
                            .listOf()
                            .fieldOf("result")
                            .flatXmap(
                                    list -> {
                                        if (list.isEmpty()) {
                                            return DataResult.error(() -> "Recipe must contain at least 1 result");
                                        }
                                        if (list.size() > 4) {
                                            return DataResult.error(() -> "Too many results for crushing recipe. The maximum is: 4");
                                        }
                                        int size = Math.max(2, list.size());
                                        NonNullList<CrushingRecipe.CrushingResult> results = NonNullList.withSize(size, CrushingRecipe.CrushingResult.EMPTY);
                                        for (int i = 0; i < list.size(); i++) {
                                            results.set(i, list.get(i));
                                        }
                                        return DataResult.success(results);
                                    },
                                    DataResult::success
                            )
                            .forGetter(r -> {
                                var all = CrushingRecipeExt.allOutputs(r);
                                NonNullList<CrushingRecipe.CrushingResult> nl = NonNullList.withSize(Math.max(2, all.size()), CrushingRecipe.CrushingResult.EMPTY);
                                for (int i = 0; i < all.size(); i++) nl.set(i, all.get(i));
                                return nl;
                            }),
                    Codec.intRange(1, 1000).optionalFieldOf("time_multiplier", 1).forGetter(CrushingRecipeExt::timeMultiplier)
            ).apply(instance, (ing, outputs, mult) -> {
                CrushingRecipe r = new CrushingRecipe(ing, outputs);
                if (r instanceof CrushingRecipeExt ext) ext.aamoreadditions$setTimeMultiplier(mult);
                return r;
            })
    );

    /**
     * Recipes are synced to clients through the stream codec (ClientboundUpdateRecipesPacket), so the
     * time multiplier must travel with them too; otherwise the client JEI and progress bar would see 1x
     * for datapack recipes such as Ancient Debris.
     */
    @Unique
    private static final StreamCodec<RegistryFriendlyByteBuf, CrushingRecipe> AAMA$STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                CrushingRecipe.Serializer.toNetwork(buf, recipe);
                buf.writeVarInt(CrushingRecipeExt.timeMultiplier(recipe));
            },
            buf -> {
                CrushingRecipe recipe = CrushingRecipe.Serializer.fromNetwork(buf);
                int mult = buf.readVarInt();
                if (recipe instanceof CrushingRecipeExt ext) ext.aamoreadditions$setTimeMultiplier(mult);
                return recipe;
            }
    );

    @Inject(method = "streamCodec", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$streamCodecWithTime(CallbackInfoReturnable<StreamCodec<RegistryFriendlyByteBuf, CrushingRecipe>> cir) {
        cir.setReturnValue(AAMA$STREAM_CODEC);
    }

    @Inject(method = "codec", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$codec4Slots(CallbackInfoReturnable<MapCodec<CrushingRecipe>> cir) {
        cir.setReturnValue(AAMA$CODEC);
    }
}
