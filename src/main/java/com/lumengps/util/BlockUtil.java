package com.lumengps.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Collision, support and hazard checks for a standing player. */
public final class BlockUtil {

    private BlockUtil() {}

    public static boolean isWalkable(BlockGetter world, BlockPos pos) {
        return isWalkable(world, pos, false, false);
    }

    public static boolean isWalkable(BlockGetter world, BlockPos pos, boolean allowWater, boolean allowLava) {
        if (world.isOutsideBuildHeight(pos) || world.isOutsideBuildHeight(pos.above())) return false;
        BlockState feet = world.getBlockState(pos);
        if (!isSafe(feet, allowWater, allowLava)) return false;
        VoxelShape shape = feet.getCollisionShape(world, pos);
        boolean partial = !shape.isEmpty() && shape.max(Direction.Axis.Y) < 1.0;
        if (!partial && !isPassable(feet, world, pos)) return false;
        if (!isClear(world, pos.above(), allowWater, allowLava)) return false;

        // A player standing on a bottom slab needs additional headroom.
        if (partial) {
            return shape.max(Direction.Axis.Y) <= 0.2 || isClear(world, pos.above(2), allowWater, allowLava);
        }
        if (isClimbable(world, pos)) return true;
        BlockPos below = pos.below();
        BlockState floor = world.getBlockState(below);
        if (!isSafe(floor, allowWater, allowLava)) return false;
        return !floor.getFluidState().isEmpty() || hasSolidFloor(world, below);
    }

    private static boolean isSafe(BlockState state, boolean allowWater, boolean allowLava) {
        if (state.is(BlockTags.FIRE) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.WITHER_ROSE) || CampfireBlock.isLitCampfire(state)) return false;
        FluidState fluid = state.getFluidState();
        return fluid.isEmpty() || (allowWater && fluid.is(Fluids.WATER)) || (allowLava && fluid.is(Fluids.LAVA));
    }

    public static boolean isBuildSupport(BlockGetter world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return !state.isAir() && !world.isOutsideBuildHeight(pos)
                && state.isCollisionShapeFullBlock(world, pos) && isSafe(state, false, false);
    }

    public static boolean isClear(BlockGetter world, BlockPos pos, boolean allowWater, boolean allowLava) {
        if (world.isOutsideBuildHeight(pos)) return false;
        BlockState state = world.getBlockState(pos);
        return isSafe(state, allowWater, allowLava) && isPassable(state, world, pos);
    }

    private static boolean isPassable(BlockState state, BlockGetter world, BlockPos pos) {
        return state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.CLIMBABLE) || state.getCollisionShape(world, pos).isEmpty();
    }

    public static boolean isPassable(BlockGetter world, BlockPos pos) {
        return isPassable(world.getBlockState(pos), world, pos);
    }

    public static boolean isSolid(BlockGetter world, BlockPos pos) {
        return !world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
    }

    public static boolean isFlyable(BlockGetter world, BlockPos pos) {
        return isPassable(world, pos) && isPassable(world, pos.above());
    }

    public static boolean isWater(BlockGetter world, BlockPos pos) {
        return world.getFluidState(pos).is(Fluids.WATER);
    }

    public static boolean hasSolidFloor(BlockGetter world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.is(BlockTags.DOORS) || state.is(BlockTags.CLIMBABLE)) return false;
        VoxelShape shape = state.getCollisionShape(world, pos);
        // Partial blocks are handled at feet level. Fences and walls extend above the block.
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) == 1.0;
    }

    /** Height of the supporting surface inside the feet block, e.g. a bottom slab. */
    public static double surfaceOffset(BlockGetter world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (isPassable(state, world, pos)) return 0;
        VoxelShape shape = state.getCollisionShape(world, pos);
        return shape.max(Direction.Axis.Y) < 1.0 ? shape.max(Direction.Axis.Y) : 0;
    }

    public static boolean canOccupy(BlockGetter world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return isPassable(state, world, pos) || state.getCollisionShape(world, pos).max(Direction.Axis.Y) < 1.0;
    }

    public static boolean isClimbable(BlockGetter world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.is(BlockTags.CLIMBABLE) || !state.getFluidState().isEmpty();
    }
}

