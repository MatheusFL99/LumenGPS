package com.lumengps.pathfinding;

import com.lumengps.LumenGPS;
import com.lumengps.data.GpsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/** Server-thread inventory checks and private placement hints for one active route. */
public final class BuildGuidance {
    private static final Set<Block> MATERIALS = Set.of(
            Blocks.STONE, Blocks.COBBLESTONE, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.GRASS_BLOCK,
            Blocks.ANDESITE, Blocks.GRANITE, Blocks.DIORITE, Blocks.TUFF, Blocks.DEEPSLATE,
            Blocks.COBBLED_DEEPSLATE, Blocks.NETHERRACK, Blocks.BLACKSTONE, Blocks.END_STONE,
            Blocks.STONE_BRICKS, Blocks.BRICKS, Blocks.GLASS);
    private static final DustParticleOptions OUTLINE = new DustParticleOptions(0x26EDFF, 0.85f);
    private static final DustParticleOptions FOOTPRINT = new DustParticleOptions(0x26EDFF, 0.55f);
    private static final int HINT_RADIUS = 8;
    private final List<BuildPlan> builds;
    private final int initialStock;
    private int current;
    private long nextCheck;
    private boolean usable = true;
    private Component hint;

    public BuildGuidance(ServerPlayer player, List<BuildPlan> builds) {
        this.builds = builds;
        this.initialStock = available(player);
    }

    private static boolean enabled(ServerPlayer player) {
        var config = GpsConfig.getInstance();
        return config.intelligentMode && config.allowBuildHints && LumenGPS.wantsBuildHints(player);
    }

    public static int available(ServerPlayer player) {
        if (!enabled(player) || !player.mayBuild() || player.isSpectator()
                || player.isFallFlying() || player.getAbilities().flying) return 0;
        int count = count(player.getOffhandItem());
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (count >= BuildPlan.MAX_BLOCKS) break;
            count += count(stack);
        }
        return Math.min(count, BuildPlan.MAX_BLOCKS);
    }

    private static int count(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) return 0;
        var state = item.getBlock().defaultBlockState();
        return MATERIALS.contains(item.getBlock()) || state.is(BlockTags.PLANKS) || state.is(BlockTags.LOGS)
                || state.is(BlockTags.WOOL) || state.is(BlockTags.TERRACOTTA) ? stack.getCount() : 0;
    }

    public boolean pending() {
        return current < builds.size();
    }

    public Component hud(Component navigation) {
        return hint == null ? navigation : hint;
    }

    public boolean hasMoreMaterials(ServerPlayer player) {
        return !pending() && initialStock < BuildPlan.MAX_BLOCKS && available(player) > initialStock;
    }

    /** False means the planned crossing is no longer usable. Never load a chunk to draw a hint. */
    public boolean update(ServerLevel world, ServerPlayer player) {
        if (!usable || !pending()) return usable;
        // Also reject plans that finished asynchronously after the preference changed.
        if (!enabled(player)) {
            hint = null;
            usable = false;
            return false;
        }
        if (world.getGameTime() < nextCheck) return true;
        nextCheck = world.getGameTime() + 4;
        usable = checkAndDraw(world, player);
        return usable;
    }

    private boolean checkAndDraw(ServerLevel world, ServerPlayer player) {
        hint = null;
        int needed = 0;
        BlockPos next = null;
        for (int i = current; i < builds.size(); i++) {
            BuildPlan build = builds.get(i);
            BlockPos bank = build.bank();
            BlockPos landing = build.landing();
            if (i == current && player.onGround() && build.passed(player.blockPosition())) {
                current++;
                continue;
            }
            if (!loaded(world, bank) || !loaded(world, landing)) {
                needed += build.length();
                continue;
            }
            if (!build.valid(world)) return false;
            for (BlockPos floor : build.placements()) {
                if (!world.getBlockState(floor).isAir()) continue;
                if (!world.mayInteract(player, floor) || !world.mayInteract(player, build.anchor(floor))) {
                    return false;
                }
                if (next == null && i == current) next = floor;
                needed++;
            }
            if (i == current && next == null && build.kind() == BuildPlan.Kind.BRIDGE) current++;
        }
        if (needed > available(player)) return false;
        if (next != null && player.position().distanceToSqr(Vec3.atCenterOf(next)) <= HINT_RADIUS * HINT_RADIUS) {
            BuildPlan.Kind kind = builds.get(current).kind();
            boolean underfoot = kind == BuildPlan.Kind.PILLAR && player.blockPosition().getX() == next.getX()
                    && player.blockPosition().getZ() == next.getZ();
            outline(world, player, next, underfoot);
            switch (kind) {
                case PILLAR -> hint = underfoot
                        ? Component.translatableWithFallback("lumengps.command.build.jump", "§bPilar §f• Pule e coloque um bloco sob os pés")
                        : Component.translatableWithFallback("lumengps.command.build.enter", "§bPilar §f• Entre no contorno ciano");
                case STAIRS -> hint = Component.translatableWithFallback("lumengps.command.build.step",
                        "§bDegrau §f• Coloque um bloco no contorno");
                case BRIDGE -> { }
            }
        } else if (next == null && pending()) {
            BuildPlan build = builds.get(current);
            if (build.kind() == BuildPlan.Kind.PILLAR && player.blockPosition().equals(build.placements().getLast().above())) {
                hint = Component.translatableWithFallback("lumengps.command.build.exit", "§bPilar §f• Salte para a borda");
            }
        }
        return true;
    }

    private static boolean loaded(ServerLevel world, BlockPos pos) {
        return world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    // 8 corners and 3 interior samples per edge. No random spread or velocity.
    private static void outline(ServerLevel world, ServerPlayer player, BlockPos floor, boolean underfoot) {
        // Inside a pillar the upper edges would fill the player's view.
        double base = floor.getY() + (underfoot ? 0.04 : 0);
        for (int x = 0; x <= 4; x++) {
            for (int y = 0; y <= (underfoot ? 0 : 4); y++) {
                for (int z = 0; z <= 4; z++) {
                    int edges = (x % 4 == 0 ? 1 : 0) + (y % 4 == 0 ? 1 : 0) + (z % 4 == 0 ? 1 : 0);
                    if (edges < 2) continue;
                    world.sendParticles(player, underfoot ? FOOTPRINT : OUTLINE, true, true, floor.getX() + x * 0.25,
                            base + y * 0.25, floor.getZ() + z * 0.25, 1, 0, 0, 0, 0);
                }
            }
        }
    }
}
