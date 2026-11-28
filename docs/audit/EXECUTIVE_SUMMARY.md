# NovaRelics Audit: Executive Summary

| | |
|---|---|
| Project | NovaRelics 1.0.1 (author: Anthony Ponder / FadedCloud LLC) |
| Commit | `b7fc158` on `main` |
| Audit date | 2026-11-12 |
| Scope | All 147 Java files (8,521 lines) and all 23 resources were read in full; live version discovery; baseline build; executed probe |
| Production code changed | **None** |

## Headline

NovaRelics is small, readable and well structured: a registry of 50 stateless abilities driven by 22 trigger listeners. It is **not release-ready** for the required Spigot + Paper 1.20 → 26.3 range.

- **Provably broken on every Spigot version.** Adventure is not bundled, and Paper-only APIs are used.
- **Provably refuses to start on 18 of 21 Paper versions.** A hard-coded version allowlist rejects them, including the current stable release, **26.3**.
- **Two critical gameplay/security issues.** An infinite-duplication loop exists in the bundled Ore Charm, and multi-block abilities bypass land protection.
- **Two silent data-quality failures.** Saving a relic from the editor or export erases its aura, enchantments and flags. Every hex/gradient colour is reduced to the 16 legacy colours (reproduced by execution).
- **No tests or CI exist.** Coverage is 0 %.

## Real-server matrix (2026-11-28): 25 of 25 real servers pass
- **Ran on real servers:** every published Paper release from 1.20 to 26.3 (21 versions), and Spigot 1.20.1, 1.20.6, 1.21.11 and 26.3, on Java 17, 21 and 25.
- **Checked on each server:** the plugin enables, relics load, commands and reload work, skull textures and the server's SQLite work, the logs are clean and the server shuts down cleanly.
- **Bot-driven checks:** a headless client played the death (NR-007) and anvil (NR-006) scenarios on every version up to 26.1.2. On 26.2 and 26.3 they were skipped, because the client has no protocol support for those versions yet.
- **Confirmed:** NR-006, NR-007, NR-015, NR-023 and NR-016 (Commodore).
- **Two new defects found and fixed:**
  - **NR-052:** the Mending Wool message threw.
  - **NR-053 (High):** the Mending Wool result could not be taken on Spigot. CraftBukkit overwrites the anvil cost after the event.
- **Still open:** 20 Spigot versions have not been run (they link cleanly), and nothing has been tested with other plugins such as protection plugins or Vault economies.

## Phase 5 complete (2026-11-18): coverage and mutation targets met
- **Coverage:** 96.44 % lines / 85.06 % branches on MockBukkit 1.21 and 26.3 (targets 90 / 85 %). The JaCoCo check now fails the build.
- **Tests:** 615 run; 609 pass; 6 skipped locally. The skipped tests are the live-MySQL contract, which runs in CI against a MySQL container.
- **Mutation testing (PIT):** 81 % killed (target 70 %); every package is above 70 %.
- **13 more defects found and fixed:** NR-037 … NR-049. The most important:
  - temporary glow could become permanent (NR-040);
  - flight and glow were not reverted on logout (NR-041);
  - `TAKE_MONEY` succeeded unpaid (NR-042);
  - explosions were not attributed to the player for protection plugins (NR-038);
  - one malformed enchantment name dropped a whole relic (NR-049).
- **Still the release gate:** no version has run on a real Spigot or Paper server, pending EULA confirmation.

## Phase 4 complete (2026-11-18): every audit finding resolved in code
- **All 36 findings are resolved in code:**
  - **33 fixed**, of which **4 still need real-server confirmation** (NR-006, NR-007, NR-015, NR-023);
  - **NR-021 partially fixed:** recipes and `allowed-items` work; charges and rarity effects moved to the feature backlog;
  - **NR-034 won't fix**, by design for Spigot;
  - **NR-035 no defect.**
- **Tests:** 335/335 pass on MockBukkit 1.21 (JDK 21) and 26.3 (JDK 25), with the full 44-API link matrix clean. No regression tests remain.
- **Jar:** 1.2 MB (was 14.5 MB). It contains only plugin classes and relocated libraries.
- **Coverage:** 67.7 % lines / 49.1 % branches. Still below the 90 / 85 % targets.
- **Not release-ready yet:** no version has run on a real Spigot or Paper server. That is blocked pending EULA confirmation, and it is the remaining release gate.

## Phase 3 complete (2026-11-17): correctness and reliability
- **13 findings fixed:**
  - no database queries on the main thread;
  - storage failures disable the plugin cleanly, and queued writes are drained on shutdown;
  - armor equip detection works in all views;
  - the COMMAND trigger fires once, on whole-command matches;
  - cooldown reduction works;
  - temporary flight, glow and cobwebs are reverted correctly;
  - `/nr give` and `/nr take` behave correctly;
  - Steal Health and Consume Relic report honestly;
  - anvil cost is at least 1;
  - Nether-roof teleport, wall phasing, denied-interaction use and duplicate armor dispatch are prevented.
- **Tests:** gate 320/320 on MockBukkit 1.21 and 26.3. The shipped jar still links on all 44 Spigot and Paper APIs.
- **10 findings remain open,** all Medium/Low, for Phase 4: NR-021, NR-023, NR-025, NR-026, NR-027, NR-028, NR-029, NR-032, NR-034, NR-035.
- **Still unverified:** behaviour on real servers. Blocked pending EULA confirmation.

## Phase 2 complete (2026-11-12): Spigot + Paper compatibility
- **NR-003 fixed:**
  - Adventure is bundled and relocated.
  - The core compiles against spigot-api 1.20.1.
  - The action bar uses the Spigot chat API.
  - Phantom Strike targets with `World#rayTrace`.
  - PREVENT_DEATH cancels the lethal `EntityDamageEvent` (cancelling `PlayerDeathEvent` is Paper-only).
- **The shipped jar links on all 44 Spigot and Paper APIs (1.20 → 26.3)** with 0 missing symbols.
- **Tests:** the gate is 300/300 on MockBukkit 1.21 and 26.3. 16 regression tests remain, all for Phase 3/4 findings.
- **All 4 Critical findings are fixed. 23 findings remain open** (High: NR-006, NR-011; the rest Medium/Low).
- **Still unverified:** behaviour on real servers. Blocked pending EULA confirmation.

## Phase 2 part 1 update (2026-11-12): version compatibility
- **4 findings fixed:** NR-002 (version gate removed), NR-016 (no renamed/removed constants: links on all 21 Paper APIs), NR-015 (skull textures via PlayerProfile), NR-009 (`&` codes; explicit hex).
- **Tests:** 265. The gate is 245/245 on MockBukkit 1.21 and 26.3. The plugin now enables under MockBukkit without the legacy-rename test double.
- **Waiting on the owner:**
  - NR-003, the Spigot platform decision;
  - EULA confirmation for real-server runs.

## Phase 1 update (2026-11-12): critical exploits and data loss fixed
- **8 findings fixed:** NR-001 (duplication), NR-004 (protection bypass), NR-005 (free repairs), NR-007 (KEEP_ITEM; needs real-server confirmation), NR-008 (config loss), NR-010 (cooldown reset), NR-012 (path traversal), NR-036 (raw message keys).
- **Tests:** 218. The gate is 170/170 on MockBukkit 1.21 and 26.3, with 48 regression tests left for open findings.
- **28 findings remain open.** Highest priority next is Phase 2 compatibility: version gate, Spigot, renamed constants, skull textures.

## Phase 0 update (2026-11-12): test infrastructure delivered
| | |
|---|---|
| Test suite | `testing/`: **191 tests** (MockBukkit 4, JUnit 6, Mockito, ArchUnit, ASM, JaCoCo) |
| MockBukkit 1.21 (JDK 21) | 117 / 117 behaviour tests pass; 74 regression tests run, 68 fail as expected |
| MockBukkit 26.3 (JDK 25) | 117 / 117 behaviour tests pass; 74 regression tests run, 69 fail as expected |
| Static API link matrix | 44 Spigot + Paper APIs, 1.20 → 26.3. Only Paper 1.20 – 1.20.4 link cleanly; every Spigot API fails |
| Coverage | 59.0 % lines / 38.2 % branches (targets 90 / 85 % not yet met) |
| Findings confirmed by execution | **25 of 36** |
| Corrections | NR-009 narrowed (hex works on Paper; `&` codes broken) and downgraded to Medium. **New NR-036**: deleted language keys are shown raw to players |
| Production changes | `release=17` (bytecode identical); `final` removed from `NovaRelics` (MockBukkit requirement, no behaviour change) |
| CI | `.github/workflows/ci.yml` (gate: behaviour tests on both generations) and `nightly.yml` (API matrix, full suites) |
| Real servers | Still **BLOCKED**: awaiting EULA confirmation |

Updated severity totals: **4 Critical, 7 High, 14 Medium, 11 Low (36)**.

## Baseline facts

| Check | Result |
|---|---|
| `mvn -B clean package` (JDK 21) | ✅ exit 0 |
| Bytecode level | Java 17 (major 61) ✅ |
| Existing tests | 0 |
| Versions validated on a real server | **0** (BLOCKED: EULA acceptance needed) |
| Findings (pre-Phase 0) | 35 total: **4 Critical, 8 High, 12 Medium, 11 Low**; see Phase 0 update above for the current 36 (see `CODE_QUALITY_FINDINGS.md`, `findings.json`) |

## Answers to the final questions

**1. What is currently broken or unreliable?**
- Startup on almost every version (NR-002, NR-003).
- Gradients and hex colours (NR-009, confirmed by execution).
- Relic saving erases config (NR-008).
- Armour EQUIP/UNEQUIP never fires (NR-017).
- Recipes never register (NR-021).
- Cooldown Reduction does nothing in the default mode (NR-019).
- The COMMAND trigger fires repeatedly (NR-018).
- `/nr give` silently loses overflow, and `/nr take` removes whole stacks (NR-022).
- The bundled Mending Wool is likely unusable in survival (NR-006, needs a server).
- KEEP_ITEM likely destroys the item (NR-007, needs a server).

**2. Which parts are incompatible with specific Minecraft versions?**
- **All Spigot versions:** Adventure is missing; `sendActionBar(String)`, `getTargetEntity` and the cancellable `PlayerDeathEvent` exist only on Paper.
- **Paper, all versions except 1.20.6, 1.21.11 and 26.1.2:** rejected by the version gate.
- **1.20.5+:** skull textures (NR-015).
- **Constant renames (NR-016):** renamed potion effects and particles (≥1.20.5) and `Attribute`/`Sound` registry changes (≥1.21.3) depend on server bytecode rewriting. A failure in `CureAbility`'s static initialiser would abort plugin enable.
- **Config particle names:** `ENCHANT` and `TOTEM` are valid in only one half of the range each.

**3. Which classes and modules should be refactored?**
- `MiniMsg` (serializer).
- `RelicLoader.save` (non-destructive save).
- `NovaRelics` (remove the gate; guarded initialisation).
- New `platform/` adapter layer.
- `StorageManager`/providers (async, cache, a shared JDBC base).
- `CooldownManager`.
- `EquipTrigger`, `CommandTrigger`.
- `SkullTextureUtil`.

No full rewrite is justified.

**4. Are there security vulnerabilities or gameplay exploits?** Yes:
- Infinite duplication (NR-001).
- Protection bypass (NR-004).
- Economy bypass (NR-005).
- Cooldown bypass by relogging (NR-010).
- Path traversal letting staff with `novarelics.create`/`import`/`delete` write, read or delete arbitrary YAML files (NR-012).
- Nether-roof teleport (NR-013).
- Wall phasing (NR-014).
- Relic use inside protected regions (NR-030).

No SQL injection was found: all queries use bound parameters.

**5. What could reduce lag?**
- Remove synchronous JDBC from the main thread (NR-011).
- Asynchronous or loaded-chunk-only random teleport.
- Cache aura config and make the viewer computation O(n).
- Slim the 13.7 MB jar.

These claims are static only. No measurements exist yet; they are planned with spark on real servers.

**6. What modern APIs or practices should be adopted?**
- `Player#breakBlock`.
- `PlayerProfile`/`PlayerTextures`.
- Registry/NamespacedKey lookups.
- `ItemMeta#setEnchantmentGlintOverride` (1.20.5+, via capability check).
- Paper `PlayerArmorChangeEvent`/`PlayerJumpEvent`/`getItemsToKeep` behind an adapter.
- `--release 17`.
- Relocated Adventure.
- Constructor injection.
- ArchUnit platform-isolation rules.
- CI version matrix.

**7. Which features lack meaningful MockBukkit coverage?** All of them; there are no tests. `MOCKBUKKIT_TEST_PLAN.md` defines suites for every subsystem.

**8. Which tests require actual Spigot or Paper servers?**
- Plugin load on each version.
- Commodore/renamed-constant resolution.
- Anvil pickup cost.
- Death inventory handling.
- Skull textures.
- Protection-plugin interaction.
- Real Spigot (no Adventure) behaviour.
- Tick-time profiling.

**9. Which versions have been successfully validated?** **None on a real server.** MockBukkit behaviour tests pass on the 1.21.11 and 26.3 APIs (with documented test doubles); static linking passes only on Paper 1.20–1.20.4.

**10. What should be corrected first?**
1. **Phase 0:** test infrastructure and failing regression tests.
2. **Phase 1:** NR-001 → NR-004 → NR-008 → NR-012 → NR-005 → NR-010 → NR-007.
3. **Phase 2:** NR-002 → NR-003 → NR-009 → NR-016 → NR-015, then the real-server matrix.
4. **Phases 3–4:** reliability and performance.

See `PRIORITIZED_IMPROVEMENT_ROADMAP.md`.

## Decisions needed from the owner
1. Approve Phase 0. It adds test-only dependencies, CI workflows and `release=17`, and changes no runtime behaviour.
2. Confirm Minecraft EULA acceptance for disposable local and CI test servers, so the real-server matrix can run.
3. Confirm the platform direction: one jar with relocated Adventure plus a Paper adapter (recommended), or keep Paper-only and drop the Spigot requirement.

## Report index
`CODEBASE_OVERVIEW` · `ARCHITECTURE_ANALYSIS` · `CODE_QUALITY_FINDINGS` · `API_COMPATIBILITY_AUDIT` · `MINECRAFT_VERSION_MATRIX` · `JAVA_COMPATIBILITY` · `MOCKBUKKIT_TEST_PLAN` · `MOCKBUKKIT_TEST_RESULTS` · `REAL_SERVER_TEST_RESULTS` · `TEST_COVERAGE_REPORT` · `PERFORMANCE_ANALYSIS` · `SECURITY_AUDIT` · `DEPENDENCY_ANALYSIS` · `RESEARCH_AND_SOURCES` · `REGRESSION_TEST_PLAN` · `FEATURE_OPPORTUNITIES` · `PRIORITIZED_IMPROVEMENT_ROADMAP`, plus `findings.json` and `compatibility-matrix.json`.
