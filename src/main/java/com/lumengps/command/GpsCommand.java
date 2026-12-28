package com.lumengps.command;

import com.lumengps.LumenGPS;
import com.lumengps.data.GpsConfig;
import com.lumengps.data.Waypoint;
import com.lumengps.data.WaypointManager;
import com.lumengps.data.ServerWaypointManager;
import com.lumengps.pathfinding.Pathfinder;
import com.lumengps.ServerGpsManager;
import com.lumengps.navigation.DimensionNavigation;
import com.lumengps.navigation.NavigationNotice;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public final class GpsCommand {

    private static final String PREFIX = "§b[LumenGPS]§r ";

    private static final Set<String> RESERVED = Set.of("help", "add", "addcord", "add_overwrite",
            "add_overwrite_cancel", "import", "go", "remove", "remove_confirm", "share", "clear",
            "list", "config", "server", "follow");
    private static final List<String> CONFIG_KEYS = List.of("intelligentMode", "allowWater", "allowLava",
            "enableDeathWaypoint", "enableLightPillar", "requireCompass", "showHud", "confirmOverwrite",
            "enablePlayerTracking", "enableDimensionAssist", "allowBuildHints");

    private GpsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                CommandBuildContext registryAccess) {

        var gps = Commands.literal("gps")
                .executes(ctx -> sendHelp(ctx.getSource()))
                .then(Commands.literal("help").executes(ctx -> sendHelp(ctx.getSource())))
                .then(Commands.argument("shortcut_name", StringArgument.string())
                    .suggests(waypointSuggestions(true, true, true))
                    .executes(ctx -> selectWaypoint(ctx.getSource(), StringArgument.getString(ctx, "shortcut_name"), null, false)))
                .then(Commands.literal("config")
                    .executes(ctx -> {
                        sendConfigMenu(ctx.getSource());
                        return 1;
                    })
                    .then(Commands.literal("buildHints")
                        .then(Commands.argument("enabled", BooleanArgument.bool())
                            .executes(ctx -> setBuildHints(ctx.getSource(), BooleanArgument.getBool(ctx, "enabled")))))
                    .then(Commands.literal("set").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("key", StringArgument.word())
                            .suggests(choices(CONFIG_KEYS))
                            .then(Commands.argument("value", BooleanArgument.bool())
                                .executes(ctx -> setConfig(ctx.getSource(), StringArgument.getString(ctx, "key"),
                                        BooleanArgument.getBool(ctx, "value")))))))
                .then(waypointAction("go", false))
                .then(waypointAction("share", true))
                .then(waypointInput("import", false))
                .then(Commands.literal("clear")
                    .executes(ctx -> {
                        ServerGpsManager.getInstance().clear(ctx.getSource().getPlayerOrException().getUUID());
                        return success(ctx.getSource(), tr("route_cleared", "Rota limpa."));
                    }))
                .then(Commands.literal("list").executes(ctx -> listWaypoints(ctx.getSource(), false)))
                // /gps follow <player>
                .then(Commands.literal("follow")
                    .then(Commands.argument("player", StringArgument.word())
                        .suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> {
                            if (GpsConfig.getInstance().enablePlayerTracking && ctx.getSource().entity() instanceof ServerPlayer sender) {
                                String prefix = builder.getRemaining().toLowerCase(Locale.ROOT);
                                server.getPlayerList().getPlayers().stream()
                                    .filter(p -> !p.equals(sender))
                                    .map(ServerPlayer::getScoreboardName)
                                    .filter(n -> n.toLowerCase(java.util.Locale.ROOT).startsWith(prefix))
                                    .forEach(builder::suggest);
                            }
                            return builder.buildFuture();
                        }))
                        .executes(ctx -> followPlayer(ctx.getSource(), StringArgument.getString(ctx, "player")))
                    )
                );
        var server = Commands.literal("server")
                .then(Commands.literal("list").executes(ctx -> listWaypoints(ctx.getSource(), true)));
        registerMutations(gps, false);
        registerMutations(server, true);
        dispatcher.register(gps.then(server));
    }

    private static void registerMutations(LiteralArgumentBuilder<CommandSourceStack> parent, boolean global) {
        var add = Commands.literal("add")
                .then(Commands.argument("name", StringArgument.string()).executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    return save(ctx.getSource(), StringArgument.getString(ctx, "name"), player.blockPosition(),
                            player.level().dimension().identifier().toString(), "glow", global, false);
                }));
        var addCord = Commands.literal("addcord")
                .then(Commands.argument("name", StringArgument.string())
                    .then(Commands.argument("coordinates", BlockPosArgument.blockPos()).executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                        return save(ctx.getSource(), StringArgument.getString(ctx, "name"),
                                BlockPosArgument.getBlockPos(ctx, "coordinates"),
                                player.level().dimension().identifier().toString(), "glow", global, false);
                    })));
        var cancel = Commands.literal("add_overwrite_cancel")
                .then(Commands.argument("name", StringArgument.string())
                    .executes(ctx -> success(ctx.getSource(), tr("overwrite_cancelled", "Sobrescrita de '%s' cancelada.", StringArgument.getString(ctx, "name")))));
        var remove = Commands.literal("remove")
                .then(Commands.argument("name", StringArgument.string())
                    .suggests(waypointSuggestions(!global, global, false))
                    .executes(ctx -> remove(ctx.getSource(), StringArgument.getString(ctx, "name"), global, false)));
        var confirm = Commands.literal("remove_confirm")
                .then(Commands.argument("name", StringArgument.string())
                    .executes(ctx -> remove(ctx.getSource(), StringArgument.getString(ctx, "name"), global, true)));
        for (var command : List.of(add, addCord, waypointInput("add_overwrite", global), cancel, remove, confirm)) {
            if (global) command.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
            parent.then(command);
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> waypointInput(String action, boolean global) {
        return Commands.literal(action)
                .then(Commands.argument("name", StringArgument.string())
                    .then(Commands.argument("x", IntegerArgument.integer())
                        .then(Commands.argument("y", IntegerArgument.integer())
                            .then(Commands.argument("z", IntegerArgument.integer())
                                .then(Commands.argument("dim", StringArgument.string())
                                    .then(Commands.argument("style", StringArgument.word()).executes(ctx -> {
                                        BlockPos pos = new BlockPos(IntegerArgument.getInteger(ctx, "x"),
                                                IntegerArgument.getInteger(ctx, "y"), IntegerArgument.getInteger(ctx, "z"));
                                        return save(ctx.getSource(), StringArgument.getString(ctx, "name"), pos,
                                                StringArgument.getString(ctx, "dim"), StringArgument.getString(ctx, "style"),
                                                global, action.equals("add_overwrite"));
                                    })))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> waypointAction(String action, boolean share) {
        return Commands.literal(action)
                .then(Commands.argument("name", StringArgument.string())
                    .suggests(waypointSuggestions(true, true, false))
                    .executes(ctx -> selectWaypoint(ctx.getSource(), StringArgument.getString(ctx, "name"), null, share))
                    .then(Commands.argument("scope", StringArgument.word())
                        .suggests(choices(List.of("personal", "server")))
                        .executes(ctx -> selectWaypoint(ctx.getSource(), StringArgument.getString(ctx, "name"),
                                StringArgument.getString(ctx, "scope"), share))));
    }

    private static SuggestionProvider<CommandSourceStack> choices(List<String> values) {
        return SuggestionProviders.serverOnly((server, ctx, builder) -> {
            String prefix = builder.getRemaining().toLowerCase(Locale.ROOT);
            values.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix)).forEach(builder::suggest);
            return builder.buildFuture();
        });
    }

    private static SuggestionProvider<CommandSourceStack> waypointSuggestions(boolean personal, boolean global, boolean shortcut) {
        return SuggestionProviders.serverOnly((server, ctx, builder) -> {
            String prefix = builder.getRemaining().toLowerCase(Locale.ROOT);
            Consumer<String> suggest = name -> {
                if (shortcut && RESERVED.contains(name.toLowerCase(Locale.ROOT))) return;
                String escaped = StringArgumentType.escapeIfRequired(name);
                if (prefix.startsWith("\"") && !escaped.startsWith("\"")) escaped = "\"" + escaped + "\"";
                if (escaped.toLowerCase(Locale.ROOT).startsWith(prefix) || name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    builder.suggest(escaped);
                }
            };
            if (personal && ctx.getSource().entity() instanceof ServerPlayer player) {
                WaypointManager.get(player.getUUID()).listNames().forEach(suggest);
            }
            if (global) ServerWaypointManager.getInstance().listNames().forEach(suggest);
            return builder.buildFuture();
        });
    }

    private static int setBuildHints(CommandSourceStack source, boolean enabled) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!GpsConfig.getInstance().allowBuildHints) return failure(source, buildHintsBlocked());
        player.setAttached(LumenGPS.BUILD_HINTS, enabled);
        return success(source, buildHintsRow(player));
    }

    private static Component buildHintsBlocked() {
        return tr("config.buildHintsBlocked", "§7Sugestões de construção bloqueadas pelo servidor.§r");
    }

    private static Component buildHintsRow(ServerPlayer player) {
        if (!GpsConfig.getInstance().allowBuildHints) return buildHintsBlocked();
        boolean current = LumenGPS.wantsBuildHints(player);
        return tr("config.buildHints", "§bMinhas sugestões de construção§r")
                .append(": ").append(current ? tr("config.on", "§aLIGADO§r") : tr("config.off", "§cDESLIGADO§r"))
                .append(button(tr("config.toggle", " §e[Alternar]§r"), "/gps config buildHints " + !current,
                        tr("config.hint", "Clique para alternar")));
    }

    private static int setConfig(CommandSourceStack source, String key, boolean val) {
        GpsConfig config = GpsConfig.getInstance();
        switch (key) {
            case "intelligentMode" -> config.intelligentMode = val;
            case "allowBuildHints" -> config.allowBuildHints = val;
            case "allowWater" -> config.allowWater = val;
            case "allowLava" -> config.allowLava = val;
            case "enableDeathWaypoint" -> config.enableDeathWaypoint = val;
            case "enableLightPillar" -> config.enableLightPillar = val;
            case "requireCompass" -> config.requireCompass = val;
            case "showHud" -> config.showHud = val;
            case "confirmOverwrite" -> config.confirmOverwrite = val;
            case "enablePlayerTracking" -> config.enablePlayerTracking = val;
            case "enableDimensionAssist" -> {
                config.enableDimensionAssist = val;
                if (!val) ServerGpsManager.getInstance().stopAssistance(source.getServer());
            }
            default -> { return failure(source, tr("invalid_key", "Configuração desconhecida '%s'. Consulte /gps config.", key)); }
        }
        config.save();
        sendConfigMenu(source);
        return 1;
    }

    private static void sendConfigMenu(CommandSourceStack source) {
        GpsConfig c = GpsConfig.getInstance();
        boolean canEdit = isOp(source);
        MutableComponent text = tr("config.header", "\n§e=== Configurações do LumenGPS ===§r\n");
        text.append(makeToggleRow(tr("config.intelligentMode", "Modo inteligente"), "intelligentMode", c.intelligentMode, canEdit));
        text.append(makeToggleRow(tr("config.allowBuildHints", "Permitir sugestões de construção"), "allowBuildHints", c.allowBuildHints, canEdit));
        text.append(makeToggleRow(tr("config.allowWater", "Permitir água"), "allowWater", c.allowWater, canEdit));
        text.append(makeToggleRow(tr("config.allowLava", "Permitir lava"), "allowLava", c.allowLava, canEdit));
        text.append(makeToggleRow(tr("config.enableDeathWaypoint", "Waypoint de morte"), "enableDeathWaypoint", c.enableDeathWaypoint, canEdit));
        text.append(makeToggleRow(tr("config.enableLightPillar", "Pilar de luz"), "enableLightPillar", c.enableLightPillar, canEdit));
        text.append(makeToggleRow(tr("config.requireCompass", "Exigir bússola"), "requireCompass", c.requireCompass, canEdit));
        text.append(makeToggleRow(tr("config.showHud", "Mostrar distância na tela"), "showHud", c.showHud, canEdit));
        text.append(makeToggleRow(tr("config.confirmOverwrite", "Confirmar sobrescrita"), "confirmOverwrite", c.confirmOverwrite, canEdit));
        text.append(makeToggleRow(tr("config.enablePlayerTracking", "Rastreamento de jogadores"), "enablePlayerTracking", c.enablePlayerTracking, canEdit));
        text.append(makeToggleRow(notice(NavigationNotice.CONFIG_LABEL), "enableDimensionAssist", c.enableDimensionAssist, canEdit));
        if (source.getEntity() instanceof ServerPlayer player) text.append(buildHintsRow(player));
        source.sendSuccess(() -> text, false);
    }

    private static Component makeToggleRow(Component label, String key, boolean current, boolean canEdit) {
        MutableComponent row = Component.literal("§7- ").append(label).append(": ")
                .append(current ? tr("config.on", "§aLIGADO§r") : tr("config.off", "§cDESLIGADO§r"));
        if (canEdit) {
            row.append(button(tr("config.toggle", " §e[Alternar]§r"), "/gps config set " + key + " " + !current, tr("config.hint", "Clique para alternar")));
        }
        return row.append("\n");
    }

    private static Component notice(NavigationNotice notice, Object... args) {
        return Component.translatableWithFallback(notice.key(), notice.fallback(), args);
    }

    private static int sendHelp(CommandSourceStack source) {
        MutableComponent help = tr("help.header", "§e=== Comandos LumenGPS ===§r")
                .append("\n").append(tr("help.add", "§b/gps add <nome>§r - Salva sua posição. Use aspas em nomes com espaços."))
                .append("\n").append(tr("help.addcord", "§b/gps addcord <nome> <x> <y> <z>§r - Salva coordenadas."))
                .append("\n").append(tr("help.go", "§b/gps go <nome> [personal|server]§r ou §b/gps <nome>§r - Inicia uma rota."))
                .append("\n").append(tr("help.share", "§b/gps share <nome> [personal|server]§r - Compartilha no chat público."))
                .append("\n").append(tr("help.remove", "§b/gps remove <nome>§r - Pede confirmação para apagar um waypoint pessoal."))
                .append("\n").append(tr("help.list", "§b/gps list§r - Lista seus waypoints e os do servidor. §b/gps server list§r mostra apenas os do servidor."))
                .append("\n").append(tr("help.follow", "§b/gps follow <jogador>§r - Rota para outro jogador em tempo real."))
                .append("\n").append(tr("help.clear", "§b/gps clear§r - Cancela a navegação."))
                .append("\n").append(tr("help.config", "§b/gps config§r - Consulte as regras do servidor e alterne suas sugestões de construção."));
        if (isOp(source)) {
            help.append("\n").append(tr("help.admin",
                    "§b/gps server add <nome>§r, §b/gps server addcord <nome> <x> <y> <z>§r e "
                    + "§b/gps server remove <nome>§r - Gerenciam os waypoints globais.\n"
                    + "§b/gps config set <chave> <true|false>§r - Altera uma configuração."));
            help.append("\n").append(notice(NavigationNotice.HELP));
        } else {
            help.append("\n").append(tr("help.assist", "Com a assistência ativa, a rota entre Overworld e Nether continua após a travessia manual do portal."));
        }
        source.sendSuccess(() -> help, false);
        return 1;
    }

    private static MutableComponent tr(String key, String fallback, Object... args) {
        return Component.translatableWithFallback("lumengps.command." + key, fallback, args);
    }

    private static int failure(CommandSourceStack source, Component message) {
        source.sendFailure(Component.literal(PREFIX).append(message));
        return 0;
    }

    private static int success(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> Component.literal(PREFIX).append(message), false);
        return 1;
    }

    private static Component button(MutableComponent label, String command, Component hint) {
        return label.withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(hint)));
    }

    private static int listWaypoints(CommandSourceStack source, boolean onlyServer) throws CommandSyntaxException {
        List<String> personal = onlyServer ? List.of() : WaypointManager.get(source.getPlayerOrException().getUUID()).listNames();
        List<String> global = ServerWaypointManager.getInstance().listNames();
        if (personal.isEmpty() && global.isEmpty()) {
            return success(source, onlyServer
                    ? tr("server.empty", "Nenhum waypoint salvo no servidor.")
                    : tr("no_waypoints_saved", "Nenhum waypoint salvo ainda. Use §e/gps add <nome>§r."));
        }
        if (!personal.isEmpty()) source.sendSuccess(() -> tr("list.personal", "§b=== Seus waypoints ===§r"), false);
        personal.forEach(name -> listEntry(source, name, false));
        if (!global.isEmpty()) source.sendSuccess(() -> tr("list.server", "§d=== Waypoints do servidor ===§r"), false);
        global.forEach(name -> listEntry(source, name, true));
        return 1;
    }

    private static void listEntry(CommandSourceStack source, String name, boolean global) {
        String arg = StringArgumentType.escapeIfRequired(name);
        String scoped = arg + (global ? " server" : " personal");
        MutableComponent line = Component.literal((global ? "§7- §d" : "§7- §e") + name + "§r ")
                .append(button(tr("list.go", "§a[Ir]§r"), "/gps go " + scoped, tr("list.go_hint", "Clique para navegar até '%s'", name)))
                .append(button(tr("list.share", " §b[Compartilhar]§r"), "/gps share " + scoped, tr("list.share_hint", "Clique para compartilhar '%s' no chat", name)));
        if (!global || isOp(source)) {
            line.append(button(tr("list.remove", " §c[Remover]§r"), (global ? "/gps server remove " : "/gps remove ") + arg,
                    tr("list.remove_hint", "Pedir confirmação para apagar '%s'", name)));
        }
        source.sendSuccess(() -> line, false);
    }

    private static int remove(CommandSourceStack source, String name, boolean global, boolean confirmed)
            throws CommandSyntaxException {
        var server = ServerWaypointManager.getInstance();
        var personal = global ? null : WaypointManager.get(source.getPlayerOrException().getUUID());
        if (confirmed) {
            boolean removed = global ? server.remove(name) : personal.remove(name);
            if (!removed) return failure(source, tr("no_waypoint_found", "Nenhum waypoint chamado §e%s§r encontrado.", name));
            return success(source, global
                    ? tr("server.removed", "Waypoint do servidor '%s' removido.", name)
                    : tr("waypoint_removed", "Waypoint §e%s§r removido.", name));
        }
        if ((global ? server.getWaypoint(name) : personal.getWaypoint(name)).isEmpty()) {
            return failure(source, tr("no_waypoint_found", "Nenhum waypoint chamado §e%s§r encontrado.", name));
        }
        String root = global ? "/gps server " : "/gps ";
        MutableComponent prompt = Component.literal(PREFIX)
                .append(global
                    ? tr("server.remove_prompt", "Apagar o waypoint '%s' para todo o servidor? ", name)
                    : tr("remove_confirm_prompt", "Apagar o waypoint pessoal '%s'? ", name))
                .append(button(tr("yes", "§a[Sim]§r"), root + "remove_confirm " + StringArgumentType.escapeIfRequired(name),
                        tr("remove_confirm_yes_hint", "Confirmar exclusão de '%s'", name)))
                .append(button(tr("cancel", " §7[Cancelar]§r"), root + "list", tr("remove_confirm_cancel_hint", "Cancelar — manter o waypoint")));
        source.sendSuccess(() -> prompt, false);
        return 1;
    }

    private static boolean validDestination(CommandSourceStack source, String dimension, BlockPos pos) {
        for (ServerLevel level : source.getServer().getAllLevels()) {
            if (level.dimension().identifier().toString().equals(dimension)) {
                return level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos);
            }
        }
        return false;
    }

    private static String waypointCommand(String command, String name, BlockPos pos, String dim, String style) {
        return command + " " + StringArgumentType.escapeIfRequired(name) + " " + pos.getX() + " " + pos.getY()
                + " " + pos.getZ() + " " + StringArgumentType.escapeIfRequired(dim) + " " + style;
    }

    private static int save(CommandSourceStack source, String name, BlockPos pos, String dim, String style,
                            boolean global, boolean confirmed) throws CommandSyntaxException {
        if (name.isBlank() || name.indexOf('§') >= 0 || name.chars().anyMatch(Character::isISOControl)) {
            return failure(source, tr("invalid_name", "Informe um nome válido para o waypoint."));
        }
        if (!validDestination(source, dim, pos)) return failure(source, tr("invalid_destination", "Dimensão inválida ou coordenadas fora dos limites do mundo."));
        if (!Set.of("glow", "fire", "soul", "end", "emerald").contains(style)) {
            return failure(source, tr("invalid_style", "Estilo inválido §c%s§r. Estilos disponíveis: glow, fire, soul, end, emerald.", style));
        }
        var server = ServerWaypointManager.getInstance();
        var personal = global ? null : WaypointManager.get(source.getPlayerOrException().getUUID());
        if (!confirmed && GpsConfig.getInstance().confirmOverwrite
                && (global ? server.getWaypoint(name) : personal.getWaypoint(name)).isPresent()) {
            String root = global ? "/gps server " : "/gps ";
            MutableComponent prompt = global
                    ? tr("server.overwrite_prompt", "O waypoint '%s' já existe. Deseja sobrescrever para todo o servidor? ", name)
                    : tr("add_overwrite_prompt", "O waypoint pessoal '%s' já existe. Deseja sobrescrever? ", name);
            prompt.append(button(tr("yes", "§a[Sim]§r"), waypointCommand(root + "add_overwrite", name, pos, dim, style),
                    tr("add_overwrite_yes_hint", "Clique para sobrescrever '%s'", name)));
            prompt.append(button(tr("cancel", " §7[Cancelar]§r"), root + "add_overwrite_cancel " + StringArgumentType.escapeIfRequired(name),
                    tr("add_overwrite_cancel_hint", "Cancelar — manter o waypoint atual")));
            return success(source, prompt);
        }
        if (global) server.add(name, pos, dim, style);
        else personal.add(name, pos, dim, style);
        return success(source, global
                    ? tr("server.saved", "Waypoint do servidor '%s' salvo em %s.", name, pos.toShortString())
                    : tr("waypoint_saved", "Waypoint §e%s§r salvo em %s.", name, pos.toShortString()));
    }

    private static int selectWaypoint(CommandSourceStack source, String name, String scope, boolean share)
            throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Optional<Waypoint> personal = WaypointManager.get(player.getUUID()).getWaypoint(name);
        Optional<Waypoint> server = ServerWaypointManager.getInstance().getWaypoint(name);
        if (scope == null && personal.isPresent() && server.isPresent()) {
            String command = (share ? "/gps share " : "/gps go ") + StringArgumentType.escapeIfRequired(name);
            MutableComponent prompt = share
                    ? tr("choose_share", "Há dois waypoints chamados '%s'. Qual deseja compartilhar? ", name)
                    : tr("choose_go", "Há dois waypoints chamados '%s'. Para qual deseja ir? ", name);
            prompt.append(button(tr("personal", "§a[Pessoal]§r"), command + " personal", tr("list.personal", "§b=== Seus waypoints ===§r")))
                    .append(button(tr("server", " §d[Servidor]§r"), command + " server", tr("list.server", "§d=== Waypoints do servidor ===§r")));
            return success(source, prompt);
        }
        if (scope != null && !"personal".equalsIgnoreCase(scope) && !"server".equalsIgnoreCase(scope)) {
            return failure(source, tr("invalid_scope", "Escopo inválido. Use personal ou server."));
        }
        boolean global = scope == null ? personal.isEmpty() : "server".equalsIgnoreCase(scope);
        Optional<Waypoint> target = global ? server : personal;
        if (target.isEmpty()) return failure(source, tr("no_waypoint_found", "Nenhum waypoint chamado §e%s§r encontrado.", name));
        Waypoint wp = target.get();
        if (!validDestination(source, wp.dimension(), wp.pos())) return failure(source, tr("invalid_destination", "Dimensão inválida ou coordenadas fora dos limites do mundo."));
        if (share) {
            MutableComponent message = Component.literal(PREFIX).append(tr("share.broadcast", "%s compartilhou o waypoint '§e%s§r' em %s na dimensão %s. ", player.getScoreboardName(),
                    name, wp.pos().toShortString(), formatDim(wp.dimension())));
            // Import through the normal save flow so a recipient's existing waypoint is protected.
            message.append(button(tr("share.add", "§b[Adicionar]§r"), waypointCommand("/gps import", name, wp.pos(), wp.dimension(), wp.style()),
                    tr("share.add_hint", "Adicionar '%s' aos seus waypoints pessoais", name)));
            source.getServer().getPlayerList().broadcastSystemMessage(message, false);
            return 1;
        }
        return navigateTo(source, player, name, global, wp);
    }

    private static int navigateTo(CommandSourceStack source, ServerPlayer player, String name, boolean serverScope, Waypoint wp) {
        if (GpsConfig.getInstance().requireCompass && !player.isHolding(Items.COMPASS)) {
            return failure(source, tr("compass_required", "§cVocê precisa segurar uma bússola para usar o GPS!§r"));
        }
        UUID pid = player.getUUID();
        ServerLevel level = (ServerLevel) player.level();
        var border = level.getWorldBorder();
        var plan = DimensionNavigation.plan(GpsConfig.getInstance().enableDimensionAssist,
                level.dimension().identifier().toString(), wp.dimension(),
                new DimensionNavigation.Point(wp.pos().getX(), wp.pos().getY(), wp.pos().getZ()), player.blockPosition().getY(),
                new DimensionNavigation.Limits(level.getMinY(), level.getMaxY(),
                        border.getMinX(), border.getMaxX(), border.getMinZ(), border.getMaxZ()));
        ServerGpsManager gps = ServerGpsManager.getInstance();
        // An invalid projection only rules out the fallback, not a nearby real portal.
        if (plan.status() == DimensionNavigation.Status.APPROACH || plan.status() == DimensionNavigation.Status.OUT_OF_RANGE) {
            gps.startCrossing(player, name, serverScope, wp, plan.goal());
            return 1;
        }
        if (!plan.accepted()) {
            NavigationNotice rejection = switch (plan.status()) {
                case DISABLED -> NavigationNotice.DISABLED;
                case UNSUPPORTED -> NavigationNotice.UNSUPPORTED;
                default -> throw new IllegalStateException("Unexpected navigation plan");
            };
            source.sendFailure(notice(rejection, formatDim(wp.dimension())));
            return 0;
        }

        BlockPos goal = wp.pos();
        var ticket = gps.beginRequest(player);
        success(source, tr("calculating_route", "Calculando rota para §e%s§r...", name));

        boolean flying = player.isFallFlying();
        Pathfinder.computeAsync(player, goal, result -> {
            if (!gps.isCurrent(ticket, player)) return;
            if (result.points().isEmpty()) {
                gps.clear(pid);
                failure(source, tr("route_not_found", "Não foi possível encontrar um caminho para §e%s§r. O destino é alcançável?", name));
            } else {
                Vec3 target = Vec3.atBottomCenterOf(goal);
                gps.setRoute(ticket, player, result, name, target, flying, wp.style(), plan.purpose());
                success(source, result.isFallback() ? fallbackWarning(name, result.points().size())
                        : tr("route_found", "Rota calculada! Siga a trilha de partículas (%s pontos).", result.points().size()));
            }
        });

        return 1;
    }

    private static int followPlayer(CommandSourceStack source, String targetName) throws CommandSyntaxException {
        ServerPlayer sender = source.getPlayerOrException();
        if (!GpsConfig.getInstance().enablePlayerTracking) return failure(source, tr("follow.disabled", "Rastreamento de jogadores desabilitado neste servidor."));
        if (GpsConfig.getInstance().requireCompass && !sender.isHolding(Items.COMPASS)) {
            return failure(source, tr("compass_required", "§cVocê precisa segurar uma bússola para usar o GPS!§r"));
        }
        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(targetName);
        if (target == null) return failure(source, tr("follow.not_found", "Jogador §e%s§r não encontrado ou offline.", targetName));
        if (target.equals(sender)) return failure(source, tr("follow.self_track", "Você não pode rastrear a si mesmo."));
        if (!target.level().dimension().equals(sender.level().dimension())) {
            return failure(source, tr("follow.dimension_mismatch", "Jogador está em uma dimensão diferente."));
        }
        ServerGpsManager gps = ServerGpsManager.getInstance();
        var ticket = gps.beginRequest(sender);
        success(source, tr("calculating_route", "Calculando rota para §e%s§r...", targetName));
        Pathfinder.computeAsync(sender, target.blockPosition(), result -> {
            if (!gps.isCurrent(ticket, sender)) return;
            if (!GpsConfig.getInstance().enablePlayerTracking) {
                gps.clear(sender.getUUID());
                failure(source, tr("follow.disabled", "Rastreamento de jogadores desabilitado neste servidor."));
            } else if (source.getServer().getPlayerList().getPlayer(target.getUUID()) != target) {
                gps.clear(sender.getUUID());
                failure(source, tr("follow.player_offline", "Jogador §e%s§r ficou offline. Rota cancelada.", targetName));
            } else if (!target.level().dimension().equals(sender.level().dimension())) {
                gps.clear(sender.getUUID());
                failure(source, tr("follow.dimension_changed", "Jogador §e%s§r mudou de dimensão. Rota cancelada.", targetName));
            } else if (result.isEmpty()) {
                gps.clear(sender.getUUID());
                failure(source, tr("route_not_found", "Não foi possível encontrar um caminho para §e%s§r. O destino é alcançável?", targetName));
            } else {
                gps.setTrackingRoute(ticket, sender, result, targetName, target.position(), "glow", target.getUUID());
                success(source, tr("follow.started", "Rota para §e%s§r iniciada! Atualizando a cada 5s.", targetName));
                gps.warnIfFallback(sender, result, targetName);
            }
        });
        return 1;
    }

    private static Component fallbackWarning(String name, int points) {
        return tr("route_blocked_fallback", "Rota calculada com trecho em linha reta até '%s' (%s pontos). "
                + "§eEsse trecho pode atravessar obstáculos ou áreas perigosas.§r", name, points);
    }

    private static boolean isOp(CommandSourceStack source) {
        return CommandPermissionLevels.LEVEL_GAMEMASTERS.check(source.permissions());
    }

    private static String formatDim(String dim) {
        return dim.contains(":") ? dim.split(":")[1] : dim;
    }
}
