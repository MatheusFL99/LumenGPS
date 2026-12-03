package com.lumengps.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Objects;
import java.util.Optional;

/**
 * Incremental, server-thread-only search for active Nether portal blocks in loaded chunks.
 * Searches a horizontal circle of radius {@value #SEARCH_RADIUS} across the level's full height.
 * The closest portal block is selected by squared 3D block distance from the original position.
 * Chunks are inspected when reached, without tickets, disk reads, POI loading or generation.
 * If the selected portal disappears during scanning, one full incremental retry is allowed.
 * Continuous world changes may yield an empty result after that retry.
 */
public final class LoadedPortalSearch {
    public static final int SEARCH_RADIUS = 64;
    private static final int BLOCKS_PER_TICK = 16_384;
    private static final int SECTIONS_PER_TICK = 256;
    private static final long TIME_PER_TICK_NS = 2_000_000;

    private final ServerLevel level;
    private final BlockPos origin;
    private final int minChunkX;
    private final int maxChunkX;
    private final int maxChunkZ;
    private int chunkX;
    private int chunkZ;
    private int sectionIndex;
    private int blockIndex;
    private BlockPos closest;
    private long closestDistance = Long.MAX_VALUE;
    private boolean retried;
    private boolean complete;

    public LoadedPortalSearch(ServerLevel level, BlockPos origin) {
        this.level = Objects.requireNonNull(level);
        this.origin = Objects.requireNonNull(origin).immutable();
        minChunkX = (origin.getX() - SEARCH_RADIUS) >> 4;
        maxChunkX = (origin.getX() + SEARCH_RADIUS) >> 4;
        chunkX = minChunkX;
        chunkZ = (origin.getZ() - SEARCH_RADIUS) >> 4;
        maxChunkZ = (origin.getZ() + SEARCH_RADIUS) >> 4;
    }

    /** Call at most once per server tick until true. The caller owns cancellation. */
    public boolean tick() {
        if (complete) return true;
        long deadline = System.nanoTime() + TIME_PER_TICK_NS;
        int blocks = 0;
        int sections = 0;
        while (chunkZ <= maxChunkZ) {
            if (sections >= SECTIONS_PER_TICK || blocks >= BLOCKS_PER_TICK
                    || System.nanoTime() >= deadline) return false;
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) {
                nextChunk();
                sections++;
                continue;
            }
            LevelChunkSection[] chunkSections = chunk.getSections();
            if (sectionIndex >= chunkSections.length) {
                nextChunk();
                continue;
            }
            LevelChunkSection section = chunkSections[sectionIndex];
            sections++;
            if (section == null || section.hasOnlyAir()
                    || !section.maybeHas(state -> state.is(Blocks.NETHER_PORTAL))) {
                sectionIndex++;
                blockIndex = 0;
                continue;
            }
            while (blockIndex < 4096) {
                if (blocks >= BLOCKS_PER_TICK
                        || ((blocks & 0xFF) == 0 && System.nanoTime() >= deadline)) return false;
                int index = blockIndex++;
                blocks++;
                int x = index & 15;
                int z = (index >> 4) & 15;
                int y = index >> 8;
                if (section.getBlockState(x, y, z).is(Blocks.NETHER_PORTAL)) {
                    consider(new BlockPos((chunkX << 4) + x,
                            level.getMinY() + (sectionIndex << 4) + y, (chunkZ << 4) + z));
                }
            }
            sectionIndex++;
            blockIndex = 0;
        }
        if (closest != null && !isStillPortal(closest) && !retried) {
            retried = true;
            chunkX = minChunkX;
            chunkZ = (origin.getZ() - SEARCH_RADIUS) >> 4;
            sectionIndex = 0;
            blockIndex = 0;
            closest = null;
            closestDistance = Long.MAX_VALUE;
            return false;
        }
        complete = true;
        return true;
    }

    /** Read after completion; revalidates the selected block without loading its chunk. */
    public Optional<BlockPos> result() {
        if (!complete) throw new IllegalStateException("Portal search is still running");
        return closest != null && isStillPortal(closest) ? Optional.of(closest) : Optional.empty();
    }

    private boolean isStillPortal(BlockPos pos) {
        if (!level.getWorldBorder().isWithinBounds(pos)) return false;
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk != null && chunk.getBlockState(pos).is(Blocks.NETHER_PORTAL);
    }

    private void consider(BlockPos candidate) {
        long dx = (long) candidate.getX() - origin.getX();
        long dz = (long) candidate.getZ() - origin.getZ();
        long horizontalDistance = dx * dx + dz * dz;
        if (horizontalDistance > (long) SEARCH_RADIUS * SEARCH_RADIUS
                || !level.getWorldBorder().isWithinBounds(candidate)) return;
        long dy = (long) candidate.getY() - origin.getY();
        long distance = horizontalDistance + dy * dy;
        if (distance < closestDistance || (distance == closestDistance && candidate.compareTo(closest) < 0)) {
            closest = candidate;
            closestDistance = distance;
        }
    }

    private void nextChunk() {
        sectionIndex = 0;
        blockIndex = 0;
        chunkX++;
        if (chunkX > maxChunkX) {
            chunkX = minChunkX;
            chunkZ++;
        }
    }
}
