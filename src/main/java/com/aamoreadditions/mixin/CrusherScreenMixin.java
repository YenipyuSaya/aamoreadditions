package com.aamoreadditions.mixin;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.client.screen.AlloyFurnaceScreen;
import com.aamoreadditions.client.screen.CrusherScreenExt;
import com.aamoreadditions.crusher.CrusherDynamicRecipes;
import com.aamoreadditions.crusher.CrusherLayout;
import com.aamoreadditions.crusher.CrusherOutputLogic;
import com.aamoreadditions.crusher.CrusherTileExt;
import com.aamoreadditions.crusher.CrushingRecipeExt;
import com.aamoreadditions.network.ModNetwork;
import com.aamoreadditions.recipe.OutputChoices;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ellpeck.actuallyadditions.mod.crafting.CrushingRecipe;
import de.ellpeck.actuallyadditions.mod.inventory.CrusherContainer;
import de.ellpeck.actuallyadditions.mod.inventory.gui.AAScreen;
import de.ellpeck.actuallyadditions.mod.inventory.gui.CrusherScreen;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityCrusher;
import de.ellpeck.actuallyadditions.mod.util.AssetUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mixin(value = CrusherScreen.class, remap = false)
public abstract class CrusherScreenMixin extends AAScreen<CrusherContainer> implements CrusherScreenExt {
    @Shadow @Final private TileEntityCrusher tileGrinder;
    @Shadow @Final private boolean isDouble;
    @Shadow private Button buttonAutoSplit;

    @Unique private static final ResourceLocation AAMA$RES_SINGLE =
            ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/gui_grinder_4slot.png");
    @Unique private static final ResourceLocation AAMA$RES_DOUBLE =
            ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/gui_grinder_double_4slot.png");
    @Unique private static final int AAMA$DIM_TOP = 0xC0101010, AAMA$DIM_BOTTOM = 0xD0101010;
    @Unique private static final int AAMA$SEL_U_DARK = 0, AAMA$SEL_U_ALERT = 10, AAMA$SEL_U_ALERT_HOVER = 20,
            AAMA$SEL_U_CHECK = 30, AAMA$SEL_U_CHECK_HOVER = 40;

    @Unique private Button aama$buttonSelect;
    @Unique private boolean aama$overlay;
    @Unique private boolean aama$swallowRelease;
    @Unique private List<CrusherOutputLogic.ChoiceRow> aama$rows = List.of();
    @Unique private OutputChoices.Look aama$look = OutputChoices.Look.DARK;

    protected CrusherScreenMixin(CrusherContainer menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void aamoreadditions$resizeHeight(CrusherContainer container, Inventory inventory, Component title, CallbackInfo ci) {
        this.imageWidth = CrusherLayout.IMAGE_WIDTH;
        this.imageHeight = CrusherLayout.IMAGE_HEIGHT;
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void aamoreadditions$addSelectButton(CallbackInfo ci) {
        this.aama$overlay = false;
        int sx = this.leftPos + CrusherLayout.selectButtonX(this.isDouble);
        int sy = this.topPos + CrusherLayout.SEL_Y;
        this.aama$buttonSelect = new Button(sx, sy, CrusherLayout.SEL_SIZE, CrusherLayout.SEL_SIZE, Component.empty(),
                b -> { if (!this.aama$rows.isEmpty()) this.aama$overlay = true; },
                s -> s.get()) {
            @Override
            protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
                int u = switch (aama$look) {
                    case ALERT -> (this.active && isHovered()) ? AAMA$SEL_U_ALERT_HOVER : AAMA$SEL_U_ALERT;
                    case CHECK -> (this.active && isHovered()) ? AAMA$SEL_U_CHECK_HOVER : AAMA$SEL_U_CHECK;
                    case DARK -> AAMA$SEL_U_DARK;
                };
                g.blit(AlloyFurnaceScreen.TEX_SELECT, getX(), getY(), u, 0, CrusherLayout.SEL_SIZE, CrusherLayout.SEL_SIZE, 50, 10);
            }
        };
        this.addRenderableWidget(this.aama$buttonSelect);
    }

    @Unique
    private void aama$refreshChoices() {
        OutputChoices choices = this.tileGrinder instanceof CrusherTileExt ext ? ext.aamoreadditions$outputChoices() : new OutputChoices();
        List<Map<String, List<String>>> lanes = new ArrayList<>(this.isDouble ? 2 : 1);
        lanes.add(aama$laneTags(CrusherLayout.SLOT_INPUT_1));
        if (this.isDouble) lanes.add(aama$laneTags(CrusherLayout.DOUBLE_SLOT_INPUT_2));
        this.aama$rows = CrusherOutputLogic.collectActiveRows(lanes, choices);
        this.aama$look = CrusherOutputLogic.combinedButtonLook(this.aama$rows);
        if (this.aama$buttonSelect != null) {
            this.aama$buttonSelect.active = !this.aama$rows.isEmpty();
        }
        if (this.aama$overlay && this.aama$rows.isEmpty()) {
            this.aama$overlay = false;
        }
    }

    @Unique
    private Map<String, List<String>> aama$laneTags(int inputSlot) {
        ItemStack in = this.tileGrinder.inv.getStackInSlot(inputSlot);
        if (in.isEmpty()) return Map.of();
        var opt = TileEntityCrusher.getRecipeForInput(in);
        if (opt.isEmpty()) return Map.of();
        CrushingRecipe recipe = opt.get().value();
        var outputs = CrushingRecipeExt.allOutputs(recipe);
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (int i = 0; i < outputs.size(); i++) {
            String tag = CrushingRecipeExt.outputTag(recipe, i);
            if (tag != null && !map.containsKey(tag)) {
                List<String> ids = CrusherDynamicRecipes.candidateIdsForTag(tag);
                if (ids.size() > 1) map.put(tag, ids);
            }
        }
        return map;
    }

    @Unique
    private int aama$energyBarX() {
        return this.leftPos + (this.isDouble ? 13 : 42);
    }

    @Unique
    private int aama$energyBarY() {
        return this.topPos + CrusherLayout.ENERGY_Y;
    }

    @Unique
    private void aama$drawExtendedEnergyBar(GuiGraphics g) {
        int barX = aama$energyBarX();
        int barY = aama$energyBarY();
        // Seamless 18x99 frame from AA's 18x85 frame at (18, 171): top 40 + middle 14 + bottom 45 = 99
        g.blit(AssetUtil.GUI_INVENTORY_LOCATION, barX, barY, 18, 171, 18, 40);
        g.blit(AssetUtil.GUI_INVENTORY_LOCATION, barX, barY + 40, 18, 190, 18, 14);
        g.blit(AssetUtil.GUI_INVENTORY_LOCATION, barX, barY + 54, 18, 211, 18, 45);

        int stored = this.tileGrinder.storage.getEnergyStored();
        int max = Math.max(1, this.tileGrinder.storage.getMaxEnergyStored());
        if (stored > 0) {
            int fill = Math.min(CrusherLayout.ENERGY_FILL_HEIGHT, stored * CrusherLayout.ENERGY_FILL_HEIGHT / max);
            Minecraft mc = Minecraft.getInstance();
            long time = mc.level != null ? mc.level.getGameTime() : 0L;
            float[] color = AssetUtil.getWheelColor((int) (time % 256));
            RenderSystem.setShaderColor(color[0] / 255F, color[1] / 255F, color[2] / 255F, 1F);
            int bottomY = barY + CrusherLayout.ENERGY_HEIGHT - 1; // barY + 98
            if (fill <= 83) {
                g.blit(AssetUtil.GUI_INVENTORY_LOCATION, barX + 1, bottomY - fill, 36, 172 + (83 - fill), 16, fill);
            } else {
                // Bottom 83px + top overflow (up to 14px) from middle of energy bar texture
                int extra = fill - 83;
                g.blit(AssetUtil.GUI_INVENTORY_LOCATION, barX + 1, bottomY - 83, 36, 172, 16, 83);
                g.blit(AssetUtil.GUI_INVENTORY_LOCATION, barX + 1, bottomY - fill, 36, 180, 16, extra);
            }
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        }
    }

    @Inject(method = "renderBg", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$renderBg4Slots(GuiGraphics guiGraphics, float f, int x, int y, CallbackInfo ci) {
        guiGraphics.blit(AssetUtil.GUI_INVENTORY_LOCATION, this.leftPos, this.topPos + CrusherLayout.PANEL_HEIGHT, 0, 0, 176, CrusherLayout.INVENTORY_HEIGHT);

        ResourceLocation usedLoc = this.isDouble ? AAMA$RES_DOUBLE : AAMA$RES_SINGLE;
        guiGraphics.blit(usedLoc, this.leftPos, this.topPos, 0, 0, 176, CrusherLayout.PANEL_HEIGHT);

        if (this.tileGrinder.firstCrushTime > 0) {
            int i = this.tileGrinder.getFirstTimeToScale(23);
            guiGraphics.blit(usedLoc, this.leftPos + (this.isDouble ? 51 : 80), this.topPos + 40, 176, 0, 24, i);
        }
        if (this.isDouble && this.tileGrinder.secondCrushTime > 0) {
            int i = this.tileGrinder.getSecondTimeToScale(23);
            guiGraphics.blit(usedLoc, this.leftPos + 101, this.topPos + 40, 176, 22, 24, i);
        }

        aama$drawExtendedEnergyBar(guiGraphics);
        ci.cancel();
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$render4Slots(GuiGraphics guiGraphics, int x, int y, float f, CallbackInfo ci) {
        aama$refreshChoices();
        if (this.aama$overlay) {
            super.render(guiGraphics, -10000, -10000, f);
            aama$renderOverlay(guiGraphics, x, y);
            ci.cancel();
            return;
        }
        super.render(guiGraphics, x, y, f);

        // Extended 99px energy bar tooltip
        int bx = aama$energyBarX(), by = aama$energyBarY();
        if (x >= bx && y >= by && x < bx + CrusherLayout.ENERGY_WIDTH && y < by + CrusherLayout.ENERGY_HEIGHT) {
            NumberFormat format = NumberFormat.getInstance();
            Component text = Component.translatable("misc.actuallyadditions.power_long",
                    format.format(this.tileGrinder.storage.getEnergyStored()),
                    format.format(this.tileGrinder.storage.getMaxEnergyStored()));
            guiGraphics.renderComponentTooltip(this.font, List.of(text), x, y);
        }

        if (this.isDouble && this.buttonAutoSplit != null && this.buttonAutoSplit.isMouseOver(x, y)) {
            guiGraphics.renderTooltip(this.font,
                    Component.translatable("info.actuallyadditions.gui.autosplititems." + (this.tileGrinder.isAutoSplit ? "on" : "off")), x, y);
        }

        if (this.aama$buttonSelect != null && this.aama$buttonSelect.active && this.aama$buttonSelect.isMouseOver(x, y)) {
            List<Component> tip = new ArrayList<>();
            if (this.aama$look == OutputChoices.Look.CHECK) {
                if (this.aama$rows.size() == 1) {
                    ItemStack chosen = aama$stackForId(this.aama$rows.get(0).resolution().item());
                    tip.add(Component.translatable("gui.aamoreadditions.alloyfurnace.same_tag.chosen",
                            chosen.isEmpty() ? Component.literal(String.valueOf(this.aama$rows.get(0).resolution().item())) : chosen.getHoverName()));
                }
                tip.add(Component.translatable("gui.aamoreadditions.alloyfurnace.same_tag.change").withStyle(ChatFormatting.GRAY));
            } else {
                tip.add(Component.translatable("gui.aamoreadditions.alloyfurnace.same_tag.1"));
                tip.add(Component.translatable("gui.aamoreadditions.alloyfurnace.same_tag.2").withStyle(ChatFormatting.GRAY));
            }
            guiGraphics.renderComponentTooltip(this.font, tip, x, y);
        }

        ci.cancel();
    }

    // --- Multi-row selection overlay ---
    @Unique
    private static void aama$slotFrame(GuiGraphics g, int x, int y) {
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
        g.fill(x, y, x + 17, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + 17, 0xFF373737);
        g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }

    @Unique
    private static ItemStack aama$stackForId(String id) {
        if (id == null) return ItemStack.EMPTY;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.get(rl);
        return new ItemStack(item);
    }

    @Unique
    private int aama$rowY(int rowIdx) {
        int totalH = this.aama$rows.size() * 22 - 4;
        int startY = this.topPos + (CrusherLayout.PANEL_HEIGHT - totalH) / 2;
        return startY + rowIdx * 22;
    }

    @Unique
    private int aama$rowStartX(int count) {
        int totalW = count * 18;
        return this.leftPos + (this.imageWidth - totalW) / 2;
    }

    @Unique
    private int[] aama$overlayHitAt(double mx, double my) {
        for (int r = 0; r < this.aama$rows.size(); r++) {
            var row = this.aama$rows.get(r);
            int fy = aama$rowY(r);
            int sx = aama$rowStartX(row.candidates().size());
            for (int c = 0; c < row.candidates().size(); c++) {
                int fx = sx + c * 18;
                if (mx >= fx && mx < fx + 18 && my >= fy && my < fy + 18) {
                    return new int[]{r, c};
                }
            }
        }
        return null;
    }

    @Unique
    private void aama$renderOverlay(GuiGraphics g, int mx, int my) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 500);
        g.fillGradient(0, 0, this.width, this.height, AAMA$DIM_TOP, AAMA$DIM_BOTTOM);

        int[] hit = aama$overlayHitAt(mx, my);
        ItemStack hoveredStack = ItemStack.EMPTY;

        for (int r = 0; r < this.aama$rows.size(); r++) {
            var row = this.aama$rows.get(r);
            String chosen = row.resolution().item();
            int fy = aama$rowY(r);
            int sx = aama$rowStartX(row.candidates().size());
            for (int c = 0; c < row.candidates().size(); c++) {
                int fx = sx + c * 18;
                aama$slotFrame(g, fx, fy);
                String candId = row.candidates().get(c);
                ItemStack st = aama$stackForId(candId);
                g.renderItem(st, fx + 1, fy + 1);
                boolean isHover = hit != null && hit[0] == r && hit[1] == c;
                boolean isChosen = candId.equals(chosen);
                if (isHover) hoveredStack = st;
                if (isHover || isChosen) {
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 200);
                    if (isHover) g.fill(fx + 1, fy + 1, fx + 17, fy + 17, 0x80FFFFFF);
                    if (isChosen) g.renderOutline(fx, fy, 18, 18, 0xFF55FF55);
                    g.pose().popPose();
                }
            }
        }
        if (!hoveredStack.isEmpty()) {
            g.renderTooltip(this.font, hoveredStack, mx, my);
        }
        g.pose().popPose();
    }

    @Override
    public boolean aamoreadditions$handleOverlayClick(double mx, double my, int button) {
        if (!this.aama$overlay) return false;
        int[] hit = aama$overlayHitAt(mx, my);
        if (hit != null) {
            if (button == 0) {
                var row = this.aama$rows.get(hit[0]);
                String picked = row.candidates().get(hit[1]);
                PacketDistributor.sendToServer(new ModNetwork.CrusherOutputChoicePayload(row.tagId(), picked));
                // Optimistically update client copy so remaining-needs check is immediate
                if (this.tileGrinder instanceof CrusherTileExt ext) {
                    ext.aamoreadditions$outputChoices().choose(row.tagId(), picked, row.candidates());
                }
                aama$refreshChoices();
                // Keep open if another row still needs a choice; close once all rows are chosen
                if (this.aama$look != OutputChoices.Look.ALERT) {
                    this.aama$overlay = false;
                }
            }
        } else {
            this.aama$overlay = false;
        }
        this.aama$swallowRelease = true;
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (aamoreadditions$handleOverlayClick(mx, my, button)) return true;
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (this.aama$swallowRelease || this.aama$overlay) {
            this.aama$swallowRelease = false;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (this.aama$overlay || this.aama$swallowRelease) return true;
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.aama$overlay) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
                this.aama$overlay = false;
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
