package com.lumengps.navigation;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.lumengps.data.GpsConfig;
import com.lumengps.command.GpsCommand;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import com.lumengps.navigation.DimensionNavigation.Limits;
import com.lumengps.navigation.DimensionNavigation.Point;
import com.lumengps.navigation.DimensionNavigation.Purpose;
import com.lumengps.navigation.DimensionNavigation.Status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** No Minecraft bootstrap, registries, worlds, loader launch, framework or assertions-enable flag needed. */
public final class NavigationUnitTest {
    private static int checks;
    private static final String OW = DimensionNavigation.OVERWORLD;
    private static final String NETHER = DimensionNavigation.NETHER;
    private static final Limits LIMITS = new Limits(-64, 319, -29_999_984, 29_999_984, -29_999_984, 29_999_984);

    public static void main(String[] args) throws Exception {
        planning();
        lifecycle();
        configAndResources();
        menuRows();
        System.out.println("LUMENGPS_UNIT PASS " + checks + " checks; no Minecraft startup");
    }

    private static void planning() {
        var toNether = DimensionNavigation.plan(true, NETHER, OW, new Point(800, 200, -400), 70, LIMITS);
        equal(toNether.goal(), new Point(100, 70, -50), "Overworld destination converted into current Nether");
        equal(toNether.status(), Status.APPROACH, "cross-dimensional plan is an approach");
        equal(DimensionNavigation.plan(true, OW, NETHER, new Point(100, 5, -50), 80, LIMITS).goal(),
                new Point(800, 80, -400), "Nether destination converted into current Overworld");
        for (int coordinate : new int[]{0, 1, 7, 8, 9, -1, -7, -8, -9, 799, -799}) {
            int expected = switch (coordinate) {
                case 0, 1, 7 -> 0;
                case 8, 9 -> 1;
                case -1, -7, -8 -> -1;
                case -9 -> -2;
                case 799 -> 99;
                case -799 -> -100;
                default -> throw new AssertionError();
            };
            equal(DimensionNavigation.plan(true, NETHER, OW, new Point(coordinate, 123, coordinate), 64, LIMITS).goal(),
                    new Point(expected, 64, expected), "floor division on both axes: " + coordinate);
            equal(DimensionNavigation.plan(true, OW, NETHER, new Point(coordinate, -10, coordinate), 64, LIMITS).goal(),
                    new Point(coordinate * 8, 64, coordinate * 8), "multiply both axes: " + coordinate);
        }
        equal(DimensionNavigation.plan(true, NETHER, OW, new Point(-1, Integer.MIN_VALUE, 7), 64, LIMITS).goal(),
                new Point(-1, 64, 0), "waypoint height never scales into approach height");
        for (int y : new int[]{Integer.MIN_VALUE, -65, -64, 0, 319, 320, Integer.MAX_VALUE}) {
            int expected = y < -64 ? -64 : Math.min(y, 319);
            equal(DimensionNavigation.plan(true, NETHER, OW, new Point(0, -999, 0), y, LIMITS).goal().y(),
                    expected, "player height clamped inclusively: " + y);
        }
        equal(DimensionNavigation.plan(true, OW, NETHER, new Point(0, 99, 0), 64,
                new Limits(10, 10, -10, 10, -10, 10)).goal().y(), 10, "single build-height layer");
        for (int extreme : new int[]{Integer.MIN_VALUE, Integer.MAX_VALUE, 268_435_456, -268_435_457}) {
            equal(DimensionNavigation.plan(true, OW, NETHER, new Point(extreme, 64, 0), 64, LIMITS).status(),
                    Status.OUT_OF_RANGE, "multiplication cannot wrap X into world: " + extreme);
            equal(DimensionNavigation.plan(true, OW, NETHER, new Point(0, 64, extreme), 64, LIMITS).status(),
                    Status.OUT_OF_RANGE, "multiplication cannot wrap Z into world: " + extreme);
        }
        equal(DimensionNavigation.plan(true, NETHER, OW, new Point(Integer.MAX_VALUE, 0, Integer.MIN_VALUE), 64, LIMITS).status(),
                Status.OUT_OF_RANGE, "division result outside hard playable range rejected");
        var small = new Limits(-64, 319, -8, 8, -8, 8);
        equal(DimensionNavigation.plan(true, NETHER, OW, new Point(-64, 0, -64), 64, small).goal(),
                new Point(-8, 64, -8), "inclusive minimum border block");
        equal(DimensionNavigation.plan(true, NETHER, OW, new Point(63, 0, 63), 64, small).goal(),
                new Point(7, 64, 7), "last whole block inside maximum border");
        for (Point target : List.of(new Point(-65, 0, 0), new Point(64, 0, 0), new Point(0, 0, -65), new Point(0, 0, 64))) {
            equal(DimensionNavigation.plan(true, NETHER, OW, target, 64, small).status(), Status.OUT_OF_RANGE,
                    "each border direction rejected: " + target);
        }
        equal(DimensionNavigation.plan(true, NETHER, OW, new Point(0, 0, 0), 64,
                new Limits(-64, 319, 0.25, 10.25, 0.25, 10.25)).status(), Status.OUT_OF_RANGE,
                "fractional border must contain the entire estimated block");
        check(!new Limits(-64, 319, -1e12, 1e12, -1e12, 1e12).containsHorizontal(30_000_000, 0), "hard upper world limit enforced despite wide border");
        check(new Limits(-64, 319, -1e12, 1e12, -1e12, 1e12).containsHorizontal(-30_000_000, 0), "hard minimum world coordinate inclusive");
        check(!new Limits(-64, 319, -1e12, 1e12, -1e12, 1e12).containsHorizontal(-30_000_001, 0), "below hard minimum world coordinate rejected");
        equal(DimensionNavigation.plan(true, OW, NETHER, new Point(3_749_997, 0, -3_749_998), 64, LIMITS).goal(),
                new Point(29_999_976, 64, -29_999_984), "multiplication at last usable default-border coordinates");
        equal(DimensionNavigation.plan(true, OW, NETHER, new Point(3_749_998, 0, 0), 64, LIMITS).status(),
                Status.OUT_OF_RANGE, "multiplication at upper default border rejected without clamp");
        check(LIMITS.containsHorizontal(-29_999_984, 29_999_983), "normal default border extremes accepted");
        equal(DimensionNavigation.plan(false, NETHER, OW, new Point(800, 70, 800), 80, LIMITS).status(), Status.DISABLED, "opt-in off rejects mismatch");
        for (String[] pair : List.of(new String[]{OW, "minecraft:the_end"}, new String[]{"minecraft:the_end", OW},
                new String[]{NETHER, "example:moon"}, new String[]{"example:moon", NETHER}, new String[]{"example:a", "example:b"})) {
            equal(DimensionNavigation.plan(true, pair[0], pair[1], new Point(0, 64, 0), 64, LIMITS).status(),
                    Status.UNSUPPORTED, "unsupported pair: " + String.join(" -> ", pair));
        }
        for (boolean enabled : List.of(false, true)) {
            for (String dimension : List.of(OW, NETHER, "minecraft:the_end", "example:moon")) {
                Point point = new Point(Integer.MAX_VALUE, -999, Integer.MIN_VALUE);
                var direct = DimensionNavigation.plan(enabled, dimension, dimension, point, 100, LIMITS);
                equal(direct.status(), Status.DIRECT, "same-dimension behavior unaffected: " + dimension + "/" + enabled);
                equal(direct.goal(), point, "same-dimension exact coordinates/height retained: " + dimension + "/" + enabled);
            }
        }
        check(!toNether.purpose().isFinalDestination(), "approach arrival is intermediate, never waypoint arrival");
        check(Purpose.WAYPOINT.isFinalDestination(), "normal arrival retains final-destination policy");
        check(!Purpose.PORTAL_APPROACH.isFinalDestination(), "portal arrival remains intermediate");
        check(!Purpose.PORTAL_APPROACH.canContinue(false) && Purpose.PORTAL_APPROACH.canContinue(true),
                "portal route follows dimension assistance toggle");
        check(!Purpose.DIMENSION_APPROACH.canContinue(false), "OP disabling assist blocks pending/installed approaches");
        check(Purpose.DIMENSION_APPROACH.canContinue(true), "enabled approach may continue");
        check(Purpose.WAYPOINT.canContinue(false), "assist toggle does not stop same-dimension navigation/tracking");
        check(toNether.accepted(), "approach accepted");
        var rejected = DimensionNavigation.plan(false, NETHER, OW, new Point(0, 0, 0), 64, LIMITS);
        check(!rejected.accepted() && rejected.goal() == null, "rejected plan cannot expose a route goal");
        expectFailure(rejected::purpose, IllegalStateException.class, "rejected plan cannot become an arrival purpose");
        expectFailure(() -> new Limits(1, 0, -1, 1, -1, 1), IllegalArgumentException.class, "invalid build height rejected");
        expectFailure(() -> new Limits(0, 1, Double.NaN, 1, -1, 1), IllegalArgumentException.class, "NaN border rejected");
        expectFailure(() -> new Limits(0, 1, -1, Double.POSITIVE_INFINITY, -1, 1), IllegalArgumentException.class, "infinite border rejected");
        expectFailure(() -> new Limits(0, 1, 1, -1, -1, 1), IllegalArgumentException.class, "reversed border rejected");
    }

    private static void menuRows() throws Exception {
        // The row factory needs no registries/world. Full command registration does; see retained failure evidence.
        var rowFactory = GpsCommand.class.getDeclaredMethod("makeToggleRow", Component.class, String.class, boolean.class, boolean.class);
        rowFactory.setAccessible(true);
        Component label = Component.literal("Dimension assistance");
        Component readOnly = (Component) rowFactory.invoke(null, label, "enableDimensionAssist", false, false);
        check(clickCommands(List.of(readOnly)).isEmpty(), "production read-only row has no mutation command");
        check(!readOnly.getString().contains("[Alternar]") && readOnly.getString().contains("DESLIGADO"), "production read-only row retains state without control");
        Component enabledControl = (Component) rowFactory.invoke(null, label, "enableDimensionAssist", false, true);
        equal(clickCommands(List.of(enabledControl)), List.of("/gps config set enableDimensionAssist true"), "production editable row enables assistance");
        Component disabledControl = (Component) rowFactory.invoke(null, label, "enableDimensionAssist", true, true);
        equal(clickCommands(List.of(disabledControl)), List.of("/gps config set enableDimensionAssist false"), "production editable row disables assistance");
    }

    private static List<String> clickCommands(List<Component> messages) {
        return messages.stream().flatMap(NavigationUnitTest::components).map(c -> c.getStyle().getClickEvent())
                .filter(ClickEvent.RunCommand.class::isInstance).map(ClickEvent.RunCommand.class::cast)
                .map(ClickEvent.RunCommand::command).toList();
    }

    private static Stream<Component> components(Component component) {
        return Stream.concat(Stream.of(component), component.getSiblings().stream().flatMap(NavigationUnitTest::components));
    }

    private static void lifecycle() {
        var requests = new NavigationRequests();
        UUID owner = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID other = UUID.fromString("00000000-0000-0000-0000-000000000002");
        var first = requests.begin(owner, OW);
        check(requests.isCurrent(first, OW), "new request can complete in origin dimension");
        check(!requests.isCurrent(first, NETHER), "pending/installed request rejected in a different dimension");
        var second = requests.begin(owner, OW);
        check(!requests.isCurrent(first, OW) && requests.isCurrent(second, OW), "same-dimension replacement invalidates old callback");
        var independent = requests.begin(other, OW);
        requests.invalidate(owner);
        check(!requests.isCurrent(second, OW), "clear invalidates pending callback and installed-route token");
        check(requests.isCurrent(independent, OW), "clearing one player preserves another request");
        var reconnect = requests.begin(owner, OW);
        check(!requests.isCurrent(first, OW) && !requests.isCurrent(second, OW), "reconnect cannot revive earlier identities");
        requests.invalidate(owner); // Same invalidation used by disconnect and AFTER_PLAYER_CHANGE_LEVEL.
        check(!requests.isCurrent(reconnect, OW), "disconnect invalidates request");
        var beforePortal = requests.begin(owner, OW);
        requests.invalidate(owner);
        check(!requests.isCurrent(beforePortal, OW) && !requests.isCurrent(beforePortal, NETHER),
                "dimension event invalidates even if player returns before callback");
        var newDimension = requests.begin(owner, NETHER);
        List<String> installed = new ArrayList<>();
        Runnable obsoleteCompletion = () -> { if (requests.isCurrent(beforePortal, NETHER)) installed.add("obsolete"); };
        Runnable currentCompletion = () -> { if (requests.isCurrent(newDimension, NETHER)) installed.add("current"); };
        currentCompletion.run();
        obsoleteCompletion.run();
        equal(installed, List.of("current"), "out-of-order async completion retains only current request");
        requests.clearAll();
        check(!requests.isCurrent(independent, OW) && !requests.isCurrent(newDimension, NETHER), "server stop clears all players and recalculation leases");
        check(!requests.isCurrent(null, OW), "null callback token rejected");
    }

    private static void configAndResources() throws Exception {
        Gson gson = new Gson();
        GpsConfig absent = gson.fromJson("{}", GpsConfig.class);
        check(!absent.enableDimensionAssist, "missing/legacy config defaults to disabled");
        GpsConfig legacy = gson.fromJson("{\"showHud\":false,\"allowWater\":true,\"enablePlayerTracking\":false}", GpsConfig.class);
        check(!legacy.enableDimensionAssist && !legacy.showHud && legacy.allowWater && !legacy.enablePlayerTracking,
                "legacy custom config values retained");
        check(absent.allowBuildHints && legacy.allowBuildHints, "new and legacy servers allow building hints by default");
        GpsConfig enabled = gson.fromJson("{\"enableDimensionAssist\":true,\"confirmOverwrite\":false}", GpsConfig.class);
        GpsConfig reloaded = gson.fromJson(gson.toJson(enabled), GpsConfig.class);
        check(reloaded.enableDimensionAssist && !reloaded.confirmOverwrite, "new flag round-trips without resetting old fields");
        JsonObject english = gson.fromJson(Files.readString(Path.of("src/main/resources/assets/lumengps/lang/en_us.json")), JsonObject.class);
        JsonObject portuguese = gson.fromJson(Files.readString(Path.of("src/main/resources/assets/lumengps/lang/pt_br.json")), JsonObject.class);
        equal(english.keySet(), portuguese.keySet(), "same translation keys in both languages");
        for (String key : english.keySet()) {
            String en = english.get(key).getAsString();
            String pt = portuguese.get(key).getAsString();
            check(!en.isBlank() && !pt.isBlank() && placeholders(en) == placeholders(pt),
                    "nonempty translations with matching placeholders: " + key);
        }
        for (NavigationNotice notice : NavigationNotice.values()) {
            check(english.has(notice.key()) && portuguese.has(notice.key()), "both language resources include " + notice.key());
            equal(portuguese.get(notice.key()).getAsString(), notice.fallback(), "vanilla fallback matches Portuguese resource: " + notice);
        }
    }

    private static int placeholders(String text) { return text.split("%s", -1).length - 1; }
    private static void equal(Object actual, Object expected, String label) {
        if (!java.util.Objects.equals(actual, expected)) throw new AssertionError(label + " [actual=" + actual + ", expected=" + expected + "]");
        check(true, label);
    }
    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        checks++;
        System.out.println("PASS " + label);
    }
    private static void expectFailure(Runnable action, Class<? extends Throwable> expected, String label) {
        try { action.run(); } catch (Throwable failure) {
            check(expected.isInstance(failure), label);
            return;
        }
        throw new AssertionError(label + " did not throw");
    }
}
