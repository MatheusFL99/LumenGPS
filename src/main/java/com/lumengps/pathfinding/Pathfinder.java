package com.lumengps.pathfinding;

import com.lumengps.LumenGPS;
import com.lumengps.data.GpsConfig;
import com.lumengps.util.BlockUtil;
import com.lumengps.util.OfflineChunkBlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.function.Consumer;

/**
 * Asynchronous A* pathfinder for LumenGPS.
 *
 * <h3>Improvements over v1</h3>
 * <ul>
 *   <li>{@value #MAX_NODES} node cap (10× larger) + {@value #MAX_TIME_MS} ms wall-clock guard.</li>
 *   <li>Walking steps rise by one block or descend up to three blocks.</li>
 *   <li>Long walking routes advance in terrain-checked legs as players explore.</li>
 * </ul>
 */
public final class Pathfinder {

    /** Safety cap: abort search after this many expanded nodes. */
    private static final int MAX_NODES = 400_000;

    /** Wall-clock time limit per search (milliseconds). Increased to allow disk reads. */
    private static final long MAX_TIME_MS = 8_000;

    /**
     * Weighted A* multiplier applied to the heuristic.
     * Values > 1.0 make the search greedier (faster, less optimal path).
     * 3.0 means A* aggressively prefers nodes closer to the goal, dramatically
     * reducing the search space for long-distance routes.
     */
    private static final double HEURISTIC_WEIGHT = 3.0;

    /** Spacing between interpolated waypoints (in blocks). */
    private static final double POINT_SPACING = 0.5;
    private static final int WALKING_LEG = 64;
    private static final int WALKING_LEG_NODES = 8_192;
    // Stopping to build must lose to a short walk around a hole, even with weighted A*.
    private static final double BUILD_SETUP_COST = 2.0;
    // Jump-placing underfoot is harder than stacking an extra block from solid ground.
    private static final double PILLAR_PENALTY = 12.0;
    private static final double PLACE_COST = 7.0;

    /**
     * Elevation added above the higher endpoint when generating a crow-fly
     * fallback trail (blocks). High enough to clear most terrain.
     */
    private static final double CROW_FLY_ELEVATION = 8.0;

    // Limit the memory and per-tick particle scan even at world-border distances.
    private static final int MAX_FALLBACK_STEPS = 16_384;

    private Pathfinder() {}

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    /**
     * Starts an asynchronous A* computation from {@code start} to {@code goal}.
     *
     * @param world         Server world used for block queries (read-only).
     * @param start         Player's current block position.
     * @param goal          Target waypoint block position.
     * @param isElytraMode  If true, the pathfinder will allow air-based movement.
     * @param callback      Invoked on the <em>main server thread</em> with the result.
     */
    public static void computeAsync(ServerLevel world,
                                    BlockPos start,
                                    BlockPos goal,
                                    boolean isElytraMode,
                                    Consumer<PathResult> callback) {

        computeAsync(world, start, goal, isElytraMode, 0, callback);
    }

    public static void computeAsync(ServerPlayer player, BlockPos goal, Consumer<PathResult> callback) {
        computeAsync(player, goal, true, callback);
    }

    public static void computeAsync(ServerPlayer player, BlockPos goal, boolean allowBuilding, Consumer<PathResult> callback) {
        // Snapshot the inventory on the server thread. Only the capped count reaches A*.
        computeAsync((ServerLevel) player.level(), player.blockPosition(), goal, player.isFallFlying(),
                allowBuilding ? BuildGuidance.available(player) : 0, callback);
    }

    private static void computeAsync(ServerLevel world, BlockPos start, BlockPos goal, boolean isElytraMode,
                                     int blocks, Consumer<PathResult> callback) {
        var server = world.getServer();
        GpsConfig config = GpsConfig.getInstance();
        boolean intelligent = config.intelligentMode;
        boolean water = config.allowWater;
        boolean lava = config.allowLava;
        Thread.ofVirtual().name("lumengps-pathfinder").start(() -> {
            PathResult result;
            try {
                result = runAStar(new OfflineChunkBlockGetter(world), start, goal, isElytraMode,
                        intelligent, water, lava, blocks);
            } catch (RuntimeException e) {
                LumenGPS.LOGGER.warn("Could not compute route from {} to {}", start, goal, e);
                result = intelligent && !isElytraMode && needsWalkingLeg(start, goal)
                        ? new PathResult(List.of(), false) : crowFlyFallback(start, goal);
            }
            PathResult completed = result;
            server.execute(() -> callback.accept(completed));
        });
    }

    // -----------------------------------------------------------------------
    // Core A* implementation
    // -----------------------------------------------------------------------

    static PathResult runAStar(BlockGetter world, BlockPos start, BlockPos goal, boolean isElytraMode,
                               boolean intelligentMode, boolean allowWater, boolean allowLava) {
        return runAStar(world, start, goal, isElytraMode, intelligentMode, allowWater, allowLava, 0);
    }

    // Reaching the same bank with more blocks left can be essential at the next gap.
    private static final class Layer {
        final Set<BlockPos> closed = new HashSet<>();
        final Map<BlockPos, Double> bestG = new HashMap<>();
    }

    private static boolean dominated(Layer[] layers, int used, BlockPos pos, double cost) {
        for (int i = 0; i <= used; i++) {
            if (layers[i].bestG.getOrDefault(pos, Double.MAX_VALUE) <= cost) return true;
        }
        return false;
    }

    static PathResult runAStar(BlockGetter world, BlockPos start, BlockPos goal, boolean isElytraMode,
                               boolean intelligentMode, boolean allowWater, boolean allowLava, int blocks) {
        boolean walking = intelligentMode && !isElytraMode;
        int budget = walking ? Math.clamp(blocks, 0, BuildPlan.MAX_BLOCKS) : 0;
        boolean segmented = walking && needsWalkingLeg(start, goal);
        int nodeLimit = segmented ? WALKING_LEG_NODES : MAX_NODES;
        long deadline = System.currentTimeMillis() + MAX_TIME_MS;

        PriorityQueue<PathNode> open   = new PriorityQueue<>();
        Layer[] layers = new Layer[budget + 1];
        Arrays.setAll(layers, i -> new Layer());

        open.add(new PathNode(start, 0.0, heuristic(start, goal), null, null));
        layers[0].bestG.put(start, 0.0);

        int explored = 0;

        PathNode closestNode = open.peek();
        double minH = closestNode.h;

        while (!open.isEmpty() && explored < nodeLimit) {

            if ((explored & 0xFF) == 0 && System.currentTimeMillis() > deadline) {
                break;
            }

            PathNode current = open.poll();
            Layer layer = layers[current.blocksUsed];
            if (!layer.closed.add(current.pos)) continue;
            explored++;

            double remaining = heuristic(current.pos, goal);
            if (remaining < minH && (segmented || current.blocksUsed == 0)) {
                minH = remaining;
                closestNode = current;
            }

            if (remaining <= (isElytraMode ? 5.0 : 1.0)) {
                return result(current, false);
            }

            // Keep the real goal as the heuristic. A projected intermediate goal
            // could fall inside a wall, over a ravine or at the wrong elevation.
            if (segmented && remaining < heuristic(start, goal)
                    && horizontalDistanceSquared(start, current.pos) >= WALKING_LEG * WALKING_LEG) {
                return result(current, true);
            }

            for (BlockPos nb : getNeighbours(current.pos, walking)) {
                if (layer.closed.contains(nb)) continue;
                double newG = current.g + distance(current.pos, nb);
                if (walking) {
                    int rise = nb.getY() - current.pos.getY();
                    // A weighted heuristic strongly favors a shortcut down a ledge.
                    // Prefer nearby gradual steps, but retain a safe drop as a last resort.
                    if (rise < -1) newG += (-rise - 1) * 3 * HEURISTIC_WEIGHT;
                    if (rise > 0) newG += 2.0;
                }
                if (dominated(layers, current.blocksUsed, nb, newG)) continue;
                if (!canMove(world, current.pos, nb, walking, allowWater, allowLava)) continue;
                // A turn at the rim of a hole leaves little braking room on ice.
                if (walking && !allowWater && exposedIce(world, nb.below())) {
                    newG += 2 * HEURISTIC_WEIGHT;
                    if (dominated(layers, current.blocksUsed, nb, newG)) continue;
                }

                layer.bestG.put(nb, newG);
                open.add(new PathNode(nb, newG, HEURISTIC_WEIGHT * heuristic(nb, goal), current, null));
            }

            if (current.blocksUsed >= budget) continue;
            BlockPos bank = current.pos.below();
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BuildPlan build = BuildPlan.find(world, bank, direction, budget - current.blocksUsed);
                if (build == null) continue;
                BlockPos landing = build.landing();
                int used = current.blocksUsed + build.length();
                double cost = current.g + distance(current.pos, landing) + BUILD_SETUP_COST + PLACE_COST * build.length();
                if (build.kind() == BuildPlan.Kind.PILLAR) cost += PILLAR_PENALTY;
                if (layers[used].closed.contains(landing) || dominated(layers, used, landing, cost)) continue;
                layers[used].bestG.put(landing, cost);
                open.add(new PathNode(landing, cost, HEURISTIC_WEIGHT * heuristic(landing, goal), current, build));
            }
        }

        if (segmented) {
            // A shorter leg is still useful at the edge of generated terrain.
            return minH < heuristic(start, goal) - 5.0
                    ? result(closestNode, true)
                    : new PathResult(List.of(), false);
        }
        if (closestNode != null && minH < heuristic(start, goal) - 5.0) {
            // A* found progress toward the goal but hit the node/time cap.
            // Build a combined path: real terrain up to the furthest point reached,
            // then a crow-fly aerial extension to guide the player the rest of the way.
            List<Vec3> partialPath = new ArrayList<>(interpolate(reconstructPath(closestNode)));
            appendCrowFly(partialPath, closestNode.pos, goal);
            return new PathResult(Collections.unmodifiableList(partialPath), true);
        }

        return crowFlyFallback(start, goal);
    }

    // -----------------------------------------------------------------------
    // Crow-fly fallback
    // -----------------------------------------------------------------------

    /**
     * Builds a straight elevated trail from {@code start} to {@code goal}.
     * Floats {@value #CROW_FLY_ELEVATION} blocks above the higher endpoint so it
     * clears most terrain and acts as a visual compass for the player.
     */
    private static PathResult crowFlyFallback(BlockPos start, BlockPos goal) {
        List<Vec3> points = new ArrayList<>();
        appendCrowFly(points, start, goal);
        return new PathResult(Collections.unmodifiableList(points), true);
    }

    /**
     * Appends an elevated straight-line segment from {@code from} to {@code goal}
     * into an existing mutable list of points. Used to extend partial A* paths
     * so the player always gets guidance all the way to the destination.
     */
    private static void appendCrowFly(List<Vec3> points, BlockPos from, BlockPos goal) {
        double y    = Math.max(from.getY(), goal.getY()) + CROW_FLY_ELEVATION;
        Vec3   src  = new Vec3(from.getX() + 0.5, y, from.getZ() + 0.5);
        Vec3   dest = new Vec3(goal.getX() + 0.5, y, goal.getZ() + 0.5);
        double len  = src.distanceTo(dest);
        int    steps = Math.clamp((long) Math.ceil(len / POINT_SPACING), 1, MAX_FALLBACK_STEPS);

        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            points.add(new Vec3(
                    src.x + (dest.x - src.x) * t,
                    src.y,
                    src.z + (dest.z - src.z) * t
            ));
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private static boolean needsWalkingLeg(BlockPos from, BlockPos to) {
        return horizontalDistanceSquared(from, to) > WALKING_LEG * WALKING_LEG;
    }

    private static double horizontalDistanceSquared(BlockPos from, BlockPos to) {
        double dx = from.getX() - to.getX();
        double dz = from.getZ() - to.getZ();
        return dx * dx + dz * dz;
    }

    /** Manhattan-distance heuristic. */
    private static double heuristic(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX())
                + Math.abs(a.getY() - b.getY())
                + Math.abs(a.getZ() - b.getZ());
    }

    /** Euclidean distance between two positions (actual movement cost). */
    private static double distance(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static List<BlockPos> getNeighbours(BlockPos pos, boolean walking) {
        List<BlockPos> neighbours = new ArrayList<>(walking ? 42 : 26);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = walking ? -3 : -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0 && (dy == 0 || dy < -1)) continue;
                    neighbours.add(pos.offset(dx, dy, dz));
                }
            }
        }
        return neighbours;
    }

    private static boolean exposedIce(BlockGetter world, BlockPos floor) {
        return world.getBlockState(floor).is(BlockTags.ICE)
                && (BlockUtil.isWater(world, floor.north()) || BlockUtil.isWater(world, floor.south())
                || BlockUtil.isWater(world, floor.east()) || BlockUtil.isWater(world, floor.west()));
    }

    private static boolean canMove(BlockGetter world, BlockPos from, BlockPos to, boolean walking,
                                   boolean water, boolean lava) {
        int dx = to.getX() - from.getX();
        int dy = to.getY() - from.getY();
        int dz = to.getZ() - from.getZ();
        if (walking) {
            if (!BlockUtil.isWalkable(world, to, water, lava)) return false;
            if (dy == 1 || dy == -3) {
                double rise = dy + BlockUtil.surfaceOffset(world, to) - BlockUtil.surfaceOffset(world, from);
                if (rise > 1.20 || rise < -3) return false;
            }
            if (dx == 0 && dz == 0 && !BlockUtil.isClimbable(world, from)
                    && !BlockUtil.isClimbable(world, to)) return false;
        } else if (!clearColumn(world, to, water, lava)) {
            return false;
        }

        // Check the space swept by the player's head on ascent and descent.
        if (dy > 0 && !BlockUtil.isClear(world, from.above(2), water, lava)) return false;
        for (int i = 2; i <= 1 - dy; i++) {
            if (!BlockUtil.isClear(world, to.above(i), water, lava)) return false;
        }

        // A player's width prevents squeezing between two touching corners.
        if (dx == 0 || dz == 0) return true;
        BlockPos corner = from.above(Math.max(dy, 0));
        return clearColumn(world, corner.offset(dx, 0, 0), water, lava)
                && clearColumn(world, corner.offset(0, 0, dz), water, lava);
    }

    private static boolean clearColumn(BlockGetter world, BlockPos pos, boolean water, boolean lava) {
        return BlockUtil.isClear(world, pos, water, lava) && BlockUtil.isClear(world, pos.above(), water, lava);
    }

    /** Walks parent pointers to build the ordered path from start → goal. */
    private static PathResult result(PathNode node, boolean partial) {
        List<BuildPlan> builds = new ArrayList<>();
        for (PathNode n = node; n != null && n.blocksUsed > 0; n = n.parent) {
            if (n.build != null) builds.add(n.build);
        }
        return new PathResult(interpolate(reconstructPath(node)), false, partial, List.copyOf(builds.reversed()));
    }

    private static List<BlockPos> reconstructPath(PathNode node) {
        List<BlockPos> path = new ArrayList<>();
        for (PathNode n = node; n != null; n = n.parent) {
            path.add(n.pos);
            if (n.build == null || n.build.kind() == BuildPlan.Kind.BRIDGE) continue;
            // Trace each tread or vertical jump instead of drawing a diagonal through the wall.
            for (BlockPos block : n.build.placements().reversed()) {
                if (n.build.kind() == BuildPlan.Kind.PILLAR || !n.build.placements().contains(block.above())) {
                    path.add(block.above());
                }
            }
        }
        Collections.reverse(path);
        return path;
    }

    /**
     * Converts a list of {@link BlockPos} nodes into dense {@link Vec3} points
     * spaced {@link #POINT_SPACING} blocks apart, offset +0.5 on X/Z and
     * +1.0 on Y so particles float just above the block surface.
     */
    private static List<Vec3> interpolate(List<BlockPos> nodes) {
        if (nodes.isEmpty()) return Collections.emptyList();
        if (nodes.size() == 1) {
            BlockPos p = nodes.get(0);
            return List.of(new Vec3(p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5));
        }

        List<Vec3> points = new ArrayList<>();

        for (int i = 0; i < nodes.size() - 1; i++) {
            BlockPos a = nodes.get(i);
            BlockPos b = nodes.get(i + 1);

            double ax = a.getX() + 0.5, ay = a.getY() + 1.0, az = a.getZ() + 0.5;
            double bx = b.getX() + 0.5, by = b.getY() + 1.0, bz = b.getZ() + 0.5;

            // Leave the edge before descending so the trail never cuts through the cliff.
            if (ay - by > 1) {
                appendSegment(points, ax, ay, az, bx, ay, bz);
                appendSegment(points, bx, ay, bz, bx, by, bz);
            } else {
                appendSegment(points, ax, ay, az, bx, by, bz);
            }
        }

        BlockPos last = nodes.getLast();
        points.add(new Vec3(last.getX() + 0.5, last.getY() + 1.0, last.getZ() + 0.5));
        return points;
    }

    private static void appendSegment(List<Vec3> points, double ax, double ay, double az,
                                      double bx, double by, double bz) {
        double segLen = Math.sqrt(Math.pow(bx-ax,2) + Math.pow(by-ay,2) + Math.pow(bz-az,2));
        int steps = Math.max(1, (int) Math.ceil(segLen / POINT_SPACING));

        for (int s = 0; s < steps; s++) {
            double t = (double) s / steps;
            points.add(new Vec3(ax + (bx-ax)*t, ay + (by-ay)*t, az + (bz-az)*t));
        }
    }
}
