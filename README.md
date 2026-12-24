# CABIN Custom Server-Side Mods (`Forge 1.20.1 / 47.4.10`)

Pure server-side Forge 1.20.1 mods built for the CABIN v2.1.9 testbed (`mc-cabin`). Every mod declares `displayTest="IGNORE_SERVER_VERSION"` and `side="SERVER"` so unmodified clients connect without adding any extra JARs.

## Mod Inventory

| Directory | Mod ID | Current Version | Purpose |
| :--- | :--- | :--- | :--- |
| `ftbchunks-maptp/` | `ftbchunks_maptp` | `1.0.0` | Non-OP FTB Chunks map/waypoint teleport with 5s FTB Essentials warmup & client UI unlock |
| `cabin-pvp/` | `cabin_pvp` | `1.0.0` | Default-OFF mutual opt-in per-player PvP toggle (`/pvp`) |
| `cabin-offline-whitelist/` | `cabin_offline_whitelist` | `1.0.0` | Offline v3 UUID resolution in `GameProfileCache` + non-OP `/whitelist add` & `list` |
| `cabin-tunnel/` | `cabin_tunnel` | `1.1.1` | Persistent pitch-aware rock tunnel & staircase miner (`/tunnel`) with action-bar HUD |
| `cabin-fluid-fix/` | `cabin_fluid_fix` | `1.0.0` | Splits stacked items in Create `GenericItemFilling.getRequiredAmountForItem` |
| `cabin-trials-netfix/` | `cabin_trials_netfix` | `1.1.0` | Deduplicates & throttles idle Trials 2.3.4 `updateBlock()` sync packets + 5m suppression stats |
| `cabin-tradecard-fix/` | `cabin_tradecard_fix` | `1.0.2` | Attaches live translatable `display.Name` NBT to CABIN trade & profession cards + patches Thermal `thermal:press` & EMI recipe display |
| `cabin-net-flush/` | `cabin_net_flush` | `1.1.0` | Tick-coalesced Netty outbound flush consolidation (`maxBytes=4096`, `maxWrites=128`) + flush stats & hourly dimension/entity/chunk snapshots |
| `cabin-bot/` | `cabin_bot` | `1.0.2` | Pure server-side invulnerable AFK bot (`/bot`, max 5) with 5x5 chunk loading, natural mob spawning & spawner activation |

## Build & Deployment Notes

- **Target Runtime**: Java 17 (`javac --release 17`), Forge `47.4.10` (`MC 1.20.1`).
- **Compile Classpath Order**: `forge-1.20.1-47.4.10-server.jar`, `server-1.20.1-20230612.114412-srg.jar`, and `forge-1.20.1-47.4.10-universal.jar` first, followed by filtered dependency JARs under `~/mc-cabin/mc-data/libraries/`.
- **Live Server Isolation**: `mc-cabin` mounts only `~/mc-cabin/mc-data -> /data`. Built JARs are manually copied into `~/mc-cabin/mc-data/mods/` as standalone files (no symlinks); `build/`, `.class`, and `.jar` artifacts are ignored by `.gitignore`.
