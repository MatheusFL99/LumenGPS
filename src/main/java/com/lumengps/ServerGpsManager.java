package com.lumengps;

import com.lumengps.data.GpsConfig;
import com.lumengps.data.ServerWaypointManager;
import com.lumengps.data.Waypoint;
import com.lumengps.data.WaypointManager;
import com.lumengps.navigation.DimensionNavigation.Point;
import com.lumengps.navigation.LoadedPortalSearch;
import net.minecraft.core.BlockPos;
import com.lumengps.pathfinding.BuildGuidance;
import com.lumengps.pathfinding.Pathfinder;
import com.lumengps.pathfinding.PathResult;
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
    // Leave the foreground clear of bright particles behind the vanilla action bar.
    private static final double HUD_CLEARANCE = 4.0;
    private static final double NEAR_GLOW_RADIUS = 10.0;
    private static final double NEAR_GLOW_SPACING = 1.5;
    private static final double ARRIVAL_HEIGHT = 1.5;
    private static final int TICK_INTERVAL = 2;
    private static final double WAYPOINT_SNAP_DISTANCE = 2.5;
    private static final double WALKING_SNAP_DISTANCE = 1.5;
    // Around 20–32 blocks of interpolated trail, bounded even on very long routes.
    private static final int REJOIN_LOOKAHEAD = 64;
    private static final int CONTINUE_WITHIN = 24;
    private static final int REPLAN_DISTANCE = 10;
    private static final long RECALC_INTERVAL_MS = 5_000;

    public record ActiveRoute(List<Vec3> route, String targetName, Vec3 targetPos, boolean isElytra, String style,
                              UUID trackedPlayerUUID, long lastRecalcTime, Ticket request, Purpose purpose,
                              boolean partial, BuildGuidance guidance) {}

    private final Map<UUID, ActiveRoute> activeRoutes = new ConcurrentHashMap<>();
    private final NavigationRequests requests = new NavigationRequests();
    private final Map<UUID, Ticket> recalculating = new HashMap<>();
    private final Set<UUID> fallbackWarnings = new HashSet<>();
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
        setRoute(ticket, player, new PathResult(route, false), targetName, targetPos, isElytra, style, purpose);
    }

    public void setRoute(Ticket ticket, ServerPlayer player, PathResult result, String targetName,
                         Vec3 targetPos, boolean isElytra, String style, Purpose purpose) {
        if (!isCurrent(ticket, player)) return;
        UUID playerId = ticket.playerId();
        if (result.isEmpty()) {
            clear(playerId);
        } else {
            activeRoutes.put(playerId, new ActiveRoute(new ArrayList<>(result.points()), targetName, targetPos, isElytra, style,
                    null, System.currentTimeMillis(), ticket, purpose, result.partial(), new BuildGuidance(player, result.builds())));
        }
    }

    public void setTrackingRoute(Ticket ticket, ServerPlayer player, PathResult result, String targetName,
                                 Vec3 targetPos, String style, UUID trackedPlayerUUID) {
        if (!isCurrent(ticket, player)) return;
        UUID playerId = ticket.playerId();
        if (result.isEmpty()) {
            clear(playerId);
        } else {
            activeRoutes.put(playerId, new ActiveRoute(new ArrayList<>(result.points()), targetName, targetPos, false, style,
                    trackedPlayerUUID, System.currentTimeMillis(), ticket, Purpose.WAYPOINT, false,
                    new BuildGuidance(player, result.builds())));
        }
    }

    public void clear(UUID playerId) {
        fallbackWarnings.remove(playerId);
        crossings.remove(playerId);
        searches.remove(playerId);
        requests.invalidate(playerId);
        recalculating.remove(playerId);
        activeRoutes.remove(playerId);
    }

    public void clearAll() {
        fallbackWarnings.clear();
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
        Pathfinder.computeAsync(player, goal, result -> {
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

            setRoute(ticket, player, result, crossing.name(), Vec3.atBottomCenterOf(goal),
                    false, crossing.destination().style(), purpose);
            warnIfFallback(player, result, crossing.name());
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

    private static Component message(String key, String fallback, Object... args) {
        return Component.literal("§b[LumenGPS]§r ").append(
                Component.translatableWithFallback("lumengps.command." + key, fallback, args));
    }

    public void warnIfFallback(ServerPlayer player, PathResult result, String name) {
        if (!result.isFallback()) {
            fallbackWarnings.remove(player.getUUID());
        } else if (fallbackWarnings.add(player.getUUID())) {
            player.sendSystemMessage(message("route_blocked_fallback",
                    "Rota calculada com trecho em linha reta até '%s' (%s pontos). "
                    + "§eEsse trecho pode atravessar obstáculos ou áreas perigosas.§r", name, result.points().size()));
        }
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
                if (!GpsConfig.getInstance().enablePlayerTracking) {
                    clear(playerId);
                    player.sendSystemMessage(message("follow.disabled", "Rastreamento de jogadores desabilitado neste servidor."));
                    continue;
                }
                ServerPlayer trackedPlayer = server.getPlayerList().getPlayer(routeData.trackedPlayerUUID());

                // Tracked player went offline
                if (trackedPlayer == null) {
                    player.sendSystemMessage(message("follow.player_offline", "Jogador §e%s§r ficou offline. Rota cancelada.", routeData.targetName()));
                    clear(playerId);
                    continue;
                }

                // Tracked player changed dimension
                if (!trackedPlayer.level().dimension().equals(player.level().dimension())) {
                    player.sendSystemMessage(message("follow.dimension_changed", "Jogador §e%s§r mudou de dimensão. Rota cancelada.", routeData.targetName()));
                    clear(playerId);
                    continue;
                }

                // Update target position to tracked player's current position
                Vec3 newTargetPos = trackedPlayer.position();
                boolean usable = routeData.guidance().update(world, player);

                // Recalculate path every 5 seconds
                long now = System.currentTimeMillis();
                if ((!usable || now - routeData.lastRecalcTime() >= RECALC_INTERVAL_MS) && !recalculating.containsKey(playerId)) {
                    Ticket ticket = routeData.request();
                    recalculating.put(playerId, ticket);
                    Pathfinder.computeAsync(player, trackedPlayer.blockPosition(), usable, result -> {
                        recalculating.remove(playerId, ticket);
                        if (!isCurrent(ticket, player)) return;
                        ServerPlayer currentTarget = server.getPlayerList().getPlayer(routeData.trackedPlayerUUID());
                        // The next tick reports the reason for cancellation to the follower.
                        if (!GpsConfig.getInstance().enablePlayerTracking || currentTarget != trackedPlayer
                                || !currentTarget.level().dimension().equals(player.level().dimension())) return;
                        if (!result.isEmpty()) {
                            warnIfFallback(player, result, routeData.targetName());
                            setTrackingRoute(ticket, player, result, routeData.targetName(),
                                    newTargetPos, routeData.style(), routeData.trackedPlayerUUID());
                        } else if (!usable) {
                            routeFailed(player, routeData);
                        }
                    });
                } else {
                    // Update targetPos even without recalc for accurate arrival/HUD
                    activeRoutes.put(playerId, new ActiveRoute(
                        routeData.route(),
                        routeData.targetName(),
                        newTargetPos,
                        false,
                        routeData.style(),
                        routeData.trackedPlayerUUID(),
                        routeData.lastRecalcTime(), routeData.request(), routeData.purpose(), false, routeData.guidance()
                    ));
                }

                // Use updated targetPos for arrival check
                Vec3 targetPos = newTargetPos;

                // 1. Check Arrival (closer radius for tracking: 3 blocks)
                if (!routeData.guidance().pending() && playerPos.distanceToSqr(targetPos) <= 9.0
                        && (player.isFallFlying() || Math.abs(targetPos.y - playerPos.y) <= ARRIVAL_HEIGHT)) {
                    player.sendSystemMessage(message("follow.reached", "§aVocê alcançou %s!§r", routeData.targetName()));
                    world.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.0f);
                    clear(playerId);
                    continue;
                }

                // 2. HUD / Actionbar
                if (GpsConfig.getInstance().showHud) {
                    int dist = (int) Math.round(Math.sqrt(playerPos.distanceToSqr(targetPos)));
                    Component hud = Component.translatableWithFallback("lumengps.command.follow.hud",
                            "§e%s m   §bLumenGPS   §fSeguindo %s", dist, routeData.targetName());
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(
                            routeData.guidance().hud(hud)));
                }

                // 3. Advance route
                advanceRoute(player, routeData.route(), WAYPOINT_SNAP_DISTANCE);

                // 4. Spawn Particles
                if (shouldSpawnParticles && usable) {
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
            if (!routeData.guidance().update(world, player)) {
                replan(player, routeData, false);
                continue;
            }

            // 1. Check Arrival
            boolean portalApproach = routeData.purpose() == Purpose.PORTAL_APPROACH;
            double arrivalRadiusSquared = portalApproach ? 2.25 : 49.0;
            boolean walkingToWaypoint = routeData.purpose().isFinalDestination() && !player.isFallFlying();
            if (!routeData.guidance().pending() && targetPos != null && playerPos.distanceToSqr(targetPos) <= arrivalRadiusSquared
                    && (!walkingToWaypoint || Math.abs(targetPos.y - playerPos.y) <= ARRIVAL_HEIGHT)) {
                if (routeData.purpose().isFinalDestination()) {
                    player.sendSystemMessage(message("destination_reached", "§aVocê chegou ao seu destino!§r"));
                    world.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.0f);
                    clear(playerId);
                } else {
                    player.sendSystemMessage(notice(portalApproach ? NavigationNotice.PORTAL_ARRIVED : NavigationNotice.ARRIVED,
                            routeData.targetName()));
                    activeRoutes.remove(playerId);
                }
                continue;
            }

            boolean walkingTrail = walkingToWaypoint && GpsConfig.getInstance().intelligentMode;
            advanceRoute(player, routeData.route(), walkingTrail ? WALKING_SNAP_DISTANCE : WAYPOINT_SNAP_DISTANCE);
            // Point at the next turn, even if a steep step hides the trail.
            if (GpsConfig.getInstance().showHud && targetPos != null) {
                int dist = (int) Math.round(Math.sqrt(playerPos.distanceToSqr(targetPos)));
                String turn = walkingTrail
                        ? turnHint(playerPos, player.getYRot(), routeData.route()) : "";
                Component hud = routeData.purpose().isFinalDestination()
                        ? waypointHud(dist, targetPos.y - playerPos.y, turn, routeData.targetName())
                        : notice(portalApproach ? NavigationNotice.PORTAL_HUD : NavigationNotice.HUD, dist, routeData.targetName());
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(
                        routeData.guidance().hud(hud)));
            }

            if (!player.isFallFlying() && player.onGround()) {
                continueWalking(player, routeData);
            }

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
                // Keep close-range guidance for a destination on another floor. Far
                // away, an altitude difference should not obscure the action bar.
                double minSq = GpsConfig.getInstance().showHud && routeData.purpose().isFinalDestination()
                        && targetPos != null && playerPos.distanceToSqr(targetPos) > arrivalRadiusSquared
                        ? HUD_CLEARANCE * HUD_CLEARANCE : 0;
                Vec3 lastGlow = null;
                for (Vec3 point : routeData.route()) {
                    double distanceSq = playerPos.distanceToSqr(point);
                    if (distanceSq > radiusSq) continue;
                    if (distanceSq < minSq && (point.y < playerPos.y + 1.75 || distanceSq < 6.25)) continue;
                    // Long-lived glow particles can still reach the camera at walking speed.
                    if (pt == ParticleTypes.GLOW && minSq > 0 && distanceSq < NEAR_GLOW_RADIUS * NEAR_GLOW_RADIUS) {
                        if (lastGlow != null && lastGlow.distanceToSqr(point) < NEAR_GLOW_SPACING * NEAR_GLOW_SPACING) continue;
                        lastGlow = point;
                    }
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

    private void continueWalking(ServerPlayer player, ActiveRoute leg) {
        UUID id = player.getUUID();
        if (recalculating.containsKey(id)
                || System.currentTimeMillis() - leg.lastRecalcTime() < RECALC_INTERVAL_MS) return;
        var points = leg.route();
        Vec3 pos = player.position();
        boolean extend = leg.partial() && (points.isEmpty()
                || pos.distanceToSqr(points.getLast()) <= CONTINUE_WITHIN * CONTINUE_WITHIN
                || pos.distanceToSqr(points.getFirst()) >= REPLAN_DISTANCE * REPLAN_DISTANCE);
        if (!extend && ((player.level().getGameTime() + player.getId()) % 20 != 0
                || !leg.guidance().hasMoreMaterials(player))) return;

        replan(player, leg, true);
    }

    private void replan(ServerPlayer player, ActiveRoute leg, boolean allowBuilding) {
        UUID id = player.getUUID();
        if (recalculating.containsKey(id)) return;
        // Keep rendering the current leg until its successor is ready. A clear,
        // replacement, arrival or dimension change must invalidate late callbacks.
        Ticket ticket = leg.request();
        recalculating.put(id, ticket);
        Pathfinder.computeAsync(player, BlockPos.containing(leg.targetPos()), allowBuilding, result -> {
            recalculating.remove(id, ticket);
            if (!isCurrent(ticket, player) || activeRoutes.get(id) != leg) return;
            if (result.isEmpty()) {
                routeFailed(player, leg);
                return;
            }
            setRoute(ticket, player, result, leg.targetName(), leg.targetPos(), false, leg.style(), leg.purpose());
            warnIfFallback(player, result, leg.targetName());
        });
    }

    private void routeFailed(ServerPlayer player, ActiveRoute route) {
        clear(player.getUUID());
        player.sendSystemMessage(message("route_not_found",
                "Não foi possível encontrar um caminho para §e%s§r. O destino é alcançável?", route.targetName()));
    }

    private static String turnHint(Vec3 pos, float yaw, List<Vec3> points) {
        for (Vec3 point : points) {
            double dx = point.x - pos.x, dz = point.z - pos.z;
            double horizontal = dx * dx + dz * dz;
            if (horizontal < 1) continue;
            if (horizontal > REPLAN_DISTANCE * REPLAN_DISTANCE) return "";
            double turn = Math.IEEEremainder(Math.toDegrees(Math.atan2(-dx, dz)) - yaw, 360);
            return Math.abs(turn) < 12 ? "↑" : turn < 0 ? "←" : "→";
        }
        return "";
    }

    private static Component waypointHud(int distance, double deltaY, String turn, String name) {
        String elevation = Math.abs(deltaY) <= ARRIVAL_HEIGHT ? ""
                : "  §f" + (deltaY > 0 ? "↑" : "↓") + Math.round(Math.abs(deltaY)) + " m";
        String direction = turn.isEmpty() ? "" : "   §6" + turn;
        return Component.literal("§e" + distance + " m" + elevation + direction + "   §bLumenGPS   §f" + name);
    }

    private void advanceRoute(ServerPlayer player, List<Vec3> route, double snapDistance) {
        if (route.isEmpty()) return;
        Vec3 playerPos = player.position().add(0, 1, 0); // compare at eye-ish height
        double snapSq = snapDistance * snapDistance;

        // A jump, a short detour or a delayed movement packet can skip the first
        // point. Rejoin at the first nearby stretch on the player's own floor.
        int next = 0;
        if (playerPos.distanceToSqr(route.getFirst()) >= snapSq) {
            int limit = Math.min(REJOIN_LOOKAHEAD, route.size());
            for (next = 1; next < limit; next++) {
                Vec3 point = route.get(next);
                if (Math.abs(point.y - playerPos.y) <= 1 && playerPos.distanceToSqr(point) < snapSq) break;
            }
            if (next == limit) return;
        }
        while (next < route.size() && playerPos.distanceToSqr(route.get(next)) < snapSq) next++;
        route.subList(0, next).clear();
    }
}
