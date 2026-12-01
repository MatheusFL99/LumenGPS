# Minecraft 26.3 — independent QA retest

Task: `LumenGPS-MC263-QA-RETESTE-01`, 2026-12-01. **Testing stopped at the user's explicit request.** Cleanup completed; execution ownership is returned to the Coordinator. This is a partial functional handoff, not release approval.

Artifact tested: `build/libs/lumengps-1.1.0.jar`, SHA256 `7840C8E0115A9F32384A4A70D2969AFCF5DDED3269353519A0341C142208E241`. Branch: `update/minecraft-26.3`. Production sources and prior evidence were not edited by QA.

| Area | Result already verified before the stop | Evidence under `build/evidencias/qa-reteste-01/` |
| --- | --- | --- |
| REV-01 independent server probe | PASS 70 and PASS 72 after restart, exit 0; direct/menu non-OP denials preserve all memory fields and config bytes/hash; OP mutation/save/reload works | `probe-run.txt`; fresh runtime `build/qa-reteste-01-probe-3e81af6d55f547e69634ece73a3757ca/` |
| Real vanilla multiplayer | Two separate vanilla Minecraft 26.3 processes connected to the isolated Fabric server with the final packaged JAR | `runtime-layout.json`, `vanilla-inventory.json`, `multiplayer-server.log`, `01-vanilla-admin-connected.png` |
| Actual non-OP socket client | Config mutation rejected; nine values remain readable without toggles; shared config bytes unchanged | `10-nonop-denied-readonly.png`, `live-denial-integrity.json` |
| Actual OP socket client | Clicked HUD toggle, accepted Minecraft's command confirmation, observed persisted false; restored true through the command | `11-op-controls.png`, `12-op-toggle-click.png`, `13-op-confirm-command.png`, `live-config-op-confirmed.json` |
| List Go | Actual click started route; vanilla client displayed particles and distance HUD | `15-list-go-particles-vanilla.png` |
| Share / Add | Actual Share click broadcast to the second vanilla client; their Add click persisted the waypoint under the second UUID | `17-share-click-broadcast.png`, `18-shared-waypoint-received-vanilla.png`, `19-shared-add-click.png` |
| Overwrite Yes | Actual Yes click changed the admin waypoint from z=-20 to z=0 | `20-overwrite-yes-ready.png`, `21-overwrite-yes-click.png`, `admin-overwrite-confirmed.json` |
| Full short obstacle traversal | In progress when stopped. Movement inputs and final screenshot are retained, but the final position/screenshot were not reviewed; **not approved** | `22-obstacle-route-start.png` through `25-short-obstacle-walked.png` |
| Real-player follow / timed recalculation / dimension / disconnect | Not executed before the stop. Synthetic coverage from the independent probe is not substituted for this GUI scenario | Explicit remaining limit |

The vanilla client JAR and all 74 selected official runtime libraries matched the existing Mojang metadata hashes. Client classpaths contain no Fabric loader or LumenGPS mod; no client download, launcher installation or credentials were needed. The server bound only `127.0.0.1:25586`, using a new synthetic world and explicitly authorized offline profiles. Its default whitelist was retained and the two synthetic offline UUIDs were enrolled explicitly.

The first second-client process crashed during resource loading; the Windows application event identified `jvm.dll`, exception `0xc0000005`. A second launch with a smaller heap/render distance succeeded. The first whitelist rejection and profile enrollment are preserved. Both successful clients used the previously established OpenGL route; Vulkan was not retried. Offline user-property/Realms errors did not prevent local play. No driver or system graphics setting was altered.

The existing verification runner was copied into the QA evidence directory with only repository-root/run-directory adaptation; its production script and the probe binary/assertions were unchanged. `test NO-SOURCE` remains absence of a unit suite, not a passed suite. No extra build/check was run after the user requested stopping.

On stopping, QA sent `stop` to its own server and closed both client windows through `computer_use`. The server exited 0; all identified client/helper/launcher/server processes were absent afterward. Logs, synthetic world/config and prior evidence are retained. See `cleanup.json`, `user-stop.json` and `resultado.json`. No commit, push, PR, publication or correction was performed. **Ownership is returned; do not resume testing without a new user instruction.** Independent review and delivery decisions remain with their owners.
