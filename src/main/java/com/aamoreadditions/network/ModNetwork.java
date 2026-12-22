package com.aamoreadditions.network;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.menu.AlloyTransfer;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = AAMoreAdditions.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModNetwork {
    private ModNetwork() {}

    /** Client -> server: "move one batch of this alloying recipe into my open Alloy Furnace". */
    public record AlloyTransferPayload(String recipeId) implements CustomPacketPayload {
        public static final Type<AlloyTransferPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "alloy_transfer"));
        public static final StreamCodec<ByteBuf, AlloyTransferPayload> CODEC = ByteBufCodecs.stringUtf8(256).map(AlloyTransferPayload::new, AlloyTransferPayload::recipeId);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> server: "in my open Alloy Furnace, produce this item for this output tag". Validated on the server. */
    public record AlloyOutputChoicePayload(String tag, String item) implements CustomPacketPayload {
        public static final Type<AlloyOutputChoicePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "alloy_output_choice"));
        public static final StreamCodec<ByteBuf, AlloyOutputChoicePayload> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(256), AlloyOutputChoicePayload::tag, ByteBufCodecs.stringUtf8(256), AlloyOutputChoicePayload::item, AlloyOutputChoicePayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> server: "in my open Crusher, produce this item for this output tag". Validated on the server. */
    public record CrusherOutputChoicePayload(String tag, String item) implements CustomPacketPayload {
        public static final Type<CrusherOutputChoicePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "crusher_output_choice"));
        public static final StreamCodec<ByteBuf, CrusherOutputChoicePayload> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(256), CrusherOutputChoicePayload::tag, ByteBufCodecs.stringUtf8(256), CrusherOutputChoicePayload::item, CrusherOutputChoicePayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void applyCrusherOutputChoice(net.minecraft.world.entity.player.Player player, String tag, String item) {
        if (player != null && player.containerMenu instanceof de.ellpeck.actuallyadditions.mod.inventory.CrusherContainer m && m.stillValid(player)
                && m.tileGrinder instanceof com.aamoreadditions.crusher.CrusherTileExt ext) {
            ext.aamoreadditions$chooseOutput(tag, item);
        }
    }

    /** Server side of {@link AlloyOutputChoicePayload}: only for the furnace in the player's open, still-valid menu. */
    static void applyOutputChoice(net.minecraft.world.entity.player.Player player, String tag, String item) {
        if (player != null && player.containerMenu instanceof com.aamoreadditions.menu.AlloyFurnaceMenu m && m.stillValid(player))
            m.furnace.chooseOutput(tag, item);
    }

    /** Client -> server: move one craft of this empowering recipe into the open Empowerer structure. */
    public record EmpowererTransferPayload(String recipeId) implements CustomPacketPayload {
        public static final Type<EmpowererTransferPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "empowerer_transfer"));
        public static final StreamCodec<ByteBuf, EmpowererTransferPayload> CODEC = ByteBufCodecs.stringUtf8(256).map(EmpowererTransferPayload::new, EmpowererTransferPayload::recipeId);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server -> client: Empowerer structure at pos is (not) working (sound). */
    public record EmpowererSoundPayload(net.minecraft.core.BlockPos pos, boolean on) implements CustomPacketPayload {
        public static final Type<EmpowererSoundPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "empowerer_sound"));
        public static final StreamCodec<ByteBuf, EmpowererSoundPayload> CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, EmpowererSoundPayload::pos, ByteBufCodecs.BOOL, EmpowererSoundPayload::on, EmpowererSoundPayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record UpgradePolicyPayload(boolean dependency, java.util.List<Integer> slots) implements CustomPacketPayload {
        public static final Type<UpgradePolicyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "upgrade_policy"));
        public static final StreamCodec<ByteBuf, UpgradePolicyPayload> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, UpgradePolicyPayload::dependency,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(com.aamoreadditions.upgrade.UpgradeStartup.KEYS.size())), UpgradePolicyPayload::slots, UpgradePolicyPayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client -> server: toggle Out-of-order / Memory mode of the Farmer in my open, still-valid Farmer GUI. */
    public record FarmerModePayload() implements CustomPacketPayload {
        public static final FarmerModePayload INSTANCE = new FarmerModePayload();
        public static final Type<FarmerModePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "farmer_mode"));
        public static final StreamCodec<ByteBuf, FarmerModePayload> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server side of {@link FarmerModePayload}. */
    static void toggleFarmerMode(net.minecraft.world.entity.player.Player player) {
        if (player != null && player.containerMenu instanceof de.ellpeck.actuallyadditions.mod.inventory.ContainerFarmer m && m.stillValid(player))
            com.aamoreadditions.farmer.FarmerMemoryRuntime.toggle(m.farmer);
    }

    /** Client -> server: toggle P2P mode of the item laser relay in my open, still-valid menu. */
    public record P2PTogglePayload(net.minecraft.core.BlockPos pos) implements CustomPacketPayload {
        public static final Type<P2PTogglePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "p2p_toggle"));
        public static final StreamCodec<ByteBuf, P2PTogglePayload> CODEC = net.minecraft.core.BlockPos.STREAM_CODEC.map(P2PTogglePayload::new, P2PTogglePayload::pos);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Panel button click: {@code setting} 0 = redstone, 1 = distribution; {@code step} +1 / -1. */
    public record P2PSettingPayload(net.minecraft.core.BlockPos pos, int setting, int step) implements CustomPacketPayload {
        public static final Type<P2PSettingPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "p2p_setting"));
        public static final StreamCodec<ByteBuf, P2PSettingPayload> CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, P2PSettingPayload::pos,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, P2PSettingPayload::setting,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, P2PSettingPayload::step,
                P2PSettingPayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client → server: a validated P2P text field (extract rate / channel). Re-validated on the server. */
    public record P2PTextPayload(net.minecraft.core.BlockPos pos, int field, String value) implements CustomPacketPayload {
        public static final Type<P2PTextPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "p2p_text"));
        public static final StreamCodec<ByteBuf, P2PTextPayload> CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, P2PTextPayload::pos,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, P2PTextPayload::field,
                net.minecraft.network.codec.ByteBufCodecs.stringUtf8(64), P2PTextPayload::value,
                P2PTextPayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void changeP2PText(net.minecraft.world.entity.player.Player player, P2PTextPayload p) {
        if (player == null || player.level() == null) return;
        var be = player.level().getBlockEntity(p.pos());
        if (be instanceof de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem tile
                && com.aamoreadditions.p2p.ItemRelayP2P.isMenuFor(player, tile)
                && tile.canPlayerUse(player))
            com.aamoreadditions.p2p.ItemRelayP2P.setTextSetting(tile, p.field(), p.value());
    }

    static void changeP2PSetting(net.minecraft.world.entity.player.Player player, P2PSettingPayload p) {
        if (player == null || player.level() == null) return;
        var be = player.level().getBlockEntity(p.pos());
        if (be instanceof de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem tile
                && com.aamoreadditions.p2p.ItemRelayP2P.isMenuFor(player, tile)
                && tile.canPlayerUse(player))
            com.aamoreadditions.p2p.ItemRelayP2P.cycleSetting(tile, p.setting(), p.step());
    }

    /** Server side of {@link P2PTogglePayload}. */
    static void toggleP2P(net.minecraft.world.entity.player.Player player, net.minecraft.core.BlockPos pos) {
        if (player == null || player.level() == null) return;
        var be = player.level().getBlockEntity(pos);
        if (be instanceof de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem tile
                && com.aamoreadditions.p2p.ItemRelayP2P.isMenuFor(player, tile)
                && tile.canPlayerUse(player))
            com.aamoreadditions.p2p.ItemRelayP2P.toggle(player, tile);
    }

    /** Client → server: set Advanced Wrench mode by id (after a local sneak+scroll). */
    public record WrenchModePayload(int modeId) implements CustomPacketPayload {
        public static final Type<WrenchModePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "wrench_mode"));
        public static final StreamCodec<ByteBuf, WrenchModePayload> CODEC = ByteBufCodecs.VAR_INT.map(WrenchModePayload::new, WrenchModePayload::modeId);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void setWrenchMode(net.minecraft.world.entity.player.Player player, int modeId) {
        if (player == null) return;
        var stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof com.aamoreadditions.item.UpgradeWrenchItem)) return;
        var mode = com.aamoreadditions.item.WrenchMode.BY_ID.apply(modeId);
        com.aamoreadditions.item.WrenchMode.set(stack, mode);
        com.aamoreadditions.item.UpgradeWrenchItem.clearRelayStaging(stack);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    /** Client → server: cycle energy/fluid laser-relay button (kind 0=energy, 1=fluid). */
    public record LaserSettingPayload(net.minecraft.core.BlockPos pos, int setting, int step, int kind) implements CustomPacketPayload {
        public static final Type<LaserSettingPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "laser_setting"));
        public static final StreamCodec<ByteBuf, LaserSettingPayload> CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, LaserSettingPayload::pos,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, LaserSettingPayload::setting,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, LaserSettingPayload::step,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, LaserSettingPayload::kind,
                LaserSettingPayload::new);
        @Override public Type<LaserSettingPayload> type() { return TYPE; }
    }

    /**
     * Client → server: set one fluid-filter slot on a fluid laser relay.
     * {@code slot} = -1 means the next empty slot in order (JEI + / shift-fill).
     * Empty {@code fluidId} clears {@code slot} when slot >= 0.
     */
    public record LaserFluidFilterPayload(net.minecraft.core.BlockPos pos, int slot, String fluidId) implements CustomPacketPayload {
        public static final Type<LaserFluidFilterPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "laser_fluid_filter"));
        public static final StreamCodec<ByteBuf, LaserFluidFilterPayload> CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, LaserFluidFilterPayload::pos,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, LaserFluidFilterPayload::slot,
                net.minecraft.network.codec.ByteBufCodecs.stringUtf8(128), LaserFluidFilterPayload::fluidId,
                LaserFluidFilterPayload::new);
        @Override public Type<LaserFluidFilterPayload> type() { return TYPE; }
    }

    /**
     * Client → server: JEI put an item into an item laser-relay filter slot.
     * {@code slot} >= 0 sets that exact filter slot; {@code slot} = -1 puts the item into the
     * first empty P2P filter slot (JEI Shift+left-click / "+"), P2P menus only.
     */
    public record LaserItemFilterPayload(net.minecraft.core.BlockPos pos, int slot, net.minecraft.world.item.ItemStack stack) implements CustomPacketPayload {
        public static final Type<LaserItemFilterPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "laser_item_filter"));
        public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, LaserItemFilterPayload> CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, LaserItemFilterPayload::pos,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, LaserItemFilterPayload::slot,
                net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC, LaserItemFilterPayload::stack,
                LaserItemFilterPayload::new);
        @Override public Type<LaserItemFilterPayload> type() { return TYPE; }
    }

    /**
     * Server side of {@link LaserItemFilterPayload}. Only for the item relay in the player's open menu.
     * <ul>
     *   <li>{@code ItemLaserRelayMenu}: P2P on only, slots 0..11 (P2P filter).</li>
     *   <li>{@code AdvancedItemLaserRelayMenu}: P2P on, slots 0..23 (P2P filter).</li>
     *   <li>{@code ContainerLaserRelayItemWhitelist}: P2P off, slots 0..11 = left/inbound, 12..23 = right/outbound;
     *       only exact slots (Shift+left-click and "+" are not offered there).</li>
     * </ul>
     * {@code slot} = -1 uses the same duplicate rule as {@code P2PFilterSlots} shift-click.
     */
    static void applyItemFilter(net.minecraft.world.entity.player.Player player, LaserItemFilterPayload p) {
        if (player == null || p.stack() == null || p.stack().isEmpty()) return;
        var be = player.level().getBlockEntity(p.pos());
        if (!(be instanceof de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem tile)) return;
        if (!com.aamoreadditions.p2p.ItemRelayP2P.isMenuFor(player, tile)) return;
        var menu = player.containerMenu;
        if (!menu.stillValid(player)) return;
        net.minecraft.world.item.ItemStack stack = p.stack().copyWithCount(1);
        int slot = p.slot();
        boolean changed = false;

        if (menu instanceof com.aamoreadditions.menu.ItemLaserRelayMenu
                || menu instanceof com.aamoreadditions.menu.AdvancedItemLaserRelayMenu) {
            if (!com.aamoreadditions.p2p.ItemRelayP2P.isEnabled(tile)) return;
            int count = menu instanceof com.aamoreadditions.menu.ItemLaserRelayMenu
                    ? com.aamoreadditions.menu.ItemLaserRelayMenu.FILTER_SLOTS
                    : com.aamoreadditions.menu.AdvancedItemLaserRelayMenu.FILTER_SLOTS;
            if (slot >= 0) {
                changed = setItemFilterSlot(menu, slot, count, stack);
            } else {
                var filter = com.aamoreadditions.p2p.ItemRelayP2P.p2pFilter(tile);
                if (filter == null || com.aamoreadditions.menu.P2PFilterSlots.alreadyPresent(filter, stack)) return;
                for (int i = 0; i < count; i++) {
                    var fs = menu.getSlot(i);
                    if (!fs.isActive() || fs.hasItem()) continue;
                    changed = setItemFilterSlot(menu, i, count, stack);
                    break;
                }
            }
        } else if (menu instanceof de.ellpeck.actuallyadditions.mod.inventory.ContainerLaserRelayItemWhitelist) {
            if (com.aamoreadditions.p2p.ItemRelayP2P.isEnabled(tile)) return;
            if (slot < 0) return; // Shift+left-click / "+" disabled in non-P2P mode
            changed = setItemFilterSlot(menu, slot, 24, stack);
        } else if (menu instanceof com.aamoreadditions.menu.UniversalLaserRelayMenu ulrMenu) {
            if (ulrMenu.getActiveTab() != com.aamoreadditions.menu.UniversalLaserRelayMenu.TAB_ITEM) return;
            if (com.aamoreadditions.p2p.ItemRelayP2P.isEnabled(tile)) {
                int start = com.aamoreadditions.menu.UniversalLaserRelayMenu.ITEM_P2P_START;
                int end = start + com.aamoreadditions.menu.UniversalLaserRelayMenu.ITEM_P2P_COUNT;
                if (slot >= 0) {
                    if (slot >= start && slot < end) changed = setItemFilterSlot(menu, slot, end, stack);
                } else {
                    var filter = com.aamoreadditions.p2p.ItemRelayP2P.p2pFilter(tile);
                    if (filter == null || com.aamoreadditions.menu.P2PFilterSlots.alreadyPresent(filter, stack)) return;
                    for (int i = start; i < end; i++) {
                        var fs = menu.getSlot(i);
                        if (!fs.isActive() || fs.hasItem()) continue;
                        changed = setItemFilterSlot(menu, i, end, stack);
                        break;
                    }
                }
            } else {
                if (slot < 0) return;
                int start = com.aamoreadditions.menu.UniversalLaserRelayMenu.ITEM_LEFT_START;
                int end = com.aamoreadditions.menu.UniversalLaserRelayMenu.INV_START;
                if (slot >= start && slot < end) changed = setItemFilterSlot(menu, slot, end, stack);
            }
        }
        if (!changed) return;
        tile.setChanged();
        tile.sendUpdate();
        menu.broadcastChanges();
    }

    private static boolean setItemFilterSlot(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, int count,
                                             net.minecraft.world.item.ItemStack stack) {
        if (slot < 0 || slot >= count || slot >= menu.slots.size()) return false;
        var s = menu.getSlot(slot);
        if (!(s instanceof de.ellpeck.actuallyadditions.mod.inventory.slot.SlotFilter) || !s.isActive()) return false;
        s.set(stack.copyWithCount(1));
        return true;
    }

    /** Client → server: energy/fluid laser-relay text field (kind 0=energy, 1=fluid). */
    public record LaserTextPayload(net.minecraft.core.BlockPos pos, int field, String value, int kind) implements CustomPacketPayload {
        public static final Type<LaserTextPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "laser_text"));
        public static final StreamCodec<ByteBuf, LaserTextPayload> CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, LaserTextPayload::pos,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, LaserTextPayload::field,
                net.minecraft.network.codec.ByteBufCodecs.stringUtf8(64), LaserTextPayload::value,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, LaserTextPayload::kind,
                LaserTextPayload::new);
        @Override public Type<LaserTextPayload> type() { return TYPE; }
    }

    /** Client → server: switch active tab on Universal Laser Relay menu (0=energy, 1=fluid, 2=item). */
    public record UniversalRelayTabPayload(net.minecraft.core.BlockPos pos, int tab) implements CustomPacketPayload {
        public static final Type<UniversalRelayTabPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "universal_relay_tab"));
        public static final StreamCodec<ByteBuf, UniversalRelayTabPayload> CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, UniversalRelayTabPayload::pos,
                ByteBufCodecs.VAR_INT, UniversalRelayTabPayload::tab,
                UniversalRelayTabPayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client → server: flip one Universal Phantomface channel (0=item, 1=fluid, 2=energy, 3=redstone). */
    public record PhantomfaceTogglePayload(net.minecraft.core.BlockPos pos, int channel) implements CustomPacketPayload {
        public static final Type<PhantomfaceTogglePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "phantomface_toggle"));
        public static final StreamCodec<ByteBuf, PhantomfaceTogglePayload> CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, PhantomfaceTogglePayload::pos,
                ByteBufCodecs.VAR_INT, PhantomfaceTogglePayload::channel,
                PhantomfaceTogglePayload::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void togglePhantomfaceChannel(net.minecraft.world.entity.player.Player player, PhantomfaceTogglePayload p) {
        if (player == null) return;
        if (player.containerMenu instanceof com.aamoreadditions.menu.UniversalPhantomfaceMenu menu
                && menu.tile.getBlockPos().equals(p.pos())
                && menu.stillValid(player)) {
            menu.tile.toggleChannel(p.channel());
        }
    }

    static void switchUniversalRelayTab(net.minecraft.world.entity.player.Player player, UniversalRelayTabPayload p) {
        if (player == null) return;
        if (player.containerMenu instanceof com.aamoreadditions.menu.UniversalLaserRelayMenu menu
                && menu.tile.getBlockPos().equals(p.pos())
                && menu.tile.canPlayerUse(player)) {
            menu.setActiveTab(p.tab());
            menu.broadcastChanges();
        }
    }

    static void changeLaserSetting(net.minecraft.world.entity.player.Player player, LaserSettingPayload p) {
        var be = player.level().getBlockEntity(p.pos());
        if (p.kind() == 0 && be instanceof de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay tile
                && com.aamoreadditions.laser.EnergyRelay.isEnergyRelay(tile)
                && com.aamoreadditions.laser.EnergyRelay.isMenuFor(player, tile)) {
            com.aamoreadditions.laser.EnergyRelay.cycleSetting(tile, p.setting(), p.step());
        } else if (p.kind() == 1 && be instanceof de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay tile
                && com.aamoreadditions.laser.FluidRelay.isFluidRelay(tile)
                && com.aamoreadditions.laser.FluidRelay.isMenuFor(player, tile)) {
            com.aamoreadditions.laser.FluidRelay.cycleSetting(tile, p.setting(), p.step());
        }
    }

    static void applyFluidFilter(net.minecraft.world.entity.player.Player player, LaserFluidFilterPayload p) {
        var be = player.level().getBlockEntity(p.pos());
        if (!(be instanceof de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay tile)
                || !com.aamoreadditions.laser.FluidRelay.isFluidRelay(tile)) return;
        if (!com.aamoreadditions.laser.FluidRelay.isMenuFor(player, tile)) return;
        if (player.containerMenu instanceof com.aamoreadditions.menu.UniversalLaserRelayMenu ulrMenu
                && ulrMenu.getActiveTab() != com.aamoreadditions.menu.UniversalLaserRelayMenu.TAB_FLUID) return;
        var filter = com.aamoreadditions.laser.FluidRelay.fluidFilter(tile);
        String raw = p.fluidId() == null ? "" : p.fluidId().trim();
        if (p.slot() < 0) {
            if (raw.isEmpty()) return;
            var id = net.minecraft.resources.ResourceLocation.tryParse(raw);
            if (id == null || !net.minecraft.core.registries.BuiltInRegistries.FLUID.containsKey(id)) return;
            if (filter.contains(id)) return;
            int empty = filter.nextEmpty();
            if (empty < 0) return;
            filter.set(empty, id);
        } else {
            if (p.slot() >= com.aamoreadditions.laser.FluidFilter.SLOTS) return;
            if (raw.isEmpty()) {
                filter.clear(p.slot());
            } else {
                var id = net.minecraft.resources.ResourceLocation.tryParse(raw);
                if (id == null || !net.minecraft.core.registries.BuiltInRegistries.FLUID.containsKey(id)) return;
                filter.set(p.slot(), id);
            }
        }
        com.aamoreadditions.laser.FluidTransfer.invalidate();
        tile.setChanged();
        tile.sendUpdate();
        if (player.containerMenu instanceof com.aamoreadditions.menu.FluidLaserRelayMenu menu && menu.tile == tile) {
            menu.refreshGhosts();
        } else if (player.containerMenu instanceof com.aamoreadditions.menu.UniversalLaserRelayMenu ulrMenu && ulrMenu.tile == tile) {
            ulrMenu.refreshFluidGhosts();
        }
    }

    static void changeLaserText(net.minecraft.world.entity.player.Player player, LaserTextPayload p) {
        var be = player.level().getBlockEntity(p.pos());
        if (p.kind() == 0 && be instanceof de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay tile
                && com.aamoreadditions.laser.EnergyRelay.isEnergyRelay(tile)
                && com.aamoreadditions.laser.EnergyRelay.isMenuFor(player, tile)) {
            com.aamoreadditions.laser.EnergyRelay.setTextSetting(tile, p.field(), p.value());
        } else if (p.kind() == 1 && be instanceof de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay tile
                && com.aamoreadditions.laser.FluidRelay.isFluidRelay(tile)
                && com.aamoreadditions.laser.FluidRelay.isMenuFor(player, tile)) {
            com.aamoreadditions.laser.FluidRelay.setTextSetting(tile, p.field(), p.value());
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("4").playToClient(UpgradePolicyPayload.TYPE, UpgradePolicyPayload.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> com.aamoreadditions.upgrade.UpgradeStartup.remote(
                        new com.aamoreadditions.upgrade.UpgradeStartup.Snapshot(p.dependency(), p.slots()))));
        event.registrar("1").optional().playToServer(AlloyTransferPayload.TYPE, AlloyTransferPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> AlloyTransfer.apply(ctx.player(), payload.recipeId())));
        event.registrar("1").optional().playToServer(AlloyOutputChoicePayload.TYPE, AlloyOutputChoicePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> applyOutputChoice(ctx.player(), payload.tag(), payload.item())));
        event.registrar("1").optional().playToServer(CrusherOutputChoicePayload.TYPE, CrusherOutputChoicePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> applyCrusherOutputChoice(ctx.player(), payload.tag(), payload.item())));
        event.registrar("1").optional().playToServer(FarmerModePayload.TYPE, FarmerModePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> toggleFarmerMode(ctx.player())));
        event.registrar("1").optional().playToServer(P2PTogglePayload.TYPE, P2PTogglePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> toggleP2P(ctx.player(), payload.pos())));
        event.registrar("1").optional().playToServer(P2PSettingPayload.TYPE, P2PSettingPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> changeP2PSetting(ctx.player(), payload)));
        event.registrar("1").optional().playToServer(P2PTextPayload.TYPE, P2PTextPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> changeP2PText(ctx.player(), payload)));
        event.registrar("1").optional().playToServer(LaserSettingPayload.TYPE, LaserSettingPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> changeLaserSetting(ctx.player(), payload)));
        event.registrar("1").optional().playToServer(LaserTextPayload.TYPE, LaserTextPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> changeLaserText(ctx.player(), payload)));
        event.registrar("1").optional().playToServer(LaserFluidFilterPayload.TYPE, LaserFluidFilterPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> applyFluidFilter(ctx.player(), payload)));
        event.registrar("1").optional().playToServer(LaserItemFilterPayload.TYPE, LaserItemFilterPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> applyItemFilter(ctx.player(), payload)));
        event.registrar("1").optional().playToServer(UniversalRelayTabPayload.TYPE, UniversalRelayTabPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> switchUniversalRelayTab(ctx.player(), payload)));
        event.registrar("1").optional().playToServer(PhantomfaceTogglePayload.TYPE, PhantomfaceTogglePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> togglePhantomfaceChannel(ctx.player(), payload)));
        event.registrar("1").optional().playToServer(EmpowererTransferPayload.TYPE, EmpowererTransferPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.aamoreadditions.menu.EmpowererTransfer.apply(ctx.player(), payload.recipeId())));
        event.registrar("1").optional().playToServer(WrenchModePayload.TYPE, WrenchModePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> setWrenchMode(ctx.player(), payload.modeId())));
        event.registrar("1").optional().playToClient(EmpowererSoundPayload.TYPE, EmpowererSoundPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient())
                        com.aamoreadditions.client.sound.EmpowererSound.onPacket(payload.pos(), payload.on());
                }));
    }
}
