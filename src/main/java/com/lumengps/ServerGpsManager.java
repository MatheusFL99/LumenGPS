package com.lumengps;

import com.lumengps.data.GpsConfig;
import com.lumengps.pathfinding.Pathfinder;
import com.lumengps.navigation.DimensionNavigation.Purpose;
import com.lumengps.navigation.NavigationNotice;
import com.lumengps.navigation.NavigationRequests;
import com.lumengps.navigation.NavigationRequests.Ticket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side GPS manager that handles routes and particles for multiple players.
 */
public final class ServerGpsManager {

    private static final ServerGpsManager INSTANCE = new ServerGpsManager();

    public static ServerGpsManager getInstance() {
        return INSTANCE;
    }

    private static final double RENDER_RADIUS = 30.0;
    private static final int TICK_INTERVAL = 2;
    private static final double WAYPOINT_SNAP_DISTANCE = 2.5;
    private static final long RECALC_INTERVAL_MS = 5_000;

    public record ActiveRoute(List<Vec3> route, String targetName, Vec3 targetPos, boolean isElytra, String style,
                              UUID trackedPlayerUUID, long lastRecalcTime, Ticket request, Purpose purpose) {}

    private final Map<UUID, ActiveRoute> activeRoutes = new ConcurrentHashMap<>();
    private final NavigationRequests requests = new NavigationRequests();
    private final Map<UUID, Ticket> recalculating = new HashMap<>();
    private int tickCounter = 0;

    private ServerGpsManager() {}

    public Ticket beginRequest(ServerPlayer player) {
        UUID playerId = player.getUUID();
        clear(playerId);
        return requests.begin(playerId, player.level().dimension().identifier().toString());
    }

    public boolean isCurrent(Ticket ticket, ServerPlayer player) {
        return ticket != null && ticket.playerId().equals(player.getUUID())
                && ((ServerLevel) player.level()).getServer().getPlayerList().getPlayer(player.getUUID()) == player
                && requests.isCurrent(ticket, player.level().dimension().identifier().toString());
    }

    public void setRoute(Ticket ticket, ServerPlayer player, List<Vec3> route, String targetName,
                         Vec3 targetPos, boolean isElytra, String style, Purpose purpose) {
        if (!isCurrent(ticket, player)) return;
        UUID playerId = ticket.playerId();
        if (route.isEmpty()) {
            clear(playerId);
        } else {
            activeRoutes.put(playerId, new ActiveRoute(new ArrayList<>(route), targetName, targetPos, isElytra, style,
                    null, 0, ticket, purpose));
        }
    }

    public void setTrackingRoute(Ticket ticket, ServerPlayer player, List<Vec3> route, String targetName,
                                 Vec3 targetPos, String style, UUID trackedPlayerUUID) {
        if (!isCurrent(ticket, player)) return;
        UUID playerId = ticket.playerId();
        if (route.isEmpty()) {
            clear(playerId);
        } else {
            activeRoutes.put(playerId, new ActiveRoute(new ArrayList<>(route), targetName, targetPos, false, style,
                    trackedPlayerUUID, System.currentTimeMillis(), ticket, Purpose.WAYPOINT));
        }
    }

    public void clear(UUID playerId) {
        requests.invalidate(playerId);
        recalculating.remove(playerId);
        activeRoutes.remove(playerId);
    }

    public void clearAll() {
        requests.clearAll();
        recalculating.clear();
        activeRoutes.clear();
    }

    public void onDimensionChanged(ServerPlayer player) {
        boolean hadRequest = requests.invalidate(player.getUUID());
        clear(player.getUUID());
        if (hadRequest) player.sendSystemMessage(notice(NavigationNotice.DIMENSION_CHANGED));
    }

    private static Component notice(NavigationNotice notice, Object... args) {
        return Component.translatableWithFallback(notice.key(), notice.fallback(), args);
    }

    public boolean isActive(UUID playerId) {
        return activeRoutes.containsKey(playerId);
    }

    public void onServerTick(MinecraftServer server) {
        if (activeRoutes.isEmpty()) return;

        tickCounter++;
        boolean shouldSpawnParticles = tickCounter >= TICK_INTERVAL;
        if (shouldSpawnParticles) {
            tickCounter = 0;
        }

        Iterator<Map.Entry<UUID, ActiveRoute>> it = activeRoutes.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveRoute> entry = it.next();
            UUID playerId = entry.getKey();
            ActiveRoute routeData = entry.getValue();

            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player == null) {
                clear(playerId);
                continue;
            }
            if (!isCurrent(routeData.request(), player)) {
                onDimensionChanged(player);
                continue;
            }
            if (!routeData.purpose().canContinue(GpsConfig.getInstance().enableDimensionAssist)) {
                clear(playerId);
                player.sendSystemMessage(notice(NavigationNotice.STOPPED));
                continue;
            }

            ServerLevel world = (ServerLevel) player.level();
            Vec3 playerPos = player.position();

            // Handle player-tracking routes
            if (routeData.trackedPlayerUUID() != null) {
                ServerPlayer trackedPlayer = server.getPlayerList().getPlayer(routeData.trackedPlayerUUID());

                // Tracked player went offline
                if (trackedPlayer == null) {
                    player.sendSystemMessage(Component.literal("§b[LumenGPS]§r Jogador '" + routeData.targetName() + "' ficou offline. Rota cancelada."));
                    clear(playerId);
                    continue;
                }

                // Tracked player changed dimension
                if (!trackedPlayer.level().dimension().equals(player.level().dimension())) {
                    player.sendSystemMessage(Component.literal("§b[LumenGPS]§r Jogador '" + routeData.targetName() + "' mudou de dimensão. Rota cancelada."));
                    clear(playerId);
                    continue;
                }

                // Update target position to tracked player's current position
                Vec3 newTargetPos = trackedPlayer.position();

                // Recalculate path every 5 seconds
                long now = System.currentTimeMillis();
                if (now - routeData.lastRecalcTime() >= RECALC_INTERVAL_MS && !recalculating.containsKey(playerId)) {
                    Vec3 finalTargetPos = newTargetPos;
                    Ticket ticket = routeData.request();
                    recalculating.put(playerId, ticket);
                    Pathfinder.computeAsync(
                        world,
                        player.blockPosition(),
                        trackedPlayer.blockPosition(),
                        false,
                        result -> {
                            recalculating.remove(playerId, ticket);
                            if (!isCurrent(ticket, player)) return;
                            ServerPlayer currentTarget = server.getPlayerList().getPlayer(routeData.trackedPlayerUUID());
                            if (currentTarget != trackedPlayer || !currentTarget.level().dimension().equals(player.level().dimension())) {
                                clear(playerId);
                                return;
                            }
                            if (!result.points().isEmpty()) {
                                activeRoutes.put(playerId, new ActiveRoute(
                                    new ArrayList<>(result.points()),
                                    routeData.targetName(),
                                    finalTargetPos,
                                    false,
                                    routeData.style(),
                                    routeData.trackedPlayerUUID(),
                                    System.currentTimeMillis(), ticket, Purpose.WAYPOINT
                                ));
                            }
                        }
                    );
                } else {
                    // Update targetPos even without recalc for accurate arrival/HUD
                    activeRoutes.put(playerId, new ActiveRoute(
                        routeData.route(),
                        routeData.targetName(),
                        newTargetPos,
                        false,
                        routeData.style(),
                        routeData.trackedPlayerUUID(),
                        routeData.lastRecalcTime(), routeData.request(), routeData.purpose()
                    ));
                }

                // Use updated targetPos for arrival check
                Vec3 targetPos = newTargetPos;

                // 1. Check Arrival (closer radius for tracking: 3 blocks)
                if (playerPos.distanceToSqr(targetPos) <= 9.0) {
                    player.sendSystemMessage(Component.literal("§b[LumenGPS]§r §aVocê alcançou " + routeData.targetName() + "!§r"));
                    world.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.0f);
                    clear(playerId);
                    continue;
                }

                // 2. HUD / Actionbar
                if (GpsConfig.getInstance().showHud) {
                    int dist = (int) Math.round(Math.sqrt(playerPos.distanceToSqr(targetPos)));
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(Component.literal("§bLumenGPS: §e" + dist + "m §7(" + routeData.targetName() + " - seguindo)")));
                }

                // 3. Advance route
                advanceRoute(player, routeData.route());

                // 4. Spawn Particles
                if (shouldSpawnParticles) {
                    SimpleParticleType pt = switch (routeData.style()) {
                        case "fire" -> ParticleTypes.FLAME;
                        case "soul" -> ParticleTypes.SOUL_FIRE_FLAME;
                        case "end" -> ParticleTypes.END_ROD;
                        case "emerald" -> ParticleTypes.HAPPY_VILLAGER;
                        default -> ParticleTypes.GLOW;
                    };

                    double radiusSq = RENDER_RADIUS * RENDER_RADIUS;
                    for (Vec3 point : routeData.route()) {
                        if (playerPos.distanceToSqr(point) > radiusSq) continue;
                        world.sendParticles(player, pt, true, true, point.x, point.y, point.z, 1, 0.0, pt == ParticleTypes.GLOW ? 0.02 : 0.0, 0.0, 0.0);
                    }
                }

                continue;
            }

            Vec3 targetPos = routeData.targetPos();

            // 1. Check Arrival
            if (targetPos != null && playerPos.distanceToSqr(targetPos) <= 49.0) { // 7 blocks radius
                if (routeData.purpose().isFinalDestination()) {
                    player.sendSystemMessage(Component.literal("§b[LumenGPS]§r §aVocê chegou ao seu destino!§r"));
                    world.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.0f);
                } else {
                    player.sendSystemMessage(notice(NavigationNotice.ARRIVED, routeData.targetName()));
                }
                clear(playerId);
                continue;
            }

            // 2. HUD / Actionbar
            if (GpsConfig.getInstance().showHud && targetPos != null) {
                int dist = (int) Math.round(Math.sqrt(playerPos.distanceToSqr(targetPos)));
                Component hud = routeData.purpose().isFinalDestination()
                        ? Component.literal("§bLumenGPS: §e" + dist + "m §7(" + routeData.targetName() + ")")
                        : notice(NavigationNotice.HUD, dist, routeData.targetName());
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(hud));
            }

            // 3. Advance route
            advanceRoute(player, routeData.route());

            // 4. Spawn Particles
            if (shouldSpawnParticles) {
                SimpleParticleType pt = switch (routeData.style()) {
                    case "fire" -> ParticleTypes.FLAME;
                    case "soul" -> ParticleTypes.SOUL_FIRE_FLAME;
                    case "end" -> ParticleTypes.END_ROD;
                    case "emerald" -> ParticleTypes.HAPPY_VILLAGER;
                    default -> ParticleTypes.GLOW;
                };

                double radiusSq = RENDER_RADIUS * RENDER_RADIUS;
                for (Vec3 point : routeData.route()) {
                    if (playerPos.distanceToSqr(point) > radiusSq) continue;
                    world.sendParticles(player, pt, true, true, point.x, point.y, point.z, 1, 0.0, pt == ParticleTypes.GLOW ? 0.02 : 0.0, 0.0, 0.0);
                }

                // Pillar
                if (GpsConfig.getInstance().enableLightPillar && targetPos != null) {
                    if (playerPos.distanceToSqr(targetPos) <= radiusSq * 4) {
                        for (int yOffset = 0; yOffset < 80; yOffset += 2) {
                            world.sendParticles(player, ParticleTypes.END_ROD, true, true, targetPos.x, targetPos.y + yOffset, targetPos.z, 1, 0.0, 0.05, 0.0, 0.0);
                        }
                    }
                }
            }
        }
    }

    private void advanceRoute(ServerPlayer player, List<Vec3> route) {
        if (route.isEmpty()) return;
        Vec3 playerPos = player.position().add(0, 1, 0); // compare at eye-ish height
        double snapSq = WAYPOINT_SNAP_DISTANCE * WAYPOINT_SNAP_DISTANCE;

        while (!route.isEmpty() && playerPos.distanceToSqr(route.get(0)) < snapSq) {
            route.remove(0);
        }
    }
}
