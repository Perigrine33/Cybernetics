package com.perigrine3.createcybernetics.expansion.clone;

import com.mojang.serialization.MapCodec;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Double-high Cloning Capsule block storing a backup clone body in its {@code LOWER} half
 * and a transparent dome in its {@code UPPER} half.
 */
public class CloningCapsuleBlock extends BaseEntityBlock {

    public static final MapCodec<CloningCapsuleBlock> CODEC = simpleCodec(CloningCapsuleBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public CloningCapsuleBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        Level level = ctx.getLevel();
        if (pos.getY() < level.getMaxBuildHeight() - 1
                && level.getBlockState(pos.above()).canBeReplaced(ctx)) {
            return this.defaultBlockState()
                    .setValue(FACING, ctx.getHorizontalDirection().getOpposite())
                    .setValue(HALF, DoubleBlockHalf.LOWER);
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            if (placer != null && level.getBlockEntity(pos) instanceof CloningCapsuleBlockEntity be) {
                String placerName = (placer instanceof ServerPlayer sp)
                        ? sp.getGameProfile().getName()
                        : placer.getName().getString();
                be.setOwner(placer.getUUID(), placerName);
            }
        }
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            Direction direction,
            BlockState neighborState,
            LevelAccessor level,
            BlockPos pos,
            BlockPos neighborPos
    ) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (half == DoubleBlockHalf.LOWER && direction == Direction.UP) {
            if (!neighborState.is(this) || neighborState.getValue(HALF) != DoubleBlockHalf.UPPER) {
                return Blocks.AIR.defaultBlockState();
            }
        } else if (half == DoubleBlockHalf.UPPER && direction == Direction.DOWN) {
            if (!neighborState.is(this) || neighborState.getValue(HALF) != DoubleBlockHalf.LOWER) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (belowState.is(this) && belowState.getValue(HALF) == DoubleBlockHalf.LOWER) {
                if (!player.isCreative() && player.hasCorrectToolForDrops(belowState)) {
                    Block.dropResources(
                            belowState,
                            level,
                            below,
                            level.getBlockEntity(below),
                            player,
                            player.getMainHandItem()
                    );
                }
                level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, below, Block.getId(belowState));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())
                && state.getValue(HALF) == DoubleBlockHalf.LOWER
                && level instanceof ServerLevel sl
                && level.getBlockEntity(pos) instanceof CloningCapsuleBlockEntity be) {
            be.onCapsuleDestroyed(sl);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER
                ? new CloningCapsuleBlockEntity(pos, state)
                : null;
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level,
            BlockState state,
            BlockEntityType<T> blockEntityType
    ) {
        if (!level.isClientSide && state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            return createTickerHelper(
                    blockEntityType,
                    CloneBlocks.CLONING_CAPSULE_BE.get(),
                    CloningCapsuleBlockEntity::serverTick
            );
        }
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (belowState.is(this) && belowState.getValue(HALF) == DoubleBlockHalf.LOWER) {
                return useWithoutItem(belowState, level, below, player, hitResult);
            }
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (level instanceof ServerLevel sl
                && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof CloningCapsuleBlockEntity be) {
            UUID ownerUuid = be.getOwnerUuid();
            if (ownerUuid == null) {
                be.setOwner(sp.getUUID(), sp.getGameProfile().getName());
            } else if (!ownerUuid.equals(sp.getUUID())) {
                String displayOwner = (be.getOwnerName() != null && !be.getOwnerName().isBlank())
                        ? be.getOwnerName()
                        : "another player";
                sp.displayClientMessage(
                        Component.translatable("message.createcybernetics.clone_capsule.not_owner", displayOwner),
                        true
                );
                return InteractionResult.CONSUME;
            } else if (be.getOwnerName() == null || !be.getOwnerName().equals(sp.getGameProfile().getName())) {
                be.setOwner(sp.getUUID(), sp.getGameProfile().getName());
            }
            be.syncWithRegistry(sl);
            ExpansionPayloads.sendCloneList(sp);
            sp.openMenu(
                    new SimpleMenuProvider(
                            (containerId, inv, p) -> new CloningCapsuleMenu(containerId, inv, pos),
                            Component.translatable("block.createcybernetics.clone_capsule")
                    ),
                    pos
            );
            sp.displayClientMessage(buildStatusMessage(sl, be), true);
        }

        return InteractionResult.CONSUME;
    }

    private static Component buildStatusMessage(ServerLevel level, CloningCapsuleBlockEntity be) {
        int fe = be.getEnergyStored();
        int maxFe = be.getEnergyCapacity();
        float rpm = be.getLastKineticRpm();
        String powerSuffix = String.format(Locale.ROOT, " | %d/%d FE | %.0f RPM", fe, maxFe, rpm);

        UUID ownerId = be.getOwnerUuid();
        UUID bodyId = be.getStoredBodyId();
        if (ownerId == null || bodyId == null) {
            return Component.literal("Capsule: Empty" + powerSuffix);
        }

        Optional<CloneBodyRecord> recordOpt = CloneRegistrySavedData.get(level).getBody(ownerId, bodyId);
        if (recordOpt.isEmpty() || recordOpt.get().status() == CloneBodyStatus.DESTROYED) {
            return Component.literal("Capsule: Empty" + powerSuffix);
        }

        CloneBodyRecord record = recordOpt.get();
        return switch (record.status()) {
            case GROWING -> Component.literal("Capsule: Growing (" + be.getGrowthProgress() + "%)" + powerSuffix);
            case READY -> Component.literal("Capsule: Ready [" + record.customName() + "]" + powerSuffix);
            case ACTIVE -> Component.literal("Capsule: Active [" + record.customName() + "]" + powerSuffix);
            case DESTROYED -> Component.literal("Capsule: Empty" + powerSuffix);
        };
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            return Shapes.empty();
        }
        return super.getVisualShape(state, level, pos, context);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            return true;
        }
        return super.propagatesSkylightDown(state, level, pos);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /**
     * Validates that {@code pos} contains the intact {@code LOWER} half of a Cloning Capsule
     * with a matching {@code UPPER} half directly above and a {@link CloningCapsuleBlockEntity}.
     */
    public static boolean isValidCapsule(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) {
            return false;
        }
        BlockPos above = pos.above();
        if (!level.isInWorldBounds(pos) || !level.isInWorldBounds(above)) {
            return false;
        }
        if (!level.isLoaded(pos) || !level.isLoaded(above)) {
            return false;
        }

        BlockState lowerState = level.getBlockState(pos);
        boolean lowerMatches = lowerState.is(CloneTransferService.CLONE_CAPSULES_TAG)
                || lowerState.is(CloneBlocks.CLONE_CAPSULE.get());
        if (!lowerMatches || !lowerState.hasProperty(HALF) || lowerState.getValue(HALF) != DoubleBlockHalf.LOWER) {
            return false;
        }

        BlockState upperState = level.getBlockState(above);
        boolean upperMatches = upperState.is(CloneTransferService.CLONE_CAPSULES_TAG)
                || upperState.is(CloneBlocks.CLONE_CAPSULE.get());
        if (!upperMatches || !upperState.hasProperty(HALF) || upperState.getValue(HALF) != DoubleBlockHalf.UPPER) {
            return false;
        }

        return level.getBlockEntity(pos) instanceof CloningCapsuleBlockEntity;
    }
}
