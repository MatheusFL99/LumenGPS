# Minecraft 26.3 migration — implementation handoff

Task: LumenGPS-MC263-IMPLEMENTACAO. Date: 2026-12-01. Implementation is ready for independent QA/review, **not** approved for release. No commit, push, PR, release or publication was performed.

## Scope and decisions

- Worktree: `C:\Users\mathe\Projects\LumenGPS-mc26.3`, branch `update/minecraft-26.3`, base `704512f74cd0b12a76a3785d6e5b76b5912ec842`.
- Original repository was read-only. Its three pre-existing modified files (`AGENTS.md`, `build.gradle`, `gradle.properties`) still match the hashes captured at handoff. The copied `AGENTS.md` is also unchanged. The existing centralized `loom_version` configuration is preserved.
- Mod version: **1.1.0**. Minecraft **26.3**, Fabric API **0.168.0+26.3**, Loader **0.19.3**, Loom **1.17.21**, Java **25** (local Temurin **25.0.3+9**), Gradle wrapper **9.6.0**.
- Fabric API's actual bundled metadata accepts Loader `>=0.19.3` and Java `>=25`; there was no need to upgrade the loader or Loom. Gradle's downloaded distribution is pinned to its official SHA256 in the wrapper properties.
- Minecraft remains unobfuscated: no mappings/remapping layer. Existing production Java sources compile and run unchanged. Persistence paths, JSON schema, command handlers and routing behavior are unchanged.
- Runtime metadata now requires Java 25 and Minecraft `~26.3`, instead of claiming compatibility with every future Minecraft version. Version/loader/game fields expand from Gradle properties. The nonexistent icon reference was removed; `environment: "*"` is retained for common/integrated-server loading.
- A separate `src/verification` source set builds an optional probe mod without adding any dependency or testing framework. It is excluded from the release JAR. The script starts a fresh loopback-only dedicated server twice, using the real packaged mod, and closes both processes.

## Official sources checked

- [Fabric 26.3 migration guidance](https://www.fabricmc.net/2026/09/15/263.html).
- [Fabric API Maven metadata](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml) and the actual `0.168.0+26.3` JAR metadata.
- [Fabric loader metadata for 26.3](https://meta.fabricmc.net/v2/versions/loader/26.3).
- [Mojang version manifest](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json); its 26.3 release entry requires Java 25.
- [Gradle 9.6.0 distribution checksum](https://services.gradle.org/distributions/gradle-9.6.0-bin.zip.sha256).

Raw responses are retained in `build/evidencias/implementacao/`.

## Reproducible checks and results

From the worktree root, PowerShell:

```powershell
.\gradlew.bat --no-daemon --console=plain build
.\gradlew.bat --no-daemon --console=plain build verificationJar --warning-mode all
.\scripts\verify-server.ps1 -AcceptMinecraftEula
git diff --check
Get-FileHash .\build\libs\lumengps-1.1.0.jar -Algorithm SHA256
jar tf .\build\libs\lumengps-1.1.0.jar
```

Read the Minecraft EULA before passing its acceptance flag. The verification script downloads runtime artifacts into a new ignored build directory and binds only `127.0.0.1:25585`; it does not use existing worlds or config files.

| Check | Result | Evidence |
| --- | --- | --- |
| Real wrapper compilation/build | Passed, exit 0 | `build/evidencias/implementacao/build-first.txt` |
| Build plus separate probe compilation | Passed, exit 0 | `build/evidencias/implementacao/build-final.txt`, `server-verification-final-v2.txt` |
| First real dedicated-server run | **29 assertions passed** | `build/verification/server-c8760612cc754a40a18a184e75863f23/result-1.txt`, `stdout-1.txt`, `stderr-1.txt` |
| Restart with the same isolated data | **31 assertions passed** | Same directory, `result-2.txt`, `stdout-2.txt`, `stderr-2.txt` |
| JAR metadata/content inspection | Passed; existing license-text gap noted below | `build/evidencias/implementacao/jar-inspection.json` |
| PowerShell parser and whitespace diff | Passed | `build/evidencias/implementacao/resultado.json` |
| Original/copy preservation | Passed | `build/evidencias/implementacao/baseline-hashes.json`, `original-preserved.json` |
| Client GUI/real players, independent QA/review | Not executed in implementation | Next phase |
| Unit test framework, lint, CI | Not configured in repository; no framework introduced | Gradle reports `test NO-SOURCE`; this is not counted as tests passing |

The 29/31 assertions cover legacy personal/global data, defaults for missing legacy fields, non-default config preservation/save/reload, help, current-position add, quoted-coordinate add, case-insensitive lookup, overwrite prompt, list, confirmation before personal/global deletion, execution of the actual personal confirmation command from its chat component, global OP permission denial/allow, follow self/offline/disabled cases, dimension mismatch, async route completion, server particle-packet emission, clear, follow start/disconnect cleanup, UUID isolation and persistence. The second process additionally checks personal/global persistence across a full server restart. Synthetic players are real server objects without client sockets; no real client/render validation is implied.

Release artifact: `build/libs/lumengps-1.1.0.jar`.

SHA256: `E7B1F4DE3DCB663216BF492D0AFFEBF57D4BDAF2934F3FC38D0F99FEDD025B25`.

The exact same hash was loaded by both final dedicated-server runs. Inspection verified expanded metadata, entrypoint/resources, Java class major 69 (Java 25), and absence of verification classes. The source JAR is also generated normally.

## Limitations and next phase

- QA must verify real client connection, clickable chat/rendering, visual particles/HUD, actual movement/arrival, terrain and unloaded-region navigation, and longer-running tracking/recalculation on this exact artifact. Integrated-server client startup is not verified.
- Independent review must examine the integrated diff. A pre-existing `/gps config set` branch has no OP permission guard; implementation did not change this behavior. Review its intended authorization policy before approval.
- The existing metadata declares MIT but the repository has no `LICENSE` file; Gradle's existing `from('LICENSE')` consequently packages none. This was explicitly recorded after an initial inspection expected a license entry. No copyright holder or license text was fabricated. Coordinator/reviewer should resolve this existing distribution gap with the owner.
- An initial disposable flat-world probe used an empty generator settings object and logged `No key layers`; the final script supplies explicit layers, and both final server logs contain no ERROR/exception entries. Previous runs/logs were retained. Upstream native-access/Unsafe warnings are present; no suppression was added.
- No server/probe Java process or listener on port 25585 remains. Download caches, generated worlds, probe JARs and logs remain under ignored `.gradle/` and `build/`; Gradle also uses its normal user cache. No personal world/config was read or changed.
- Ownership of all implementation sources is returned to the Coordinator for independent QA and review. Remote delivery remains the Coordinator/Delivery phase.
