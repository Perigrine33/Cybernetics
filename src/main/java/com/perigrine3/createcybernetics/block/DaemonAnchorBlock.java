package com.perigrine3.createcybernetics.block;

import com.perigrine3.createcybernetics.block.entity.DaemonAnchorBlockEntity;
import com.perigrine3.createcybernetics.block.entity.ModBlockEntities;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonManager;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public class DaemonAnchorBlock extends Block implements EntityBlock {

    public DaemonAnchorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DaemonAnchorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.DAEMON_ANCHOR.get()) return null;
        return (world, pos, block, anchor) -> ((DaemonAnchorBlockEntity) anchor).serverTick();
    }

    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return isHoldingDataMiner(player) ? super.getDestroyProgress(state, player, level, pos) : 0.0F;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        return isHoldingDataMiner(player) && super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return entity instanceof Player player && isHoldingDataMiner(player);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this) && level instanceof ServerLevel server) {
            CyberspaceDungeonManager.anchorChanged(server, pos, 1);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!next.is(this) && level instanceof ServerLevel server) {
            CyberspaceDungeonManager.anchorChanged(server, pos, -1);
            if (server.dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) {
                CyberspaceDungeonSavedData.get(server.getServer()).bossChanged(pos, CyberspaceDungeonSavedData.BossEvent.ANCHOR_BROKEN);
            }
        }
    }

    private static boolean isHoldingDataMiner(Player player) {
        return player.getMainHandItem().is(ModItems.MATERIALIZED_DATA_MINER.get());
    }
}
