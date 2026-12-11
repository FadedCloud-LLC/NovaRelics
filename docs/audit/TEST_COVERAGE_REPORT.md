# Test Coverage Report

Measured 2026-11-12 with JaCoCo 0.8.16 over the production classes. All 191 tests ran, including the failing regression tests. Source data:
- [`test-results/jacoco-mockbukkit-1.21.csv`](test-results/jacoco-mockbukkit-1.21.csv)
- [`test-results/jacoco-mockbukkit-26.3.csv`](test-results/jacoco-mockbukkit-26.3.csv)

| Metric | Measured (1.21 / 26.3) | Target | Status |
|---|---|---|---|
| Line coverage | **59.0 % / 59.0 %** (2 275 / 3 858) | ≥ 90 % | ❌ not met |
| Branch coverage | **38.3 % / 38.2 %** | ≥ 85 % | ❌ not met |
| Method coverage | 71.0 % | — | — |
| Command permission paths | 8 protected + 3 public sub-commands, inherited admin permission, runtime revocation | 100 % | ✅ |
| Confirmed-defect regression tests | 25 findings reproduced by 74 tests (see MOCKBUKKIT_TEST_RESULTS.md) | 100 % of fixed findings | ✅ for every finding testable in MockBukkit |
| Mutation score (PIT) | **81 %** (Phase 5) | ≥ 70 % core | ✅ every package |
| Supported versions verified on real servers | 0 / 45 | 100 % | ❌ BLOCKED (EULA) |

The JaCoCo check is configured at 90 / 85 % but reports a warning rather than failing the build (`jacoco.haltOnFailure=false`). The threshold will be enforced once Phase 1 adds the remaining tests. It is not hidden: CI logs `Rule violated … lines covered ratio is 0.59`.

## Latest (Phase 5, 2026-11-18): targets met
Measured with JaCoCo 0.8.16 over all production classes. The numbers are identical on both generations:

| Metric | MockBukkit 1.21 / JDK 21 | MockBukkit 26.3 / JDK 25 | Target |
|---|---|---|---|
| Tests | 615 run: 609 pass, 0 fail, **6 skipped** | 615 run: 609 pass, 0 fail, **6 skipped** | — |
| Line coverage | **96.44 %** | **96.44 %** | ≥ 90 % ✅ |
| Branch coverage | **85.06 %** | **85.06 %** | ≥ 85 % ✅ |
| Method coverage | 95.69 % | 95.69 % | — |

- **The 6 skipped tests** are `MySqlLiveContractTest`. They need a real MySQL server (`NR_MYSQL_HOST`) and run in CI against a `mysql:8.4` service container. The CI job fails if they are skipped there. Locally the same contract runs against SQLite and, for the MySQL-dialect SQL, against H2 in MySQL mode. That H2 run is not proof of MySQL behaviour. The first CI run against a real MySQL 8.4 proved the point: it found NR-050, a statement H2 had accepted.
- **The JaCoCo check now fails the build** below 90 % lines / 85 % branches (`jacoco.haltOnFailure=true`). The branch margin is small (85.06 %), so a change that adds untested branches will fail CI until it is tested.
- **Item-plugin hooks** (ItemsAdder, Oraxen, Nexo, HeadDatabase) are tested through stand-ins for their API classes, kept in test sources only. This checks NovaRelics' reflection contract, not the real plugins.

### Per package (1.21)
| Package | Lines | Branches |
|---|---|---|
| hook | 85.3 % | 78.7 % |
| rarity | 86.1 % | 75.0 % |
| command.sub | 91.7 % | 81.4 % |
| ability | 93.6 % | 80.0 % |
| texture | 96.3 % | 91.1 % |
| relic | 96.4 % | 82.5 % |
| (root) `NovaRelics` | 96.5 % | 72.2 % |
| storage | 97.3 % | 77.4 % |
| util | 97.3 % | 87.8 % |
| ability.impl | 97.4 % | 83.7 % |
| recipe | 97.5 % | 85.3 % |
| gui | 98.0 % | 91.2 % |
| config | 98.7 % | 79.4 % |
| aura | 98.9 % | 86.7 % |
| trigger.impl | 99.0 % | 86.9 % |
| aura.impl | 99.1 % | 100.0 % |
| trigger | 100.0 % | 91.7 % |
| command | 100.0 % | 100.0 % |
| cooldown | 100.0 % | 90.5 % |

Source data: [`test-results/jacoco-mockbukkit-1.21.csv`](test-results/jacoco-mockbukkit-1.21.csv), [`test-results/jacoco-mockbukkit-26.3.csv`](test-results/jacoco-mockbukkit-26.3.csv), [`test-results/mockbukkit-1.21.json`](test-results/mockbukkit-1.21.json).

### Mutation testing (PIT 1.30.1, MockBukkit 1.21 / JDK 21, 2026-11-28)
**81 % of mutations killed** (1,376 of 1,704; test strength 83 % excluding the 47 uncovered mutations). Target ≥ 70 % for core code ✅, and every package is above it.

Scope: ability (TemporaryEffects, AbilityRegistry), ability.impl, command, command.sub, cooldown, relic, storage, trigger, util. GUI layout, aura renderers and the reflection hooks are out of scope.

| Package | Mutations | Killed | Score | Survived | No coverage |
|---|---|---|---|---|---|
| ability | 124 | 106 | 85 % | 15 | 3 |
| ability.impl | 537 | 414 | 77 % | 98 | 25 |
| command | 35 | 30 | 86 % | 5 | 0 |
| command.sub | 192 | 177 | 92 % | 15 | 0 |
| cooldown | 63 | 49 | 78 % | 13 | 1 |
| relic | 248 | 185 | 75 % | 56 | 7 |
| storage | 167 | 126 | 75 % | 38 | 3 |
| storage.model | 7 | 6 | 86 % | 1 | 0 |
| trigger | 46 | 38 | 83 % | 8 | 0 |
| trigger.impl | 153 | 137 | 90 % | 15 | 1 |
| util | 132 | 108 | 82 % | 17 | 7 |

**What changed for `command.sub` (67 % → 92 %).**
- About half of its survivors were equivalent mutants: `SubCommand.execute` returned a boolean that nothing read. It now returns `void`.
- The rest were real gaps, now covered by `CommandMessageTest`: message text was never asserted, tab completion was untested, and the give-amount boundary was untested.
- Asserting the messages exposed NR-051: `/nr info` printed a literal `<rarity_color>` tag.

**Notes.**
- PIT reports "tests examined" per test class or parameterised container, not per test case.
- Source data: [`test-results/pit/mutations-1.21.csv`](test-results/pit/mutations-1.21.csv). The nightly workflow re-runs PIT and uploads the HTML report.

Writing these tests found 13 more defects (NR-037 … NR-049). Each is fixed and has a regression test; see `findings.json`.

## Latest (Phase 4, 2026-11-18)
| Metric | Value | Target |
|---|---|---|
| Line coverage | **67.7 %** | ≥ 90 % (not met) |
| Branch coverage | **49.1 %** | ≥ 85 % (not met) |
| Tests | 335, all passing on both generations | — |
| Confirmed-defect regression tests | Every fixed finding has a passing test in the gate | 100 % ✅ |

The JaCoCo check still reports rather than fails (`jacoco.haltOnFailure=false`) until the gap plan below is done.

## Coverage by package (1.21)

| Package | Lines | Notes |
|---|---|---|
| (root) `NovaRelics` | 96.1 % | |
| command | 97.8 % | |
| config | 90.8 % | |
| relic | 84.6 % | |
| cooldown | 83.6 % | DATABASE cooldown mode not yet exercised |
| rarity | 82.7 % | |
| ability | 78.9 % | |
| aura | 78.9 % | Manager covered; renderers mostly not |
| trigger | 74.7 % | |
| trigger.impl | 67.5 % | Anvil/grindstone/smithing/fish/projectile listeners not yet driven |
| command.sub | 67.4 % | |
| gui | 59.2 % | Chat-input edit flows not yet driven |
| ability.impl | 57.3 % | 24 of 50 abilities have direct tests |
| storage | 50.9 % | MySQL provider requires Testcontainers (Docker; CI only) |
| util | 45.3 % | ParticleUtil dust/transition paths |
| hook | 30.7 % | Reflection hooks for absent plugins; documented exclusion candidate |
| texture | 18.6 % | Skull textures: real-server item (NR-015) |
| recipe | 17.3 % | Feature is non-functional (NR-021) |
| aura.impl | 8.8 % | 14 particle renderers; decision-level tests planned |

## Gap plan to reach the targets (Phase 1, alongside fixes)
1. Aura renderers: a capturing `ParticleUtil` seam, then one test per renderer (≈ +250 lines).
2. The remaining 26 abilities, especially Teleport random/bed, Lightning, Explosion, Fireball, Firework, Glow, Pull, Shockwave, StealHealth, WebTrap, AutoSmelt, AutoReplant and TreeFeller happy paths (≈ +350 lines).
3. Anvil, grindstone, smithing, fish and projectile trigger listeners (≈ +80 lines).
4. GUI chat-input editing flows (≈ +90 lines).
5. MySQL provider via Testcontainers in CI (≈ +130 lines).

## Documented exclusions (proposed)
- `hook/*Hook` reflection wrappers for ItemsAdder, Oraxen, Nexo, HeadDatabase and MythicMobs. Those plugins cannot be test dependencies; only the "absent → disabled, no exception" path is covered.
- `NovaRelics#isVersionSupported`: to be deleted by the NR-002 fix.
