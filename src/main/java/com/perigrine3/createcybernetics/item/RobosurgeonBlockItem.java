package com.perigrine3.createcybernetics.item;

import com.perigrine3.createcybernetics.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class RobosurgeonBlockItem extends BlockItem {
    public RobosurgeonBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        BlockPos topPos;
        if (clickedState.is(ModBlocks.SURGERY_CHAMBER_BOTTOM.get())) {
            topPos = clickedPos.above();
        } else if (clickedState.is(ModBlocks.SURGERY_CHAMBER_TOP.get())) {
            topPos = clickedPos;
        } else {
            return super.useOn(context);
        }

        BlockPos placementPos = topPos.above();
        if (!level.getBlockState(topPos).is(ModBlocks.SURGERY_CHAMBER_TOP.get())
                || !level.getBlockState(placementPos).isAir()) {
            return InteractionResult.FAIL;
        }

        Player player = context.getPlayer();
        if (player != null && (!level.mayInteract(player, placementPos)
                || !player.mayUseItemAt(placementPos, Direction.UP, context.getItemInHand()))) {
            return InteractionResult.FAIL;
        }

        BlockHitResult topHit = new BlockHitResult(Vec3.atBottomCenterOf(placementPos), Direction.UP, topPos, false);
        return super.useOn(new UseOnContext(level, player, context.getHand(), context.getItemInHand(), topHit));
    }
}
