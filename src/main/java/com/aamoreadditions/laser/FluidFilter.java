package com.aamoreadditions.laser;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Fluid filter of one fluid laser relay: 12 ghost slots holding fluid types (stored by registry id),
 * plus WH (whitelist, default on), ST (strictTags, default on) and MO (distinguish mods, default off).
 *
 * <p>Rules (all slots empty = no filter, everything passes):
 * <ul>
 *   <li>ST on: a candidate matches a slot only if it is the same fluid (exact fluid id, which
 *       already includes the namespace, so MO has no effect while ST is on).</li>
 *   <li>ST off: a candidate matches a slot if it is the same fluid, or if the candidate's fluid
 *       tags and the slot fluid's tags have at least one tag in common (milk tagged as water
 *       matches a water slot, and a water candidate matches a milk slot).</li>
 *   <li>MO on (only matters with ST off): the candidate and the slot fluid must also have the
 *       same namespace.</li>
 *   <li>Whitelist: passes if it matches at least one slot. Blacklist: passes if it matches none.</li>
 * </ul>
 * Fluid components / data are ignored; only the fluid type is stored and compared.
 */
public final class FluidFilter {
    public static final int SLOTS = 12;

    private final ResourceLocation[] fluids = new ResourceLocation[SLOTS];
    public boolean whitelist = true;
    public boolean strictTags = true;
    public boolean respectMod = false;

    public ResourceLocation get(int slot) { return slot >= 0 && slot < SLOTS ? fluids[slot] : null; }

    public void set(int slot, ResourceLocation id) {
        if (slot < 0 || slot >= SLOTS) return;
        fluids[slot] = id;
    }

    public void set(int slot, Fluid fluid) {
        set(slot, fluid == null || fluid == Fluids.EMPTY ? null : idOf(fluid));
    }

    public boolean isWhitelist() { return whitelist; }
    public void setWhitelist(boolean v) { whitelist = v; }
    public boolean isStrict() { return strictTags; }
    public void setStrict(boolean v) { strictTags = v; }
    public boolean isRespectMod() { return respectMod; }
    public void setRespectMod(boolean v) { respectMod = v; }

    /** True if at least one slot is filled. */
    public boolean needsCheck() {
        for (ResourceLocation id : fluids) if (id != null) return true;
        return false;
    }

    public boolean contains(ResourceLocation id) {
        if (id == null) return false;
        for (ResourceLocation f : fluids) if (id.equals(f)) return true;
        return false;
    }

    /** Filter test for a fluid stack. */
    public boolean check(FluidStack stack) {
        if (stack == null || stack.isEmpty()) return true;
        return check(stack.getFluid());
    }

    public boolean check(Fluid fluid) {
        if (!needsCheck()) return true;
        boolean matched = matchesAny(fluid);
        return whitelist == matched;
    }

    private boolean matchesAny(Fluid candidate) {
        if (candidate == null || candidate == Fluids.EMPTY) return false;
        Fluid c = source(candidate);
        ResourceLocation cid = idOf(c);
        Set<TagKey<Fluid>> ctags = null;
        for (ResourceLocation id : fluids) {
            if (id == null) continue;
            if (id.equals(cid)) return true;
            if (strictTags) continue;
            if (respectMod && !id.getNamespace().equals(cid.getNamespace())) continue;
            Optional<Fluid> f = BuiltInRegistries.FLUID.getOptional(id);
            if (f.isEmpty()) continue;
            if (ctags == null) {
                ctags = new HashSet<>();
                c.builtInRegistryHolder().tags().forEach(ctags::add);
            }
            if (ctags.isEmpty()) continue;
            Fluid sf = source(f.get());
            if (sf.builtInRegistryHolder().tags().anyMatch(ctags::contains)) return true;
        }
        return false;
    }

    /** Put a fluid into the first empty slot (slot-index order) unless it is already present. */
    public boolean addInOrder(Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) return false;
        ResourceLocation id = idOf(fluid);
        if (contains(id)) return false;
        for (int i = 0; i < SLOTS; i++) {
            if (fluids[i] == null) {
                fluids[i] = id;
                return true;
            }
        }
        return false;
    }

    public static Fluid source(Fluid f) {
        return f instanceof FlowingFluid ff ? ff.getSource() : f;
    }

    public static ResourceLocation idOf(Fluid f) {
        return BuiltInRegistries.FLUID.getKey(source(f));
    }

    /** The fluid a slot fluid is shown as: its bucket, or empty if it has none. */
    public static ItemStack displayStack(ResourceLocation id) {
        if (id == null) return ItemStack.EMPTY;
        Optional<Fluid> f = BuiltInRegistries.FLUID.getOptional(id);
        if (f.isEmpty()) return ItemStack.EMPTY;
        ItemStack bucket = FluidUtil.getFilledBucket(new FluidStack(source(f.get()), 1000));
        if (!bucket.isEmpty()) return bucket;
        var block = source(f.get()).defaultFluidState().createLegacyBlock().getBlock();
        return block.asItem() == net.minecraft.world.item.Items.AIR ? ItemStack.EMPTY : new ItemStack(block.asItem());
    }

    /**
     * Fluid recorded from an item: a filled fluid bucket / container (item fluid capability),
     * a bucket item, or the block item of a fluid block (LiquidBlock / BucketPickup).
     * Returns null if the item does not stand for a registered fluid.
     */
    public static Fluid fluidOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        Optional<FluidStack> contained = FluidUtil.getFluidContained(stack);
        if (contained.isPresent() && !contained.get().isEmpty()) return source(contained.get().getFluid());
        if (stack.getItem() instanceof BucketItem bucket) {
            Fluid f = bucket.content;
            if (f != null && f != Fluids.EMPTY) return source(f);
        }
        if (stack.getItem() instanceof BlockItem bi) {
            var block = bi.getBlock();
            Fluid f = null;
            if (block instanceof LiquidBlock) {
                f = block.defaultBlockState().getFluidState().getType();
            } else if (block instanceof BucketPickup) {
                f = block.defaultBlockState().getFluidState().getType();
            }
            if (f != null && f != Fluids.EMPTY) return source(f);
        }
        return null;
    }

    private static final String KEY_SLOTS = "aamoreadditions_fluid_filter";
    private static final String KEY_WHITELIST = "aamoreadditions_fluid_filter_whitelist";
    private static final String KEY_STRICT = "aamoreadditions_fluid_filter_strict";
    private static final String KEY_MOD = "aamoreadditions_fluid_filter_mod";

    public void save(CompoundTag tag) {
        CompoundTag slots = new CompoundTag();
        for (int i = 0; i < SLOTS; i++) {
            if (fluids[i] != null) slots.putString(Integer.toString(i), fluids[i].toString());
        }
        tag.put(KEY_SLOTS, slots);
        tag.putBoolean(KEY_WHITELIST, whitelist);
        tag.putBoolean(KEY_STRICT, strictTags);
        tag.putBoolean(KEY_MOD, respectMod);
    }

    public void load(CompoundTag tag) {
        CompoundTag slots = tag.getCompound(KEY_SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            String s = slots.getString(Integer.toString(i));
            fluids[i] = s.isEmpty() ? null : ResourceLocation.tryParse(s);
        }
        whitelist = !tag.contains(KEY_WHITELIST) || tag.getBoolean(KEY_WHITELIST);
        strictTags = !tag.contains(KEY_STRICT) || tag.getBoolean(KEY_STRICT);
        respectMod = tag.getBoolean(KEY_MOD);
    }

    // ---- aliases used by the menu / mixin ----
    public void write(CompoundTag tag) { save(tag); }
    public void read(CompoundTag tag) { load(tag); }

    /** Display item (bucket or fluid block item) for slot {@code slot}; empty if unset. */
    public ItemStack displayStack(int slot) { return displayStack(get(slot)); }

    public void clear(int slot) { set(slot, (ResourceLocation) null); }

    /** First empty slot in slot-index order, or -1. */
    public int nextEmpty() {
        for (int i = 0; i < SLOTS; i++) if (fluids[i] == null) return i;
        return -1;
    }

    /** Registry id of the fluid an item stands for (see {@link #fluidOf}), or null. */
    public static ResourceLocation fluidFromItem(ItemStack stack) {
        Fluid f = fluidOf(stack);
        return f == null ? null : idOf(f);
    }
}
