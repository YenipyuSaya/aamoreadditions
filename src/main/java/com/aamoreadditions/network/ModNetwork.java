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

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("4").playToClient(UpgradePolicyPayload.TYPE, UpgradePolicyPayload.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> com.aamoreadditions.upgrade.UpgradeStartup.remote(
                        new com.aamoreadditions.upgrade.UpgradeStartup.Snapshot(p.dependency(), p.slots()))));
        event.registrar("1").optional().playToServer(AlloyTransferPayload.TYPE, AlloyTransferPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> AlloyTransfer.apply(ctx.player(), payload.recipeId())));
        event.registrar("1").optional().playToServer(AlloyOutputChoicePayload.TYPE, AlloyOutputChoicePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> applyOutputChoice(ctx.player(), payload.tag(), payload.item())));
        event.registrar("1").optional().playToServer(FarmerModePayload.TYPE, FarmerModePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> toggleFarmerMode(ctx.player())));
        event.registrar("1").optional().playToServer(P2PTogglePayload.TYPE, P2PTogglePayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> toggleP2P(ctx.player(), payload.pos())));
        event.registrar("1").optional().playToServer(P2PSettingPayload.TYPE, P2PSettingPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> changeP2PSetting(ctx.player(), payload)));
        event.registrar("1").optional().playToServer(P2PTextPayload.TYPE, P2PTextPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> changeP2PText(ctx.player(), payload)));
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
