# Changelog

All notable changes to NovaRelics are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/). `NR-xxx` numbers are audit findings; the details are in
[docs/audit/CODE_QUALITY_FINDINGS.md](docs/audit/CODE_QUALITY_FINDINGS.md).

## [Unreleased]

## [1.1.1] — 2026-12-23

Minecraft 26.4 joins the tested range, and two bundled libraries are updated. The plugin's own code is unchanged
since 1.1.0, so configs, relic files and stored data need no changes.

### Added
- **Minecraft 26.4.** Paper 26.4, Paper 26.4.1 and Spigot 26.4 pass the real-server checks for startup, relic loading,
  reload, storage and clean shutdown, and the plugin links against the Paper and Spigot 26.4 APIs. The anvil and
  keep-on-death tests are skipped there, because the test bot can't connect to 26.2 or newer yet. Paper's 26.4 builds
  are still on its alpha channel. The 1.1.0 jar also runs on 26.4.

### Changed
- **Bundled libraries updated:** Adventure (MiniMessage) 4.17.0 → 4.26.1 and HikariCP 5.0.1 → 5.1.0. Both stay
  relocated inside the jar and remain Java 17 compatible. The jar is about 1.3 MB (was 1.2 MB). Checked on real
  Paper 1.20.1 and Spigot 1.20.1 servers on Java 17, including the anvil and death scenarios.

### For developers
- The API check now covers 46 Spigot and Paper APIs (adds `spigot-api 26.4` and `paper-api 26.4.build.61-alpha`).
- The nightly real-server matrix runs Spigot 26.4. Paper 26.4 was already picked up automatically.
- Test and build tooling updated: JUnit 6.1.3, Mockito 5.25.0, H2 2.5.252, MySQL Connector/J 26.10.0, PIT 1.31.0,
  Surefire 3.7.0, mineflayer 4.39.1, and the Maven compiler, shade, jar, clean and build-helper plugins. `maven-dependency-plugin` stays on 3.10.0:
  3.11+ can no longer copy `paper-api 1.20.5` for the API check, because that POM imports an Adventure BOM snapshot
  that is no longer published. GitHub Actions moved to the current
  major versions of checkout, cache, upload-artifact, setup-java and setup-node.
- Dependabot no longer updates the pinned server APIs, MockBukkit, server-provided libraries (`sqlite-jdbc`,
  `log4j-core`) or the Vault and PlaceholderAPI APIs, and leaves major versions of the bundled libraries to manual
  updates.

## [1.1.0] — 2026-12-11

A full audit of 1.0.1, followed by fixes for every confirmed finding, Spigot support and a test suite that runs on
real servers.

### Added
- **Spigot support** (NR-003). One jar runs on Spigot and Paper from Minecraft 1.20 to 26.3, on Java 17, 21 or 25.
  Adventure (MiniMessage) is bundled and relocated, so Spigot doesn't need it and it can't clash with Paper's copy.
- **Relic recipes are registered** (NR-021). The `recipes:` section of a relic file adds shaped, shapeless and
  furnace recipes, and they survive save and duplicate. Turn them off with `recipes.enabled: false`.
- MySQL `use-ssl` and `allow-public-key-retrieval` settings. Defaults are unchanged.
- New message key `invalid-relic-id` (English, Spanish, Russian).
- A Sponsor button (`.github/FUNDING.yml`) and a [wiki](https://github.com/FadedCloud-LLC/NovaRelics/wiki) with a
  page for every part of the plugin.

### Changed
- **Any version from 1.20 to 26.3 is accepted** (NR-002). The plugin no longer disables itself on versions outside
  a fixed list. Renamed sounds, potion effects, particles and attributes are resolved by key on every version
  (NR-016).
- **The jar is 1.2 MB instead of 14.5 MB** (NR-023). The SQLite driver that Spigot and Paper ship is used instead of
  a bundled one, which also removes a source of conflicts.
- **Vein Mine and Tree Feller** break blocks as the player would: Fortune and Silk Touch apply, the tool loses
  durability, and the chain stops if the tool breaks.
- **`/nr export`** writes to `plugins/NovaRelics/exports/<id>.yml` instead of overwriting the live relic file.
- **`PREVENT_DEATH`** acts on the lethal hit, so it works on Spigot too. A totem of undying still takes precedence.
- **`/nr give`** drops what doesn't fit at the player's feet and refuses amounts above 2304. `/nr take` removes
  exactly one relic.
- **Auras:** `update-ticks` is now measured in server ticks, as documented (it was multiplied by
  `global-update-ticks`) (NR-025).
- The "on cooldown" message is sent at most once every 2 seconds per relic (NR-027).
- All 15 bundled relics are installed on first run; before, only 5 were (NR-028).
- The bundled Mending Wool uses `xp-cost: 1`, because survival players can't take an anvil result that costs 0.

### Fixed
- **Item duplication** (NR-001). Ore Charm's `DOUBLE_DROPS` no longer copies a drop that is the broken block itself
  (ancient debris, silk-touched ores), which allowed a place-and-break loop. It gives no bonus in creative or when
  another plugin disabled the drops.
- **Protection bypass** (NR-004). Vein Mine, Tree Feller and Web Trap ask protection plugins about every block.
  Relics are not used when another plugin denies the interaction (NR-030).
- **Free repairs** (NR-005). Full Repair takes payment first and cancels the repair if it fails. A `money-cost`
  without a Vault economy now denies the repair instead of making it free.
- **Path traversal** (NR-012). Relic ids must match `[a-z0-9_-]{1,64}`, and every file operation stays inside the
  plugin folder.
- **Relic settings lost on save** (NR-008). The editor updates the file in place and keeps every field, your
  comments and unknown keys. Duplicate copies every field.
- **`KEEP_ITEM` destroyed the relic** (NR-007). The relic now comes back after respawn, or on join if the player
  left while dead, and survives restarts.
- **Reconnecting reset cooldowns** (NR-010).
- **Server lag from storage** (NR-011). Cooldowns are read from memory and written in the background; player data
  loads before the player joins. If no storage can start, the plugin disables itself with a clear message (NR-024).
- **MySQL storage never worked** (NR-050). The table definition was rejected by MySQL, so no table was created. If
  table creation fails now, the plugin falls back to SQLite.
- **Mending Wool in survival** (NR-006, NR-053). The anvil cost is never 0, and on Spigot, where the server
  overwrites the cost after the event, it is re-applied one tick later. The success message names the repaired item
  and no longer logs a warning (NR-052).
- **Skull textures on 1.20.5+** (NR-015). Textures use the public profile API; URLs, texture hashes and Base64
  values all work, and identical relic heads stack.
- **Armour `EQUIP` / `UNEQUIP`** fire for clicks, drags, shift-clicks, hotkeys, right-click equipping and
  dispensers (NR-017). A relic worn in several slots fires once (NR-033).
- **`COMMAND` trigger** fires each relic once, with only the abilities whose `command-pattern` matches. `/home`
  matches `/home bed` but not `/homes` (NR-018).
- **`COOLDOWN_REDUCTION`** works with every cooldown type and storage (NR-019).
- **Flight, glow and cobwebs** are reverted when the effect ends, the player logs out or the plugin disables. Flight
  the player already had is kept (NR-020, NR-041). Glow can no longer stay on a mob forever (NR-040).
- **Random teleport** never lands on the Nether roof, in lava or outside the world border, and doesn't load chunks
  on the main thread (NR-013). Phantom Strike only teleports where there is room to stand (NR-014).
- **Knockback, Pull and Shockwave** no longer fail for an entity at the player's exact position (NR-029).
- **`STEAL_HEALTH`** only heals by the health actually taken. `CONSUME_RELIC` and `TAKE_MONEY` report failure when
  nothing was taken, so the following abilities don't run for free (NR-031, NR-042).
- **`EXPLOSION`** is attributed to the player, so protection plugins check that player when `break-blocks: true`
  (NR-038).
- **Aura colours:** `from-color` / `to-color` work in every style, and a colour out of range falls back to white
  instead of erroring every frame (NR-037, NR-045).
- **Relic files:** a file with a YAML error is reported and skipped instead of loading as an empty relic (NR-048).
  Enchantment and effect names with spaces, dashes or legacy Bukkit names work (NR-047, NR-049), and non-vanilla
  enchantments keep their namespace on save.
- **Text:** `&` colour codes are translated (NR-009), messages fall back to English instead of showing the raw key
  (NR-036), `%novarelics_equipped%` returns formatted text (NR-039), and `/nr info` shows the rarity colour (NR-051).
- Only items with real durability are treated as repairable (NR-046).
- Tab completion only suggests players and relic ids for sub-commands you can use (NR-043).
- Move and jump trigger state is released when a player quits (NR-026). Dragging items into the editor is blocked
  (NR-032).

### Removed
- The LuckPerms, MythicMobs, ModelEngine and ProtocolLib hooks, which were never used.
- Config keys that did nothing: `cooldown.cooldown-bar`, `drops.*`, `performance.async-data-loading`,
  `performance.particle-distance-squared`, `gui.*` and `aura.max-particles-per-player` (NR-044). They are ignored if
  left in an existing config.

### For developers
- `testing/`: a MockBukkit test suite run against the unchanged plugin classes, on MockBukkit 1.21 (JDK 21) and
  26.3 (JDK 25). 633 tests (592 on 26.3), 96 % line and 85 % branch coverage, enforced by the build. PIT mutation testing with
  the `-Ppit` profile.
- `testing/server-harness/`: runs the plugin on real Paper and Spigot servers with a headless bot player. All 25
  servers pass; see [REAL_SERVER_TEST_RESULTS.md](docs/audit/REAL_SERVER_TEST_RESULTS.md).
- The production bytecode is checked against all 44 Spigot and Paper APIs from 1.20 to 26.3.
- CI builds the jar, checks it is Java 17 bytecode, runs both test suites and a live MySQL test. A nightly job runs
  the API matrix and the real-server matrix.
- The plugin compiles against `spigot-api 1.20.1` with `maven.compiler.release=17`, so Paper-only or Java 18+ APIs
  are compile errors.
- Audit reports are in [docs/audit/](docs/audit/).

## [1.0.1] — 2026-06-18

### Added
- Anonymous usage statistics through [bStats](https://bstats.org/plugin/bukkit/NovaRelics/32075), including which
  storage type is used.

## [1.0.0] — 2026-06-13

First release, for Paper 1.18.2, 1.19.4, 1.20.6, 1.21.11 and 26.1.2.

### Added
- Relics defined in YAML, with triggers, abilities, auras, cooldowns and rarities.
- Ability types for repair, combat, survival, economy and messages; 28 trigger types; particle auras.
- 7 rarities with gradient names, and hex colour and gradient support in all text.
- SQLite and MySQL storage with HikariCP.
- In-game GUI editor, PlaceholderAPI expansion and optional plugin hooks.
- Bundled relics.
