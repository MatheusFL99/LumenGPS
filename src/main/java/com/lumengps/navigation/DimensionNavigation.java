package com.lumengps.navigation;

import java.util.Objects;

/** Pure coordinate planning; this does not find portals or validate safe terrain. */
public final class DimensionNavigation {
    public static final String OVERWORLD = "minecraft:overworld";
    public static final String NETHER = "minecraft:the_nether";

    public enum Status { DIRECT, APPROACH, DISABLED, UNSUPPORTED, OUT_OF_RANGE }
    public enum Purpose {
        WAYPOINT, DIMENSION_APPROACH, PORTAL_APPROACH;
        public boolean isFinalDestination() { return this == WAYPOINT; }
        public boolean canContinue(boolean assistanceEnabled) { return isFinalDestination() || assistanceEnabled; }
    }
    public record Point(int x, int y, int z) {}
    public record Plan(Status status, Point goal) {
        public boolean accepted() { return status == Status.DIRECT || status == Status.APPROACH; }
        public Purpose purpose() {
            if (!accepted()) throw new IllegalStateException("Rejected plan has no route purpose");
            return status == Status.APPROACH ? Purpose.DIMENSION_APPROACH : Purpose.WAYPOINT;
        }
    }

    /** Build limits are inclusive; the projected block must fit wholly inside the current border. */
    public record Limits(int minY, int maxY, double minX, double maxX, double minZ, double maxZ) {
        public Limits {
            if (minY > maxY || !Double.isFinite(minX) || !Double.isFinite(maxX)
                    || !Double.isFinite(minZ) || !Double.isFinite(maxZ) || minX >= maxX || minZ >= maxZ) {
                throw new IllegalArgumentException("Invalid current-level limits");
            }
        }
        public boolean containsHorizontal(long x, long z) {
            // Minecraft's hard horizontal range, checked before narrowing to BlockPos integers.
            return x >= -30_000_000L && x < 30_000_000L && z >= -30_000_000L && z < 30_000_000L
                    && x >= minX && x + 1.0 <= maxX && z >= minZ && z + 1.0 <= maxZ;
        }
    }

    private DimensionNavigation() {}

    public static Plan plan(boolean enabled, String currentDimension, String targetDimension,
                            Point waypoint, int playerY, Limits currentLimits) {
        Objects.requireNonNull(currentDimension);
        Objects.requireNonNull(targetDimension);
        Objects.requireNonNull(waypoint);
        Objects.requireNonNull(currentLimits);
        if (currentDimension.equals(targetDimension)) return new Plan(Status.DIRECT, waypoint);
        if (!enabled) return new Plan(Status.DISABLED, null);
        boolean targetIsOverworld = OVERWORLD.equals(targetDimension) && NETHER.equals(currentDimension);
        boolean targetIsNether = NETHER.equals(targetDimension) && OVERWORLD.equals(currentDimension);
        if (!targetIsOverworld && !targetIsNether) return new Plan(Status.UNSUPPORTED, null);

        // Convert the DESTINATION into the CURRENT level. Long arithmetic prevents integer wraparound.
        long x = targetIsOverworld ? Math.floorDiv(waypoint.x(), 8) : (long) waypoint.x() * 8;
        long z = targetIsOverworld ? Math.floorDiv(waypoint.z(), 8) : (long) waypoint.z() * 8;
        if (!currentLimits.containsHorizontal(x, z)) return new Plan(Status.OUT_OF_RANGE, null);
        int y = Math.clamp(playerY, currentLimits.minY(), currentLimits.maxY());
        return new Plan(Status.APPROACH, new Point((int) x, y, (int) z));
    }
}
