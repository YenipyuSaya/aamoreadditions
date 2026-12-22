package com.aamoreadditions.mixin;

import com.aamoreadditions.crusher.CrusherDynamicRecipes;
import com.aamoreadditions.crusher.CrusherLayout;
import com.aamoreadditions.crusher.CrusherOutputLogic;
import com.aamoreadditions.crusher.CrusherTileExt;
import com.aamoreadditions.crusher.CrushingRecipeExt;
import com.aamoreadditions.effect.UpgradeEffects;
import com.aamoreadditions.recipe.OutputChoices;
import de.ellpeck.actuallyadditions.mod.AASounds;
import de.ellpeck.actuallyadditions.mod.crafting.CrushingRecipe;
import de.ellpeck.actuallyadditions.mod.tile.CustomEnergyStorage;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityCrusher;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityInventoryBase;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityPoweredFurnace;
import de.ellpeck.actuallyadditions.mod.util.ItemStackHandlerAA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Overhauls AA's Crusher & Double Crusher:
 * - Expands inventory from 3->5 (Single) and 6->10 (Double) while preserving existing slot indices on world load;
 * - Supports up to 4 outputs per recipe + 4-slot output buffering without voiding items;
 * - Supports per-lane custom recipe duration (e.g. 8x for raw ore blocks) scaled by AAMA upgrades;
 * - Integrates OutputChoices (saved to NBT & synced to client, shared across double crusher lanes).
 */
@Mixin(value = TileEntityCrusher.class, remap = false)
public abstract class TileEntityCrusherMixin extends TileEntityInventoryBase implements com.aamoreadditions.upgrade.UpgradeResetState, CrusherTileExt {
    @Shadow @Final public CustomEnergyStorage storage;
    @Shadow public int firstCrushTime;
    @Shadow public int secondCrushTime;
    @Shadow public boolean isDouble;
    @Shadow public boolean isAutoSplit;
    @Shadow private int lastEnergy;
    @Shadow private int lastFirstCrush;
    @Shadow private int lastSecondCrush;
    @Shadow private boolean lastAutoSplit;
    @Shadow private boolean lastCrushed;

    @Unique private static final String AAMA$TAG_CHOICES = "AamaOutputChoices";
    @Unique private final OutputChoices aamoreadditions$outputChoices = new OutputChoices();
    @Unique private static final int AAMACHINEUPGRADE$BASE_ENERGY = readEnergyUse();

    protected TileEntityCrusherMixin(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state, slots);
    }

    @Unique
    private static int readEnergyUse() {
        try {
            return TileEntityCrusher.class.getField("ENERGY_USE").getInt(null);
        } catch (ReflectiveOperationException e) {
            return 40;
        }
    }

    @Override
    public void aamoreadditions$resetUpgradeWork() {
        lastCrushed = false;
    }

    @Override
    public OutputChoices aamoreadditions$outputChoices() {
        return aamoreadditions$outputChoices;
    }

    @Override
    public void aamoreadditions$chooseOutput(String tag, String item) {
        List<String> cands = CrusherDynamicRecipes.candidateIdsForTag(tag);
        if (aamoreadditions$outputChoices.choose(tag, item, cands)) {
            this.firstCrushTime = 0;
            this.secondCrushTime = 0;
            this.setChanged();
            this.sendUpdate();
        }
    }

    @Unique
    private void aamoreadditions$ensureExpandedInventory() {
        int expected = CrusherLayout.inventorySize(this.isDouble);
        int current = this.inv.getSlots();
        if (current >= expected) return;
        ItemStack[] preserved = new ItemStack[current];
        for (int i = 0; i < current; i++) {
            preserved[i] = this.inv.getStackInSlot(i).copy();
        }
        this.inv.setSize(expected);
        for (int i = 0; i < current; i++) {
            this.inv.setStackInSlot(i, preserved[i]);
        }
    }

    @Inject(method = "<init>(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V", at = @At("TAIL"))
    private void aamoreadditions$expandSingleInit(BlockPos pos, BlockState state, CallbackInfo ci) {
        aamoreadditions$ensureExpandedInventory();
    }

    @Inject(method = "<init>(Lnet/minecraft/world/level/block/entity/BlockEntityType;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)V", at = @At("TAIL"))
    private void aamoreadditions$expandSubInit(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, CallbackInfo ci) {
        if (slots == 3) this.inv.setSize(CrusherLayout.SINGLE_INV_SIZE);
        else if (slots == 6) this.inv.setSize(CrusherLayout.DOUBLE_INV_SIZE);
    }

    @Inject(method = "writeSyncableNBT", at = @At("TAIL"))
    private void aamoreadditions$writeChoices(CompoundTag compound, HolderLookup.Provider lookupProvider, NBTType type, CallbackInfo ci) {
        if (!aamoreadditions$outputChoices.isEmpty()) {
            CompoundTag mapTag = new CompoundTag();
            for (var e : aamoreadditions$outputChoices.view().entrySet()) {
                mapTag.putString(e.getKey(), e.getValue());
            }
            compound.put(AAMA$TAG_CHOICES, mapTag);
        }
    }

    @Inject(method = "readSyncableNBT", at = @At("TAIL"))
    private void aamoreadditions$readChoicesAndExpand(CompoundTag compound, HolderLookup.Provider lookupProvider, NBTType type, CallbackInfo ci) {
        aamoreadditions$ensureExpandedInventory();
        java.util.Map<String, String> loaded = new java.util.HashMap<>();
        if (compound.contains(AAMA$TAG_CHOICES, CompoundTag.TAG_COMPOUND)) {
            CompoundTag mapTag = compound.getCompound(AAMA$TAG_CHOICES);
            for (String key : mapTag.getAllKeys()) {
                loaded.put(key, mapTag.getString(key));
            }
        }
        aamoreadditions$outputChoices.decode(loaded);
    }

    @Inject(method = "getRemover", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$remover4Slots(CallbackInfoReturnable<ItemStackHandlerAA.IRemover> cir) {
        cir.setReturnValue((slot, automation) -> !automation || CrusherLayout.isOutputSlot(this.isDouble, slot));
    }

    @Unique
    private List<ItemStack> aamoreadditions$resolveRecipeStacks(CrushingRecipe recipe, List<Float> outChances) {
        List<CrushingRecipe.CrushingResult> all = CrushingRecipeExt.allOutputs(recipe);
        List<ItemStack> resolved = new ArrayList<>(all.size());
        for (int i = 0; i < all.size(); i++) {
            CrushingRecipe.CrushingResult r = all.get(i);
            if (r.stack().isEmpty()) continue;
            String tag = CrushingRecipeExt.outputTag(recipe, i);
            ItemStack st;
            if (tag != null) {
                List<String> candIds = CrusherDynamicRecipes.candidateIdsForTag(tag);
                OutputChoices.Resolution res = aamoreadditions$outputChoices.resolve(tag, candIds);
                if (!res.producible()) return null; // waiting for player choice or empty tag
                ResourceLocation rl = ResourceLocation.tryParse(res.item());
                if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return null;
                Item chosen = BuiltInRegistries.ITEM.get(rl);
                st = new ItemStack(chosen, r.stack().getCount());
            } else {
                st = r.stack().copy();
            }
            resolved.add(st);
            if (outChances != null) outChances.add(r.chance());
        }
        return resolved.isEmpty() ? null : resolved;
    }

    @Unique
    private boolean aamoreadditions$canCrushLane(int lane) {
        int inputSlot = CrusherLayout.inputSlot(this.isDouble, lane);
        ItemStack inputStack = this.inv.getStackInSlot(inputSlot);
        if (inputStack.isEmpty()) return false;
        Optional<RecipeHolder<CrushingRecipe>> recipeOpt = TileEntityCrusher.getRecipeForInput(inputStack);
        if (recipeOpt.isEmpty()) return false;

        List<Float> chances = new ArrayList<>(4);
        List<ItemStack> stacks = aamoreadditions$resolveRecipeStacks(recipeOpt.get().value(), chances);
        if (stacks == null) return false;

        int[] outSlots = CrusherLayout.outputSlots(this.isDouble, lane);
        List<CrusherOutputLogic.SlotState> states = new ArrayList<>(4);
        for (int s : outSlots) {
            ItemStack cur = this.inv.getStackInSlot(s);
            if (cur.isEmpty()) {
                states.add(new CrusherOutputLogic.SlotState(null, 0, 64));
            } else {
                states.add(new CrusherOutputLogic.SlotState(aamoreadditions$stackKey(cur), cur.getCount(), cur.getMaxStackSize()));
            }
        }
        List<CrusherOutputLogic.OutputEntry> entries = new ArrayList<>(stacks.size());
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack st = stacks.get(i);
            entries.add(new CrusherOutputLogic.OutputEntry(aamoreadditions$stackKey(st), st.getCount(), st.getMaxStackSize(), chances.get(i)));
        }
        return CrusherOutputLogic.canFitAll(states, entries);
    }

    @Unique
    private static String aamoreadditions$stackKey(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        var comps = stack.getComponentsPatch();
        return comps.isEmpty() ? id : id + "#" + comps.hashCode();
    }

    @Unique
    private void aamoreadditions$finishLane(int lane) {
        int inputSlot = CrusherLayout.inputSlot(this.isDouble, lane);
        ItemStack inputStack = this.inv.getStackInSlot(inputSlot);
        Optional<RecipeHolder<CrushingRecipe>> recipeOpt = TileEntityCrusher.getRecipeForInput(inputStack);
        if (recipeOpt.isEmpty()) return;

        List<Float> chances = new ArrayList<>(4);
        List<ItemStack> stacks = aamoreadditions$resolveRecipeStacks(recipeOpt.get().value(), chances);
        if (stacks == null) return;

        int[] outSlots = CrusherLayout.outputSlots(this.isDouble, lane);
        for (int i = 0; i < stacks.size(); i++) {
            float chance = chances.get(i);
            if (chance <= 0f) continue;
            if (chance >= 1.0f || this.level.random.nextFloat() < chance) {
                aamoreadditions$insertStack(outSlots, stacks.get(i));
            }
        }
        inputStack.shrink(1);
    }

    @Unique
    private void aamoreadditions$insertStack(int[] outSlots, ItemStack toInsert) {
        if (toInsert.isEmpty()) return;
        int rem = toInsert.getCount();
        // Merge into existing matching stacks first
        for (int slot : outSlots) {
            if (rem <= 0) break;
            ItemStack cur = this.inv.getStackInSlot(slot);
            if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, toInsert)) {
                int cap = Math.min(cur.getMaxStackSize(), this.inv.getSlotLimit(slot));
                int room = cap - cur.getCount();
                if (room > 0) {
                    int add = Math.min(rem, room);
                    ItemStack grown = cur.copy();
                    grown.grow(add);
                    this.inv.setStackInSlot(slot, grown);
                    rem -= add;
                }
            }
        }
        // Spill into empty slots
        for (int slot : outSlots) {
            if (rem <= 0) break;
            if (this.inv.getStackInSlot(slot).isEmpty()) {
                int cap = Math.min(toInsert.getMaxStackSize(), this.inv.getSlotLimit(slot));
                int add = Math.min(rem, cap);
                ItemStack placed = toInsert.copy();
                placed.setCount(add);
                this.inv.setStackInSlot(slot, placed);
                rem -= add;
            }
        }
    }

    @Override
    public int aamoreadditions$maxCrushTimeForLane(int lane) {
        int base = this.isDouble ? 150 : 100;
        int inputSlot = CrusherLayout.inputSlot(this.isDouble, lane);
        ItemStack input = this.inv.getStackInSlot(inputSlot);
        int mult = 1;
        if (!input.isEmpty()) {
            var opt = TileEntityCrusher.getRecipeForInput(input);
            if (opt.isPresent()) mult = CrushingRecipeExt.timeMultiplier(opt.get().value());
        }
        return Math.max(1, UpgradeEffects.time((BlockEntity) (Object) this, base * mult));
    }

    @Inject(method = "getFirstTimeToScale", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$firstTimeScale(int i, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(this.firstCrushTime * i / aamoreadditions$maxCrushTimeForLane(0));
    }

    @Inject(method = "getSecondTimeToScale", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$secondTimeScale(int i, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(this.secondCrushTime * i / aamoreadditions$maxCrushTimeForLane(1));
    }

    @Inject(method = "canCrushOn", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$canCrushRedirect(int theInput, int theFirstOutput, int theSecondOutput, CallbackInfoReturnable<Boolean> cir) {
        int lane = (this.isDouble && theInput == TileEntityCrusher.SLOT_INPUT_2) ? 1 : 0;
        cir.setReturnValue(aamoreadditions$canCrushLane(lane));
    }

    @Inject(method = "finishCrushing", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$finishRedirect(int theInput, int theFirstOutput, int theSecondOutput, CallbackInfo ci) {
        int lane = (this.isDouble && theInput == TileEntityCrusher.SLOT_INPUT_2) ? 1 : 0;
        aamoreadditions$finishLane(lane);
        ci.cancel();
    }

    @Inject(method = "serverTick()V", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$serverTick4Slots(CallbackInfo ci) {
        super.serverTick();
        if (this.isDouble && this.isAutoSplit) {
            TileEntityPoweredFurnace.autoSplit(this.inv, TileEntityCrusher.SLOT_INPUT_1, TileEntityCrusher.SLOT_INPUT_2);
        }

        int energyPerTick = UpgradeEffects.energyPerTick((BlockEntity) (Object) this, AAMACHINEUPGRADE$BASE_ENERGY);
        boolean crushed = false;
        boolean shouldPlaySound = false;

        if (aamoreadditions$canCrushLane(0)) {
            if (this.storage.getEnergyStored() >= energyPerTick) {
                if (this.firstCrushTime % 20 == 0) shouldPlaySound = true;
                this.firstCrushTime++;
                if (this.firstCrushTime >= aamoreadditions$maxCrushTimeForLane(0)) {
                    aamoreadditions$finishLane(0);
                    this.firstCrushTime = 0;
                }
                this.storage.extractEnergyInternal(energyPerTick, false);
            }
            crushed = this.storage.getEnergyStored() >= energyPerTick;
        } else {
            this.firstCrushTime = 0;
        }

        if (this.isDouble) {
            if (aamoreadditions$canCrushLane(1)) {
                if (this.storage.getEnergyStored() >= energyPerTick) {
                    if (this.secondCrushTime % 20 == 0) shouldPlaySound = true;
                    this.secondCrushTime++;
                    if (this.secondCrushTime >= aamoreadditions$maxCrushTimeForLane(1)) {
                        aamoreadditions$finishLane(1);
                        this.secondCrushTime = 0;
                    }
                    this.storage.extractEnergyInternal(energyPerTick, false);
                }
                crushed = this.storage.getEnergyStored() >= energyPerTick;
            } else {
                this.secondCrushTime = 0;
            }
        }

        boolean current = getBlockState().getValue(BlockStateProperties.LIT);
        boolean changeTo = current;
        if (this.lastCrushed != crushed) changeTo = crushed;
        if (this.isRedstonePowered) changeTo = true;
        if (!crushed && !this.isRedstonePowered) changeTo = false;
        if (changeTo != current) {
            this.level.setBlockAndUpdate(getBlockPos(), getBlockState().setValue(BlockStateProperties.LIT, changeTo));
        }
        this.lastCrushed = crushed;

        if ((this.lastEnergy != this.storage.getEnergyStored()
                || this.lastFirstCrush != this.firstCrushTime
                || this.lastSecondCrush != this.secondCrushTime
                || this.isAutoSplit != this.lastAutoSplit) && sendUpdateWithInterval()) {
            this.lastEnergy = this.storage.getEnergyStored();
            this.lastFirstCrush = this.firstCrushTime;
            this.lastSecondCrush = this.secondCrushTime;
            this.lastAutoSplit = this.isAutoSplit;
        }

        if (shouldPlaySound) {
            this.level.playSound(null, getBlockPos().getX(), getBlockPos().getY(), getBlockPos().getZ(),
                    AASounds.CRUSHER.get(), SoundSource.BLOCKS, 0.025F, 1.0F);
        }

        ci.cancel();
    }
}
