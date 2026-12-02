# Assisted inter-dimensional navigation

Task: LumenGPS-DIMENSIONS. Base: `origin/main`, merge commit `8c7839b` (Minecraft 26.3 / LumenGPS 1.1.0). Status: implemented with headless checks; independent review and owner manual validation pending.

## Behavior and acceptance

- Implement the coordinate-conversion alternative requested by the owner. There is no portal registry today; this feature must not claim to know an existing portal, create one, teleport a player or scan/load distant chunks to discover portals.
- Add `enableDimensionAssist`, default `false`, preserving old config-file behavior. Only OPs can change it, through the existing server-authorized config command/menu. Non-OP viewing remains read-only.
- Existing `/gps go <name> [personal|server]`, its shortcut and list actions use the same resolved waypoint and scope. Same-dimension navigation keeps its current behavior.
- When enabled, a waypoint in the other member of the Overworld/Nether pair produces a route to the equivalent horizontal position in the player's CURRENT dimension. An Overworld target (800, -400) is approached at Nether (100, -50); a Nether target (100, -50) is approached at Overworld (800, -400). These examples are X/Z pairs, not X/Y coordinates.
- Scale X/Z only. Negative fractions must use floor semantics (e.g. Overworld -1 becomes Nether -1, not 0). Do not scale height. Choose an appropriate Y in the current level, using the player's height constrained to its build limits. Prevent overflow and reject out-of-border/out-of-range projected coordinates explicitly instead of silently changing the destination.
- Explain in chat and HUD that the destination is an ESTIMATE for a dimensional crossing and that no portal or safe passage is guaranteed. Reaching it must not claim arrival at the actual waypoint. Explain that the player crosses a portal manually and runs `/gps go` again in the destination dimension.
- Disabled assistance and unsupported pairs (End/custom dimensions) retain a clear dimension-mismatch response and do not start a route. No cross-dimensional player tracking is added.
- Pending calculations and installed routes must not leak into a different dimension or reappear after clear, disconnect or replacement by another navigation request. Preserve the existing server-thread callback contract. Cover the new lifecycle logic with reproducible tests.
- Preserve personal/global waypoint schemas and files, server OP controls, waypoint styles, command scope conflict handling and same-dimension behavior. Add matching English/Portuguese resource keys for new messages, with a vanilla-client-compatible fallback if needed by the existing server-side architecture.
- Version the feature as 1.2.0, update bilingual README/help/changelog, and provide a short manual test checklist for the owner.

## Verification boundary set by the owner

The owner will perform manual in-game validation. Do NOT start Minecraft clients or servers, `runClient`, `runServer`, dedicated-server probes, GUI tests or existing `verify-server.ps1` for this task. Compilation, packaging, unit tests and other tests that do not start the game are authorized.

Use dependency-free headless Java tests with explicit failing assertions and a reproducible Gradle task wired into `check`/`build`; do not introduce a testing framework or unnecessary dependencies. Isolate the conversion/planning/request-lifecycle logic enough to test actual production code without starting Minecraft. Compile the existing verification source set, updating its assumptions about the number of config fields if necessary, but do not execute it.

Automated acceptance covers both conversion directions, positive/negative/zero/edge/overflow coordinates, height/border handling, config default and permissions where feasible without starting the game, supported/unsupported/disabled plans, unchanged same-dimension decisions, intermediate-vs-final arrival and stale callback invalidation. Report exactly what was tested and any integration behavior left for manual validation. Independent review must finish with no unresolved critical/high findings.

## Delivery

Work only in `C:\Users\mathe\Projects\LumenGPS-dimension-navigation`, branch `feature/dimension-navigation`. Preserve the original dirty checkout and the previous migration worktree. Implementation hands ownership back before independent review. Commit/push on this feature branch and a PR targeting `main` are authorized by the standing project instructions; no merge, main push or public release. Document manual validation as pending rather than claiming the game was tested.

## Implementation decisions (2026-12-02)

- Version **1.2.0**. Toolchain, Minecraft/Fabric dependencies, wrapper and waypoint storage classes/files are unchanged. Only the optional config field is added; an absent legacy field remains `false`. Config-path lookup is now lazy so the real config class can be deserialized in headless tests without initializing Fabric or touching disk.
- `navigation/DimensionNavigation` is the production pure planner. Same-dimension plans retain the original waypoint coordinates, including Y. Cross-dimensional plans scale only destination X/Z into the current dimension, use `floorDiv` for division and `long` multiplication before range checks, and clamp player Y to inclusive current build limits. Minecraft 26.3's actual `getMaxY()` was checked in the cached official artifact: it is inclusive.
- The entire estimated block must fit within the current border, including fractional borders; X/Z are never adjusted to force acceptance. Minecraft's hard horizontal range `[-30000000, 30000000)` also applies before narrowing to block integers. Invalid estimates return an explicit error. Border/build-limit snapshots are taken when planning; this is not continuous border following or a safe-terrain guarantee.
- A route has an explicit purpose: final waypoint or intermediate dimensional approach. An approach uses the projected goal for its arrival/distance check, while same-dimension paths retain the existing end-point behavior and radius. Approach arrival sends only the intermediate message and no final waypoint arrival chime. Chat, HUD and help disclaim portals/safety and explain manual crossing and `/gps go` again.
- Each accepted `go`/`follow` request clears the previous route and receives a unique opaque ticket bound to the player and origin dimension. Rejected plans or unresolved scope choices leave an existing request alone. Tokens fence initial callbacks, installed-route ticks and tracking recalculations. Clear/disconnect/arrival/server stop invalidate tickets; Fabric's actual `AFTER_PLAYER_CHANGE_LEVEL` event invalidates them even if the player leaves and returns before a callback. Online player identity is checked before accepting a result.
- Tracking remains same-dimension only. Only one recalculation is in flight per request; late completions cannot restore a cleared/replaced route. Worker calculations may finish within the existing bounded pathfinder timeout, but invalid callbacks are ignored on the server thread. The existing pathfinder callback-thread contract is unchanged.
- OP disabling dimension assistance also blocks an approach callback before installation and cancels an installed approach on the next tick. It does not cancel ordinary same-dimension navigation/tracking. The existing `COMMANDS_GAMEMASTER` guard remains on the shared config `set` branch; its menu now has ten options and still shows no toggle controls to non-OPs.
- New notices have matching English/Portuguese keys and explicit Portuguese `translatableWithFallback` text, consistent with the existing server-side language. Vanilla clients can read the fallback without installing mod resources.

## Automated validation and limits

Commands run from this worktree only:

```powershell
.\gradlew.bat --no-daemon --console=plain unitTest
.\gradlew.bat --no-daemon --console=plain build verificationJar --rerun-tasks --warning-mode all
git diff --check
Get-FileHash .\build\libs\lumengps-1.2.0.jar -Algorithm SHA256
jar tf .\build\libs\lumengps-1.2.0.jar
```

The final build ran **141 explicit headless assertions**, passed all ten build tasks, generated release/source JARs and **compiled** the existing probe. The `unitTest` Java runner is a dependency-free source set connected to `check`/`build`; it does not call Minecraft bootstrap, Fabric launch, a client/server main, create a world, or use a test framework. `test NO-SOURCE` is not counted as a passing suite.

Checks cover both directions, zero/positive/negative coordinates and floor boundaries, overflow/extreme and world/border coordinates, inclusive height clamping, assistance off, supported/unsupported/same-dimension plans, intermediate/final purpose, disabling assistance mid-request policy, ticket replacement/clear/disconnect/leave-and-return/server-stop invalidation and out-of-order completion. They also deserialize/round-trip the real config with legacy fields, check all new language keys/placeholders/fallbacks, and call the actual production menu-row factory for read-only/editable states.

One exploratory test attempted to register the full command tree headlessly. The Minecraft permission codec initializes a registry and failed with `Not bootstrapped`; log and exit **1** are retained in `build/evidencias/dimensions-implementacao/unit-command-contracts.txt`. No bootstrap/game launch was added to bypass that boundary. Final tests exercise the real row factory instead; direct command authorization is checked statically against the preserved OP predicate and remains an in-game/manual integration item. Headless Gson tests cover serialization/defaults, not Fabric-backed file load/save. Pure ticket tests cover the production gate, not a running server/event loop.

Evidence is under `build/evidencias/dimensions-implementacao/`: final build log `build-final-v2.txt`, API inspections, initial spec/hash inventory, packaging/preservation checks, final diff and `resultado.json`. The prior failed exploration and earlier successful runs remain available. Existing Gradle resource-processing deprecation/native-access warnings remain visible; no warnings or checks were suppressed.

**No Minecraft client or server, GUI, `runClient`, `runServer`, dedicated probe or `verify-server.ps1` was started.** No personal world/config, original checkout or previous migration worktree was written. Normal Gradle/Loom caches and build/test artifacts were produced. Runtime rendering, world traversal, portal crossing, live event wiring and authorization/network behavior are explicitly unverified for this version. Independent review is required before remote delivery; the author does not grant acceptance.

## Owner manual checklist (pending; not executed)

- [ ] On a disposable copy with legacy config missing the new flag, confirm assistance is off and cross-dimensional `go` still gives a clear mismatch. Confirm same-dimension routes/styles/arrival are unchanged.
- [ ] As non-OP, view `/gps config` with ten values/no toggles and attempt direct `/gps config set enableDimensionAssist true`; confirm denial and unchanged config. As OP, enable/save/reload it without resetting old values.
- [ ] From Nether, route toward an Overworld waypoint at X/Z `(800, -400)`; expect `(100, -50)` in the current dimension at current/clamped Y. From Overworld, route to Nether `(100, -50)`; expect `(800, -400)`. Include `-1` division, both scopes, duplicate-name scope choice, shortcut and list Go.
- [ ] Check chat/HUD explicitly label the estimate and disclaim portal/safety. At the estimate, confirm the intermediate message rather than waypoint arrival. Cross a real portal manually and issue `/gps go` again toward the original unchanged waypoint.
- [ ] Test unsupported End/custom pairs, a reduced/fractional border and out-of-range projections; confirm explicit rejection without silently changing X/Z. Check high/low player height limits on a safe test fixture.
- [ ] Start a slow request, immediately clear or replace it, disconnect/reconnect, or change dimension and return. Confirm no obsolete success message, route revival or particle coordinates from the old world. Repeat while a tracking recalculation is pending.
- [ ] Disable assistance while an estimate is pending/active; confirm no late installation and cancellation on the next tick. Confirm the flag does not stop a normal same-dimension route.
- [ ] Confirm ordinary same-dimension tracking still works and cross-dimensional tracking is still rejected; verify waypoint/config persistence and no new portal/storage files.

## Handoff identity

Release JAR: `build/libs/lumengps-1.2.0.jar`, SHA256 `261EDB4DBDBC9A7B7EE8DA11386BC04698D08C36936F69D00EB5BE89FFD76E3F`. Release/source inspection passed 132 packaging/preservation checks, including exclusion of test/probe classes, all eleven new translation keys, source-JAR identity and preservation of the original acceptance text.

The exact artifact/hash, file manifest and command exits are recorded in `build/evidencias/dimensions-implementacao/resultado.json` and `manifest-sha256.json`. Ownership is returned to the Coordinator for independent review. No commit, push, PR, merge or release was performed by implementation.
