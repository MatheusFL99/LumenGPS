package com.lumengps.verification;

import com.lumengps.LumenGPS;
import com.lumengps.ServerGpsManager;
import com.lumengps.data.GpsConfig;
import com.lumengps.data.ServerWaypointManager;
import com.lumengps.data.WaypointManager;
import com.lumengps.navigation.DimensionNavigation.Purpose;
import com.lumengps.pathfinding.PathResult;
import com.lumengps.pathfinding.BuildGuidance;
import com.mojang.authlib.GameProfile;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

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
            "allowLava", "enableDeathWaypoint", "enableLightPillar", "requireCompass", "showHud", "confirmOverwrite", "enableDimensionAssist",
            "allowBuildHints");
    private final List<String> passed = new ArrayList<>();
    private final Capture output = new Capture();
    private final List<Packet<?>> packets = new ArrayList<>();
    private final List<Packet<?>> observerPackets = new ArrayList<>();
    private final List<Component> received = new ArrayList<>();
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
        com.lumengps.pathfinding.TerrainVerification.verify();
        check(true, "terrain courses passed");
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
        check(!output.contains("/gps config set") && !output.contains("/gps server add"), "non-OP help hides admin actions");
        opCommand(server, "gps help");
        check(output.contains("/gps config set") && output.contains("/gps server add"), "OP help documents admin actions");
        command(server, "gps add \" \"");
        check(output.hasKey("invalid_name") && personal.getWaypoint(" ").isEmpty(), "blank names rejected");
        command(server, "gps addcord outside 1 999 1");
        check(output.hasKey("invalid_destination") && personal.getWaypoint("outside").isEmpty(), "invalid coordinates rejected");
        command(server, "gps go legacy unknown");
        check(output.hasKey("invalid_scope"), "invalid scope rejected");
        command(server, "gps remove unknown");
        check(menuCommands().isEmpty() && output.hasKey("no_waypoint_found"), "missing waypoint has no delete button");
        opCommand(server, "gps config set requireCompass true");
        for (String action : List.of("go legacy", "legacy", "follow LumenTarget")) {
            command(server, "gps " + action);
            check(output.hasKey("compass_required"), "compass required for " + action);
        }
        for (var hand : InteractionHand.values()) {
            player.setItemInHand(hand, new ItemStack(Items.COMPASS));
            command(server, "gps legacy");
            check(output.hasKey("calculating_route"), "compass accepted in " + hand);
            command(server, "gps clear");
            player.setItemInHand(hand, ItemStack.EMPTY);
        }
        opCommand(server, "gps config set requireCompass false");
        personal.add("legacyserver", BlockPos.ZERO, "minecraft:overworld", "end");
        command(server, "gps legacyserver");
        check(menuCommands().containsAll(List.of("/gps go legacyserver personal", "/gps go legacyserver server")), "shortcut resolves scopes explicitly");
        command(server, "gps share legacyserver");
        check(menuCommands().containsAll(List.of("/gps share legacyserver personal", "/gps share legacyserver server")), "share resolves scopes explicitly");
        received.clear();
        command(server, "gps share legacyserver server");
        String add = received.stream().flatMap(ServerVerification::components)
                .map(c -> c.getStyle().getClickEvent()).filter(ClickEvent.RunCommand.class::isInstance)
                .map(ClickEvent.RunCommand.class::cast).map(ClickEvent.RunCommand::command)
                .filter(c -> c.startsWith("/gps import ")).findFirst().orElseThrow();
        var recipient = WaypointManager.get(TARGET);
        recipient.add("legacyserver", BlockPos.ZERO, "minecraft:overworld", "soul");
        var recipientSource = target.createCommandSourceStack().withSource(output).withPermission(PermissionSet.NO_PERMISSIONS);
        output.messages.clear();
        execute(server, add.substring(1), recipientSource);
        check(output.hasKey("add_overwrite_prompt") && recipient.getWaypoint("legacyserver").orElseThrow().style().equals("soul"),
                "shared Add button protects existing waypoint");
        execute(server, menuCommands().stream().filter(c -> c.startsWith("/gps add_overwrite ")).findFirst().orElseThrow().substring(1), recipientSource);
        check(recipient.getWaypoint("legacyserver").equals(global.getWaypoint("legacyserver"))
                && personal.getWaypoint("legacyserver").orElseThrow().style().equals("end"), "confirmed import preserves coordinates, dimension, style and sender data");
        personal.remove("legacyserver");
        command(server, "gps add probe");
        check(personal.getWaypoint("probe").orElseThrow().pos().equals(player.blockPosition()), "add current position");
        command(server, "gps addcord \"probe quoted\" 16 -60 0");
        check(personal.getWaypoint("PROBE QUOTED").orElseThrow().pos().equals(new BlockPos(16, -60, 0)), "quoted addcord and case-insensitive lookup");
        command(server, "gps addcord probe 30 -60 0");
        check(personal.getWaypoint("probe").orElseThrow().pos().equals(player.blockPosition()) && output.hasKey("add_overwrite_prompt"), "overwrite prompts without replacing");
        command(server, "gps list");
        check(output.contains("probe quoted") && output.contains("legacyserver"), "list personal and global");
        command(server, "gps remove probe");
        check(personal.getWaypoint("probe").isPresent() && output.hasKey("remove_confirm_prompt"), "remove waits for confirmation");
        String confirmation = output.messages.stream().flatMap(ServerVerification::components)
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
        check(output.hasKey("follow.self_track"), "follow rejects self");
        command(server, "gps follow MissingPlayer");
        check(output.hasKey("follow.not_found"), "follow rejects offline target");
        opCommand(server, "gps config set enablePlayerTracking false");
        command(server, "gps follow LumenTarget");
        check(output.hasKey("follow.disabled") && !ServerGpsManager.getInstance().isActive(PLAYER), "disabled tracking blocks follow");
        opCommand(server, "gps config set enablePlayerTracking true");
        GpsConfig.load();
        check(GpsConfig.getInstance().enablePlayerTracking && !GpsConfig.getInstance().showHud, "config save/reload preserves other options");
        personal.add("otherdimension", BlockPos.ZERO, "minecraft:the_nether", "glow");
        command(server, "gps go otherdimension");
        check(output.hasKey("dimension_assist.disabled") && !ServerGpsManager.getInstance().isActive(PLAYER), "cross-dimension navigation rejected");
        // Synthetic connections do not create player chunk tickets.
        for (int x = 0; x <= 2; x++) server.overworld().setChunkForced(x, 0, true);
        for (int y = -60; y <= -59; y++) {
            server.overworld().setBlock(new BlockPos(6, y, 0), Blocks.STONE.defaultBlockState(), 2);
        }
        check(server.overworld().getBlockState(new BlockPos(6, -60, 0)).is(Blocks.STONE), "wall fixture installed");
        // A raised road in the loaded chunk, with two missing floor blocks.
        for (int x = 0; x <= 14; x++) {
            server.overworld().setBlock(new BlockPos(x, -49, 4),
                    (x == 2 || x == 3 ? Blocks.AIR : Blocks.STONE).defaultBlockState(), 2);
        }
        player.setPos(0.5, -48, 4.5);
        player.getInventory().setItem(10, new ItemStack(Items.SAND, 16));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_SLAB, 16));
        check(BuildGuidance.available(player) == 0, "falling and partial blocks excluded");
        player.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.OAK_PLANKS));
        check(BuildGuidance.available(player) == 2, "backpack and offhand count once");
        command(server, "gps config buildHints false");
        check(BuildGuidance.available(player) == 0 && LumenGPS.wantsBuildHints(target)
                && menuCommands().equals(List.of("/gps config buildHints true")), "opt-out affects only the requesting player");
        opCommand(server, "gps config set allowBuildHints false");
        command(server, "gps config buildHints true");
        check(output.hasKey("config.buildHintsBlocked") && !LumenGPS.wantsBuildHints(player),
                "server ban rejects a stale personal toggle");
        command(server, "gps config");
        check(output.hasKey("config.buildHintsBlocked") && menuCommands().isEmpty(), "blocked menu has no personal action");
        opCommand(server, "gps config set allowBuildHints true");
        check(BuildGuidance.available(player) == 0, "lifting a ban preserves opt-out");
        command(server, "gps config buildHints true");
        check(BuildGuidance.available(player) == 2, "player can enable hints again");
        personal.add("bridge", new BlockPos(6, -48, 4), "minecraft:overworld", "glow");
        personal.add("bridgefar", new BlockPos(14, -48, 4), "minecraft:overworld", "glow");
        packets.clear();
        observerPackets.clear();
        command(server, "gps go bridgefar");
        stage = -9;
        running = true;
        deadline = System.currentTimeMillis() + 30_000;
    }

    private void startContinuation() {
        packets.clear();
        // An exhausted walking leg is not an arrival. Observe the next leg through
        // outgoing particles and the HUD without inspecting the stored path.
        var gps = ServerGpsManager.getInstance();
        GpsConfig.getInstance().showHud = true;
        player.setOnGround(true);
        gps.setRoute(gps.beginRequest(player), player,
                new PathResult(List.of(player.position().add(0, 1, 0)), false, true),
                "continuation", new Vec3(16.5, -60, 0.5), false, "glow", Purpose.WAYPOINT);
        stage = -1;
        deadline = System.currentTimeMillis() + 30_000;
    }

    private static List<ClientboundLevelParticlesPacket> outlines(List<Packet<?>> source) {
        return source.stream().filter(ClientboundLevelParticlesPacket.class::isInstance)
                .map(ClientboundLevelParticlesPacket.class::cast)
                .filter(p -> p.particle() instanceof DustParticleOptions).toList();
    }

    private void advance(MinecraftServer server) throws Exception {
        if (System.currentTimeMillis() > deadline) throw new AssertionError("Async route timed out at stage " + stage);
        var gps = ServerGpsManager.getInstance();
        if (stage == -2) {
            if (gps.isActive(PLAYER)) return;
            check(outlines(packets).isEmpty(), "completed bridge stops hints and allows arrival");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setPos(0.5, -60, 0.5);
            startContinuation();
            return;
        }
        if (!gps.isActive(PLAYER)) return;
        if (stage == -9) {
            if (outlines(packets).isEmpty()) return;
            opCommand(server, "gps config set allowBuildHints false");
            packets.clear();
            stage++;
            return;
        }
        if (stage == -8) {
            if (trackingRoute().guidance().pending()) return;
            check(outlines(packets).isEmpty() && BuildGuidance.available(player) == 0 && LumenGPS.wantsBuildHints(player),
                    "server ban replans active route without outlines or loss of preference");
            opCommand(server, "gps config set allowBuildHints true");
            player.setOnGround(true);
            stage++;
            return;
        }
        if (stage == -7) {
            player.setOnGround(true);
            if (outlines(packets).isEmpty()) return;
            player.getInventory().setItem(10, ItemStack.EMPTY);
            packets.clear();
            stage++;
            return;
        }
        if (stage == -6) {
            if (trackingRoute().guidance().pending()) return;
            check(outlines(packets).isEmpty() && trackingRoute().route().stream().anyMatch(p -> p.y > -45),
                    "losing material suppresses hints and replans without a bridge");
            player.getInventory().setItem(10, new ItemStack(Items.COBBLESTONE));
            stage++;
            return;
        }
        if (stage == -5) {
            player.setOnGround(true);
            if (outlines(packets).isEmpty()) return;
            check(trackingRoute().guidance().pending(), "restocking enables a bridge on the active route");
            packets.clear();
            command(server, "gps go bridge");
            stage++;
            return;
        }
        if (stage == -4 || stage == -3) {
            var dust = outlines(packets);
            if (dust.isEmpty()) return;
            int x = stage == -4 ? 2 : 3;
            check(dust.size() == 44 && dust.stream().allMatch(p -> p.x() >= x && p.x() <= x + 1
                            && p.y() >= -49 && p.y() <= -48 && p.z() >= 4 && p.z() <= 5)
                            && outlines(observerPackets).isEmpty(),
                    "private outline for next floor block " + x + " even within arrival radius");
            BlockPos missing = new BlockPos(x, -49, 4);
            check(server.overworld().getBlockState(missing).isAir() && BuildGuidance.available(player) == 4 - x,
                    "guidance does not place or consume block " + x);
            server.overworld().setBlock(missing, Blocks.COBBLESTONE.defaultBlockState(), 2);
            if (stage == -4) player.getInventory().setItem(10, ItemStack.EMPTY);
            else player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            packets.clear();
            stage++;
            return;
        }
        if (stage == -1) {
            player.setOnGround(true);
            boolean resumed = packets.stream().filter(ClientboundLevelParticlesPacket.class::isInstance)
                    .map(ClientboundLevelParticlesPacket.class::cast).anyMatch(p -> p.x() > 10 && p.y() == -59);
            if (!resumed) return;
            check(packets.stream().filter(ClientboundSetActionBarTextPacket.class::isInstance)
                    .map(ClientboundSetActionBarTextPacket.class::cast).map(p -> p.text().getString())
                    .anyMatch(s -> s.startsWith("§e16 m") && s.endsWith("continuation")),
                    "exhausted walking leg renews ground particles with original destination on HUD");
            GpsConfig.getInstance().showHud = false;
            packets.clear();
            command(server, "gps go \"probe quoted\"");
            stage = 0;
            deadline = System.currentTimeMillis() + 30_000;
        } else if (stage == 0) {
            check(output.hasKey("route_found"), "go completes real asynchronous pathfinding");
            check(!output.hasKey("route_blocked_fallback") && trackingRoute().route().stream().anyMatch(p -> p.x == 6.5 && p.z != 0.5),
                    "route detours around newly built wall in loaded chunk");
            check(trackingRoute().targetPos().y == -60 && trackingRoute().targetPos().x == 16.5, "arrival uses waypoint, not last particle");
            gps.onServerTick(server);
            gps.onServerTick(server);
            check(packets.stream().anyMatch(ClientboundLevelParticlesPacket.class::isInstance), "server emits route particle packets");
            check(packets.stream().noneMatch(ClientboundSetActionBarTextPacket.class::isInstance), "disabled HUD stays hidden");
            GpsConfig.getInstance().showHud = true;
            gps.onServerTick(server);
            check(packets.stream().filter(ClientboundSetActionBarTextPacket.class::isInstance)
                    .map(ClientboundSetActionBarTextPacket.class::cast).map(packet -> packet.text().getString())
                    .anyMatch(text -> text.startsWith("§e16 m") && text.endsWith("probe quoted")),
                    "action bar puts distance before the trail and shows the waypoint name");
            var points = trackingRoute().route();
            int beforeSkip = points.size();
            player.setPos(0.5, -58, 0.5);
            packets.clear();
            gps.onServerTick(server);
            gps.onServerTick(server);
            var particles = packets.stream().filter(ClientboundLevelParticlesPacket.class::isInstance)
                    .map(ClientboundLevelParticlesPacket.class::cast).toList();
            check(!particles.isEmpty() && particles.stream().allMatch(p ->
                    player.position().distanceToSqr(p.x(), p.y(), p.z()) >= 16.0),
                    "distant waypoint on another level keeps particles away from HUD");
            var nearGlow = particles.stream().map(p -> new Vec3(p.x(), p.y(), p.z()))
                    .filter(p -> player.position().distanceToSqr(p) < 100).toList();
            check(nearGlow.size() >= 2 && java.util.stream.IntStream.range(1, nearGlow.size())
                            .allMatch(i -> nearGlow.get(i - 1).distanceToSqr(nearGlow.get(i)) >= 2.25),
                    "nearby glow trail remains visible with reduced density");
            player.setPos(8.5, -57, 0.5);
            gps.onServerTick(server);
            check(points.size() == beforeSkip, "parallel floor does not consume the trail below");
            player.setPos(8.5, -60, 0.5);
            gps.onServerTick(server);
            check(!points.isEmpty() && points.size() < beforeSkip && points.getFirst().x > 8.5,
                    "walking past a missed point resumes trimming the trail");
            points.clear();
            points.add(player.position().add(2.5, 2, 0));
            for (int yaw : List.of(0, -90, -180)) {
                player.setYRot(yaw);
                packets.clear();
                gps.onServerTick(server);
                gps.onServerTick(server);
                String hint = yaw == 0 ? "←" : yaw == -90 ? "↑" : "→";
                check(packets.stream().filter(ClientboundSetActionBarTextPacket.class::isInstance)
                                .map(ClientboundSetActionBarTextPacket.class::cast)
                                .anyMatch(p -> p.text().getString().contains("§6" + hint)),
                        "HUD points to nearby step relative to yaw " + yaw);
                check(packets.stream().anyMatch(ClientboundLevelParticlesPacket.class::isInstance),
                        "uphill step visible inside HUD clearance at yaw " + yaw);
            }
            player.setYRot(0);
            player.setPos(0.5, -60, 0.5);
            GpsConfig.getInstance().showHud = false;
            command(server, "gps clear");
            check(!gps.isActive(PLAYER), "clear removes active route");
            command(server, "gps server list");
            check(output.contains("legacyserver"), "non-OP can list global waypoints");
            command(server, "gps go legacyserver server");
            stage = 1;
            deadline = System.currentTimeMillis() + 30_000;
        } else if (stage == 1) {
            check(output.hasKey("route_found"), "non-OP can navigate global waypoints");
            GpsConfig.getInstance().showHud = true;
            for (int offset : List.of(-5, 5)) {
                player.setPos(8.5, -60 + offset, 8.5);
                packets.clear();
                gps.onServerTick(server);
                check(gps.isActive(PLAYER) && packets.stream().filter(ClientboundSetActionBarTextPacket.class::isInstance)
                        .map(ClientboundSetActionBarTextPacket.class::cast)
                        .anyMatch(p -> p.text().getString().contains(offset < 0 ? "↑5 m" : "↓5 m")),
                        "separate floors keep route active and show vertical distance " + offset);
            }
            GpsConfig.getInstance().showHud = false;
            player.setPos(8.5, -60, 8.5);
            gps.onServerTick(server);
            check(!gps.isActive(PLAYER), "arrival ends global route");
            player.setPos(0.5, -60, 0.5);
            command(server, "gps follow LumenTarget");
            stage = 2;
            deadline = System.currentTimeMillis() + 30_000;
        } else if (stage == 2) {
            check(output.hasKey("follow.started"), "follow computes tracking route");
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
        } else if (stage == 4) {
            opCommand(server, "gps config set enablePlayerTracking false");
            gps.onServerTick(server);
            check(!gps.isActive(PLAYER), "disabling tracking stops active follow");
            opCommand(server, "gps config set enablePlayerTracking true");
            command(server, "gps follow LumenTarget");
            stage = 5;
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
        check(output.hasKey("follow.disabled") && !ServerGpsManager.getInstance().isActive(PLAYER),
                "non-OP cannot reactivate administrator-disabled tracking");

        opCommand(server, "gps config");
        List<String> toggles = menuCommands().stream().filter(c -> c.startsWith("/gps config set ")).toList();
        check(toggles.size() == CONFIG_KEYS.size() && CONFIG_KEYS.stream().allMatch(key -> toggles.stream()
                .anyMatch(c -> c.startsWith("/gps config set " + key + " "))), "OP menu exposes all server toggles");
        for (String toggle : toggles) verifyDeniedConfig(server, toggle.substring(1), "OP menu command " + toggle);
        command(server, "gps config");
        check(output.hasKey("config.header") && menuCommands().equals(List.of("/gps config buildHints false")),
                "non-OP config menu allows only the personal toggle, enabled by default");
        check(output.messages.stream().map(Component::getString).mapToLong(s -> s.lines().filter(l -> l.contains("§7- ")).count()).sum()
                == CONFIG_KEYS.size(), "non-OP config menu shows all shared values");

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
        var state = new LinkedHashMap<>(Map.of("intelligentMode", c.intelligentMode, "allowWater", c.allowWater, "allowLava", c.allowLava,
                "enableDeathWaypoint", c.enableDeathWaypoint, "enableLightPillar", c.enableLightPillar,
                "requireCompass", c.requireCompass, "showHud", c.showHud, "confirmOverwrite", c.confirmOverwrite,
                "enablePlayerTracking", c.enablePlayerTracking, "enableDimensionAssist", c.enableDimensionAssist));
        state.put("allowBuildHints", c.allowBuildHints);
        return state;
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
        var player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault()) {
            @Override public void sendSystemMessage(Component message, boolean overlay) {
                if (getUUID().equals(TARGET) && !overlay) received.add(message);
            }
        };
        player.setPos(x, -60, 0.5);
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) {
                packets.add(packet);
                if (id.equals(TARGET)) observerPackets.add(packet);
            }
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
        if (!condition) throw new AssertionError(name + " output=" + output.messages);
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
        private boolean hasKey(String suffix) {
            return messages.stream().flatMap(ServerVerification::components)
                    .anyMatch(c -> c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                            && text.getKey().equals("lumengps.command." + suffix));
        }
        private boolean contains(String text) { return messages.stream().anyMatch(c -> c.getString().contains(text)); }
    }
}
