package com.lumengps.pathfinding;

import net.minecraft.world.phys.Vec3;
import java.util.List;

/**
 * Result of a pathfinding computation.
 *
 * @param points     Dense list of world-space Vec3 points along the route.
 * @param isFallback whether the trail includes a straight aerial fallback.
 * @param partial whether this is a verified walking leg that needs continuation.
 * @param builds construction steps in travel order, separate from interpolated particles.
 */
public record PathResult(List<Vec3> points, boolean isFallback, boolean partial, List<BuildPlan> builds) {
    public PathResult(List<Vec3> points, boolean isFallback, boolean partial) {
        this(points, isFallback, partial, List.of());
    }

    public PathResult(List<Vec3> points, boolean isFallback) {
        this(points, isFallback, false);
    }

    /** {@code true} when no route points are available at all. */
    public boolean isEmpty() {
        return points.isEmpty();
    }
}
