package com.aamoreadditions.item;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.aamoreadditions.structure.CasingCrossEvents;
import com.aamoreadditions.upgrade.UpgradeRules;
import com.aamoreadditions.upgrade.UpgradeSlots;
import com.aamoreadditions.upgrade.WrenchPlanner;
import de.ellpeck.actuallyadditions.api.ActuallyAdditionsAPI;
import de.ellpeck.actuallyadditions.api.laser.IConnectionPair;
import de.ellpeck.actuallyadditions.api.laser.Network;
import de.ellpeck.actuallyadditions.mod.components.ActuallyComponents;
import de.ellpeck.actuallyadditions.mod.items.ItemPhantomConnector;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = AAMoreAdditions.MODID)
public final class UpgradeWrenchItem extends Item {
    public UpgradeWrenchItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null || WrenchMode.of(stack) != WrenchMode.RELAY) return InteractionResult.PASS;
        return useRelay(context.getLevel(), context.getClickedPos(), player, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(WrenchModeText.line(stack));
        WrenchRecord record = stack.get(WrenchRecord.TYPE.get());
        if (record != null) {
            tooltip.add(Component.translatable("tooltip.aamoreadditions.upgrade_wrench.recorded"));
            for (ItemStack upgrade : record.slots()) {
                tooltip.add(upgrade.isEmpty()
                        ? Component.translatable("tooltip.aamoreadditions.upgrade_wrench.empty")
                        : upgrade.getItem().getName(upgrade));
            }
        }
        if (WrenchMode.of(stack) == WrenchMode.RELAY) {
            BlockPos coords = ItemPhantomConnector.getStoredPosition(stack);
            if (coords != null) {
                tooltip.add(Component.translatable("tooltip.actuallyadditions.boundTo.desc").append(":"));
                tooltip.add(Component.literal("X: " + coords.getX()));
                tooltip.add(Component.literal("Y: " + coords.getY()));
                tooltip.add(Component.literal("Z: " + coords.getZ()));
                tooltip.add(Component.translatable("tooltip.actuallyadditions.clearStorage.desc").withStyle(ChatFormatting.ITALIC));
            }
        }
    }

    /** Cycle mode on the server (main-hand wrench only). Clears relay staging data. */
    public static WrenchMode cycle(ItemStack stack, int direction) {
        WrenchMode next = direction < 0 ? WrenchMode.of(stack).next() : WrenchMode.of(stack).previous();
        WrenchMode.set(stack, next);
        clearRelayStaging(stack);
        return next;
    }

    public static void clearRelayStaging(ItemStack stack) {
        ItemPhantomConnector.clearStorage(stack, ActuallyComponents.POSITION.get(), ActuallyComponents.LEVEL.get());
        stack.remove(WrenchComponents.RELAY_P2P.get());
    }

    /**
     * Improved Relay Connector: AA Laser Wrench connection logic, plus copy of the starting
     * item-relay P2P on/off onto the destination after a real new connection (not a disconnect).
     */
    private static InteractionResult useRelay(Level world, BlockPos pos, Player player, ItemStack stack) {
        BlockEntity tile = world.getBlockEntity(pos);
        if (!(tile instanceof TileEntityLaserRelay relay)) return InteractionResult.FAIL;
        if (!world.isClientSide) {
            if (ItemPhantomConnector.getStoredPosition(stack) == null) {
                ItemPhantomConnector.storeConnection(stack, pos.getX(), pos.getY(), pos.getZ(), world);
                stack.remove(WrenchComponents.RELAY_P2P.get());
                if (relay instanceof TileEntityLaserRelayItem itemRelay) {
                    stack.set(WrenchComponents.RELAY_P2P.get(), ItemRelayP2P.isEnabled(itemRelay));
                }
                player.displayClientMessage(Component.translatable("tooltip.actuallyadditions.laser.stored.desc"), true);
            } else {
                BlockPos savedPos = ItemPhantomConnector.getStoredPosition(stack);
                if (savedPos != null) {
                    BlockEntity savedTile = world.getBlockEntity(savedPos);
                    if (savedTile instanceof TileEntityLaserRelay savedRelay) {
                        int distanceSq = (int) savedPos.distSqr(pos);
                        int lowestRange = Math.min(relay.getMaxRange(), savedRelay.getMaxRange());
                        int range = lowestRange * lowestRange;
                        boolean sameWorld = ItemPhantomConnector.getStoredWorld(stack) == world.dimension();
                        boolean sameType = savedRelay.type == relay.type;
                        boolean inRange = distanceSq <= range;
                        if (sameWorld && sameType && inRange) {
                            boolean wereConnected = alreadyConnected(world, savedPos, pos);
                            // Cap check for the failure message; the authoritative cap/distance check and
                            // order recording are done on the relay handler for every tool.
                            if (!wereConnected
                                    && !com.aamoreadditions.laser.LaserConnections.inSameNetwork(world, savedPos, pos)
                                    && !com.aamoreadditions.laser.LaserConnections.canConnect(world, savedPos, pos, player)) {
                                clearRelayStaging(stack);
                                return InteractionResult.SUCCESS;
                            }
                            boolean ok = ActuallyAdditionsAPI.connectionHandler.addConnection(
                                    savedPos, pos, relay.type, world, false, true);
                            if (ok) {
                                Boolean sourceP2P = stack.get(WrenchComponents.RELAY_P2P.get());
                                clearRelayStaging(stack);
                                savedRelay.sendUpdate();
                                relay.sendUpdate();
                                // Only after a real new connection — not when the wrench disconnected an existing pair.
                                if (!wereConnected && sourceP2P != null
                                        && relay instanceof TileEntityLaserRelayItem destItem
                                        && savedRelay instanceof TileEntityLaserRelayItem) {
                                    applyRelayP2P(destItem, sourceP2P);
                                }
                                player.displayClientMessage(Component.translatable("tooltip.actuallyadditions.laser.connected.desc"), true);
                                return InteractionResult.SUCCESS;
                            }
                        }
                        player.displayClientMessage(Component.translatable("tooltip.actuallyadditions.laser.cantConnect.desc"), false);
                        clearRelayStaging(stack);
                    }
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    private static boolean alreadyConnected(Level world, BlockPos a, BlockPos b) {
        Network network = ActuallyAdditionsAPI.connectionHandler.getNetworkFor(a, world);
        if (network == null) return false;
        for (IConnectionPair pair : network.connections) {
            if (pair.contains(a) && pair.contains(b)) return true;
        }
        return false;
    }

    private static void applyRelayP2P(TileEntityLaserRelayItem dest, boolean enabled) {
        if (ItemRelayP2P.isEnabled(dest) == enabled) return;
        ItemRelayP2P.of(dest).aamoreadditions$setP2P(enabled);
        ItemRelayP2P.notifyInterfaces(dest);
        dest.setChanged();
        com.aamoreadditions.p2p.ItemRelayP2PTransfer.invalidate();
        dest.sendUpdate();
    }

    /**
     * Settings / Upgrades / Dismantle. Main hand only. Relay mode is handled in {@link #useOn}.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof UpgradeWrenchItem) || player.isSpectator() || !player.mayBuild()) return;
        WrenchMode mode = WrenchMode.of(held);
        if (mode == WrenchMode.RELAY) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        boolean sneaking = player.isSecondaryUseActive();

        if (mode == WrenchMode.DISMANTLE) {
            if (!sneaking) return; // non-sneak: no new action; normal block interaction
            if (!isAaOrAama(level.getBlockState(pos))) return;
            if (!level.isClientSide) dismantle(level, pos, player, held);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            return;
        }

        if (mode == WrenchMode.SETTINGS) {
            if (!sneaking && !held.has(WrenchComponents.SETTINGS.get())) return;
            if (level.isClientSide) {
                BlockEntity be = level.getBlockEntity(pos);
                if (be == null && !CasingCrossEvents.clientLooksActive(level, pos)) return;
            } else if (!WrenchSettings.isCasingCross(level, pos)) {
                // 充能台 still cannot copy settings; refuse silently with no prompt.
                BlockEntity be = level.getBlockEntity(pos);
                if (be == null) return;
                if (sneaking) {
                    WrenchSettingsRecord captured = WrenchSettings.capture(be, level.registryAccess());
                    if (captured == null) {
                        player.displayClientMessage(Component.translatable("message.aamoreadditions.upgrade_wrench.settings.unsupported").withStyle(ChatFormatting.RED), true);
                    } else {
                        held.set(WrenchComponents.SETTINGS.get(), captured);
                        player.displayClientMessage(Component.translatable("message.aamoreadditions.upgrade_wrench.settings.recorded"), true);
                    }
                } else {
                    WrenchSettingsRecord recorded = held.get(WrenchComponents.SETTINGS.get());
                    if (recorded == null) return;
                    if (!WrenchSettings.blockId(level.getBlockState(pos)).equals(recorded.blockId())) {
                        player.displayClientMessage(Component.translatable("message.aamoreadditions.upgrade_wrench.settings.wrong_block").withStyle(ChatFormatting.RED), true);
                    } else if (WrenchSettings.apply(be, recorded, level.registryAccess())) {
                        player.displayClientMessage(Component.translatable("message.aamoreadditions.upgrade_wrench.settings.applied"), true);
                    }
                }
                player.getInventory().setChanged();
                player.containerMenu.broadcastChanges();
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            return;
        }

        // UPGRADES mode — existing record/install behaviour, unchanged.
        boolean recording = sneaking;
        if (!recording && !held.has(WrenchRecord.TYPE.get())) return;
        if (level.isClientSide) {
            var be = level.getBlockEntity(pos);
            if ((be == null || !UpgradeSlots.supports(be)) && !CasingCrossEvents.clientLooksActive(level, pos)) return;
        } else {
            UpgradeSlots.Handler handler = UpgradeSlots.target(level, pos);
            if (handler == null) return;
            if ((recording && !handler.legal()) || (!recording && !UpgradeRules.validContents(held.get(WrenchRecord.TYPE.get()).slots()))) {
                player.displayClientMessage(Component.translatable("message.aamoreadditions.upgrades.wrong_logic").withStyle(ChatFormatting.RED), true);
            } else if (recording) {
                held.set(WrenchRecord.TYPE.get(), WrenchRecord.capture(handler.contents()));
                player.displayClientMessage(Component.translatable("message.aamoreadditions.upgrade_wrench.recorded"), true);
            } else if (applyUpgrades(player, handler, held.get(WrenchRecord.TYPE.get()))) {
                player.displayClientMessage(Component.translatable("message.aamoreadditions.upgrade_wrench.installed"), true);
            }
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    private static boolean isAaOrAama(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String ns = id.getNamespace();
        return "actuallyadditions".equals(ns) || "aamoreadditions".equals(ns);
    }

    private static void dismantle(Level level, BlockPos pos, Player player, ItemStack tool) {
        if (!(level instanceof ServerLevel server)) return;
        BlockState state = level.getBlockState(pos);
        BlockEntity be = level.getBlockEntity(pos);
        List<ItemStack> drops = Block.getDrops(state, server, pos, be, player, tool);
        if (!level.destroyBlock(pos, false, player)) return;
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            ItemStack remaining = drop.copy();
            player.getInventory().add(remaining);
            if (!remaining.isEmpty()) Block.popResource(level, pos, remaining);
        }
    }

    private static Item item(ItemStack stack) { return stack.isEmpty() ? null : stack.getItem(); }

    private static boolean applyUpgrades(Player player, UpgradeSlots.Handler handler, WrenchRecord record) {
        List<Item> current = handler.contents().stream().map(UpgradeWrenchItem::item).toList();
        List<Item> recorded = record.slots().stream().map(UpgradeWrenchItem::item).toList();
        Map<Item, Integer> inventory = new HashMap<>();
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty()) inventory.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        List<Item> result = WrenchPlanner.plan(recorded, current,
                i -> handler.isItemValid(0, new ItemStack(i)), inventory, player.getAbilities().instabuild,
                items -> valid(handler, items));
        if (!WrenchPlanner.changed(current, result)) return false;

        List<ItemStack> displaced = new ArrayList<>();
        List<ItemStack> replacement = new ArrayList<>();
        for (int i = 0; i < current.size(); i++) {
            ItemStack existing = handler.getStackInSlot(i);
            boolean keep = current.get(i) == result.get(i);
            replacement.add(keep ? existing.copy() : ItemStack.EMPTY);
            if (!keep && !existing.isEmpty()) displaced.add(existing.copy());
        }
        List<ItemStack> backpack = player.getInventory().items.stream().map(ItemStack::copy).toList();
        for (int i = 0; i < result.size(); i++) {
            Item wanted = result.get(i);
            if (wanted == null || !replacement.get(i).isEmpty()) continue;
            ItemStack supplied = take(displaced, wanted);
            if (supplied.isEmpty()) {
                supplied = player.getAbilities().instabuild ? new ItemStack(wanted) : take(backpack, wanted);
            }
            if (supplied.isEmpty()) return false;
            replacement.set(i, supplied);
        }
        for (int i = 0; i < backpack.size(); i++) player.getInventory().items.set(i, backpack.get(i));
        handler.replaceContents(replacement);
        for (ItemStack remainder : displaced) {
            ItemStack overflow = insert(player.getInventory().items, remainder);
            if (!overflow.isEmpty()) player.drop(overflow, false);
        }
        return true;
    }

    private static boolean valid(UpgradeSlots.Handler handler, List<Item> items) {
        List<ItemStack> stacks = items.stream().map(i -> i == null ? ItemStack.EMPTY : new ItemStack(i)).toList();
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            if (!stack.isEmpty() && (!handler.isItemValid(i, stack)
                    || UpgradeRules.canInstall(stacks, stack, i) != UpgradeRules.Check.OK)) return false;
        }
        return true;
    }

    private static ItemStack take(List<ItemStack> stacks, Item wanted) {
        for (ItemStack stack : stacks) {
            if (stack.is(wanted)) {
                ItemStack one = stack.copyWithCount(1);
                stack.shrink(1);
                return one;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack insert(List<ItemStack> inventory, ItemStack offered) {
        ItemStack stack = offered.copy();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        for (ItemStack existing : inventory) {
            if (ItemStack.isSameItemSameComponents(existing, stack) && !existing.isEmpty()) {
                int count = Math.min(stack.getCount(), Math.max(0, existing.getMaxStackSize() - existing.getCount()));
                existing.grow(count);
                stack.shrink(count);
                if (stack.isEmpty()) return ItemStack.EMPTY;
            }
        }
        for (int i = 0; i < inventory.size(); i++) {
            if (inventory.get(i).isEmpty()) {
                inventory.set(i, stack.copy());
                return ItemStack.EMPTY;
            }
        }
        return stack;
    }
}
