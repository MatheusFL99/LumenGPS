# Minecraft 26.3 — independent QA

Task: `LumenGPS-MC263-QA`. Date: 2026-12-01. QA execution finished; **release acceptance is withheld** for reviewer finding **REV-01 (high)** and the remaining validation limits below. No implementation source was changed. Ownership of Gradle/client/server execution is returned to the Coordinator.

## Version and reproducibility

- Worktree: `LumenGPS-mc26.3`, branch `update/minecraft-26.3`, base `704512f74cd0b12a76a3785d6e5b76b5912ec842`; changes are uncommitted.
- Release JAR SHA256: `E7B1F4DE3DCB663216BF492D0AFFEBF57D4BDAF2934F3FC38D0F99FEDD025B25`.
- All 14 handoff hashes match before QA, after client testing, and after a fresh build. The three original-repository preservation hashes also match.
- Java 25.0.3, wrapper Gradle 9.6.0, Loom 1.17.21, Loader 0.19.3, Fabric API 0.168.0+26.3, Minecraft 26.3, LumenGPS 1.1.0.
- Both `build verificationJar --warning-mode all` and `build verificationJar --rerun-tasks --warning-mode all` completed with exit 0. The latter executed all eight build tasks, including Java compilation, and reproduced the same release JAR. `test NO-SOURCE` is **not** a passing test suite. No test framework, lint or CI was added.
- The fresh build reports the existing `Task.project` execution-time deprecation in resource processing; this warns about future Gradle 10 compatibility, without failing this build.
- Existing dedicated-server probe records were audited, not rerun: PASS 29 and PASS 31 after restart; its installed release JAR hash matches. Those synthetic-player assertions are separate from the real GUI observations below.

## Real client and isolated data

The GUI was launched through OpenBot `computer_use` and the repository wrapper. A QA-owned Gradle init file selects `build/qa-client-mc263` as the run directory and `LumenQA` as the offline development profile. A new creative test world, `aLumenGPS QA 26.3`, was created through the game UI. No personal profile, world or credential was used.

The first `runClient` failed before displaying its window: native `EXCEPTION_ACCESS_VIOLATION` in `vulkan-1.dll`, during Minecraft's Vulkan availability check. The crash stack has no LumenGPS frame. This suggests a graphics/runtime issue, but a vanilla control was not run, so attribution is not conclusively isolated. The saved crash report and first log preserve this failure.

Inspection of the actual Minecraft 26.3 classes confirmed the supported `--graphicsBackend OPENGL` argument. With this argument the second launch rendered successfully on the existing AMD Radeon driver, loaded the mod, entered the world and remained usable through two integrated-server sessions. Normal shutdown ended `runClient` with `BUILD SUCCESSFUL`. **Default/Vulkan startup remains a compatibility limitation on this machine.** No driver or system graphics setting was changed.

`runClient` loads development classes/resources, rather than the packaged release JAR directly. All 18 production class entries in the JAR match those development class files byte-for-byte. The dedicated-server records cover actual packaged-JAR loading; a packaged-JAR/vanilla-client multiplayer session was not performed.

Offline-profile user-property/Realms authentication errors appear in the log. They did not prevent local singleplayer testing. No authentication workaround was attempted. Background input occasionally produced no effect; those actions were not counted, and the affected commands were reissued through the supported foreground route and verified in chat/logs.

## Acceptance matrix

All evidence names below are under `build/evidencias/qa/`; `client-session.log` and `scenario-chat.txt` contain the observed command results and timestamps.

| Scenario | Expected | Observed / classification | Evidence |
| --- | --- | --- | --- |
| Integrated startup | Mod initializes and a real player joins | Approved with OpenGL: joins at 17:33:26 and again at 17:42:05 | `01-client-start.png`, `08-world-entered.png`, client log |
| `/gps help` | Help text appears | Approved: supported commands rendered in chat | `11-chat-focus.png`, 17:33:47 log |
| `/gps add`, `addcord`, `list` | Correct personal coordinates and entries | Approved: current-position `qa_home`; coordinate `qa_route`/`qa_flat`; persisted `qa_far`; list shows clickable controls | `20-cancel-click.png`, waypoint JSON, chat log |
| `/gps go` and render | Route completes asynchronously; particles and distance HUD appear | Approved: real green/teal trail and `30m (qa_route)` HUD rendered | `15-particles-hud.png` |
| Actual movement and arrival | Distance falls and route reports arrival within its configured radius | Approved for the final segment: natural-terrain taps reduced 30m to 29m; on the flat fixture, teleport to about 10m away, then 100 discrete W taps triggered arrival | `16-walking-attempt.png`, `18-walk-arrival.png`, 17:36:38 log |
| Removal cancel | Confirmation precedes deletion; Cancel keeps the waypoint | Approved: clicked Cancel, list still included `qa_home` | `19-remove-confirmation.png`, `20-cancel-click.png` |
| Removal confirm | List Remove opens confirmation; Yes deletes | Approved: actual clicks on Remove and Yes produced removal; entry remained absent after reentry | `21-remove-list-click.png`, `22-remove-yes-click.png`, waypoint JSON |
| Persistence / reentry | Same player's saved entries survive world shutdown/reload | Approved: saved/quit, reopened the same world, list restored `qa_route`, `qa_flat`, `qa_far`; deleted `qa_home` stayed absent | `31-world-list.png`, `33-reentry-unloaded-route.png`, 17:42:22 log |
| Terrain / obstacle | Route respects a solid wall | Limited: route recalculated around a 7-wide, 4-high stone wall; visible trail bends around its left edge. Full manual traversal was not completed | `23-obstacle-route.png` |
| Unloaded saved region | Bounded navigation request returns without crashing while target chunk is unloaded | Approved for bounded route creation, limited for path fidelity: saved region exists; `/execute unless loaded 1024 72 1024 run say QA_TARGET_UNLOADED` confirmed unload; response arrived in about 8s and rendered an elevated fallback trail, HUD 1750m | `33-reentry-unloaded-route.png`, `34-unloaded-particles.png`, 17:42:25–34 log |
| `/gps clear` | Active trail stops | Approved: success message and subsequent views without the trail | `35-clear-overwrite-prompt.png`, 17:38:35 / 17:43:38 log |
| Duplicate / overwrite cancel | Existing coordinates are not replaced before confirmation or after Cancel | Approved: prompt shown; actual Cancel click; before/after JSON hashes are identical | `35-clear-overwrite-prompt.png`, `36-overwrite-cancel-click.png`, `overwrite-cancel-integrity.json` |
| Missing waypoint | Error without starting a route | Approved: `qa_missing` rejected | 17:40:16 log |
| Tracking negative cases | Reject self and missing/offline player | Approved: both errors rendered | `28-nether-mismatch.png`, 17:40:54–56 log |
| Dimension mismatch | Reject Overworld waypoint while in Nether | Approved: actual dimension teleport, then `/gps go qa_flat` returned the dimension error; returned to Overworld afterward | `28-nether-mismatch.png`, 17:41:02 log |
| Positive tracking / timed recalculation | Follow a second real player and react to motion/disconnect/dimension | Not executed in GUI: one real player was used. Existing probe covers synthetic follow/disconnect, not real multiplayer rendering | Dedicated probe records only |
| Vanilla-client multiplayer | Unmodified client connects to Fabric server and uses GPS | Not executed; the GUI session was a modded development client and integrated server | Explicit limit |
| Other clickable flows | Execute list Go, Share/Add, and overwrite Yes | Not executed; controls were rendered, but only Remove/Yes/Cancel and overwrite Cancel were actually clicked | Explicit limit |
| Non-OP global config mutation | Deny mutation of shared policy | Acceptance withheld: reviewer REV-01 reports a pre-existing missing OP guard. Reviewed source/bytecode finding; not independently reproduced with a non-OP socket client in this QA pass | `build/evidencias/revisor/resultado.json` |

The unloaded-region test does not prove that a continuous 1750m walkable terrain route exists: the visible result was an elevated fallback, consistent with the documented bounded search contract. The natural-terrain test and wall test establish rendering/path creation, not exhaustive traversal or path optimality.

## Cleanup and handoff

- Saved and exited the integrated world, then used **Quit Game**. Both client PIDs and all identified QA launcher/wrapper/daemon PIDs are absent; no QA server/helper was left running. The pre-existing unrelated Gradle process was not touched. See `cleanup.json`.
- Synthetic world/config/assets and screenshots/logs are retained under ignored `build/`; normal Loom/Gradle caches were populated. They are evidence, not user data. No installation, commit, push, PR, publication, credential change or personal-world mutation occurred.
- Only this report and QA-owned evidence/helpers/environment were authored. Implementation/reviewer reports and production sources were preserved. `git diff --check` passed.
- Full details and hashes: `build/evidencias/qa/resultado.json` and `manifest-sha256.json`.
- **Ownership is explicitly returned to the Coordinator.** Coordinate any REV-01 correction and a new artifact before retesting authorization and affected runtime flows. The missing LICENSE text remains the reviewer's separate distribution decision; QA did not invent attribution or license text.
