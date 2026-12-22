package com.aamoreadditions.recipe;

import com.aamoreadditions.AAMoreAdditions;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Dynamic Efficient-Smelting recipes for items in {@code #create:crushed_raw_materials}.
 * Treats crushed raw materials identically to raw ores (2 -> 3 ingots, 3 -> 5 ingots, RAW_ORE kind)
 * without modifying {@code c:raw_materials/*} tags.
 */
@EventBusSubscriber(modid = AAMoreAdditions.MODID)
public final class CrushedOreEfficientRecipes {
    public static final TagKey<Item> CRUSHED_RAW_MATERIALS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("create", "crushed_raw_materials"));

    private static volatile List<RecipeHolder<EfficientSmeltingRecipe>> cachedList = null;
    private static volatile Map<ResourceLocation, EfficientSmeltingRecipe> cachedById = null;

    private CrushedOreEfficientRecipes() {}

    /** Pure helper (Minecraft-free): extract metal name from an item path like "crushed_raw_iron" -> "iron", or null. */
    public static String extractMetal(String itemPath) {
        if (itemPath == null) return null;
        if (itemPath.startsWith("crushed_raw_") && itemPath.length() > "crushed_raw_".length()) {
            return itemPath.substring("crushed_raw_".length());
        }
        return null;
    }

    public static void invalidate() {
        cachedList = null;
        cachedById = null;
    }

    @SubscribeEvent
    static void onTagsUpdated(TagsUpdatedEvent event) {
        invalidate();
    }

    public static List<RecipeHolder<EfficientSmeltingRecipe>> recipes() {
        List<RecipeHolder<EfficientSmeltingRecipe>> list = cachedList;
        if (list != null) return list;
        rebuild();
        return cachedList;
    }

    public static EfficientSmeltingRecipe byId(ResourceLocation id) {
        if (id == null) return null;
        Map<ResourceLocation, EfficientSmeltingRecipe> map = cachedById;
        if (map == null) {
            rebuild();
            map = cachedById;
        }
        return map.get(id);
    }

    private static synchronized void rebuild() {
        if (cachedList != null) return;
        List<RecipeHolder<EfficientSmeltingRecipe>> list = new ArrayList<>();
        Map<ResourceLocation, EfficientSmeltingRecipe> map = new HashMap<>();

        var tagOpt = BuiltInRegistries.ITEM.getTag(CRUSHED_RAW_MATERIALS);
        if (tagOpt.isPresent()) {
            List<Item> items = new ArrayList<>();
            for (Holder<Item> h : tagOpt.get()) items.add(h.value());
            items.sort(Comparator.comparing(i -> BuiltInRegistries.ITEM.getKey(i).toString()));

            for (Item item : items) {
                ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(item);
                String metal = extractMetal(itemKey.getPath());
                if (metal == null) continue;
                TagKey<Item> ingotTag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/" + metal));
                AlloyResult res3 = AlloyResult.ofTag(ingotTag, 3);
                if (!res3.available()) continue;
                AlloyResult res5 = AlloyResult.ofTag(ingotTag, 5);
                Ingredient ing = Ingredient.of(item);

                String base = "efficient_smelting/crushed/" + itemKey.getNamespace() + "_" + itemKey.getPath();
                ResourceLocation id2 = ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, base + "_x2");
                ResourceLocation id3 = ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, base + "_x3");

                EfficientSmeltingRecipe r2 = new EfficientSmeltingRecipe(List.of(ing, ing), res3, Optional.empty());
                EfficientSmeltingRecipe r3 = new EfficientSmeltingRecipe(List.of(ing, ing, ing), res5, Optional.empty());

                list.add(new RecipeHolder<>(id2, r2));
                list.add(new RecipeHolder<>(id3, r3));
                map.put(id2, r2);
                map.put(id3, r3);
            }
        }

        cachedList = List.copyOf(list);
        cachedById = Map.copyOf(map);
    }
}
