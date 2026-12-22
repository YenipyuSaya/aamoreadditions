package com.aamoreadditions.crusher;

import com.aamoreadditions.AAMoreAdditions;
import de.ellpeck.actuallyadditions.api.ActuallyAdditionsAPI;
import de.ellpeck.actuallyadditions.mod.crafting.ActuallyRecipes;
import de.ellpeck.actuallyadditions.mod.crafting.CrushingRecipe;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Runtime bridge for AAMA's dynamic & special Crusher recipes.
 * Populates {@link ActuallyAdditionsAPI#CRUSHER_RECIPES} on both server and client after tags/recipes load,
 * and supplies the complete merged list to JEI.
 */
@EventBusSubscriber(modid = AAMoreAdditions.MODID)
public final class CrusherDynamicRecipes {
    private static volatile List<RecipeHolder<CrushingRecipe>> cachedDynamic = List.of();
    private static volatile List<RecipeHolder<CrushingRecipe>> lastBaseRecipes = List.of();

    private CrusherDynamicRecipes() {}

    /** Sorted candidate items for an output tag (e.g. "c:dusts/iron"). */
    public static List<Item> candidatesForTag(String tagId) {
        if (tagId == null || tagId.isEmpty()) return List.of();
        ResourceLocation rl = ResourceLocation.tryParse(tagId);
        if (rl == null) return List.of();
        var tag = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, rl));
        if (tag.isEmpty()) return List.of();
        List<Item> list = new ArrayList<>();
        for (Holder<Item> h : tag.get()) list.add(h.value());
        list.sort(Comparator.comparing(i -> BuiltInRegistries.ITEM.getKey(i).toString()));
        return list;
    }

    /** Sorted candidate item ID strings for an output tag. */
    public static List<String> candidateIdsForTag(String tagId) {
        List<Item> items = candidatesForTag(tagId);
        if (items.isEmpty()) return List.of();
        List<String> ids = new ArrayList<>(items.size());
        for (Item item : items) ids.add(BuiltInRegistries.ITEM.getKey(item).toString());
        return ids;
    }

    public static synchronized List<RecipeHolder<CrushingRecipe>> rebuild(RecipeManager recipeManager, net.minecraft.core.HolderLookup.Provider registries) {
        if (recipeManager == null) return List.of();
        if (registries == null) registries = net.minecraft.core.RegistryAccess.EMPTY;
        List<RecipeHolder<CrushingRecipe>> base = List.copyOf(recipeManager.getAllRecipesFor(ActuallyRecipes.Types.CRUSHING.get()));
        lastBaseRecipes = base;
        List<RecipeHolder<CrushingRecipe>> dynamic = buildDynamic(recipeManager, base, registries);
        cachedDynamic = dynamic;

        ActuallyAdditionsAPI.CRUSHER_RECIPES.clear();
        ActuallyAdditionsAPI.CRUSHER_RECIPES.addAll(base);
        ActuallyAdditionsAPI.CRUSHER_RECIPES.addAll(dynamic);
        return ActuallyAdditionsAPI.CRUSHER_RECIPES;
    }

    public static List<RecipeHolder<CrushingRecipe>> dynamicRecipes() {
        return cachedDynamic;
    }

    private static List<RecipeHolder<CrushingRecipe>> buildDynamic(RecipeManager recipeManager, List<RecipeHolder<CrushingRecipe>> baseRecipes, net.minecraft.core.HolderLookup.Provider registries) {
        // 1. Collect all registered item IDs
        Set<String> existingItems = new HashSet<>();
        for (ResourceLocation key : BuiltInRegistries.ITEM.keySet()) {
            existingItems.add(key.toString());
        }

        // 2. Collect already-covered input item IDs from base (AA / datapack / KubeJS) crushing recipes
        Set<String> covered = new HashSet<>();
        for (RecipeHolder<CrushingRecipe> h : baseRecipes) {
            ItemStack[] stacks = h.value().getInput().getItems();
            for (ItemStack st : stacks) {
                if (!st.isEmpty()) {
                    covered.add(BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
                }
            }
        }

        // 3. Collect relevant item tags (all c: tags + special mod tags)
        Map<String, List<String>> tagToItems = new HashMap<>();
        BuiltInRegistries.ITEM.getTags().forEach(pair -> {
            ResourceLocation tagLoc = pair.getFirst().location();
            String tagId = tagLoc.toString();
            if ("c".equals(tagLoc.getNamespace())
                    || tagId.startsWith("create:stone_types/")
                    || tagId.equals("createnuclear:stone_types/autunite")) {
                List<String> ids = new ArrayList<>();
                for (Holder<Item> h : pair.getSecond()) {
                    ids.add(BuiltInRegistries.ITEM.getKey(h.value()).toString());
                }
                if (!ids.isEmpty()) {
                    ids.sort(Comparator.naturalOrder());
                    tagToItems.put(tagId, ids);
                }
            }
        });

        // 4. Collect loaded mod IDs
        Set<String> loadedMods = new HashSet<>();
        for (var mod : ModList.get().getMods()) {
            loadedMods.add(mod.getModId());
        }

        // 5. Existing crushing input -> outputs, for the reverse-recipe guard
        Map<String, Set<String>> existingOutputs = new HashMap<>();
        for (RecipeHolder<CrushingRecipe> h : baseRecipes) {
            Set<String> outs = new HashSet<>();
            for (CrushingRecipe.CrushingResult res : CrushingRecipeExt.allOutputs(h.value())) {
                if (!res.stack().isEmpty()) outs.add(BuiltInRegistries.ITEM.getKey(res.stack().getItem()).toString());
            }
            for (ItemStack st : h.value().getInput().getItems()) {
                if (!st.isEmpty()) existingOutputs.computeIfAbsent(BuiltInRegistries.ITEM.getKey(st.getItem()).toString(), k -> new HashSet<>()).addAll(outs);
            }
        }

        // Storage block crafting yields (4 for 2x2 blocks, 9 for 3x3 blocks)
        List<CrusherStorageYield.CraftingView> crafting = new ArrayList<>();
        for (RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe> h : recipeManager.getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
            net.minecraft.world.item.crafting.CraftingRecipe cr = h.value();
            ItemStack result;
            try {
                result = cr.getResultItem(registries);
            } catch (RuntimeException e) {
                continue;
            }
            if (result == null || result.isEmpty()) continue;
            List<List<String>> slots = new ArrayList<>();
            for (Ingredient ing : cr.getIngredients()) {
                if (ing == null || ing.isEmpty()) continue;
                List<String> ids = new ArrayList<>();
                for (ItemStack st : ing.getItems()) {
                    if (!st.isEmpty()) ids.add(BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
                }
                if (!ids.isEmpty()) slots.add(ids);
            }
            crafting.add(new CrusherStorageYield.CraftingView(BuiltInRegistries.ITEM.getKey(result.getItem()).toString(), result.getCount(), slots));
        }
        Map<String, Integer> yields = CrusherStorageYield.detect(tagToItems, crafting);

        List<CrusherRecipePlanner.PlannedRecipe> planned = CrusherRecipePlanner.plan(tagToItems, covered, loadedMods, existingItems, existingOutputs, yields);
        List<RecipeHolder<CrushingRecipe>> built = new ArrayList<>(planned.size());

        for (CrusherRecipePlanner.PlannedRecipe p : planned) {
            Ingredient input = buildIngredient(p);
            if (input == null) continue;

            int size = Math.max(2, p.outputs().size());
            NonNullList<CrushingRecipe.CrushingResult> results = NonNullList.withSize(size, CrushingRecipe.CrushingResult.EMPTY);
            List<String> outputTags = new ArrayList<>(size);
            boolean valid = true;

            for (int i = 0; i < p.outputs().size(); i++) {
                CrusherRecipePlanner.PlannedOutput po = p.outputs().get(i);
                Item item;
                String tagId = null;
                if (po.tagId() != null) {
                    List<Item> cands = candidatesForTag(po.tagId());
                    if (cands.isEmpty()) { valid = false; break; }
                    item = cands.get(0);
                    tagId = po.tagId();
                } else {
                    ResourceLocation rl = ResourceLocation.tryParse(po.fixedItemId());
                    if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) { valid = false; break; }
                    item = BuiltInRegistries.ITEM.get(rl);
                }
                results.set(i, new CrushingRecipe.CrushingResult(new ItemStack(item, po.count()), po.chance()));
                outputTags.add(tagId);
            }
            while (outputTags.size() < size) outputTags.add(null);
            if (!valid) continue;

            CrushingRecipe recipe = new CrushingRecipe(input, results);
            if (recipe instanceof CrushingRecipeExt ext) {
                ext.aamoreadditions$setTimeMultiplier(p.timeMultiplier());
                // outputTags intentionally contains null entries (null = fixed-item output), so no List.copyOf here.
                ext.aamoreadditions$setOutputTags(CrusherOutputLogic.copyOutputTags(outputTags));
            }
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "crushing/" + p.idPath());
            built.add(new RecipeHolder<>(id, recipe));
        }

        return List.copyOf(built);
    }

    private static Ingredient buildIngredient(CrusherRecipePlanner.PlannedRecipe p) {
        if (p.useFullTag() && p.inputTag() != null) {
            ResourceLocation rl = ResourceLocation.tryParse(p.inputTag());
            if (rl != null) return Ingredient.of(TagKey.create(Registries.ITEM, rl));
        }
        Stream<ItemStack> stacks = p.inputItems().stream()
                .map(ResourceLocation::tryParse)
                .filter(rl -> rl != null && BuiltInRegistries.ITEM.containsKey(rl))
                .map(BuiltInRegistries.ITEM::get)
                .map(ItemStack::new);
        List<ItemStack> list = stacks.toList();
        if (list.isEmpty()) return null;
        return Ingredient.of(list.stream());
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        rebuild(event.getServer().getRecipeManager(), event.getServer().registryAccess());
    }

    @SubscribeEvent
    static void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            var server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) rebuild(server.getRecipeManager(), server.registryAccess());
        } else if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) {
            ClientBridge.rebuildFromClient();
        }
    }

    @EventBusSubscriber(modid = AAMoreAdditions.MODID, value = Dist.CLIENT)
    static final class ClientEvents {
        @SubscribeEvent
        static void onRecipesUpdated(net.neoforged.neoforge.client.event.RecipesUpdatedEvent event) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            rebuild(event.getRecipeManager(), mc.level != null ? mc.level.registryAccess() : net.minecraft.core.RegistryAccess.EMPTY);
        }
    }

    /** Isolated client classloader bridge so dedicated servers never load Minecraft.class. */
    private static final class ClientBridge {
        static void rebuildFromClient() {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc != null && mc.level != null) {
                rebuild(mc.level.getRecipeManager(), mc.level.registryAccess());
            }
        }
    }
}
