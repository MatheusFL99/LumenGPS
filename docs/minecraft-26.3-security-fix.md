# Minecraft 26.3 — REV-01 authorization correction

Task: `LumenGPS-MC263-CORRECAO-01`, 2026-12-01. Implementation correction completed; **independent QA and review are still required**. Version remains the unpublished `1.1.0`. No commit, remote operation or release was performed.

## Behavior and scope

`/gps config set` now requires the same `COMMANDS_GAMEMASTER` permission predicate as the global waypoint administration commands. A non-OP can still read all nine shared values through `/gps config`, but receives no toggle text or clickable mutation commands. OP controls and existing messages are preserved. Authorization is enforced in the server command tree, including direct command submission.

Only `GpsCommand.java` changed in production Java. Config fields, persistence format/paths, routing implementation, metadata, toolchain, instructions and the original repository were not changed. The existing probe was expanded; no framework or dependency was introduced. The runtime script was not modified.

## Failure before the fix

The original release JAR was copied before rebuilding into `build/evidencias/implementacao-correcao-01/before/`, together with the affected source/doc files. SHA256:

`E7B1F4DE3DCB663216BF492D0AFFEBF57D4BDAF2934F3FC38D0F99FEDD025B25`.

The new regression probe first disabled tracking as OP, then attempted `gps config set enablePlayerTracking true` with `NO_PERMISSIONS`. On that original JAR it failed as intended: `denied=false`, `memoryUnchanged=false`, `fileUnchanged=false`. Config SHA256 changed from `0488d0dee161ea574aa7e0c9dce59cd495496f7cad4fc6cadda611caa7c362cb` to `1543c24b85cdfa61c838cdd3e75550e82cbbd0f5941f030cded8a1b92667ac3b`. The script rejected the failure marker and exited **1**. This was a real isolated dedicated-server reproduction, without a socket client.

Failure evidence: `build/evidencias/implementacao-correcao-01/regression-before.txt` and `build/verification/server-7d2a4d14a0984262b19fcd9afa2cecba/`. The test probe JAR is byte-identical between the failing and corrected runs; assertions were not relaxed after observing the failure.

## Corrected artifact and checks

Release JAR: `build/libs/lumengps-1.1.0.jar`.

SHA256: `7840C8E0115A9F32384A4A70D2969AFCF5DDED3269353519A0341C142208E241`.

From the worktree root, PowerShell:

```powershell
.\scripts\verify-server.ps1 -AcceptMinecraftEula
.\gradlew.bat --no-daemon --console=plain build verificationJar --rerun-tasks --warning-mode all
.\build\evidencias\implementacao-correcao-01\check-artifact-and-preservation.ps1
```

Read the Minecraft EULA before passing its acceptance flag. The existing script creates fresh test worlds/configs only under `build/verification/`, binds `127.0.0.1:25585` and stops its owned processes.

| Requirement | Correction / regression | Result |
| --- | --- | --- |
| REV-01: no non-OP config writes | Server-side `set` predicate; direct attempts against all nine exact keys compare all in-memory fields and config bytes/SHA256 | Passed |
| Captured controls cannot bypass permission | All nine commands extracted from the actual OP menu are submitted with `NO_PERMISSIONS`; same memory/byte/hash checks | Passed |
| Public config viewing remains available | Non-OP menu contains nine current-value rows and no `[Alternar]` text or clickable commands | Passed |
| OP configuration remains functional | All nine fields toggled, saved, reloaded and restored individually; every other field compared | Passed |
| Tracking cannot be re-enabled by non-OP | Tracking disabled by OP remains disabled after denied direct/menu attempts; follow reports disabled | Passed |
| All global administrative endpoints deny non-OP | `add`, `addcord`, `add_overwrite`, `remove`, `remove_confirm`, `add_overwrite_cancel`; compare complete waypoint map and file bytes after every denial | Passed |
| Existing player/public commands remain available | Personal help/add/addcord/list/go/clear/remove run with `NO_PERMISSIONS`; public global list/navigation succeed; OP add/removal still work | Passed |
| Tracking server behavior | Synthetic target moves; real five-second interval triggers callback/timestamp update; dimension mismatch and disconnect each cancel tracking | Passed, synthetic players only |
| Dedicated-server run / restart | Exact corrected JAR loaded twice; personal/global data retained | **70 / 72 assertions passed**, script exit 0 |
| Full rebuild | All eight tasks executed with `--rerun-tasks`; release hash reproduced | Exit 0 |
| Packaging / preservation | Metadata expanded, Java 25 class major 69, required resources present, verification excluded, snapshots/history/original preserved, script parser and diff checks | **218 checks passed**, exit 0 |

Exact runtime evidence is under `build/verification/server-11af9ac7f6174231b4376f525f73d307/`: `result-1.txt`, `result-2.txt`, stdout/stderr and `artifacts.json`. Both stdout logs contain 18 config-denial audit records with identical before/after hashes and no ERROR/exception/failure entries. The full rebuild produced the same JAR hash as the runtime copy. `build/evidencias/implementacao-correcao-01/` holds command output, checks, before/after diffs, hashes and `resultado.json`.

The tracking test reads the existing private route record to observe its recalculation timestamp; it does not modify the production clock or expose a new API. Setting a synthetic target's server-level reference tests server cancellation logic, not a real client's dimension-transfer protocol.

## Limits and handoff

- No GUI or real-client retest was performed in this correction. The earlier QA report belongs to the prior JAR. Independent QA must retest this exact corrected artifact, especially authorization/menu behavior and affected flows. Vanilla-client multiplayer, a second real tracking player and full terrain traversal remain unverified here.
- The existing Gradle resource-processing deprecation and upstream native/Unsafe warnings remain visible; no checks or warnings were suppressed. `test NO-SOURCE` remains an absence of unit tests, not a passing suite.
- Historical implementation, reviewer and QA evidence/docs are unchanged, as are AGENTS and the three original-repository transfer hashes. The initial failing JAR and logs remain available. LICENSE was not edited or invented; its previously recorded absence remains a distribution note.
- No owned probe server/process or listener remains. Generated fixtures, downloads and logs remain in ignored build/cache directories. No personal config or world was used.
- Ownership of the assigned implementation files is returned to the Coordinator for independent QA/review. The author does not approve the release or close REV-01 on behalf of the reviewer.
