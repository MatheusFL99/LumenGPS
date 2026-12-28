package com.lumengps.pathfinding;

import com.lumengps.util.BlockUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;

import java.util.ArrayList;
import java.util.List;

/** A complete construction edge between real supports. Only the landing is a search node. */
public record BuildPlan(Kind kind, BlockPos bank, Direction direction, List<BlockPos> placements, BlockPos landing) {
    public enum Kind { BRIDGE, STAIRS, PILLAR }
    public static final int MAX_BLOCKS = 4;

    public BuildPlan {
        placements = List.copyOf(placements);
    }

    public int length() {
        return placements.size();
    }

    /** A bridge extends sideways. Every vertical placement stacks on a solid base. */
    BlockPos anchor(BlockPos pos) {
        return kind == Kind.BRIDGE ? pos.relative(direction.getOpposite()) : pos.below();
    }

    /** A player can jump past the landing between two particle updates. */
    boolean passed(BlockPos feet) {
        int dx = feet.getX() - landing.getX();
        int dz = feet.getZ() - landing.getZ();
        int forward = dx * direction.getStepX() + dz * direction.getStepZ();
        int sideways = dx * direction.getStepZ() - dz * direction.getStepX();
        int dy = feet.getY() - landing.getY();
        return forward >= 0 && forward <= 4 && Math.abs(sideways) <= 2
                && dy >= (kind == Kind.BRIDGE ? -1 : 0) && dy <= 1;
    }

    private static boolean clear(BlockGetter world, BlockPos floor, int height) {
        if (world.isOutsideBuildHeight(floor) || world.isOutsideBuildHeight(floor.above(height))) return false;
        for (int y = 1; y <= height; y++) {
            if (!world.getBlockState(floor.above(y)).isAir()) return false;
        }
        return true;
    }

    /** Recheck the same jump volumes during planning and while the player builds. */
    boolean valid(BlockGetter world) {
        if (!BlockUtil.isBuildSupport(world, bank) || !BlockUtil.isBuildSupport(world, landing.below())
                || !clear(world, landing.below(), 2)) return false;
        if (kind != Kind.PILLAR && !clear(world, bank, kind == Kind.BRIDGE ? 2 : 3)) return false;
        for (BlockPos pos : placements) {
            if (!world.getBlockState(pos).isAir() && !BlockUtil.isBuildSupport(world, pos)) return false;
            if (kind != Kind.BRIDGE && !placements.contains(pos.below())
                    && !BlockUtil.isBuildSupport(world, pos.below())) return false;
            // The top of each column needs clearance for the jump onto the next step.
            if (!placements.contains(pos.above()) && !clear(world, pos, kind == Kind.BRIDGE ? 2 : 3)) return false;
        }
        return true;
    }

    static BuildPlan find(BlockGetter world, BlockPos bank, Direction direction, int budget) {
        BlockPos adjacent = bank.relative(direction);
        if (world.getBlockState(adjacent).isAir()) {
            BlockPos end = adjacent;
            int gap = 0;
            while (gap < budget && world.getBlockState(end).isAir()) {
                gap++;
                end = end.relative(direction);
            }
            if (BlockUtil.isBuildSupport(world, end)) {
                List<BlockPos> span = new ArrayList<>(gap);
                for (int i = 1; i <= gap; i++) span.add(bank.relative(direction, i));
                var bridge = new BuildPlan(Kind.BRIDGE, bank, direction, span, end.above());
                if (bridge.valid(world)) return bridge;
            }
        }

        // Look for a one- or two-step staircase. A second step uses two stacked blocks.
        if (world.getBlockState(adjacent.above()).isAir()) {
            BlockPos first = adjacent.above();
            BlockPos second = first.relative(direction);
            for (int steps = 1; steps <= (budget >= 3 ? 2 : 1); steps++) {
                BlockPos top = bank.relative(direction, steps + 1).above(steps + 1);
                if (!BlockUtil.isBuildSupport(world, top)) continue;
                List<BlockPos> stairs = steps == 1 ? List.of(first) : List.of(first, second, second.above());
                var plan = new BuildPlan(Kind.STAIRS, bank, direction, stairs, top.above());
                if (plan.valid(world) && plan.empty(world)) return plan;
            }
        }

        // Stack beneath the player, then jump sideways onto an existing ledge.
        for (int height = 1; height <= budget; height++) {
            BlockPos top = adjacent.above(height + 1);
            if (!BlockUtil.isBuildSupport(world, top) || !clear(world, top, 2)) continue;
            List<BlockPos> pillar = new ArrayList<>(height);
            for (int i = 1; i <= height; i++) pillar.add(bank.above(i));
            var plan = new BuildPlan(Kind.PILLAR, bank, direction, pillar, top.above());
            if (plan.valid(world) && plan.empty(world)) return plan;
        }
        return null;
    }

    private boolean empty(BlockGetter world) {
        for (BlockPos pos : placements) if (!world.getBlockState(pos).isAir()) return false;
        return true;
    }
}
