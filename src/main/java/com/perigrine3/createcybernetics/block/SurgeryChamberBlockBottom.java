package com.perigrine3.createcybernetics.block;

import com.mojang.serialization.MapCodec;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.surgery.SurgeryChamberSurgeryHandler;
import com.perigrine3.createcybernetics.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class SurgeryChamberBlockBottom extends SurgeryChamberBlock {
    public static final BooleanProperty OPENED = BooleanProperty.create("opened");
    public static final BooleanProperty SLAVE = BooleanProperty.create("slave");
    public static final BooleanProperty SURGERY_DONE = BooleanProperty.create("surgery_done");
    public static final MapCodec<SurgeryChamberBlockBottom> CODEC = simpleCodec(SurgeryChamberBlockBottom::new);

    private static final VoxelShape BACKWALL     = Block.box(14, 0, 0,  16, 16, 16);
    private static final VoxelShape WESTWALL     = Block.box(0,  0, 14, 16, 16, 16);
    private static final VoxelShape EASTWALL     = Block.box(0,  0, 0,  16, 16, 2);
    private static final VoxelShape BOTTOMWALL   = Block.box(0,  0, 0,  16, 2,  16);
    private static final VoxelShape DOOR_CLOSED  = Block.box(1,  2, 2,  2,  16, 14);

    private static final VoxelShape SHAPE_OPEN   = Shapes.or(BACKWALL, WESTWALL, EASTWALL, BOTTOMWALL);
    private static final VoxelShape SHAPE_CLOSED = Shapes.or(BACKWALL, WESTWALL, EASTWALL, BOTTOMWALL, DOOR_CLOSED);

    public SurgeryChamberBlockBottom(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(WATERLOGGED, false)
                .setValue(FACING, Direction.NORTH)
                .setValue(OPENED, false)
                .setValue(SLAVE, false)
                .setValue(SURGERY_DONE, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPENED, SLAVE, SURGERY_DONE, WATERLOGGED);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape baseShape = state.getValue(OPENED) ? SHAPE_OPEN : SHAPE_CLOSED;
        return rotateShapeFromNorth(state.getValue(FACING), baseShape);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape baseShape = state.getValue(OPENED) ? SHAPE_OPEN : SHAPE_CLOSED;
        VoxelShape normalCollision = rotateShapeFromNorth(state.getValue(FACING), baseShape);

        if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Player player) {
            PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);

            if (data.hasSpecificItem(ModItems.BASECYBERWARE_RIGHTARM.get(), CyberwareSlot.RARM) && data.hasSpecificItem(ModItems.BASECYBERWARE_LEFTARM.get(), CyberwareSlot.LARM) &&
                    data.hasSpecificItem(ModItems.BASECYBERWARE_RIGHTLEG.get(), CyberwareSlot.RLEG) && data.hasSpecificItem(ModItems.BASECYBERWARE_LEFTLEG.get(), CyberwareSlot.LLEG) &&
                    data.hasSpecificItem(ModItems.SKINUPGRADES_METALPLATING.get(), CyberwareSlot.SKIN) && data.hasSpecificItem(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE.get(), CyberwareSlot.MUSCLE) &&
                    data.hasSpecificItem(ModItems.HEARTUPGRADES_CYBERHEART.get(), CyberwareSlot.HEART) && data.hasSpecificItem(ModItems.BASECYBERWARE_LINEARFRAME.get(), CyberwareSlot.BONE) &&
                    data.hasSpecificItem(ModItems.BASECYBERWARE_CYBEREYES.get(), CyberwareSlot.EYES) && data.hasMultipleSpecificItem(ModItems.BONEUPGRADES_BONELACING.get(), CyberwareSlot.BONE, 3) &&
                    data.hasMultipleSpecificItem(ModItems.ARMUPGRADES_PNEUMATICWRIST.get(), 2, CyberwareSlot.RARM, CyberwareSlot.LARM) &&
                    data.hasMultipleSpecificItem(ModItems.LEGUPGRADES_ANKLEBRACERS.get(), 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG) &&
                    data.hasMultipleSpecificItem(ModItems.LEGUPGRADES_JUMPBOOST.get(), 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG) &&
                    data.hasSpecificItem(ModItems.ARMUPGRADES_ARMCANNON.get(), CyberwareSlot.RARM, CyberwareSlot.LARM) &&
                    data.hasSpecificItem(ModItems.EYEUPGRADES_TARGETING.get(), CyberwareSlot.EYES) &&
                    data.hasSpecificItem(ModItems.BRAINUPGRADES_MATRIX.get(), CyberwareSlot.BRAIN) &&
                    data.hasSpecificItem(ModItems.BONEUPGRADES_SANDEVISTAN.get(), CyberwareSlot.BONE)) {
                if (player.isCrouching()) {
                    return Shapes.empty();
                }
            }
        }

        return normalCollision;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos bottomPos = context.getClickedPos();
        BlockPos topPos = bottomPos.above();

        if (!level.getBlockState(topPos).canBeReplaced(context)) return null;
        Direction facing = context.getHorizontalDirection();
        BlockState bottomState = this.defaultBlockState()
                .setValue(WATERLOGGED, hasWater(level, bottomPos))
                .setValue(FACING, facing)
                .setValue(OPENED, false)
                .setValue(SLAVE, false)
                .setValue(SURGERY_DONE, false);

        BlockState topState = ModBlocks.SURGERY_CHAMBER_TOP.get()
                .defaultBlockState()
                .setValue(WATERLOGGED, hasWater(level, topPos))
                .setValue(FACING, facing)
                .setValue(SurgeryChamberBlockTop.OPENED, false)
                .setValue(SurgeryChamberBlockTop.SLAVE, true)
                .setValue(SurgeryChamberBlockTop.CONNECTED, false);

        var placer = context.getPlayer();
        var cc = (placer != null) ? CollisionContext.of(placer) : CollisionContext.empty();
        if (!level.isUnobstructed(bottomState, bottomPos, cc)) return null;
        if (!level.isUnobstructed(topState, topPos, cc)) return null;

        return bottomState;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) return;

        BlockPos topPos = pos.above();
        if (!level.getBlockState(topPos).canBeReplaced()) {
            level.destroyBlock(pos, false);
            return;
        }

        Direction facing = state.getValue(FACING);

        BlockState topState = ModBlocks.SURGERY_CHAMBER_TOP.get()
                .defaultBlockState()
                .setValue(WATERLOGGED, hasWater(level, topPos))
                .setValue(FACING, facing)
                .setValue(SurgeryChamberBlockTop.OPENED, state.getValue(OPENED))
                .setValue(SurgeryChamberBlockTop.SLAVE, true)
                .setValue(SurgeryChamberBlockTop.CONNECTED, false);

        level.setBlock(topPos, topState, 3);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.UP) {
            if (!neighborState.is(ModBlocks.SURGERY_CHAMBER_TOP.get())) {
                return state.getFluidState().createLegacyBlock();
            }
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (isWaterBucketInteraction(stack) || stack.is(ModBlocks.ROBOSURGEON.asItem())
                || (hand == InteractionHand.MAIN_HAND && stack.isEmpty()
                && (isWaterBucketInteraction(player.getOffhandItem())
                || player.getOffhandItem().is(ModBlocks.ROBOSURGEON.asItem())))) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        toggleChamber(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void toggleChamber(Level level, BlockPos bottomPos, Player player) {
        if (level.isClientSide) return;

        BlockState bottomState = level.getBlockState(bottomPos);
        if (!bottomState.is(ModBlocks.SURGERY_CHAMBER_BOTTOM.get())) return;

        BlockPos topPos = bottomPos.above();
        BlockState topState = level.getBlockState(topPos);
        if (!topState.is(ModBlocks.SURGERY_CHAMBER_TOP.get())) return;

        boolean opened = !bottomState.getValue(OPENED);

        if (opened && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            SurgeryChamberSurgeryHandler.cancelIfActive(serverLevel, bottomPos, true);
        }

        BlockState newBottomState = bottomState.setValue(OPENED, opened);
        if (opened) {
            newBottomState = newBottomState.setValue(SURGERY_DONE, false);
        }

        level.setBlock(bottomPos, newBottomState, 3);
        level.setBlock(topPos, topState.setValue(SurgeryChamberBlockTop.OPENED, opened), 3);

        level.playSound(null, bottomPos, opened ? net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN : net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 1.0F);

        if (!opened && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            SurgeryChamberSurgeryHandler.tryStartForClosedChamber(serverLevel, bottomPos);
        }
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        if (brokenByCreativePlayer(builder)) return List.of();
        if (state.getValue(SLAVE)) return List.of();
        return List.of(new ItemStack(ModBlocks.SURGERY_CHAMBER_BOTTOM.get()));
    }

    private static boolean brokenByCreativePlayer(LootParams.Builder builder) {
        Entity e = builder.getOptionalParameter(LootContextParams.THIS_ENTITY);
        return e instanceof Player p && p.getAbilities().instabuild;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide && level instanceof net.minecraft.server.level.ServerLevel sl) {
                SurgeryChamberSurgeryHandler.cancelIfActive(sl, pos, false);
            }

            BlockPos topPos = pos.above();
            BlockState topState = level.getBlockState(topPos);
            if (topState.is(ModBlocks.SURGERY_CHAMBER_TOP.get())) {
                level.destroyBlock(topPos, false);
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }

    private static VoxelShape rotateShapeFromNorth(Direction facing, VoxelShape shapeNorth) {
        return switch (facing) {
            case NORTH -> rotateYCounterClockwise(shapeNorth);
            case EAST  -> shapeNorth;
            case SOUTH -> rotateYClockwise(shapeNorth);
            case WEST  -> rotateYClockwise(rotateYClockwise(shapeNorth));
            default    -> shapeNorth;
        };
    }

    private static VoxelShape rotateYClockwise(VoxelShape shape) {
        final VoxelShape[] out = new VoxelShape[]{Shapes.empty()};
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> out[0] = Shapes.or(out[0], Shapes.box(
                1.0D - maxZ, minY, minX,
                1.0D - minZ, maxY, maxX
        )));
        return out[0];
    }

    private static VoxelShape rotateYCounterClockwise(VoxelShape shape) {
        final VoxelShape[] out = new VoxelShape[]{Shapes.empty()};
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> out[0] = Shapes.or(out[0], Shapes.box(
                minZ, minY, 1.0D - maxX,
                maxZ, maxY, 1.0D - minX
        )));
        return out[0];
    }
}
