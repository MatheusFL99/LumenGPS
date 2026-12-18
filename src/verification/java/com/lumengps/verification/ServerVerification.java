package com.lumengps.verification;

import com.lumengps.ServerGpsManager;
import com.lumengps.data.GpsConfig;
import com.lumengps.data.ServerWaypointManager;
import com.lumengps.data.WaypointManager;
import com.mojang.authlib.GameProfile;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.level.Level;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/** Real dedicated-server probe, using synthetic players; no client/render assertions. */
public final class ServerVerification implements ModInitializer {
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TARGET = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final List<String> CONFIG_KEYS = List.of("enablePlayerTracking", "intelligentMode", "allowWater",
            "allowLava", "enableDeathWaypoint", "enableLightPillar", "requireCompass", "showHud", "confirmOverwrite", "enableDimensionAssist");
    private final List<String> passed = new ArrayList<>();
    private final Capture output = new Capture();
    private final List<Packet<?>> packets = new ArrayList<>();
    private ServerPlayer player;
    private ServerPlayer target;
    private CommandSourceStack source;
    private long deadline;
    private long trackingRecalculationTime;
    private int stage;
    private boolean running;

    @Override
    public void onInitialize() {
        if (Boolean.getBoolean("lumengps.verification.dimensions")) return;
        // Refuse accidental use in a normal server, even if somebody copies this JAR.
        if (!Boolean.getBoolean("lumengps.verification")) {
            throw new IllegalStateException("Verification requires an isolated test server");
        }
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try {
                start(server);
            } catch (Throwable failure) {
                finish(server, failure);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!running) return;
            try {
                advance(server);
            } catch (Throwable failure) {
                finish(server, failure);
            }
        });
    }

    private void start(MinecraftServer server) throws Exception {
        player = player(server, PLAYER, "LumenProbe", 0.5);
        target = player(server, TARGET, "LumenTarget", 24.5);
        source = player.createCommandSourceStack().withSource(output).withPermission(PermissionSet.NO_PERMISSIONS);
        var personal = WaypointManager.get(PLAYER);
        var global = ServerWaypointManager.getInstance();
        check(personal.getWaypoint("legacy").orElseThrow().pos().equals(new BlockPos(4, -60, 4)), "legacy personal coordinates");
        check(personal.getWaypoint("legacy").orElseThrow().style().equals("soul"), "legacy particle style");
        check(personal.getWaypoint("defaults").orElseThrow().dimension().equals("minecraft:overworld"), "legacy missing-field defaults");
        check(global.getWaypoint("legacyserver").orElseThrow().pos().equals(new BlockPos(8, -60, 8)), "legacy global coordinates");
        check(!GpsConfig.getInstance().showHud && GpsConfig.getInstance().enablePlayerTracking, "existing non-default config preserved");
        if (Boolean.getBoolean("lumengps.verification.restarted")) {
            check(personal.getWaypoint("restartpersonal").isPresent(), "personal persisted across server restart");
            check(global.getWaypoint("restartserver").isPresent(), "global persisted across server restart");
        }
        verifyAuthorization(server);
        command(server, "gps help");
        check(output.contains("/gps follow"), "help registered and replies");
        command(server, "gps add probe");
        check(personal.getWaypoint("probe").orElseThrow().pos().equals(player.blockPosition()), "add current position");
        command(server, "gps addcord \"probe quoted\" 16 -60 0");
        check(personal.getWaypoint("PROBE QUOTED").orElseThrow().pos().equals(new BlockPos(16, -60, 0)), "quoted addcord and case-insensitive lookup");
        command(server, "gps addcord probe 30 -60 0");
        check(personal.getWaypoint("probe").orElseThrow().pos().equals(player.blockPosition()) && output.contains("sobrescrever"), "overwrite prompts without replacing");
        command(server, "gps list");
        check(output.contains("probe quoted") && output.contains("legacyserver"), "list personal and global");
        command(server, "gps remove probe");
        check(personal.getWaypoint("probe").isPresent() && output.contains("Apagar"), "remove waits for confirmation");
        String confirmation = output.messages.stream().flatMap(c -> c.getSiblings().stream())
                .map(c -> c.getStyle().getClickEvent()).filter(ClickEvent.RunCommand.class::isInstance)
                .map(ClickEvent.RunCommand.class::cast).map(ClickEvent.RunCommand::command)
                .filter(c -> c.startsWith("/gps remove_confirm")).findFirst().orElseThrow();
        command(server, confirmation.substring(1));
        check(personal.getWaypoint("probe").isEmpty(), "actual clickable confirmation removes");
        boolean denied = denied(server, "gps server add forbidden");
        check(denied && global.getWaypoint("forbidden").isEmpty(), "global add denied without OP permission");
        opCommand(server, "gps server add globalprobe");
        check(global.getWaypoint("globalprobe").isPresent(), "global add with OP permission");
        opCommand(server, "gps server remove globalprobe");
        check(global.getWaypoint("globalprobe").isPresent(), "global remove waits for confirmation");
        opCommand(server, "gps server remove_confirm globalprobe");
        check(global.getWaypoint("globalprobe").isEmpty(), "global confirmed removal");
        command(server, "gps follow LumenProbe");
        check(output.contains("si mesmo"), "follow rejects self");
        command(server, "gps follow MissingPlayer");
        check(output.contains("offline"), "follow rejects offline target");
        opCommand(server, "gps config set enablePlayerTracking false");
        command(server, "gps follow LumenTarget");
        check(output.contains("desabilitado") && !ServerGpsManager.getInstance().isActive(PLAYER), "disabled tracking blocks follow");
        opCommand(server, "gps config set enablePlayerTracking true");
        GpsConfig.load();
        check(GpsConfig.getInstance().enablePlayerTracking && !GpsConfig.getInstance().showHud, "config save/reload preserves other options");
        personal.add("otherdimension", BlockPos.ZERO, "minecraft:the_nether", "glow");
        command(server, "gps go otherdimension");
        check(output.contains("dimensão diferente") && !ServerGpsManager.getInstance().isActive(PLAYER), "cross-dimension navigation rejected");
        command(server, "gps go \"probe quoted\"");
        running = true;
        deadline = System.currentTimeMillis() + 30_000;
    }

    private void advance(MinecraftServer server) throws Exception {
        if (System.currentTimeMillis() > deadline) throw new AssertionError("Async route timed out at stage " + stage);
        var gps = ServerGpsManager.getInstance();
        if (!gps.isActive(PLAYER)) return;
        if (stage == 0) {
            check(output.contains("Rota calculada"), "go completes real asynchronous pathfinding");
            gps.onServerTick(server);
            gps.onServerTick(server);
            check(packets.stream().anyMatch(ClientboundLevelParticlesPacket.class::isInstance), "server emits route particle packets");
            command(server, "gps clear");
            check(!gps.isActive(PLAYER), "clear removes active route");
            command(server, "gps server list");
            check(output.contains("legacyserver"), "non-OP can list global waypoints");
            command(server, "gps go legacyserver server");
            stage = 1;
            deadline = System.currentTimeMillis() + 30_000;
        } else if (stage == 1) {
            check(output.contains("Rota calculada"), "non-OP can navigate global waypoints");
            command(server, "gps clear");
            command(server, "gps follow LumenTarget");
            stage = 2;
            deadline = System.currentTimeMillis() + 30_000;
        } else if (stage == 2) {
            check(output.contains("Atualizando a cada 5s"), "follow computes tracking route");
            trackingRecalculationTime = trackingRoute().lastRecalcTime();
            target.setPos(40.5, -60, 0.5);
            stage = 3;
            deadline = System.currentTimeMillis() + 30_000;
        } else if (stage == 3) {
            var route = trackingRoute();
            if (route.lastRecalcTime() <= trackingRecalculationTime) return;
            check(System.currentTimeMillis() - trackingRecalculationTime >= 5_000
                    && route.targetPos().equals(target.position()), "follow recalculates after interval for moving target");
            target.setServerLevel(server.getLevel(Level.NETHER));
            gps.onServerTick(server);
            check(!gps.isActive(PLAYER), "tracking cancelled when target changes dimension");
            target.setServerLevel(server.overworld());
            command(server, "gps follow LumenTarget");
            stage = 4;
            deadline = System.currentTimeMillis() + 30_000;
        } else {
            server.getPlayerList().getPlayers().remove(target);
            server.getPlayerList().getPlayersByUUID().remove(TARGET);
            gps.onServerTick(server);
            check(!gps.isActive(PLAYER), "tracking cancelled when target disconnects");
            WaypointManager.get(PLAYER).add("restartpersonal", new BlockPos(12, -60, 12), "minecraft:overworld", "emerald");
            ServerWaypointManager.getInstance().add("restartserver", new BlockPos(20, -60, 20), "minecraft:overworld", "fire");
            WaypointManager.unload(PLAYER);
            check(WaypointManager.get(PLAYER).getWaypoint("restartpersonal").orElseThrow().style().equals("emerald"), "personal unload/reload persistence");
            check(WaypointManager.get(TARGET).getWaypoint("restartpersonal").isEmpty(), "per-player UUID isolation");
            check(Files.readString(Path.of("config/lumengps/server_waypoints.json")).contains("restartserver"), "global JSON saved");
            finish(server, null);
        }
    }

    private void verifyAuthorization(MinecraftServer server) throws Exception {
        // Keep the policy disabled while testing direct commands and the actual OP menu commands.
        opCommand(server, "gps config set enablePlayerTracking false");
        for (String key : CONFIG_KEYS) {
            verifyDeniedConfig(server, "gps config set " + key + " " + !configState().get(key), "direct " + key);
        }
        command(server, "gps follow LumenTarget");
        check(output.contains("desabilitado") && !ServerGpsManager.getInstance().isActive(PLAYER),
                "non-OP cannot reactivate administrator-disabled tracking");

        opCommand(server, "gps config");
        List<String> toggles = menuCommands();
        check(toggles.size() == CONFIG_KEYS.size() && CONFIG_KEYS.stream().allMatch(key -> toggles.stream()
                .anyMatch(c -> c.startsWith("/gps config set " + key + " "))), "OP menu exposes all ten toggles");
        for (String toggle : toggles) verifyDeniedConfig(server, toggle.substring(1), "OP menu command " + toggle);
        command(server, "gps config");
        check(output.contains("Configurações") && !output.contains("[Alternar]") && menuCommands().isEmpty(),
                "non-OP config menu is readable without mutation controls");
        check(output.messages.stream().map(Component::getString).mapToLong(s -> s.lines().filter(l -> l.contains("§7- ")).count()).sum()
                == CONFIG_KEYS.size(), "non-OP config menu shows all ten current values");

        for (String key : CONFIG_KEYS) {
            Map<String, Boolean> before = configState();
            Map<String, Boolean> expected = new LinkedHashMap<>(before);
            expected.put(key, !before.get(key));
            opCommand(server, "gps config set " + key + " " + expected.get(key));
            GpsConfig.load();
            check(configState().equals(expected), "OP changes/saves/reloads " + key + " without resetting other fields");
            opCommand(server, "gps config set " + key + " " + before.get(key));
        }

        var global = ServerWaypointManager.getInstance();
        global.add("adminseed", new BlockPos(32, -60, 0), "minecraft:overworld", "fire");
        List<String> adminCommands = List.of("gps server add forbidden", "gps server addcord forbiddencords 40 -60 0",
                "gps server add_overwrite adminseed 48 -60 0 \"minecraft:overworld\" soul",
                "gps server remove adminseed", "gps server remove_confirm adminseed", "gps server add_overwrite_cancel adminseed");
        for (String admin : adminCommands) {
            var before = globalState();
            byte[] bytes = Files.readAllBytes(Path.of("config/lumengps/server_waypoints.json"));
            boolean denied = denied(server, admin);
            check(denied && globalState().equals(before)
                    && Arrays.equals(bytes, Files.readAllBytes(Path.of("config/lumengps/server_waypoints.json"))),
                    "non-OP denied without global memory/file mutation: " + admin);
        }
        opCommand(server, "gps config set enablePlayerTracking true");
    }

    private void verifyDeniedConfig(MinecraftServer server, String command, String label) throws Exception {
        var before = configState();
        Path file = Path.of("config/lumengps.json");
        byte[] bytes = Files.readAllBytes(file);
        boolean denied = denied(server, command);
        boolean memoryUnchanged = configState().equals(before);
        byte[] after = Files.readAllBytes(file);
        boolean fileUnchanged = Arrays.equals(bytes, after);
        System.out.println("LUMENGPS_VERIFY CONFIG_ATTEMPT " + label + " denied=" + denied
                + " memoryUnchanged=" + memoryUnchanged + " fileUnchanged=" + fileUnchanged
                + " beforeSha256=" + sha256(bytes) + " afterSha256=" + sha256(after));
        check(denied && memoryUnchanged && fileUnchanged, "non-OP config denied without memory/file mutation: " + label);
    }

    private boolean denied(MinecraftServer server, String command) throws Exception {
        try {
            execute(server, command, source.withPermission(PermissionSet.NO_PERMISSIONS));
            return false;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException expected) {
            return true;
        }
    }

    private Map<String, Boolean> configState() {
        var c = GpsConfig.getInstance();
        return Map.of("intelligentMode", c.intelligentMode, "allowWater", c.allowWater, "allowLava", c.allowLava,
                "enableDeathWaypoint", c.enableDeathWaypoint, "enableLightPillar", c.enableLightPillar,
                "requireCompass", c.requireCompass, "showHud", c.showHud, "confirmOverwrite", c.confirmOverwrite,
                "enablePlayerTracking", c.enablePlayerTracking, "enableDimensionAssist", c.enableDimensionAssist);
    }

    private Map<String, com.lumengps.data.Waypoint> globalState() {
        var manager = ServerWaypointManager.getInstance();
        Map<String, com.lumengps.data.Waypoint> result = new LinkedHashMap<>();
        manager.listNames().forEach(name -> result.put(name, manager.getWaypoint(name).orElseThrow()));
        return result;
    }

    private List<String> menuCommands() {
        return output.messages.stream().flatMap(ServerVerification::components).map(c -> c.getStyle().getClickEvent())
                .filter(ClickEvent.RunCommand.class::isInstance).map(ClickEvent.RunCommand.class::cast)
                .map(ClickEvent.RunCommand::command).toList();
    }

    private static Stream<Component> components(Component component) {
        return Stream.concat(Stream.of(component), component.getSiblings().stream().flatMap(ServerVerification::components));
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private ServerGpsManager.ActiveRoute trackingRoute() throws Exception {
        // Read-only instrumentation of the test server; no production accessor or clock override.
        var field = ServerGpsManager.class.getDeclaredField("activeRoutes");
        field.setAccessible(true);
        return (ServerGpsManager.ActiveRoute) ((Map<?, ?>) field.get(ServerGpsManager.getInstance())).get(PLAYER);
    }

    private ServerPlayer player(MinecraftServer server, UUID id, String name, double x) {
        var profile = new GameProfile(id, name);
        var player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        player.setPos(x, -60, 0.5);
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) { packets.add(packet); }
        };
        server.getPlayerList().getPlayers().add(player);
        server.getPlayerList().getPlayersByUUID().put(id, player);
        return player;
    }

    static void execute(MinecraftServer server, String command, CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        // Keep syntax and permission failures observable by the negative tests.
        server.getCommands().parseBox().parse(command, ParseContext.of(source))
                .unpack().executeAll(source, (context, success, result) -> {});
    }

    private void command(MinecraftServer server, String command) throws Exception {
        output.messages.clear();
        execute(server, command, source);
    }

    private void opCommand(MinecraftServer server, String command) throws Exception {
        output.messages.clear();
        execute(server, command, source.withPermission(PermissionSet.ALL_PERMISSIONS));
    }

    private void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
        passed.add(name);
        System.out.println("LUMENGPS_VERIFY PASS " + name);
    }

    private void finish(MinecraftServer server, Throwable failure) {
        running = false;
        for (UUID id : List.of(PLAYER, TARGET)) {
            server.getPlayerList().getPlayers().removeIf(p -> p.getUUID().equals(id));
            server.getPlayerList().getPlayersByUUID().remove(id);
            ServerGpsManager.getInstance().clear(id);
            WaypointManager.unload(id);
        }
        try {
            String result = failure == null ? "PASS " + passed.size() : "FAIL " + failure;
            Files.writeString(Path.of("verification-result.txt"), result + "\n" + String.join("\n", passed) + "\n");
            System.out.println("LUMENGPS_VERIFY " + result);
        } catch (Exception ioFailure) {
            ioFailure.printStackTrace();
        }
        if (failure != null) failure.printStackTrace();
        server.halt(false);
    }

    private static final class Capture implements CommandSource {
        private final List<Component> messages = new ArrayList<>();
        public void sendSystemMessage(Component message) { messages.add(message); }
        public boolean acceptsSuccess() { return true; }
        public boolean acceptsFailure() { return true; }
        public boolean shouldInformAdmins() { return false; }
        private boolean contains(String text) { return messages.stream().anyMatch(c -> c.getString().contains(text)); }
    }
}
