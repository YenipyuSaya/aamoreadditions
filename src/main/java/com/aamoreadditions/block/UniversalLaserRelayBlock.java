package com.aamoreadditions.block;

import de.ellpeck.actuallyadditions.mod.blocks.BlockLaserRelay;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Universal Laser Relay block. Inherits AA's laser relay behaviour: six-way facing from the clicked face,
 * facing-dependent shape, laser relay upgrades (range / invisibility) insertion and sneak removal,
 * laser wrench pass-through, network removal and client sync when broken, and upgrade drops.
 * The GUI is added in stage 2.
 */
public class UniversalLaserRelayBlock extends BlockLaserRelay {
    public UniversalLaserRelayBlock() {
        // The AA type only selects AA's default block entity / ticker, both overridden below.
        super(Type.ENERGY_EXTREME);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new UniversalLaserRelayBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState blockState, BlockEntityType<T> entityType) {
        return level.isClientSide ? UniversalLaserRelayBlockEntity::clientTick : UniversalLaserRelayBlockEntity::serverTick;
    }
}
