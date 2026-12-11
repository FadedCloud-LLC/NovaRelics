# Changelog

All notable changes to NovaRelics are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Documentation
- New [wiki](https://github.com/FadedCloud-LLC/NovaRelics/wiki) with pages for installation, commands, relic files, triggers, abilities, auras, rarities, configuration, placeholders, integrations and building from source.
- README: CI, release, compatibility, licence and GitHub Sponsors badges, a Sponsor section, a link to the wiki, and corrected feature counts (50 abilities, 14 aura styles).
- Added `.github/FUNDING.yml`, which shows a Sponsor button on the repository page.

### Real-server testing
- **New real-server harness** (`testing/server-harness/`). It starts throwaway Paper and Spigot servers and loads NovaRelics with a test-only plugin, `NovaRelicsTestHarness`. A headless offline-mode client (mineflayer 4.39.0, test tooling only, never shipped) plays the death and anvil scenarios. Paper jars are checked against their published SHA-256, and Spigot is built with BuildTools. The Minecraft EULA is accepted only inside the throwaway server directories, with the owner's approval (2026-11-28). A nightly CI job runs the matrix.
- **Result: 25 of 25 real servers pass.** That covers every Paper release from 1.20 to 26.3 (21 versions) and Spigot 1.20.1, 1.20.6, 1.21.11 and 26.3, on Java 17, 21 and 25. NR-006, NR-007, NR-015 and NR-023 are confirmed on real servers. The bot scenarios are skipped on 26.2 and 26.3, because the client has no protocol support there yet. See `docs/audit/REAL_SERVER_TEST_RESULTS.md`.
- **NR-052 (Medium) the Mending Wool success message failed on real servers.** The anvil click runs in a new ability context, so the message fell back to the relic. It named the wool instead of the repaired item, and passed the wool's §-coloured name to MiniMessage, which throws on legacy codes. The repair happened, but the player got no message and the server logged a warning on every use. The item is now read from the anvil, and legacy names are converted with the new `MiniMsg.fromLegacy`. The bug was found by the harness on Paper 1.21.11. MockBukkit tests ran both phases in one context, so they could not see it. The regression test follows the real two-phase flow.
- **NR-053 (High) the Mending Wool could not be used in survival on Spigot.** For an item pair vanilla can't combine (any tool plus a relic), CraftBukkit fires `PrepareAnvilEvent` and then overwrites the anvil's cost with -1. That discards the plugin's cost, and vanilla refuses to give a survival player a result whose cost isn't above 0. Paper sets the cost before the event, so NR-006 had only been fixed on Paper. The cost is now re-applied one tick later if the server overwrote it. Found by the harness on Spigot 1.20.1 and confirmed in CraftBukkit's `ContainerAnvil` bytecode. The regression test reproduces the overwrite.

### Phase 5: test coverage, mutation testing, and the defects the new tests found
- **Fixed, found while writing the new tests** (each has a regression test named after it):
  - **NR-037** The Circle, Double Spiral, Ground Ring and Pulse auras ignored `from-color` / `to-color` for `DUST_COLOR_TRANSITION` (only Spiral used them). All five now share one styled-spawn helper.
  - **NR-038** `EXPLOSION` is attributed to the player (`createExplosion(..., source)`), so protection plugins check that player's build rights when `break-blocks: true`.
  - **NR-039** `%novarelics_equipped%` returned raw MiniMessage tags (`<gold>Name`); it now returns legacy-formatted text like other placeholders.
  - **NR-040** Glow could become permanent: the glowing flag is saved with the entity, so a mob whose chunk unloaded before the timer kept glowing forever. Glowing entities are now marked, and the mark is cleared when the entity loads again (and on join for players).
  - **NR-041** Temporary flight and glow were not reverted when a player logged out mid-effect (the revert task skipped offline players). They are now reverted on quit.
  - **NR-042** `TAKE_MONEY` reported success even when the economy refused the withdrawal (frozen account, another plugin's rule), so a relic's following abilities ran unpaid.
  - **NR-043** Tab completion of arguments (player names, relic ids) was offered for sub-commands the sender has no permission to run.
  - **NR-044** `aura.max-particles-per-player` was never enforced (read from a different path and ignored). Removed; each aura style already caps its own particles per frame (8–30).
  - **NR-045** A colour outside `000000`–`FFFFFF` (e.g. 8-digit ARGB `#FFFFFFFF`) threw on every aura frame or firework. It now falls back to white.
  - **NR-046** Every CraftBukkit `ItemMeta` implements `Damageable`, so stone, sticks etc. were treated as repairable tools. Items now need real durability.
  - **NR-047** Legacy Bukkit enchantment names in relic files (`DURABILITY`, `DAMAGE_ALL`, ...) are mapped to their keys by the plugin, rather than depending on the server still translating them.
  - **NR-048** A relic file with a YAML syntax error loaded as an empty relic named after the file. It is now reported and skipped; `/nr import` shows the parse error.
  - **NR-049** An enchantment or effect name with a space (`Fire Aspect`, `Night Vision`) threw out of the parser and dropped the whole relic. Spaces and dashes are now read as underscores, and malformed names are skipped with a warning.
- **NR-050 (High, pre-existing) MySQL storage never worked.**
  - `MySQLProvider` created `discovered_relics TEXT DEFAULT ''`, which MySQL rejects. The error was only logged, so the tables were never created and every query failed.
  - The default is removed. A table-creation failure now fails the connection, so the plugin falls back to SQLite instead of running broken.
  - Found by the first CI run of the live MySQL contract test. H2's MySQL mode accepts the statement, so a local DDL check was added as well.
- **NR-051** `/nr info` printed the literal `<rarity_color>` tag; it now uses the rarity's colour.
- **`SubCommand.execute` returns `void`.** Its boolean result was never read; PIT counted every `return true` as a surviving mutant.
- **Fixed after code review:**
  - The NR-040 glow revert now finds an entity whose chunk unloaded and reloaded during the timer (the server replaces the entity object, and the stored one went stale).
  - Enchantment and effect names are first looked up exactly as written, so another plugin's keys that contain `-` (e.g. `myplugin:life-steal`) still resolve; the space/dash clean-up is only a fallback.
  - Saving a relic keeps a non-vanilla enchantment's namespace (it was written as `life-steal` and reloaded as the non-existent `minecraft:life-steal`). This bug predates Phase 5.
- **Removed dead code:** `TriggerContext`, `CooldownEntry`, `StorageManager.savePlayer`, `ConfigManager.save`, `RelicManager.getRelicsByCategory/ByRarity`, `RarityManager.exists`, the unused `isCustomItem`/`has`/`format`/`isHooked` hook methods, and unused `ColorUtil`/`ItemUtil`/`MiniMsg` helpers.
- **Tests:** new suites for every aura renderer (with a particle data-type check a real server enforces), the remaining abilities, workstation/fishing/projectile/death/jump triggers, the editor's chat-input flows and paging, storage backends, hooks and placeholders, commands' usage and completion paths, and many edge cases.
  - `StorageProviderContract` runs one contract against SQLite, MySQL-dialect SQL on H2 (local), and a real MySQL server (CI only, via a `mysql:8.4` service; CI fails if that test is skipped).
  - Item-plugin hooks are tested against small stand-ins for the ItemsAdder, Oraxen, Nexo and HeadDatabase API classes (test sources only).
- **Test dependencies added** (test scope only, documented in `DEPENDENCY_ANALYSIS.md`): H2 2.3.232, mysql-connector-j 9.1.0, PlaceholderAPI 2.11.5, PIT 1.30.1 with pitest-junit5-plugin 1.2.3 (`-Ppit` profile).
- **Results:**
  - 615 tests, 609 passing and 6 skipped locally (live MySQL);
  - 96.44 % lines / 85.06 % branches on both MockBukkit generations, and the JaCoCo gate now fails the build;
  - PIT mutation score 81 %.
- **CI:** removed the obsolete regression-test step (no regression-tagged tests remain); added the MySQL service.

### Phase 4: performance, cleanup and polish
- **NR-023 the jar is 1.2 MB instead of 14.5 MB.** SQLite JDBC is no longer bundled: Spigot and Paper ship it, and this was verified in Paper 1.20.1 and 26.3. The bundled native libraries were also a known source of conflicts with the server's copy. Hikari now logs through the server's slf4j instead of an un-relocated private copy. Compile-time annotations are no longer shaded. The jar contains only `dev.aponder.novarelics` classes (including relocated Adventure, Hikari and bStats) plus resources.
- **NR-025 auras.** `update-ticks` is now measured in server ticks, as documented (it used to be multiplied by `global-update-ticks`, so `update-ticks: 8` rendered every 32 ticks). Removed a per-relic scan over all world players that never skipped anything, because the wearer always counted as a viewer.
- **NR-021 unfinished features.**
  - Recipes declared under `recipes:` in a relic file are now registered (shaped, shapeless, furnace) and survive save and duplicate.
  - `FULL_REPAIR` honours `allowed-items`.
  - Removed: the LuckPerms, MythicMobs, ModelEngine and ProtocolLib hooks, which were never used, along with their softdepends and the LuckPerms API dependency. The README now lists the 6 real integrations.
  - Removed config keys that did nothing (`cooldown.cooldown-bar`, `drops.*`, `performance.async-data-loading`, `performance.particle-distance-squared`, `gui.*`). They are harmless if left in existing configs.
  - Still not implemented, moved to `FEATURE_OPPORTUNITIES.md`: `max-charges`, and rarity `sound` / `particles` / `glow` / `aura-enabled`.
- **NR-026** Move and jump trigger state is released when a player quits.
- **NR-027** The "on cooldown" message is sent at most once every 2 seconds per relic.
- **NR-028** All 15 bundled relics are installed on first run (previously 5).
- **NR-029** Knockback, Pull and Shockwave no longer fail (NaN velocity) for an entity at the player's exact position.
- **NR-032** Dragging items into the editor GUIs is cancelled.
- **NR-034 (won't fix)** `AsyncPlayerChatEvent` is kept for the editor's chat input on purpose: it is the only chat event Spigot has, and Paper still fires it.
- **NR-035 (no defect)** ResultSets are closed by their Statement, which is in try-with-resources (JDBC guarantees this). The new queries use explicit try-with-resources.

### Fixed — Phase 3: correctness and reliability
- **NR-011 no database work on the main thread.**
  - Cooldowns are always read from memory. In `cooldown.storage: DATABASE` mode, changes are written behind on a dedicated `NovaRelics-Storage` thread.
  - Player data and a player's cooldowns load in `AsyncPlayerPreLoginEvent`.
  - Global cooldowns load once at startup, off the main thread.
- **NR-024 storage robustness.**
  - If no storage can start, the plugin disables itself with a clear message instead of throwing NPEs later.
  - Queued writes are drained before the pool closes.
  - Saves use an independent snapshot of `PlayerData` (now backed by a concurrent set).
  - Expired cooldown rows are purged on start.
  - MySQL `use-ssl` / `allow-public-key-retrieval` are configurable (defaults unchanged).
- **NR-017 armor EQUIP/UNEQUIP.** Detected by comparing the armor relics before and one tick after any click, drag, right-click equip or dispenser. Works in every inventory view, with shift-click and hotkeys.
- **NR-018 COMMAND trigger.** Fires each relic once, with only the abilities whose `command-pattern` matches. Patterns match whole commands (`/home` matches `home bed` but not `homes`).
- **NR-030** Relics are not used when another plugin denies the interaction (e.g. region protection).
- **NR-033** The same relic worn in several slots dispatches once.
- **NR-019 COOLDOWN_REDUCTION.** Works with MEMORY and DATABASE storage, shared keys and GLOBAL cooldowns.
- **NR-020 temporary effects** (new `TemporaryEffects`):
  - Flight no longer revokes flight the player already had, and re-use extends rather than ends early.
  - Flight, glow and cobwebs are all reverted when the plugin disables.
- **NR-022** `/nr give` drops what doesn't fit at the player's feet and rejects amounts above 2304. `/nr take` removes exactly one relic.
- **NR-031** `STEAL_HEALTH` only heals by the health actually taken (nothing when the damage was cancelled). `CONSUME_RELIC` reports failure when there was nothing to consume.
- **NR-006** Full Repair never sets an anvil cost of 0, which vanilla refuses to let survival players take. The bundled Mending Wool now uses `xp-cost: 1`.
- **NR-013** Random teleport:
  - never lands on the Nether roof (it searches below the bedrock ceiling);
  - skips unloaded chunks instead of loading them on the main thread;
  - stays inside the world border;
  - avoids hazardous ground (lava, magma, cactus, fire, powder snow...).
- **NR-014** Phantom Strike only teleports where there is room to stand (no phasing into walls or doors).

### Tests (Phase 3)
- New `SafetyTest` (Nether roof, hazards, Phantom Strike walls, anvil cost) and DATABASE-mode cooldown, purge and snapshot tests.
- MockBukkit limitation found: `Block#isPassable` / `isLiquid` are not implemented, so the stand-room check uses `Material#isSolid`.

### Fixed — Phase 2 (part 1): version compatibility
- **NR-002 version allowlist removed.** The plugin no longer disables itself on anything other than 1.18.2/1.19.4/1.20.6/1.21.11/26.1.2. It logs the detected server version and only *warns* below the supported floor (1.20).
- **NR-016 renamed constants.** No production class references a constant that was renamed or removed between 1.20 and 26.3. A new `util/Compat` resolves potion effects by key (accepting legacy, modern and `minecraft:` names), max health via `Registry.ATTRIBUTE` (`max_health` / `generic.max_health`) and sounds via reflective `Sound.valueOf` (Sound changed from an enum to an interface in 1.21.3). `CureAbility` builds its negative-effect list by key, which also adds later effects such as `infested` and `oozing` where present. Particle names in config accept both pre- and post-1.20.5 spellings, and particles that need data (DUST, DUST_COLOR_TRANSITION...) get defaults instead of throwing. The production bytecode now links against all 21 published Paper APIs (1.20 to 26.3) with 0 missing symbols.
- **NR-015 skull textures.** `SkullTextureUtil` uses the public `PlayerProfile`/`PlayerTextures` API (Spigot and Paper 1.18.1+) instead of reflecting into `CraftMetaSkull`, which broke in 1.20.5. It accepts a URL, a bare texture hash or a base64 `textures` value. Profile UUIDs are derived from the texture, so identical relics stack.
- **NR-009 colour codes.** Legacy `&` codes are translated (they were shown literally). The legacy serializer is built with explicit hex support, so gradients no longer depend on Paper supplying one.

### Fixed — Phase 2 (part 2): Spigot support (NR-003)
- **Adventure/MiniMessage is bundled and relocated** to `dev.aponder.novarelics.libs.kyori`. Spigot has no Adventure, and the private copy cannot clash with Paper's. All text is sent as legacy strings, which every platform accepts.
- **The core compiles against `spigot-api 1.20.1`** (was `paper-api 1.18.2`), so any Paper-only API is now a compile error. `api-version` is raised to `1.20`.
- **Paper-only calls replaced:**
  - `ACTIONBAR` uses the Spigot chat API (`player.spigot().sendMessage(ACTION_BAR, …)`), which is still present on Paper 26.3.
  - `PHANTOM_STRIKE` targets via `World#rayTrace` (blocks stop the ray, as before).
  - Broadcast and console messages go through legacy text.
- **PREVENT_DEATH now acts on the lethal hit.** It cancels the `EntityDamageEvent` that would kill the player, instead of cancelling `PlayerDeathEvent` (Paper-only). If it succeeds, the rest of the relic's PLAYER_DEATH abilities run and its cooldown starts. A totem of undying in either hand still takes precedence, as in vanilla. Relic permission and cooldown are respected.
- **No separate Paper adapter was needed.** Every Paper-only call had a portable Bukkit/Spigot equivalent. `PlatformIsolationTest` keeps `dev.aponder.novarelics.platform.paper` reserved for any future Paper-only feature.
- **Shaded jar** is 14.5 MB (Adventure adds about 0.8 MB).

### Tests (Phase 2 part 1)
- 265 tests. Gate 245/245 on MockBukkit 1.21 and 26.3; 20 regression tests remain for open findings (19 fail as expected).
- The plugin now enables under MockBukkit **without** the legacy-rename test double, which is therefore off by default.
- `ApiCompatibilityTest` is split: Paper APIs are part of the gate; Spigot APIs remain a regression test for NR-003.
- MockBukkit limitation found: `SkullMeta#setOwnerProfile` drops profile textures, so the skin URL is verified by parsing tests and must be confirmed on a real server.

### Fixed — Phase 1: critical exploits and data loss
- **NR-001 item duplication.** `DOUBLE_DROPS` no longer duplicates a drop that is the broken block itself (ancient debris, silk-touched ores), which closes the place → break → place loop. It also gives no bonus when drops are disabled by another plugin or the player is in creative. `ANCIENT_DEBRIS` was removed from the bundled Ore Charm list (it could never receive a bonus under the new rule).
- **NR-004 protection bypass.** Vein Mine and Tree Feller now break blocks through `Player#breakBlock`, which fires `BlockBreakEvent`. Protection plugins can deny each block, tool durability is consumed, vanilla drops apply, and the cascade stops if the tool breaks. Web Trap only places cobwebs where a `BlockPlaceEvent` for the player is allowed. Blocks broken or placed by these abilities do not re-trigger relics.
- **NR-008 relic configs lost on save.** Saving now updates the existing YAML in place, writing every field (aura, enchantments, item-flags, max-charges, texture ids). Comments and unknown keys are preserved. `/nr export` writes to `exports/<id>.yml` instead of overwriting the live file. Duplicate copies every field. Enchantments accept namespaced keys (`sharpness`) as well as legacy names.
- **NR-012 path traversal.** Relic ids must match `[a-z0-9_-]{1,64}`. Create, import, save, delete, duplicate and export all resolve paths through a canonical-path check. Relic files with unsafe ids are skipped on load. New message key `invalid-relic-id` (en/es/ru).
- **NR-005 free repairs.** Full Repair takes payment first, checks that the withdrawal succeeded, and cancels the anvil click on failure. A `money-cost` with no Vault economy now denies the repair (and logs a warning) instead of making it free.
- **NR-010 cooldown reset by reconnecting.** Quitting only prunes *expired* cooldowns.
- **NR-007 KEEP_ITEM destroyed the relic.** The relic is removed from the death drops, stored in the player's persistent data and returned on respawn, or on join if the player left while dead. It survives restarts and works the same on Spigot and Paper. Not yet confirmed on a real server.
- **NR-036 raw message keys.** Message lookup now falls back from the active language file to its bundled defaults, then to English, instead of printing the key.

### Design notes (deviations from the audit roadmap)
- NR-001 uses the self-drop rule instead of tracking player-placed blocks. Placing a silk-touched ore and mining it later still gives one bonus. That is the charm's normal effect, deferred, not a repeatable loop. With the rule, `requires-silk-touch: true` can no longer give a bonus.
- NR-004 leaves Auto Replant unchanged. It only re-plants the crop the player just broke at that same spot, which the protection plugin already allowed.

### Changed (behaviour, from the fixes above)
- Vein Mine and Tree Feller drops now follow vanilla rules (Fortune and Silk Touch apply) and consume tool durability.
- Exports are written to `plugins/NovaRelics/exports/`.

### Tests
- 218 tests (170 gate tests pass on MockBukkit 1.21 and 26.3; 48 regression tests remain for open findings, of which 42/43 fail as expected).
- Each fix has positive controls, so a test cannot pass merely because MockBukkit lacks the behaviour.
- Each profile now compiles tests into its own `target/test-classes-<generation>`, so switching profiles no longer requires `clean`.

### Added — Phase 0: test infrastructure (no gameplay or runtime behaviour change)
- `testing/`: a separate Maven test project (MockBukkit 4, JUnit 6, Mockito, ArchUnit, ASM, JaCoCo). It runs against the unchanged production classes in `target/classes`.
  - Profile `mb-1.21` (default): `mockbukkit-v1.21:4.116.3` / Paper API 1.21.11 on JDK 21.
  - Profile `mb-26.3`: `mockbukkit-v26.3:4.120.0` / Paper API 26.3 on JDK 25.
  - Profile `api-matrix`: a static link check of the production bytecode against all 44 published Spigot and Paper APIs from 1.20 to 26.3.
- 191 tests:
  - 117 behaviour tests, covering lifecycle, commands, permissions, configuration, items, triggers, cooldowns, abilities, storage, GUI and stress.
  - 74 `regression`-tagged tests that reproduce audit findings NR-001 to NR-036. These fail until each finding is fixed.
- `.github/workflows/ci.yml`: build with a Java 17 bytecode check, then behaviour tests on both MockBukkit generations (the gate), then regression tests (reported, not gating).
- `.github/workflows/nightly.yml`: full API link matrix and full suites with reports.
- `docs/audit/`: the audit reports, plus `test-results/` holding JUnit summaries, JaCoCo CSVs and per-API link reports.

### Changed
- `pom.xml`: `maven.compiler.release=17` replaces `source`/`target` 17. This now also blocks Java 18+ library APIs, which would break 1.20.1–1.20.4 servers. Emitted bytecode is byte-for-byte identical (verified on all 156 classes).
- `NovaRelics` main class: removed the `final` modifier. MockBukkit 4 loads plugins through a generated subclass, so a final main class cannot be tested. This changes no behaviour; only the class's `ACC_FINAL` flag differs.

### Known issues (documented, not yet fixed)
See `docs/audit/CODE_QUALITY_FINDINGS.md` and `docs/audit/PRIORITIZED_IMPROVEMENT_ROADMAP.md`.

## [1.0.1] - 2026-06-18
- bStats metrics, README update.
