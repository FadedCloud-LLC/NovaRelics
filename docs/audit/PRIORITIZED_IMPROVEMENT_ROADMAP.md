# Prioritised Improvement Roadmap

Each phase is a focused, reviewable change set. Every phase follows the same sequence:
1. Regression tests are written first and fail.
2. The fix is implemented.
3. All tests pass.
4. A CHANGELOG entry is written.

No production code is changed until this plan is approved.

## Phase 0 — Test infrastructure ✅ DONE (2026-11-12)
Delivered:
- `testing/` (191 tests; 117 behaviour tests green on 1.21 and 26.3; 74 regression tests failing as expected)
- static API link matrix
- `ci.yml` and `nightly.yml`
- `release=17` (bytecode identical)
- `NovaRelics` made non-final (MockBukkit requirement)
- `CHANGELOG.md`

Still open from the original Phase 0 scope:
- PIT mutation testing (moved to Phase 1)
- reaching 90/85 % coverage (59/38 % now; gap plan in `TEST_COVERAGE_REPORT.md`)

Original scope:
- Add the MockBukkit (v26.3 primary, v1.21 secondary), JUnit 6, Mockito, jqwik, JaCoCo and ArchUnit test dependencies, Maven toolchains, and per-generation Surefire profiles.
- Add `maven.compiler.release=17` (compile-time safety only; produces identical bytecode).
- Write the `support/` fixtures, the lifecycle, command, permission and configuration suites, and all failing regression tests from `REGRESSION_TEST_PLAN.md`. Failing tests are recorded, not suppressed.
- Add the GitHub Actions `ci.yml` (PR tier) and `nightly.yml` (matrix) skeletons.
- **Effort:** M. **Risk:** none to runtime.

## Phase 1 — Critical exploits and data loss ✅ DONE (2026-11-12, branch `phase1-critical-fixes`)
All 8 items below are fixed and covered by gate tests on MockBukkit 1.21 and 26.3. NR-007 still needs real-server confirmation.

Results: 218 tests; 170 gate tests green; 48 regression tests left for later phases. Coverage 61.7 % lines / 41.4 % branches.

Next: **Phase 2 (compatibility).** Phase 2 needs the owner's decision on the platform direction (relocated Adventure + Paper adapter, the recommended option, or Paper-only). Its real-server step needs EULA confirmation.


| Order | Finding | Change | Effort |
|---|---|---|---|
| 1 | NR-001 | Exclude self-dropping blocks; track placed blocks; fix `ore_charm.yml` | S |
| 2 | NR-004 | `Player#breakBlock` + re-entrancy guard in Vein Mine/Tree Feller; protection-aware block changes in Web Trap/Auto Replant | M |
| 3 | NR-008 | Non-destructive relic save (edit-in-place YAML); export to `exports/` | M |
| 4 | NR-012 | Id validation + canonical-path guard | S |
| 5 | NR-005 | Pay-first, cancel-on-failure in Full Repair | S |
| 6 | NR-010 | Keep cooldowns across quit; prune task | S |
| 7 | NR-007 | KeepItem via respawn restore (Spigot) / `getItemsToKeep` (Paper adapter) | S |
| 8 | NR-036 | Message lookup honours jar defaults and English fallback | XS |

## Phase 2 — Compatibility ✅ DONE in code (2026-11-12, branch `phase2-compatibility`)
NR-002, NR-003, NR-009, NR-015, NR-016 are fixed.
- The shipped jar links on all 44 Spigot and Paper APIs from 1.20 to 26.3.
- The core compiles against spigot-api 1.20.1, with `api-version: 1.20`.
- Gate: 300 tests pass on MockBukkit 1.21 and 26.3.
- **Remaining:** the real-server matrix, blocked pending EULA confirmation.

**Next: Phase 3 (correctness and reliability):** NR-006, NR-011, NR-013, NR-014, NR-017, NR-018, NR-019, NR-020, NR-022, NR-024, NR-030, NR-031.

### Part 1 notes (2026-11-12, branch `phase2-compatibility`)
Done: NR-002, NR-016, NR-015, NR-009. All 21 Paper APIs now link with 0 problems.

Still open:
- **NR-003 Spigot support.** Needs the owner's decision: one jar with relocated Adventure plus a Paper adapter (recommended), or Paper-only.
- Compile the core against `spigot-api 1.20.1`, then raise `api-version`.
- The real-server harness. Needs EULA confirmation.

| Order | Finding | Change | Effort |
|---|---|---|---|
| 1 | NR-002 | Remove the version allowlist | XS |
| 2 | NR-003 | Shade/relocate Adventure; `Platform` interface with Spigot default + Paper adapter; replace Paper-only calls | M |
| 3 | NR-009 | Hex-capable legacy serializer; correct `&` handling | S |
| 4 | NR-016 | Registry/key-based lookups with alias tables for particles, effects, enchants, attributes, sounds, entity types | M |
| 5 | NR-015 | `PlayerProfile` skull textures with deterministic UUID | S |
| 6 | — | Compile core against `spigot-api 1.20.1`; then raise `api-version` to `1.20` | S |
| 7 | — | Real-server harness (after EULA approval); run the full matrix; update `MINECRAFT_VERSION_MATRIX.md` with real PASS/FAIL: **done 2026-11-28 (25/25)** | L |

## Phase 3 — Correctness and reliability ✅ DONE (2026-11-17)
All 12 listed findings are fixed, plus NR-033. Gate: 320/320 on MockBukkit 1.21 and 26.3. Coverage 64.9 % lines / 46.4 % branches.

**Next: Phase 4:** NR-021, NR-023, NR-025, NR-026, NR-027, NR-028, NR-029, NR-032, NR-034, NR-035.

### Original Phase 3 scope
NR-006, NR-011 (async storage + cache), NR-013, NR-014, NR-017, NR-018, NR-019, NR-020, NR-022, NR-024, NR-030, NR-031.

## Phase 4 — Performance and maintainability ✅ DONE (2026-11-18)
- **Fixed:** NR-023 (jar 14.5 → 1.2 MB), NR-025, NR-026, NR-027, NR-028, NR-029, NR-032.
- **Partially fixed:** NR-021 (recipes and allowed-items done; unused hooks and config keys removed; charges and rarity effects moved to Phase 5).
- **Resolved without code:** NR-034 (won't fix), NR-035 (no defect).
- **Tests:** 335/335 on both MockBukkit generations.

**Remaining before release (as of Phase 4):**
1. ~~The real-server matrix.~~ **Done 2026-11-28:** 25 of 25 real servers pass. It confirmed NR-006, NR-007, NR-015 and NR-023, and found and fixed NR-052 and NR-053.
2. ~~Coverage from 67.7 % to 90 %.~~ Done in Phase 5.
3. ~~PIT mutation testing.~~ Done in Phase 5.

**Remaining now:**
- Real-server runs for the other 20 Spigot versions: extend the nightly job's version list.
- Death and anvil scenarios on 26.2 and 26.3, once mineflayer supports those protocols.
- Integration runs with WorldGuard, a Vault economy and PlaceholderAPI on real servers.
- Optional: spark profiling for the open performance items (P5–P8).

### Original Phase 4 scope
NR-023 (jar slimming), NR-025, NR-026, NR-027, NR-028, NR-029, NR-032, NR-033.

Also:
- Extract `AbstractJdbcProvider`.
- Constructor-inject collaborators incrementally.
- Remove or implement the unused hooks and config keys (NR-021).

## Phase 5 — Coverage and mutation testing ✅ DONE (2026-11-18)
- **Coverage:** 96.44 % lines / 85.06 % branches on both MockBukkit generations (targets 90 / 85 % met). The JaCoCo check now fails the build.
- **Tests:** 615 tests; 609 pass and 6 are skipped locally (live MySQL, CI only).
- **Defects found and fixed:** NR-037 … NR-049.
- **Mutation testing:** PIT added (`-Ppit`, nightly job); see TEST_COVERAGE_REPORT.md for the score.

## Phase 6 — Optional features
See `FEATURE_OPPORTUNITIES.md` (charges, rarity effects).

## Release gate (definition of "release ready")
- Every declared version row in the matrix is PASS on its real server, with zero NOT TESTED rows.
- All regression tests pass.
- Coverage is ≥ 90 % lines and ≥ 85 % branches, or a documented exclusion applies. ✅ (Phase 5)
- There are no unexplained skipped tests.
- The OWASP scan reports no high CVEs.
