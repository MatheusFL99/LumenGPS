# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.4.0] - 2026-12-28

### Added
- Intelligent walking routes can suggest manual bridges, steps and pillars, with a private cyan outline for the next placement.
- Personal building-hint preferences and an administrator-wide allowBuildHints policy, for Fabric and the vanilla datapack.
- Material-aware planning, placement budgets, headroom checks and automatic replanning as blocks are placed or inventory changes.

### Fixed
- Avoid premature arrival on a different floor or while a planned climb is unfinished.
- Keep walking detours and construction hints out of flight, Adventure and Spectator modes.

## [1.3.0] - 2026-12-28

### Added
- Plan long walks in ground-level sections as new terrain becomes available. Keep the destination distance visible while recalculating.
- Show the next turn in gold and the destination elevation difference in white on the vanilla action bar.

### Fixed
- Resume trails after missed points, keep uphill guidance visible, and prefer walking paths away from openings in ice.
- Improve clearance checks around obstacles, arrival on different floors, command feedback, permission checks and clickable waypoint actions.

## [1.2.1] - 2026-12-18

### Changed
- Target Minecraft Java 26.4.1 with Fabric Loader 0.20.1, Fabric API 0.170.0+26.4.1, Loom 1.20.1 and Gradle 9.9.2.
- Use serializable Minecraft command arguments and permission checks, server-side waypoint suggestions and direct fluid checks.
- Extend the standalone datapack format range from 107.1–121.0 to 107.1–129.0.

## [1.2.0] - 2026-12-02

### Added
- Opt-in `enableDimensionAssist` (default false, OP-only) for estimated Overworld/Nether crossing approaches. Convert destination X/Z into the current dimension with negative floor division and checked 8:1 multiplication; use current player height within build limits and reject out-of-border/range estimates.
- Estimated-route chat/HUD/arrival messages with English/Portuguese resources and vanilla-client fallbacks. No portal discovery, creation, teleportation or safe-passage guarantee; players cross manually and run `/gps go` again.
- Dependency-free headless Java tests connected to `check`/`build`, covering conversion/plans, bounds, intermediate arrival, request invalidation, legacy config and production config-menu rows. No game startup was used for this feature; manual validation remains pending.

### Fixed
- Fence pending and installed routes by request identity and origin dimension. Clear/replacement/disconnect/dimension change/server stop invalidate stale callbacks, including tracking recalculations; only one tracking recalculation per request is in flight. Cross-dimensional player tracking remains unsupported.

## [1.1.0] - 2026-12-01

### Changed
- Target Minecraft 26.3.x (Java 25, unobfuscated), Fabric API 0.168.0+26.3 and Gradle wrapper 9.6.0 with its distribution SHA256 pinned. Preserve the centralized Loom version (1.17.21) and compatible Loader minimum (0.19.3).
- Declare the Java 25 runtime requirement and constrain Minecraft compatibility to the supported 26.3 minor line. Expand game/loader metadata from `gradle.properties`.
- Keep existing waypoint/config JSON schemas and paths; no data migration is required by LumenGPS.

### Added
- Optional dependency-free dedicated-server verification with synthetic players and a two-start persistence check, isolated from the distributed mod JAR.
- **Server-Side Mod Migration**: The mod is now fully server-side. Clients running vanilla Minecraft can see the glowing particle trails and execute all commands without installing the mod locally.
- **Offline Chunk Pathfinding**: Pathfinder now loads block data directly from the server's `.mca` region files asynchronously when calculating routes through unloaded/unexplored chunks.
- **Server-Wide Waypoints (Global)**: OPs can define global waypoints using `/gps server add <name>` that any player can see, list, and navigate to.
- **Quoted / Escaped Arguments**: Supported names with spaces and special characters for shortcuts and arguments.
- **Waypoint Name Conflict Resolution**: Prompts players with a chat dialog (`[Pessoal]` / `[Servidor]`) when a personal waypoint and a server waypoint share the same name.
- **Clean Emoteless Buttons**: Removed `✓`, `✗`, `▶`, and `📤` icons from chat interfaces, replacing them with clean colored brackets (e.g. `[Ir]`, `[Compartilhar]`, `[Remover]`, `[Sim]`, `[Cancelar]`) for maximum chat aesthetic compliance.
- **Confirmation Prompts on Overwrite**: Prevents accidental waypoint overwrites with interactive prompt confirmation before replacing a waypoint name.

### Fixed
- Restrict shared `/gps config set` mutations to OPs on the server; keep `/gps config` readable without toggle controls for non-OPs. This prevents players from overriding administrator-disabled tracking and other global policies.
- Remove the metadata reference to an icon that is not present in the project.
- Fixed an issue where the shortcut command `/gps <nome>` failed when the second parameter clashed with the new conflict resolution scope argument.
- Fixed a static class initialization order issue in `ServerWaypointManager` that caused `NullPointerException` on server startup.

## [1.0.0] - 2026-05-13

### Added
- **Multi-Dimension Support**: Waypoints now track whether they belong to the Overworld, Nether, or End, preventing cross-dimension navigation errors.
- **Per-World Storage**: Waypoints are now stored separately for each Singleplayer world and Multiplayer server.
- **Remove Confirmation**: Clicking `[✗ Remove]` in the list now shows an inline confirmation with `[✓ Yes]` and `[✗ Cancel]` buttons before deleting.
- **Share Waypoint**: New `/gps share <name>` command (and `[📤 Share]` button in the list) sends the waypoint name and coordinates in public chat. Other players see a `[+ Add Waypoint]` button that pre-fills `/gps addpos ...` in their command bar.
- **Interactive Waypoint List**: `/gps list` now shows clickable `[▶ Go]` and `[✗ Remove]` buttons for each waypoint in chat.
- **Command Shortcut**: `/gps <name>` now works as a shortcut for `/gps go <name>`.
- **Coordinate Waypoints**: Added `/gps addpos <name> <x> <y> <z> [style]` to manually save waypoints using specific coordinates instead of the player's current location.
- **Auto-completion**: Fast complete support added! Pressing `TAB` will now auto-suggest your saved waypoint names for `/gps go` and `/gps remove`, and visual styles for `/gps add`.
- **Destination Reached**: The particle trail now completely disappears and sends a confirmation message in the chat when the player comes within a 5-block radius of the target waypoint.
- **Help Menu**: Typing `/gps` or `/gps help` now displays a quick reference guide in chat for all available commands.
- **Visual Styles**: Added optional `[style]` parameter to `/gps add`. Supported styles are `glow`, `fire`, `soul`, `end`, and `emerald`.
- **Auto-Death Waypoint**: The mod automatically saves a waypoint named `death` (with the `soul` fire style) when the player dies.
- **Remove Command**: Added `/gps remove <name>` to delete saved waypoints via chat.
- **Internationalization (i18n)**: Fully integrated `en_us` and `pt_br` language files for all in-game messages.
- **Crow-fly Fallback**: The A* pathfinder now generates a straight elevated line if a walkable path cannot be found within the node/time limits.
- **Advanced Terrain Support**: Pathfinding now supports swimming, walking on bottom-slabs, stepping up to 2 blocks, and jumping down up to 3 blocks.

### Fixed
- Fixed an issue where the pathfinder would crash the client by hitting excessive node limits (capped at 100k nodes and 3 seconds).
- Fixed walkability checks that previously rejected transparent blocks and fluids.
