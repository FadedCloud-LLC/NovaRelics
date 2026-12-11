# Real-server harness

Runs NovaRelics on real, throwaway Paper and Spigot servers. MockBukkit can't cover this: Commodore rewriting, vanilla anvil rules, the real death and respawn sequence, server-provided libraries, and real logging.

**Never point this at a real server.** Each server is created in `work/<platform>-<version>/` and deleted after its run. `eula.txt` is written only there. The project owner accepted the Minecraft EULA for these disposable test servers on 2026-11-28.

## Pieces

| Path | What it is |
|---|---|
| `run_matrix.py` | The runner. For Paper it downloads the latest build of each version from `fill.papermc.io` and checks its published SHA-256. For Spigot it builds the version with BuildTools. It then writes `eula.txt` and a flat-world `server.properties`, copies both plugins in and starts the server on the right JDK. When the client supports the version, it starts the bot once the server prints `Done (`. Finally it scans the log and writes the results. |
| `plugin/` | `NovaRelicsTestHarness`, a test-only plugin, built for Java 17 against spigot-api 1.20.1. It talks to NovaRelics through console commands and reflection, writes `results.json`, and shuts the server down. |
| `bot/` | A headless offline-mode client using mineflayer 4.39.0, pinned in `package-lock.json`. It only carries out what the harness plugin tells it over chat, which is the anvil steps. It covers every version that minecraft-data has protocol data for: currently 1.20 through 26.1.2, not 26.2 or 26.3. |

## Scenarios

| Scenario | Checks |
|---|---|
| enable | NovaRelics is enabled on the server. |
| command-registered | `/novarelics` exists and `/nr list` runs from the console. |
| bundled-relics | All 15 bundled relics load. Any renamed constant that Commodore failed to patch would break this (NR-016). |
| reload-with-new-relics | `/nr reload` picks up two relic files added at runtime. |
| NR-015 skull texture | A `skull-texture` relic is built as a `PLAYER_HEAD` whose profile carries the exact skin URL, and two builds stack. |
| NR-023 server-provided SQLite | Storage connects and `data.db` exists, using the server's `org.sqlite.JDBC` rather than a bundled copy. |
| NR-007 keep-item on death *(bot)* | A `KEEP_ITEM` relic is not among the death drops, is back in the inventory after respawn, and is not on the ground. `keepInventory` stays false. |
| NR-006 anvil full repair *(bot)* | A survival player puts a damaged diamond sword and Mending Wool in a real anvil and takes the result. The sword is fully repaired, the wool is used up, and at least one level is spent. |
| log check | The log has no `NoSuchFieldError` / `NoSuchMethodError` / `ClassNotFoundException` or other linkage errors. It also has no `[NovaRelics]` warning or error, and no stack frame from the plugin. |
| clean shutdown | The server exits with code 0 within the timeout, and NovaRelics logs that it is disabling. |

When the bot can't connect to a version, the bot scenarios are recorded as **SKIPPED**. They are never recorded as passing.

## Running locally

```powershell
mvn -B package -DskipTests
```

```powershell
mvn -B -f testing/server-harness/plugin/pom.xml package
```

```powershell
npm ci --prefix testing/server-harness/bot
```

```powershell
$env:NR_JAVA17="C:\Program Files\Eclipse Adoptium\jdk-17.0.16.8-hotspot"; $env:NR_JAVA21="C:\Program Files\Eclipse Adoptium\jdk-21.0.12.8-hotspot"; $env:NR_JAVA25="C:\Program Files\Java\jdk-25.0.3"; python testing/server-harness/run_matrix.py --platform paper --versions all
```

`--versions` takes a comma-separated list. Spigot needs explicit versions, for example `--platform spigot --versions 1.21.11`, and each new version takes several minutes to build with BuildTools. Server jars are cached in `.cache/`.

Results go to `docs/audit/test-results/real-server/<platform>-<version>/`, which holds `summary.json`, `latest.log`, `console.log` and `bot.log`. Absolute paths of the checkout are replaced with `<repo>`. Only `summary.json` and the index are committed; the logs are ignored by git and uploaded as CI artifacts. Each platform also gets an index, `docs/audit/test-results/real-server/matrix-<platform>.json`.
