# NovaRelics tests

The automated test suite for NovaRelics. It uses MockBukkit, JUnit 6, Mockito and ArchUnit, plus a static bytecode-vs-API compatibility checker.

## Why a separate Maven project?

The plugin is compiled against `paper-api 1.18.2`, but MockBukkit needs a modern `paper-api` on the classpath. Maven cannot hold two versions of one artifact in a single module.

This project therefore runs against the **unchanged production classes** in `../target/classes` (configured as its output directory). The bytecode under test is byte-for-byte what ships, and JaCoCo reports coverage of the real classes.

## Running

```bash
# from the repository root
mvn -B package -DskipTests                                  # build the plugin first

mvn -B -f testing/pom.xml verify                             # MockBukkit 1.21 (JDK 21) – default
mvn -B -f testing/pom.xml clean verify -Pmb-26.3             # MockBukkit 26.3 (needs JDK 25)

mvn -B -f testing/pom.xml clean test -Papi-matrix -Dtest=ApiCompatibilityTest   # all 44 Spigot/Paper APIs
mvn -B -f testing/pom.xml -Ppit test-compile org.pitest:pitest-maven:mutationCoverage   # PIT, report in target/pit-reports
```

Each profile compiles tests into its own `target/test-classes-<generation>`, so switching profiles needs no `clean`.

- **Coverage gate:** `verify` fails below 90 % lines / 85 % branches. Add `-Djacoco.haltOnFailure=false` to only warn.
- **Live MySQL:** `MySqlLiveContractTest` runs only when `NR_MYSQL_HOST` is set (also `NR_MYSQL_PORT`, `NR_MYSQL_DATABASE`, `NR_MYSQL_USER`, `NR_MYSQL_PASSWORD`). Point it at a throwaway database: it deletes all rows in the `nr_*` tables. Without it the 6 tests are reported as skipped. CI runs them against a `mysql:8.4` service container.
- **Item-plugin stand-ins:** `testing/src/test/java/{dev/lone,io/th0rgal,com/nexomc,me/arcaniax}` are minimal copies of the API classes NovaRelics' hooks look up by reflection. They exist only in test sources.

## Results

| Output | Location |
|---|---|
| JUnit XML | `target/surefire-reports/` |
| Coverage (HTML / CSV) | `target/site/jacoco/` |
| API link reports | `target/api-compat/<api>.txt` |

## Test categories

| Tag | Meaning |
|---|---|
| *(none)* | Behaviour tests. They must pass, and form the CI gate. |
| `regression` | Each one reproduces a confirmed audit finding (`NR-xxx` in the display name) and **fails until that finding is fixed**. When fixed, remove the tag so the test joins the gate. Never delete or weaken one to get a green build. |
| `control` | Positive control next to a regression test, proving the test harness can observe the behaviour. |

## Test doubles you should know about

| Double | Why it exists |
|---|---|
| `support/LegacyRenameAgent` | **Off by default since Phase 2** (NR-016 is fixed, and the plugin links without it). It reproduces CraftBukkit's *Commodore* renames for testing older builds; enable it with `-Dnovarelics.legacyRename=true`. |
| `support/CompatServerMock` | Reports Bukkit version `1.21.11`, which passes the plugin's version allowlist. This lets behaviour be tested on the 26.3 API too. The allowlist itself is tested in `compat/VersionGateTest` (NR-002). |
| Mockito `Block` in `ExploitRegressionTest` | MockBukkit's `Block#getDrops` always returns an empty list. |
| Skull skins | MockBukkit's `SkullMeta#setOwnerProfile` drops textures, so tests check input parsing and the profile id. The skin itself needs a real server. |
| Mockito `InventoryClickEvent` in `TriggerTest` | MockBukkit's own player inventory view has no top inventory; a real server has a `CRAFTING` one. |
