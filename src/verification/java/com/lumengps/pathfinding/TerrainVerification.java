package com.lumengps.pathfinding;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.HashMap;
import java.util.Map;

/** Finite synthetic courses using the running server's block states and collision shapes. */
public final class TerrainVerification implements BlockGetter {
    private final Map<BlockPos, BlockState> blocks = new HashMap<>();

    private TerrainVerification() {}

    public static void verify() {
        checkCourse(Blocks.STONE, 0, false, false, true);
        checkCourse(Blocks.STONE, 1, false, false, true);
        checkCourse(Blocks.STONE, 2, false, false, false);
        checkCourse(Blocks.STONE, -3, false, false, true);
        checkCourse(Blocks.STONE, -4, false, false, false);
        checkCourse(Blocks.AIR, 0, false, false, false);
        checkCourse(Blocks.WATER, 0, false, true, false);
        checkCourse(Blocks.WATER, 0, true, false, true);
        checkCourse(Blocks.LAVA, 0, true, false, false);
        checkCourse(Blocks.LAVA, 0, false, true, true);
        checkCourse(Blocks.MAGMA_BLOCK, 0, false, false, false);
        checkCourse(Blocks.OAK_SLAB, 0, false, false, true);
        checkCourse(Blocks.OAK_FENCE, 0, false, false, false);
        verifyForest();
        verifyCave();
        verifyMountain();
        verifyLedge();

        var step = course(Blocks.STONE, 1);
        step.put(3, 2, 0, Blocks.STONE);
        check(step.route(new BlockPos(15, 1, 0)).isFallback(), "headroom required over takeoff");

        // The only link between the two platforms is a diagonal squeezed between walls.
        var corner = new TerrainVerification();
        corner.put(0, -1, 0, Blocks.STONE);
        for (int x = 1; x <= 8; x++) corner.put(x, -1, 1, Blocks.STONE);
        for (int y = 0; y <= 1; y++) {
            corner.put(1, y, 0, Blocks.STONE);
            corner.put(0, y, 1, Blocks.STONE);
        }
        check(corner.route(new BlockPos(8, 0, 1)).isFallback(), "blocked diagonal");

        var wall = course(Blocks.STONE, 0);
        for (int x = 3; x <= 8; x++) wall.put(x, -1, 1, Blocks.STONE);
        wall.put(5, 0, 0, Blocks.STONE);
        wall.put(5, 1, 0, Blocks.STONE);
        PathResult detour = wall.route(new BlockPos(15, 0, 0));
        check(!detour.isFallback() && detour.points().stream().anyMatch(p -> p.x == 5.5 && p.z == 1.5),
                "wall detour follows the side platform");

        PathResult distant = course(Blocks.STONE, 0).route(new BlockPos(29_999_980, 0, 0));
        check(distant.partial() && !distant.isFallback() && distant.points().getLast().x == 15.5
                && distant.points().stream().allMatch(p -> p.y == 1),
                "distant waypoint stops at the edge of known ground without a floating extension");
        verifyWalkingLegs();
        var ice = course(Blocks.ICE, 0);
        ice.put(7, -1, -1, Blocks.WATER);
        for (int x = 4; x <= 10; x++) ice.put(x, -1, 1, Blocks.ICE);
        PathResult crossing = ice.route(new BlockPos(15, 0, 0));
        check(!crossing.isFallback() && crossing.points().stream().anyMatch(p -> p.x == 7.5 && p.z == 1.5),
                "prefer a buffer between the walking trail and an opening in the ice");
    }

    private static void verifyWalkingLegs() {
        var road = new TerrainVerification();
        BlockPos start = BlockPos.ZERO;
        BlockPos goal = new BlockPos(1_050, 0, 0);
        int legs = 0;
        do {
            for (int x = start.getX(); x <= start.getX() + 72; x++) road.put(x, -1, 0, Blocks.STONE);
            PathResult path = Pathfinder.runAStar(road, start, goal, false, true, false, false);
            check(!path.isEmpty() && !path.isFallback() && path.points().stream().allMatch(p -> p.y == 1),
                    "successive walking legs stay on newly available terrain");
            BlockPos end = BlockPos.containing(path.points().getLast()).below();
            check(end.getX() > start.getX() && ++legs < 40, "leg advances toward the original destination");
            if (!path.partial()) {
                check(legs > 1 && end.getX() >= goal.getX() - 1, "only final leg reaches the waypoint");
                return;
            }
            start = end.offset(-20, 0, 0);
        } while (true);
    }

    private static void verifyForest() {
        var forest = course(Blocks.GRASS_BLOCK, 0);
        for (int y = 0; y < 5; y++) forest.put(4, y, 0, Blocks.OAK_LOG);
        forest.put(10, 1, 0, Blocks.OAK_LEAVES);
        for (int x = 2; x <= 6; x++) forest.put(x, -1, 1, Blocks.GRASS_BLOCK);
        for (int x = 8; x <= 12; x++) forest.put(x, -1, -1, Blocks.GRASS_BLOCK);
        PathResult path = forest.route(new BlockPos(15, 0, 0));
        check(!path.isFallback() && path.points().stream().anyMatch(p -> p.x == 4.5 && p.z == 1.5)
                && path.points().stream().anyMatch(p -> p.x == 10.5 && p.z == -0.5),
                "forest trail avoids both the trunk and head-height leaves");
    }

    private static void verifyCave() {
        var cave = course(Blocks.STONE, 1);
        // Two blocks of clearance suffice for walking, but not for jumping up at x=3.
        for (int x = 0; x <= 3; x++) cave.put(x, 2, 0, Blocks.STONE);
        for (int x = 4; x <= 15; x++) cave.put(x, 3, 0, Blocks.STONE);
        for (int x = 2; x <= 6; x++) cave.put(x, x < 4 ? -1 : 0, 1, Blocks.STONE);
        PathResult path = cave.route(new BlockPos(15, 1, 0));
        check(!path.isFallback() && path.points().stream().anyMatch(p -> p.x == 3.5 && p.z == 1.5),
                "cave trail leaves the low tunnel before jumping");
        cave.put(1, 1, 0, Blocks.STONE);
        check(cave.route(new BlockPos(15, 1, 0)).isFallback(), "one-block cave opening is impassable");
    }

    private static void verifyMountain() {
        var mountain = new TerrainVerification();
        for (int x = 0; x <= 16; x++) {
            int height = Math.min(6, Math.min(x, 16 - x));
            for (int y = -1; y < height; y++) mountain.put(x, y, 0, Blocks.STONE);
        }
        PathResult path = mountain.route(new BlockPos(16, 0, 0));
        check(!path.isFallback() && path.points().stream().anyMatch(p -> p.x == 8.5 && p.y == 7)
                && path.points().getLast().x >= 15.5 && path.points().getLast().y <= 2,
                "mountain trail climbs to the summit and returns to the valley");

        var slope = course(Blocks.STONE, -3);
        for (int x = 3; x <= 6; x++) slope.put(x, 2 - x, 1, Blocks.STONE);
        PathResult descent = slope.route(new BlockPos(15, -3, 0));
        check(!descent.isFallback() && descent.points().stream().anyMatch(p -> p.x == 4.5 && p.z == 1.5 && p.y == 0)
                && descent.points().stream().anyMatch(p -> p.x == 5.5 && p.z == 1.5 && p.y == -1),
                "prefer the adjacent one-block steps over a three-block drop");
    }

    private static void verifyLedge() {
        var cliff = course(Blocks.STONE, -3);
        PathResult path = cliff.route(new BlockPos(15, -3, 0));
        check(!path.isFallback() && path.points().stream().allMatch(p -> cliff.getBlockState(BlockPos.containing(p)).isAir()),
                "three-block descent particles stay outside the ledge");

        var snow = course(Blocks.STONE, 1);
        // The collision shape of three snow layers adds 2/8 block to the step.
        snow.blocks.put(new BlockPos(4, 1, 0), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
        check(snow.route(new BlockPos(15, 1, 0)).isFallback(), "1.25-block jump is too high");
    }

    private static void checkCourse(Block floor, int rise, boolean water, boolean lava, boolean walkable) {
        PathResult path = Pathfinder.runAStar(course(floor, rise), BlockPos.ZERO, new BlockPos(15, rise, 0),
                false, true, water, lava);
        check(!path.isEmpty() && !path.isFallback() == walkable,
                floor + " rise=" + rise + " water=" + water + " lava=" + lava + " expected walkable=" + walkable);
    }

    private static TerrainVerification course(Block floor, int rise) {
        var world = new TerrainVerification();
        for (int x = 0; x <= 15; x++) {
            world.put(x, x < 4 ? -1 : rise - 1, 0, x >= 4 && x <= 8 ? floor : Blocks.STONE);
        }
        return world;
    }

    private PathResult route(BlockPos goal) {
        return Pathfinder.runAStar(this, BlockPos.ZERO, goal, false, true, false, false);
    }

    private void put(int x, int y, int z, Block block) {
        blocks.put(new BlockPos(x, y, z), block.defaultBlockState());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("Terrain: " + message);
    }

    @Override public int getHeight() { return 384; }
    @Override public int getMinY() { return -64; }
    @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
    @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
    @Override public BlockState getBlockState(BlockPos pos) {
        return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
    }
}
