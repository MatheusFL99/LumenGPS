# Assisted inter-dimensional navigation

## Current behavior

`enableDimensionAssist` defaults to `false`. OPs can change it with `/gps config set enableDimensionAssist true`. The mod uses server-side particles and vanilla chat components with Portuguese fallbacks. Both language resources contain every `NavigationNotice` key.

`/gps go <name> [personal|server]` and `/gps <name>` resolve the original waypoint and scope through the same command flow. Assistance supports Overworld and Nether. Same-dimension navigation follows the ordinary waypoint flow.

## Portal search contract

- Search active Nether portal blocks in the player's current dimension within a horizontal radius of 64 blocks from the request position, across the dimension's build height.
- Consider already loaded chunks only. Portal discovery never generates chunks, loads them from disk, or scans distant region files. An unlit obsidian frame has no active portal blocks and is excluded.
- Choose the closest eligible active portal block by squared 3D distance. Selection describes proximity to the player. Minecraft determines the portal linkage and arrival location.
- Bound the amount of search work per server tick. Read live chunks on the server thread and fence completion with the current navigation ticket so a cancelled or replaced request cannot install its result.
- If no eligible portal is found, show an explicit notice with the loaded-chunk/radius limit and route to the 8:1 estimate. Project only destination X/Z into the current dimension, using floor division for Overworld-to-Nether conversion and overflow-safe multiplication in the opposite direction. Use current/clamped player Y. Reject an estimate outside the world border or hard coordinate limits.
- Terrain and actual portal linkage determine traversal. GPS never creates portals or teleports players.

## Continuation contract

An assisted request retains the resolved waypoint name, personal/server scope, original destination and particle style from search through approach and portal crossing. Reaching the portal or estimate gives an intermediate arrival notice and keeps the continuation pending. `/gps clear`, another accepted route, disconnect and server stop discard it.

After the player changes into the destination dimension, invalidate the old calculation ticket, revalidate the waypoint in the original scope, and compute a fresh route from the new position. The player receives a resume notice and follows the particle trail without issuing `/gps go` again.

Assistance being disabled cancels a pending or active assisted request. Entering an incompatible dimension cancels it with an explanatory notice. A missing or changed waypoint cancels continuation. Results from older async calculations must not overwrite a later route, including after a leave-and-return transition. Scope conflicts are resolved before starting a request and cannot silently switch a personal waypoint to a server waypoint during continuation.

Player tracking remains subject to its existing same-dimension rules.

## Verification

The repository currently pins Java 25 in `build.gradle`, Gradle 9.9.2 in the wrapper, and Minecraft 26.4.1 in `gradle.properties`. Existing dependency-free `unitTest` runs as part of `build`. The separate `verificationJar` contains the optional disposable-server probe and is excluded from the release JAR.

```powershell
.\gradlew.bat --no-daemon --console=plain build verificationJar
git diff --check
```

Compilation and headless tests verify the code and translation contracts they exercise. Runtime portal discovery, automatic continuation, rendering and event wiring require server integration or manual game evidence. The earlier report `dimension-navigation-qa.md` records the previous estimate-only version and does not validate this extension.

## Runtime acceptance checklist

- [ ] Enable assistance and create two active portals at different distances from the player. Route to a waypoint in the other supported dimension through both `/gps go` and the shortcut. Check that the closest eligible loaded portal is selected, including vertical separation.
- [ ] Repeat with an unlit frame, a portal beyond 64 horizontal blocks and a portal in an unloaded chunk. Confirm the predictable estimate fallback and its chat notice when no eligible portal exists.
- [ ] Reach the approach target. Confirm the intermediate message, cross a real portal and observe automatic routing toward the original waypoint. Test personal/server scopes, duplicate names and each particle style.
- [ ] Remove or overwrite the destination during the approach. Confirm cancellation on continuation. Repeat after disabling assistance and after entering The End.
- [ ] Cancel or replace a request while portal search/pathfinding is pending and just before crossing. Confirm obsolete callbacks cannot restore it. Repeat after approach arrival, disconnect/reconnect and a leave-and-return transition.
- [ ] Confirm EN/PT keys and placeholders match, Portuguese fallback text is readable on vanilla clients, and all new chat/HUD messages use `NavigationNotice`.

## Disposable-server probe

After reviewing and accepting the Minecraft EULA, run the dimension-specific probe in a new disposable server directory.

```powershell
.\scripts\verify-server.ps1 -AcceptMinecraftEula -Dimensions
```

The probe flag `-Dlumengps.verification.dimensions=true` selects `DimensionVerification` and bypasses the general `ServerVerification` scenario. It uses synthetic players, real commands, active portal-block fixtures, actual async pathfinding and cross-level `ServerPlayer.teleportTo` calls. Portal blocks are placed directly to isolate discovery. Physical portal entry, client rendering and portal-link selection require the runtime checklist above.

## Current runtime evidence (2026-12-03)

`build/verification/dimension-events/dimension-verification-result.txt` reports **PASS 16**. The corresponding `server.log` records a Fabric 26.3 dedicated server with Java 25, synthetic player registration, real GPS command execution, actual async pathfinder completion and `teleportTo` dimension changes that trigger the Fabric event listener. The server shut down normally after the checks.

The probe verified nearest portal selection with horizontal/vertical alternatives and an obsidian decoy, personal/server scope and style, intermediate arrival preserving continuation, automatic resume, the shortcut, clear-before-transition, removed waypoint, disabling during search, incompatible dimension, route replacement, explicit 8:1 fallback and absence of late revival after the worker deadline. The fallback fixture places the player outside the search radius of the portals. The probe reads route state through test-only reflection and checks notices by translation key.

The first run under `build/verification/dimension-current` failed a test assertion comparing rendered English text against the Portuguese fallback. The assertion was corrected to inspect `TranslatableContents.getKey()`. The successful run above uses that correction and real cross-level teleports. Both runs retain their raw logs.

These checks use direct active-block fixtures and synthetic cross-level teleportation. Manual physical portal entry, actual portal linkage and vanilla-client rendering remain pending. No new EULA was accepted for this run. The disposable directory reused the previously accepted `run/eula.txt`, and cached dependencies supplied the runtime. Existing gameplay worlds and configuration were preserved.
