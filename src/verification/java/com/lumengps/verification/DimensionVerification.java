package com.lumengps.verification;

import com.lumengps.ServerGpsManager;
import com.lumengps.data.GpsConfig;
import com.lumengps.data.ServerWaypointManager;
import com.lumengps.data.WaypointManager;
import com.lumengps.navigation.DimensionNavigation.Purpose;
import com.lumengps.navigation.NavigationNotice;
import com.mojang.authlib.GameProfile;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Disposable-server checks with synthetic players and real cross-level teleport event wiring. */
public final class DimensionVerification implements ModInitializer {
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-000000000011");
    private final List<String> checks = new ArrayList<>();
    private final List<Component> messages = new ArrayList<>();
    private ServerPlayer player;
    private int stage;
    private long deadline;
    private boolean running;

    @Override public void onInitialize() {
        if (!Boolean.getBoolean("lumengps.verification.dimensions")) return;
        if (!Boolean.getBoolean("lumengps.verification")) throw new IllegalStateException("Isolated verification required");
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try { start(server); } catch (Throwable failure) { finish(server, failure); }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!running) return;
            try { advance(server); } catch (Throwable failure) { finish(server, failure); }
        });
    }

    private void start(MinecraftServer server) throws Exception {
        var profile = new GameProfile(OWNER, "DimensionProbe");
        player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault()) {
            @Override public void sendSystemMessage(Component message) { messages.add(message); }
        };
        player.setPos(0.5, -60, 0.5);
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) { }
        };
        server.getPlayerList().getPlayers().add(player);
        server.getPlayerList().getPlayersByUUID().put(OWNER, player);
        GpsConfig.getInstance().enableDimensionAssist = true;
        GpsConfig.getInstance().showHud = false;
        var world = server.overworld();
        // Synthetic players do not keep the fixture loaded during the incremental search.
        world.setChunkForced(0, 0, true);
        world.setChunkForced(1, 0, true);
        // Fixtures bypass portal physics intentionally. This checks active block discovery.
        world.setBlock(new BlockPos(12, -60, 0), Blocks.NETHER_PORTAL.defaultBlockState(), 2);
        world.setBlock(new BlockPos(24, -60, 0), Blocks.NETHER_PORTAL.defaultBlockState(), 2);
        world.setBlock(new BlockPos(8, 10, 0), Blocks.NETHER_PORTAL.defaultBlockState(), 2);
        world.setBlock(new BlockPos(4, -60, 0), Blocks.OBSIDIAN.defaultBlockState(), 2);
        WaypointManager.get(OWNER).add("destination", new BlockPos(80, 64, 0), "minecraft:the_nether", "soul");
        ServerWaypointManager.getInstance().add("destination", new BlockPos(160, 64, 0), "minecraft:the_nether", "fire");
        command(server, "gps go destination personal");
        running = true;
        deadline = System.currentTimeMillis() + 60_000;
    }

    private void advance(MinecraftServer server) throws Exception {
        if (System.currentTimeMillis() > deadline) throw new AssertionError("Timeout at dimension stage " + stage);
        if (hasNotice(NavigationNotice.FAILED)) {
            throw new AssertionError("Route computation failed at dimension stage " + stage + " at " + player.position());
        }
        var gps = ServerGpsManager.getInstance();
        var route = route();
        if (stage == 0) {
            if (route == null) return;
            check(route.purpose() == Purpose.PORTAL_APPROACH && route.targetPos().x == 12.5,
                    "go selects nearest active loaded portal by 3D distance and excludes obsidian");
            check(route.style().equals("soul"), "personal approach style preserved");
            player.setPos(12.5, -60, 0.5);
            gps.onServerTick(server);
            check(!gps.isActive(OWNER) && state("crossings").containsKey(OWNER), "intermediate arrival retains continuation");
            // The synthetic player provides no chunk ticket between crossings.
            // Keep only the test exit loaded and seal it against falling gravel/lava.
            var nether = server.getLevel(Level.NETHER);
            nether.setChunkForced(0, 0, true);
            for (int x = -1; x <= 11; x++) {
                for (int y = 63; y <= 66; y++) {
                    for (int z = -1; z <= 1; z++) {
                        boolean inside = x >= 0 && x <= 10 && y >= 64 && y <= 65 && z == 0;
                        nether.setBlock(new BlockPos(x, y, z), (inside ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 2);
                    }
                }
            }
            changeLevel(server, Level.NETHER, 0.5, 64);
            check(hasNotice(NavigationNotice.RESUMING), "dimension handler announces automatic resume");
            next(1);
        } else if (stage == 1) {
            if (route == null) return;
            check(route.purpose() == Purpose.WAYPOINT && route.targetPos().x == 80.5 && route.style().equals("soul"),
                    "automatic continuation preserves personal scope and original destination style");
            gps.clear(OWNER);
            changeLevel(server, Level.OVERWORLD, 0.5, -60);
            command(server, "gps go destination server");
            next(2);
        } else if (stage == 2) {
            if (route == null) return;
            check(route.style().equals("fire"), "server scope approach style preserved");
            changeLevel(server, Level.NETHER, 0.5, 64);
            next(3);
        } else if (stage == 3) {
            if (route == null) return;
            check(route.targetPos().x == 160.5 && route.style().equals("fire"), "automatic continuation preserves server scope");
            gps.clear(OWNER);
            server.getLevel(Level.NETHER).setChunkForced(0, 0, false);
            changeLevel(server, Level.OVERWORLD, 0.5, -60);
            WaypointManager.get(OWNER).add("shortcut", new BlockPos(80, 64, 0), "minecraft:the_nether", "soul");
            command(server, "gps shortcut");
            check(state("searches").containsKey(OWNER), "shortcut starts portal search");
            command(server, "gps clear");
            changeLevel(server, Level.NETHER, 0.5, 64);
            check(!state("crossings").containsKey(OWNER) && !gps.isActive(OWNER), "clear before transition prevents resume");
            changeLevel(server, Level.OVERWORLD, 0.5, -60);
            command(server, "gps go destination personal");
            WaypointManager.get(OWNER).remove("destination");
            changeLevel(server, Level.NETHER, 0.5, 64);
            check(hasNotice(NavigationNotice.MISSING) && !state("crossings").containsKey(OWNER), "removed waypoint cancels continuation");
            WaypointManager.get(OWNER).add("destination", new BlockPos(80, 64, 0), "minecraft:the_nether", "soul");
            changeLevel(server, Level.OVERWORLD, 0.5, -60);
            command(server, "gps go destination personal");
            GpsConfig.getInstance().enableDimensionAssist = false;
            gps.onServerTick(server);
            check(hasNotice(NavigationNotice.STOPPED) && !state("crossings").containsKey(OWNER), "disable cancels pending search");
            GpsConfig.getInstance().enableDimensionAssist = true;
            command(server, "gps go destination personal");
            changeLevel(server, Level.END, 0.5, 64);
            check(!state("crossings").containsKey(OWNER) && !gps.isActive(OWNER), "incompatible dimension cancels continuation");
            changeLevel(server, Level.OVERWORLD, 0.5, -60);
            command(server, "gps go destination personal");
            WaypointManager.get(OWNER).add("local", new BlockPos(40, -60, 0), "minecraft:overworld", "emerald");
            command(server, "gps go local personal");
            check(!state("crossings").containsKey(OWNER), "accepted replacement clears crossing intent");
            gps.clear(OWNER);
            // Move outside all fixture portals. The original estimate remains within world bounds.
            // setPos alone does not load the ground beneath a synthetic player.
            server.overworld().setChunkForced(1000 >> 4, 0, true);
            server.overworld().setBlock(new BlockPos(1000, -61, 0), Blocks.STONE.defaultBlockState(), 2);
            player.setPos(1000.5, -60, 0.5);
            command(server, "gps go destination personal");
            next(4);
        } else if (stage == 4) {
            if (route == null) return;
            check(route.purpose() == Purpose.DIMENSION_APPROACH && route.targetPos().x == 640.5,
                    "no nearby portal falls back to destination projection");
            check(hasNotice(NavigationNotice.ESTIMATE), "fallback explicitly communicated");
            gps.clear(OWNER);
            next(5);
        } else if (stage == 5) {
            // Wait beyond the pathfinder deadline to expose late callbacks from replaced requests.
            if (System.currentTimeMillis() + 50_000 < deadline) return;
            check(!gps.isActive(OWNER) && state("crossings").isEmpty() && state("searches").isEmpty(),
                    "cleared request remains absent after stale callback deadline");
            finish(server, null);
        }
    }

    private void next(int value) { stage = value; deadline = System.currentTimeMillis() + 60_000; }
    private void command(MinecraftServer server, String command) throws Exception {
        ServerVerification.execute(server, command, player.createCommandSourceStack());
    }
    private void changeLevel(MinecraftServer server, net.minecraft.resources.ResourceKey<Level> key, double x, double y) {
        if (!player.teleportTo(server.getLevel(key), x, y, 0.5, java.util.Set.of(), 0, 0, true)) {
            throw new AssertionError("Synthetic player teleport rejected");
        }
    }
    private boolean hasNotice(NavigationNotice notice) {
        return messages.stream().anyMatch(message -> message.getContents() instanceof TranslatableContents content
                && content.getKey().equals(notice.key()));
    }
    private Map<?, ?> state(String name) throws Exception {
        var field = ServerGpsManager.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Map<?, ?>) field.get(ServerGpsManager.getInstance());
    }
    private ServerGpsManager.ActiveRoute route() throws Exception {
        return (ServerGpsManager.ActiveRoute) state("activeRoutes").get(OWNER);
    }
    private void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        checks.add(label);
        System.out.println("LUMENGPS_DIMENSION_VERIFY PASS " + label);
    }
    private void finish(MinecraftServer server, Throwable failure) {
        running = false;
        String result = failure == null ? "PASS " + checks.size() : "FAIL " + failure;
        try { Files.writeString(Path.of("dimension-verification-result.txt"), result + "\n" + String.join("\n", checks)); }
        catch (Exception io) { io.printStackTrace(); }
        if (failure != null) failure.printStackTrace();
        System.out.println("LUMENGPS_DIMENSION_VERIFY " + result);
        ServerGpsManager.getInstance().clear(OWNER);
        server.getPlayerList().getPlayers().remove(player);
        server.getPlayerList().getPlayersByUUID().remove(OWNER);
        WaypointManager.unload(OWNER);
        server.halt(false);
    }
}
