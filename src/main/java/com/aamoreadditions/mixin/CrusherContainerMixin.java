package com.aamoreadditions.mixin;

import com.aamoreadditions.crusher.CrusherLayout;
import com.aamoreadditions.upgrade.UpgradeMenus;
import de.ellpeck.actuallyadditions.mod.inventory.CrusherContainer;
import de.ellpeck.actuallyadditions.mod.inventory.slot.SlotOutput;
import de.ellpeck.actuallyadditions.mod.recipe.CrusherRecipeRegistry;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityCrusher;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CrusherContainer.class, remap = false)
public abstract class CrusherContainerMixin extends AbstractContainerMenu {
    @Shadow @Final public TileEntityCrusher tileGrinder;
    @Shadow @Final public boolean isDouble;

    protected CrusherContainerMixin(MenuType<?> menuType, int containerId) {
        super(menuType, containerId);
    }

    @Unique
    private void aamoreadditions$replaceSlot(int menuIndex, Slot replacement) {
        replacement.index = menuIndex;
        this.slots.set(menuIndex, replacement);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void aamoreadditions$layout4SlotsAndUpgrades(int windowId, Inventory inventory, TileEntityCrusher tile, CallbackInfo ci) {
        if (!this.isDouble) {
            // Reposition original output slots 1 & 2 into top row of 2x2
            aamoreadditions$replaceSlot(1, new SlotOutput(tile.inv, CrusherLayout.SLOT_OUTPUT_1_1, CrusherLayout.SINGLE_OUT_POS[0][0], CrusherLayout.SINGLE_OUT_POS[0][1]));
            aamoreadditions$replaceSlot(2, new SlotOutput(tile.inv, CrusherLayout.SLOT_OUTPUT_1_2, CrusherLayout.SINGLE_OUT_POS[1][0], CrusherLayout.SINGLE_OUT_POS[1][1]));
            // Shift player inventory slots (indices 3..38) down by +14px
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 9; j++) {
                    int idx = 3 + i * 9 + j;
                    aamoreadditions$replaceSlot(idx, new Slot(inventory, j + i * 9 + 9, 8 + j * 18, CrusherLayout.INV_MAIN_Y + i * 18));
                }
            }
            for (int i = 0; i < 9; i++) {
                aamoreadditions$replaceSlot(30 + i, new Slot(inventory, i, 8 + i * 18, CrusherLayout.INV_HOTBAR_Y));
            }
            // Add bottom row of 2x2 (inv slots 3 & 4)
            this.addSlot(new SlotOutput(tile.inv, CrusherLayout.SINGLE_SLOT_OUTPUT_1_3, CrusherLayout.SINGLE_OUT_POS[2][0], CrusherLayout.SINGLE_OUT_POS[2][1]));
            this.addSlot(new SlotOutput(tile.inv, CrusherLayout.SINGLE_SLOT_OUTPUT_1_4, CrusherLayout.SINGLE_OUT_POS[3][0], CrusherLayout.SINGLE_OUT_POS[3][1]));
        } else {
            // Reposition original output slots into top rows of each 2x2
            aamoreadditions$replaceSlot(1, new SlotOutput(tile.inv, CrusherLayout.SLOT_OUTPUT_1_1, CrusherLayout.DOUBLE_OUT_1_POS[0][0], CrusherLayout.DOUBLE_OUT_1_POS[0][1]));
            aamoreadditions$replaceSlot(2, new SlotOutput(tile.inv, CrusherLayout.SLOT_OUTPUT_1_2, CrusherLayout.DOUBLE_OUT_1_POS[1][0], CrusherLayout.DOUBLE_OUT_1_POS[1][1]));
            aamoreadditions$replaceSlot(4, new SlotOutput(tile.inv, CrusherLayout.DOUBLE_SLOT_OUTPUT_2_1, CrusherLayout.DOUBLE_OUT_2_POS[0][0], CrusherLayout.DOUBLE_OUT_2_POS[0][1]));
            aamoreadditions$replaceSlot(5, new SlotOutput(tile.inv, CrusherLayout.DOUBLE_SLOT_OUTPUT_2_2, CrusherLayout.DOUBLE_OUT_2_POS[1][0], CrusherLayout.DOUBLE_OUT_2_POS[1][1]));
            // Shift player inventory slots (indices 6..41) down by +14px
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 9; j++) {
                    int idx = 6 + i * 9 + j;
                    aamoreadditions$replaceSlot(idx, new Slot(inventory, j + i * 9 + 9, 8 + j * 18, CrusherLayout.INV_MAIN_Y + i * 18));
                }
            }
            for (int i = 0; i < 9; i++) {
                aamoreadditions$replaceSlot(33 + i, new Slot(inventory, i, 8 + i * 18, CrusherLayout.INV_HOTBAR_Y));
            }
            // Add bottom rows of each 2x2 (inv slots 6, 7 for lane 1; 8, 9 for lane 2)
            this.addSlot(new SlotOutput(tile.inv, CrusherLayout.DOUBLE_SLOT_OUTPUT_1_3, CrusherLayout.DOUBLE_OUT_1_POS[2][0], CrusherLayout.DOUBLE_OUT_1_POS[2][1]));
            this.addSlot(new SlotOutput(tile.inv, CrusherLayout.DOUBLE_SLOT_OUTPUT_1_4, CrusherLayout.DOUBLE_OUT_1_POS[3][0], CrusherLayout.DOUBLE_OUT_1_POS[3][1]));
            this.addSlot(new SlotOutput(tile.inv, CrusherLayout.DOUBLE_SLOT_OUTPUT_2_3, CrusherLayout.DOUBLE_OUT_2_POS[2][0], CrusherLayout.DOUBLE_OUT_2_POS[2][1]));
            this.addSlot(new SlotOutput(tile.inv, CrusherLayout.DOUBLE_SLOT_OUTPUT_2_4, CrusherLayout.DOUBLE_OUT_2_POS[3][0], CrusherLayout.DOUBLE_OUT_2_POS[3][1]));
        }
        UpgradeMenus.addSlots(this, tile);
    }

    /** Shift-click covering all 4 output slots per lane, inputs, and player inventory/hotbar (runs after UpgradeQuickMoveMixin). */
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true, order = 1100)
    private void aamoreadditions$quickMove4Slots(Player player, int slotIndex, CallbackInfoReturnable<ItemStack> cir) {
        int inventoryStart = this.isDouble ? 6 : 3;
        int inventoryEnd = inventoryStart + 26;
        int hotbarStart = inventoryEnd + 1;
        int hotbarEnd = hotbarStart + 8;

        if (slotIndex < 0 || slotIndex >= this.slots.size()) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        Slot theSlot = this.slots.get(slotIndex);
        if (theSlot == null || !theSlot.hasItem()) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }

        ItemStack newStack = theSlot.getItem();
        ItemStack currentStack = newStack.copy();

        if (theSlot instanceof SlotOutput) {
            if (!this.moveItemStackTo(newStack, inventoryStart, hotbarEnd + 1, true)) {
                cir.setReturnValue(ItemStack.EMPTY);
                return;
            }
            theSlot.onQuickCraft(newStack, currentStack);
        } else if (slotIndex >= inventoryStart && slotIndex <= hotbarEnd) {
            if (CrusherRecipeRegistry.getRecipeFromInput(newStack) != null) {
                if (!this.moveItemStackTo(newStack, TileEntityCrusher.SLOT_INPUT_1, TileEntityCrusher.SLOT_INPUT_1 + 1, false)) {
                    if (this.isDouble) {
                        if (!this.moveItemStackTo(newStack, TileEntityCrusher.SLOT_INPUT_2, TileEntityCrusher.SLOT_INPUT_2 + 1, false)) {
                            cir.setReturnValue(ItemStack.EMPTY);
                            return;
                        }
                    } else {
                        cir.setReturnValue(ItemStack.EMPTY);
                        return;
                    }
                }
            } else if (slotIndex <= inventoryEnd) {
                if (!this.moveItemStackTo(newStack, hotbarStart, hotbarEnd + 1, false)) {
                    cir.setReturnValue(ItemStack.EMPTY);
                    return;
                }
            } else if (!this.moveItemStackTo(newStack, inventoryStart, inventoryEnd + 1, false)) {
                cir.setReturnValue(ItemStack.EMPTY);
                return;
            }
        } else if (!this.moveItemStackTo(newStack, inventoryStart, hotbarEnd + 1, false)) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }

        if (newStack.isEmpty()) theSlot.set(ItemStack.EMPTY);
        else theSlot.setChanged();

        if (newStack.getCount() == currentStack.getCount()) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        theSlot.onTake(player, newStack);
        cir.setReturnValue(currentStack);
    }
}
