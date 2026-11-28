# MockBukkit Test Results

**Run date:** 2026-11-12. **Production commit:** `b7fc158`, plus Phase 0 (`release=17`, non-final main class).

Machine-readable results:
- [`test-results/mockbukkit-1.21.json`](test-results/mockbukkit-1.21.json)
- [`test-results/mockbukkit-26.3.json`](test-results/mockbukkit-26.3.json)
- JaCoCo CSVs and per-API link reports in [`test-results/`](test-results/)

## Phase 5 complete (2026-11-18)

| Generation | Total | Pass | Fail | Skipped |
|---|---|---|---|---|
| 1.21 / JDK 21 | 615 | **609** | 0 | 6 |
| 26.3 / JDK 25 | 615 | **609** | 0 | 6 |

- **The 6 skipped tests are `MySqlLiveContractTest`.** They need a real MySQL server and run only in CI (`mysql:8.4` service), where the job fails if they are skipped. They are not counted as passing here.
- Coverage: 96.44 % lines / 85.06 % branches on both generations. Both targets are met, and the JaCoCo check now fails the build below them.
- 13 defects found by the new tests (NR-037 … NR-049) are fixed; see CODE_QUALITY_FINDINGS.md.

### MockBukkit limitations met in Phase 5 (worked around, not hidden)
- `Location` holds its `World` weakly. A test-local Mockito world can be garbage-collected mid-test ("World unloaded"), so tests keep a strong reference.
- `PlayerMock#getWorld` is declared to return `WorldMock`, so it cannot be stubbed to a Mockito `World`. Those tests use a plain Mockito `Player`.
- Random teleport needs `world.loadChunk(...)`: MockBukkit chunks start unloaded, and the ability correctly skips unloaded chunks (NR-013).
- `Enchantment.getByName("DURABILITY")` returns null under MockBukkit 1.21 and 26.3. That is what exposed NR-047.

## Phase 4 complete (2026-11-18)

| Generation | Total | Pass | Fail | Skipped |
|---|---|---|---|---|
| 1.21 / JDK 21 (+44-API matrix) | 335 | **335** | 0 | 0 |
| 26.3 / JDK 25 (+44-API matrix) | 335 | **335** | 0 | 0 |

- No `regression`-tagged tests remain: every finding that MockBukkit can exercise is fixed and part of the gate.
- No "Not implemented" warnings in any test log.
- Coverage: 67.7 % lines / 49.1 % branches.

## Phase 3 complete (2026-11-17)

| Generation | Total | Gate | Regression tests for open findings |
|---|---|---|---|
| 1.21 / JDK 21 (with 44-jar API matrix) | 325 | **320 pass, 0 fail** | 5 fail (expected; Phase 4) |
| 26.3 / JDK 25 (default 3 API jars) | 284 | **279 pass, 0 fail** | 5 fail (expected; Phase 4) |

- Coverage: 64.9 % lines / 46.4 % branches.
- New MockBukkit limitation: `Block#isPassable` and `Block#isLiquid` throw "Not implemented". This briefly let a Phantom Strike test pass for the wrong reason. The check now uses `Material#isSolid`, and the test logs were confirmed free of "Not implemented" warnings.

## Phase 2 complete (2026-11-12, branch `phase2-compatibility`)

| Generation | Total | Gate | Regression tests for open findings |
|---|---|---|---|
| 1.21 / JDK 21 (with 44-jar API matrix) | 316 | **300 pass, 0 fail** | 16 fail (expected) |
| 26.3 / JDK 25 (default 3 API jars) | 275 | **259 pass, 0 fail** | 16 fail (expected) |

- The API link check reads the **shipped jar** (relocation happens at packaging): 46/46 surfaces have 0 problems.
- New: `PreventDeathTest` (lethal hit, totem precedence, cooldown, chance, permission, already-cancelled damage), plus Phantom Strike and action-bar tests.
- Coverage: 64.3 % lines / 44.4 % branches.
- New MockBukkit limitation: `World#rayTrace`, `rayTraceEntities` and `LivingEntity#hasLineOfSight` throw `UnimplementedOperationException`. Phantom Strike is therefore tested with a Mockito world, and real targeting needs a real server.

## Phase 2 part 1 update (2026-11-12, branch `phase2-compatibility`)

| Generation | Total | Gate | Regression tests for open findings |
|---|---|---|---|
| 1.21 / JDK 21 | 265 | **245 / 245 pass** | 20 run: 19 fail (expected), 1 pass |
| 26.3 / JDK 25 | 265 | **245 / 245 pass** | 20 run: 19 fail (expected), 1 pass |

- The `LegacyRenameAgent` test double is **no longer used** (off by default). The production classes link and enable on the 1.21.11 and 26.3 APIs as built.
- Coverage: 63.2 % lines / 42.9 % branches.
- New: `CompatTest` (potion effects, sounds, particles, max health, skull profiles, `&` codes) and `SkullTextureUtilTest`.
- New MockBukkit limitation: `SkullMeta#setOwnerProfile` discards `PlayerTextures`, so the applied skin URL can only be confirmed on a real server.

## Phase 1 update (2026-11-12, branch `phase1-critical-fixes`)

| Generation | Total | Gate (behaviour + fixed findings) | Regression tests for open findings |
|---|---|---|---|
| 1.21 / JDK 21 | 218 | **170 / 170 pass** | 48 run: 42 fail (expected), 6 pass |
| 26.3 / JDK 25 | 218 | **170 / 170 pass** | 48 run: 43 fail (expected), 5 pass |

Fixed and moved into the gate: NR-001, NR-004, NR-005, NR-008 (all 15 bundled relics round-trip), NR-010, NR-012 and NR-036.

New tests:
- `RelicPersistenceTest`: export, comments, duplicate, ids and import.
- `KeepItemTest`: NR-007 death → clear → respawn/relog sequence.
- Positive controls for Vein Mine, Tree Feller, Ore Charm and Full Repair.

Coverage: 61.7 % lines / 41.4 % branches.

The Phase 0 baseline follows.

## Summary

| Generation | JDK | MockBukkit | Total | Behaviour tests | Regression tests (open findings) | Skipped |
|---|---|---|---|---|---|---|
| 1.21 (Paper API 1.21.11) | 21.0.12 | mockbukkit-v1.21 4.116.3 | 191 | **117 / 117 pass** | 74 run: **68 fail** (expected), 6 pass | 0 |
| 26.3 (Paper 26.3 build 200) | 25.0.3 | mockbukkit-v26.3 4.120.0 | 191 | **117 / 117 pass** | 74 run: **69 fail** (expected), 5 pass | 0 |

**Legacy 1.20 generation:** not run. `com.github.seeseemelk:MockBukkit-v1.20` uses a different package (`be.seeseemelk.mockbukkit`) and is no longer maintained, so it would need a duplicate test tree. The 1.20 range is covered by the static API link check (below) and must be confirmed on real servers.

The CI gate is `-DexcludedGroups=regression`, which passes on both generations. Regression tests are executed and reported on every run; none are skipped or suppressed.

### Regression tests that pass (and why that is correct)

| Test | Reason |
|---|---|
| `ApiCompatibilityTest[paper-api-1.20.1]` | The production bytecode links cleanly against Paper 1.20.1 |
| `PlatformIsolationTest.coreDoesNotDependOnPaperPackages` | No `io.papermc`/`com.destroystokyo` packages are used. Paper-only *methods* on Bukkit types are caught by the API link check instead. |
| `VersionGateTest` for 1.20.6, 1.21.11, 26.1.2 | These three versions are on the allowlist |
| `VersionGateTest.enablesOnMockBukkitReportedVersion` (1.21 only) | MockBukkit 1.21 reports `1.21.11`, which is allowlisted; 26.3 is not |

## Findings confirmed by execution

| Finding | Test(s) | Observed result |
|---|---|---|
| NR-001 duplication | `ExploitRegressionTest.oreCharmPlaceAndBreakLoop`, `oreCharmSilkTouchLoop` (+ control `oreCharmDoublesNormalDrop` passes) | 1 bonus ANCIENT_DEBRIS / DIAMOND_ORE spawned |
| NR-002 version gate | `VersionGateTest` | Plugin disables itself on 21 of 24 stable versions (and on 26.3, as MockBukkit reports it) |
| NR-003 Spigot | `ApiCompatibilityTest` (spigot-api), `PlatformIsolationTest` | 9–17 missing symbols on every Spigot API; core depends on `net.kyori` |
| NR-004 protection bypass | `veinMineRespectsProtection`, `treeFellerRespectsProtection` | Protected blocks became AIR |
| NR-005 economy bypass | `fullRepairWithoutMoneyIsCancelled` | `setCancelled(true)` never called |
| NR-008 data loss | `saveLoadRoundTripPreservesEverything` × 15 bundled relics | All 15 lose aura and/or item-flags/enchantments on save |
| NR-009 (`&` codes) | `ampersandCodesTranslated` | `&aGreen` stays literal |
| NR-010 relog bypass | `cooldownSurvivesReconnect` | Cooldown 0 after reconnect |
| NR-012 path traversal | `createRejectsPathTraversal` × 4 | `escape.yml`, `evil_config.yml`, `relics/sub/dir.yml` written |
| NR-016 renamed constants | Plugin **cannot enable** under MockBukkit without the rename agent: `NoSuchFieldError: PotionEffectType.CONFUSION`. Also `ApiCompatibilityTest` | 6–8 missing symbols from 1.20.5 / 1.21.3 |
| NR-017 armor equip | `armorEquipFromPlayerInventory` | No EQUIP dispatch |
| NR-018 command trigger | `commandTriggerFiresOnce` | `[A, B, A, B]`; `/spawnpoint` matched |
| NR-019 cooldown reduction | `cooldownReductionInMemoryMode` | 59 s remaining after "50 %" reduction |
| NR-020 temporary effects | `flightRestoresPreviousState`, `disableRevertsTemporaryFlight` | Flight revoked / kept permanently |
| NR-022 give/take | `giveOverflowIsNotLost`, `takeRemovesOne` | Overflow relics deleted; whole stack of 5 removed |
| NR-024 storage failure | `brokenStorageDisablesPlugin` | Plugin stays enabled; `NullPointerException` from `HikariDataSource` |
| NR-026 state leak | `triggerStateReleasedOnQuit` | `MoveTrigger.lastFire` keeps the player |
| NR-027 notice spam | `cooldownNoticeIsThrottled` | 10 notices in under a second |
| NR-028 bundled relics | `firstRunInstallsAllBundledRelics` | 5 of 15 installed |
| NR-029 NaN velocity | `knockbackZeroVector` | Velocity not finite |
| NR-030 denied interaction | `deniedInteractionDoesNotFire` | Relic fired |
| NR-031 consume relic | `consumeRelicFailsWhenMissing` | Returned success with nothing consumed |
| NR-032 GUI drag | `dragIntoGuiIsCancelled` | Not cancelled |
| NR-033 duplicate armor | `duplicateArmorRelicFiresOnce` | Fired twice |
| **NR-036 (new)** | `translationMissingAKeyFallsBackToEnglish` | Raw key `no-permission` shown to players |

## Correction to an earlier claim (NR-009)

The audit's scratch probe ran Adventure 4.17.0 *without a server* and showed gradients collapsing to 16 colours. Under MockBukkit, which mirrors Paper, `LegacyComponentSerializer.legacySection()` is supplied by the platform **with** hex support, and `ItemTest.hexColoursAreNotDownsampled` passes.

- **On Paper, hex and gradient colours work.**
- The `&`-code defect is real on Paper.
- Hex loss will occur wherever Paper's provider is absent, such as Spigot after Adventure is shaded for NR-003. The NR-003/NR-009 fix must therefore configure the serializer explicitly.

## MockBukkit limitations found while testing

| Limitation | Effect | How it is handled |
|---|---|---|
| No CraftBukkit Commodore bytecode rewriting | The production plugin cannot enable at all (NR-016) | `support/LegacyRenameAgent` test double (7 field renames + 1 enum→interface fix), documented as such; real servers remain authoritative |
| `Block#getDrops()` always empty | Drop-based exploits are invisible | Mockito `Block` double in NR-001 tests, plus a positive control |
| Player's default inventory view has no top inventory | Armor-slot clicks cannot be reproduced | Mockito `InventoryClickEvent` matching a real server's CRAFTING view (NR-017) |
| `PlayerInventory#addItem` uses armor and off-hand slots | Full-inventory scenarios need every slot filled | Test fills all `getSize()` slots (NR-022) |
| Paper-style hex legacy serializer provided | Hides Spigot-only text issues | Covered by the static Spigot API check and future real Spigot runs |
| Several `simulate*` helpers deprecated for removal in MockBukkit 4 | Compiler warnings only | Track for migration when MockBukkit removes them |
