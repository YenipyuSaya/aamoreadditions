package com.aamoreadditions.phantomface;

import de.ellpeck.actuallyadditions.mod.blocks.IHudDisplay;
import de.ellpeck.actuallyadditions.mod.blocks.base.BlockContainerBase;
import de.ellpeck.actuallyadditions.mod.blocks.blockhuds.IBlockHud;
import de.ellpeck.actuallyadditions.mod.blocks.blockhuds.PhantomHud;
import de.ellpeck.actuallyadditions.mod.items.ActuallyItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Universal Phantomface block: AA phantom block stats and HUD, opens its toggle GUI on right-click. */
public class UniversalPhantomfaceBlock extends BlockContainerBase implements IHudDisplay {
    private static final IBlockHud HUD = new PhantomHud();

    public UniversalPhantomfaceBlock() {
        super(de.ellpeck.actuallyadditions.mod.blocks.ActuallyBlocks.defaultPickProps(4.5F, 10.0F));
    }

    @Override
    public IBlockHud getHud() {
        return HUD;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new UniversalPhantomfaceBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState blockState, BlockEntityType<T> entityType) {
        return level.isClientSide ? UniversalPhantomfaceBlockEntity::clientTick : UniversalPhantomfaceBlockEntity::serverTick;
    }

    @Override
    public boolean shouldDropInventory(Level world, BlockPos pos) {
        return false;
    }

    private static void openGui(Level world, BlockPos pos, Player player) {
        if (!world.isClientSide && world.getBlockEntity(pos) instanceof MenuProvider provider) {
            player.openMenu(provider, pos);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        openGui(world, pos, player);
        return InteractionResult.sidedSuccess(world.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level world, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        // The Phantom Connector binds through its own useOn; never open the GUI while it is held.
        if (stack.getItem() == ActuallyItems.PHANTOM_CONNECTOR.get()) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        openGui(world, pos, player);
        return ItemInteractionResult.sidedSuccess(world.isClientSide);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter world, BlockPos pos, Direction side) {
        return world.getBlockEntity(pos) instanceof UniversalPhantomfaceBlockEntity tile ? tile.weakSignal(side) : 0;
    }

    @Override
    public int getDirectSignal(BlockState state, BlockGetter world, BlockPos pos, Direction side) {
        return world.getBlockEntity(pos) instanceof UniversalPhantomfaceBlockEntity tile ? tile.strongSignal(side) : 0;
    }
}
