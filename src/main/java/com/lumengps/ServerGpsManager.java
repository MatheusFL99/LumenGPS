package com.lumengps;

import com.lumengps.data.GpsConfig;
import com.lumengps.data.ServerWaypointManager;
import com.lumengps.data.Waypoint;
import com.lumengps.data.WaypointManager;
import com.lumengps.navigation.DimensionNavigation.Point;
import com.lumengps.navigation.LoadedPortalSearch;
import net.minecraft.core.BlockPos;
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
    private record Crossing(String name, boolean serverScope, Waypoint destination) {
        boolean stillExists(UUID owner) {
            var current = serverScope ? ServerWaypointManager.getInstance().getWaypoint(name)
                    : WaypointManager.get(owner).getWaypoint(name);
            return current.filter(destination::equals).isPresent();
        }
    }
    private record Search(Ticket ticket, LoadedPortalSearch portals, Point estimate) {}

    // Main-thread state. A crossing outlives its approach trail while the player enters the portal.
    private final Map<UUID, Crossing> crossings = new HashMap<>();
    private final LinkedHashMap<UUID, Search> searches = new LinkedHashMap<>();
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
        crossings.remove(playerId);
        searches.remove(playerId);
        requests.invalidate(playerId);
        recalculating.remove(playerId);
        activeRoutes.remove(playerId);
    }

    public void clearAll() {
        crossings.clear();
        searches.clear();
        requests.clearAll();
        recalculating.clear();
        activeRoutes.clear();
    }

    public void startCrossing(ServerPlayer player, String name, boolean serverScope, Waypoint waypoint, Point estimate) {
        Ticket ticket = beginRequest(player);
        crossings.put(ticket.playerId(), new Crossing(name, serverScope, waypoint));
        searches.put(ticket.playerId(), new Search(ticket,
                new LoadedPortalSearch((ServerLevel) player.level(), player.blockPosition()), estimate));
        player.sendSystemMessage(notice(NavigationNotice.SEARCHING));
    }

    private void advancePortalSearch(MinecraftServer server) {
        if (searches.isEmpty()) return;
        // One bounded slice per server tick, round-robin across all players.
        var entry = searches.pollFirstEntry();
        Search search = entry.getValue();
        ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
        if (player == null || !isCurrent(search.ticket(), player)) return;
        if (!search.portals().tick()) {
            searches.put(entry.getKey(), search);
            return;
        }

        Crossing crossing = crossings.get(entry.getKey());
        var portal = search.portals().result();
        BlockPos goal;
        Purpose purpose;
        if (portal.isPresent()) {
            goal = portal.get();
            purpose = Purpose.PORTAL_APPROACH;
            player.sendSystemMessage(notice(NavigationNotice.PORTAL, crossing.name(), goal.getX(), goal.getY(), goal.getZ()));
        } else if (search.estimate() != null) {
            Point estimate = search.estimate();
            goal = new BlockPos(estimate.x(), estimate.y(), estimate.z());
            purpose = Purpose.DIMENSION_APPROACH;
            player.sendSystemMessage(notice(NavigationNotice.ESTIMATE, crossing.name(), goal.getX(), goal.getZ()));
        } else {
            clear(entry.getKey());
            player.sendSystemMessage(notice(NavigationNotice.OUT_OF_RANGE));
            return;
        }
        computeCrossingLeg(player, search.ticket(), crossing, goal, purpose);
    }

    private void computeCrossingLeg(ServerPlayer player, Ticket ticket, Crossing crossing, BlockPos goal, Purpose purpose) {
        Pathfinder.computeAsync((ServerLevel) player.level(), player.blockPosition(), goal, false, result -> {
            if (!isCurrent(ticket, player)) return;
            NavigationNotice failure = null;
            if (!GpsConfig.getInstance().enableDimensionAssist) failure = NavigationNotice.STOPPED;
            else if (!crossing.stillExists(ticket.playerId())) failure = NavigationNotice.MISSING;
            else if (result.points().isEmpty()) failure = NavigationNotice.FAILED;
            if (failure != null) {
                clear(ticket.playerId());
                player.sendSystemMessage(failure == NavigationNotice.MISSING ? notice(failure, crossing.name()) : notice(failure));
                return;
            }

            setRoute(ticket, player, result.points(), crossing.name(), Vec3.atBottomCenterOf(goal),
                    false, crossing.destination().style(), purpose);
            if (purpose.isFinalDestination()) crossings.remove(ticket.playerId());
            else player.sendSystemMessage(notice(NavigationNotice.READY));
        });
    }

    public void stopAssistance(MinecraftServer server) {
        for (UUID owner : List.copyOf(crossings.keySet())) {
            clear(owner);
            ServerPlayer player = server.getPlayerList().getPlayer(owner);
            if (player != null) player.sendSystemMessage(notice(NavigationNotice.STOPPED));
        }
    }

    public void onDimensionChanged(ServerPlayer player) {
        UUID owner = player.getUUID();
        Crossing crossing = crossings.get(owner);
        boolean hadRequest = requests.invalidate(owner);
        clear(owner);
        if (crossing == null) {
            if (hadRequest) player.sendSystemMessage(notice(NavigationNotice.DIMENSION_CHANGED));
            return;
        }
        String dimension = player.level().dimension().identifier().toString();
        if (!GpsConfig.getInstance().enableDimensionAssist) {
            player.sendSystemMessage(notice(NavigationNotice.STOPPED));
        } else if (!dimension.equals(crossing.destination().dimension())) {
            player.sendSystemMessage(notice(NavigationNotice.DIMENSION_CHANGED));
        } else if (!crossing.stillExists(owner)) {
            player.sendSystemMessage(notice(NavigationNotice.MISSING, crossing.name()));
        } else {
            Ticket ticket = beginRequest(player);
            crossings.put(owner, crossing);
            player.sendSystemMessage(notice(NavigationNotice.RESUMING, crossing.name()));
            computeCrossingLeg(player, ticket, crossing, crossing.destination().pos(), Purpose.WAYPOINT);
        }
    }

    private static Component notice(NavigationNotice notice, Object... args) {
        return Component.translatableWithFallback(notice.key(), notice.fallback(), args);
    }

    public boolean isActive(UUID playerId) {
        return activeRoutes.containsKey(playerId);
    }

    public void onServerTick(MinecraftServer server) {
        if (!crossings.isEmpty() && !GpsConfig.getInstance().enableDimensionAssist) stopAssistance(server);
        advancePortalSearch(server);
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
            boolean portalApproach = routeData.purpose() == Purpose.PORTAL_APPROACH;
            double arrivalRadiusSquared = portalApproach ? 2.25 : 49.0;
            if (targetPos != null && playerPos.distanceToSqr(targetPos) <= arrivalRadiusSquared) {
                if (routeData.purpose().isFinalDestination()) {
                    player.sendSystemMessage(Component.literal("§b[LumenGPS]§r §aVocê chegou ao seu destino!§r"));
                    world.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.0f);
                    clear(playerId);
                } else {
                    player.sendSystemMessage(notice(portalApproach ? NavigationNotice.PORTAL_ARRIVED : NavigationNotice.ARRIVED,
                            routeData.targetName()));
                    activeRoutes.remove(playerId);
                }
                continue;
            }

            // 2. HUD / Actionbar
            if (GpsConfig.getInstance().showHud && targetPos != null) {
                int dist = (int) Math.round(Math.sqrt(playerPos.distanceToSqr(targetPos)));
                Component hud = routeData.purpose().isFinalDestination()
                        ? Component.literal("§bLumenGPS: §e" + dist + "m §7(" + routeData.targetName() + ")")
                        : notice(portalApproach ? NavigationNotice.PORTAL_HUD : NavigationNotice.HUD, dist, routeData.targetName());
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
