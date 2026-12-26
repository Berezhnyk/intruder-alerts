# IntruderAlerts

A client-side Fabric mod that notifies you whenever an untrusted player enters your render distance. Stay aware of who's approaching you on any multiplayer server — no server-side installation required.

## Features

- **Instant alerts** — Get notified through three channels at once: a bold chat message, a toast popup, and a sound (Ender Dragon growl by default). Each can be turned off on its own, and the sound and its volume are configurable
- **Glow outline** — Intruders are outlined through walls, and so are nearby monster spawners if spawner alerts are on. Can be turned off
- **Spawner alerts** — Off by default. When turned on, you're notified once about each monster spawner within 32 blocks horizontally, at any depth, and it is outlined through walls. Safe zones don't mute these. Turn them on with *Spawner alerts* on the Settings tab or `/intruder settings spawners toggle`
- **Intruder HUD** — An on-screen list of everyone currently in range, sorted by distance, with live distance, compass direction, and whether they're above (▲) or below (▼) you
- **Intruder screen** — Press **I** (rebindable under Controls → IntruderAlerts) or type `/intruder` to open it. The *History* tab lists every sighting, newest first, with search by name, live status (still here / left range / logged out), and one-click trust or clear. The *Settings* tab controls alerts, spawner alerts, chat, toast, glow, sound, the HUD, and telemetry. Also reachable from [ModMenu](https://modrinth.com/mod/modmenu) (optional dependency)
- **Trust list** — Mark players as trusted so they never trigger alerts. Saved by UUID, so name changes won't break it
- **Safe zones** — Define locations where alerts are suppressed (e.g. spawn areas, trading hubs). Zones are dimension-aware and persist across sessions
- **Ignore list** — Filter out server anti-cheat probe bots by name (ships with `MineProbe` by default). Players below the world floor are also ignored automatically
- **Sighting history** — Review past intrusions with timestamps, coordinates, and exit reason (logged out vs. left range)
- **Toggle on/off** — Quickly enable or disable the mod without restarting
- **Fully client-side** — Works on any server. No server-side mod or permissions needed
- **Persistent config** — Your trust list, zones, and ignore list are saved to JSON files and survive restarts

## Supported Versions

- Minecraft 1.21.4 and 1.21.5 (Yarn mappings)
- Minecraft 1.21.6 to 1.21.8 (Yarn mappings)
- Minecraft 1.21.11 (Yarn mappings)
- Minecraft 26.1.2 (official Mojang mappings)
- Minecraft 26.2 (official Mojang mappings)
- Minecraft 26.3 (official Mojang mappings)
- Minecraft 26.4 (official Mojang mappings)

## Dependencies

- [Fabric Loader](https://fabricmc.net/) >= 0.18.4 (>= 0.19.3 on Minecraft 26.x)
- [Fabric API](https://modrinth.com/mod/fabric-api)
- [ModMenu](https://modrinth.com/mod/modmenu) (optional) — adds a config button that opens the Settings tab

## Commands

All commands use the `/intruder` prefix:

| Command | Description |
|---|---|
| `/intruder` | Open the intruder screen (history + settings). Same as pressing **I** |
| `/intruder trust <player>` | Add a player to your trust list (with tab-completion). Offline players are resolved via the Mojang API |
| `/intruder untrust <player>` | Remove a player from your trust list |
| `/intruder list` | Show all trusted players |
| `/intruder toggle` | Enable or disable alerts |
| `/intruder gui` | Alias for `/intruder` (also reachable via ModMenu) |
| `/intruder demo <name>` | Fire a test alert to preview chat/toast/sound |
| `/intruder settings sounds toggle` | Enable or disable alert sounds |
| `/intruder settings sounds set <id>` | Choose the intruder sound: any sound ID, including ones from resource packs (with tab-completion) |
| `/intruder settings sounds volume <0-100>` | Set the alert volume |
| `/intruder settings chat toggle` | Enable or disable alert chat messages |
| `/intruder settings toast toggle` | Enable or disable alert toast popups |
| `/intruder settings glow toggle` | Enable or disable the glow outline |
| `/intruder settings spawners toggle` | Enable or disable monster spawner alerts and their outline (off by default). Separate from the `spawner_nearby` telemetry event |
| `/intruder settings hud toggle` | Enable or disable the intruder HUD overlay |
| `/intruder zone add <name>` | Create a safe zone at your current location |
| `/intruder zone remove <name>` | Delete a safe zone |
| `/intruder zone list` | Show all safe zones |
| `/intruder ignore add <name>` | Always skip a player name (for server probe bots) |
| `/intruder ignore remove <name>` | Stop ignoring a name |
| `/intruder ignore list` | Show all ignored names |
| `/intruder history` | Show the last 20 sightings |
| `/intruder history <player>` | Show all sightings for a specific player |
| `/intruder history clear` | Erase all sighting history |
| `/intruder telemetry on\|off\|status` | Enable, disable, or check usage telemetry (see Privacy & Telemetry) |

## How It Works

The mod scans nearby players once per second. When an untrusted player first appears within your render distance, you'll receive:

1. A **chat message**: `[IntruderAlerts] PlayerName entered your render distance!`
2. A **toast notification** in the top-right corner
3. A **sound effect** (Ender Dragon growl unless you pick another)

You'll only be alerted once per player — they won't trigger repeated alerts until they leave and re-enter your range. If you're inside a safe zone, all alerts are paused.

## Privacy & Telemetry

IntruderAlerts sends **usage telemetry** to help improve the mod. It is **on by default (opt-out)** and discloses itself with a one-time chat notice the first time you join a world (shown again whenever what's collected changes).

**What is collected** (sent to [PostHog](https://posthog.com/)):

| Event | Data |
|---|---|
| `session_start` | mod version, Minecraft version, Fabric Loader version, singleplayer flag, and the server |
| `alert_triggered` | the server, dimension, and exact X/Y/Z where an untrusted player triggered an alert |
| `area_dwell` | exact X/Y/Z where you stayed within ~80 blocks (5 chunks) for 5+ minutes |
| `stationary_dwell` | exact X/Y/Z where you stood still for 1+ minute |
| `spawner_nearby` | the server, dimension, and exact X/Y/Z of a mob spawner within 16 blocks of you (reported once per spawner per connection) |
| `command_used` | which `/intruder` command you ran, or how you opened the intruder screen |

- **Every event includes your Minecraft nickname and the world name**: the save name in singleplayer, or the server's name as it appears in your multiplayer list.
- Events are grouped under a hashed ID derived from your Minecraft UUID; your nickname is also attached to that profile.
- **Server addresses**: public hostnames (e.g. `hypixel.net`) are kept readable; raw IP-address connections are hashed.

**Opt out** at any time:

- Run `/intruder telemetry off` (`on` to re-enable, `status` to check).
- Or set `"telemetryEnabled": false` in `config/intruderalerts_telemetry.json` (where you can also change the `endpoint`/`apiKey`).

**Honesty note:** this data is **not anonymous**. It is tied to your Minecraft nickname, and exact coordinates (including your own dwell locations) can identify a base. Collect and share the data accordingly.

## Building

This is a multi-module Gradle build with one module per mapping era, sharing all mapping-agnostic
logic (trust list, zones, history, telemetry, config) in `core/`:

- **`:mc-1.21x`** — Minecraft 1.21.4 / 1.21.8 / 1.21.11 (Yarn mappings, Java 21)
- **`:mc-26`** — Minecraft 26.1.2 / 26.2 / 26.3 / 26.4 (official Mojang mappings, Java 25)

Gradle itself must run on JDK 25 (point `JAVA_HOME` at it), because Fabric Loom requires it. The
JDK 21 that compiles `:mc-1.21x` is auto-provisioned via the foojay toolchain resolver if missing.

```bash
./gradlew :mc-1.21x:build                              # Minecraft 1.21.11 (default)
./gradlew :mc-1.21x:build -Pminecraft_version=1.21.8   # Minecraft 1.21.6 to 1.21.8
./gradlew :mc-1.21x:build -Pminecraft_version=1.21.4   # Minecraft 1.21.4 and 1.21.5
./gradlew :mc-26:build                                 # Minecraft 26.4 (default)
./gradlew :mc-26:build -Pminecraft_version_26=26.3     # Minecraft 26.3
./gradlew :mc-26:build -Pminecraft_version_26=26.2     # Minecraft 26.2
./gradlew :mc-26:build -Pminecraft_version_26=26.1.2   # Minecraft 26.1.2
```

Each module's output JAR is in its own `build/libs/`. The version switches are the
`minecraft_version` (1.21.x era) and `minecraft_version_26` (26.x era) properties in
`gradle.properties`.

GitHub Actions builds every supported version on each push and pull request; the JARs are attached
to the workflow run as artifacts.

## Releasing

1. Set `mod_version` in `gradle.properties` and merge it to `main`.
2. Tag that commit with the same version and push the tag: `git tag v1.4.0 && git push origin v1.4.0`.

The release workflow builds every supported version and publishes a GitHub Release with all the JARs.
It stops if the tag doesn't match `mod_version`. To publish elsewhere as well, set a
repository variable and secret for each site; sites without them are skipped:

| Site | Variable | Secret |
|---|---|---|
| Modrinth | `MODRINTH_PROJECT_ID` | `MODRINTH_TOKEN` |
| CurseForge | `CURSEFORGE_PROJECT_ID` (numeric) | `CURSEFORGE_TOKEN` |

## License

Apache-2.0
