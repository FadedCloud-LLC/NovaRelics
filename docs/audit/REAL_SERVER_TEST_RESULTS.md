# Real Server Test Results

## Status: 27 of 27 real servers pass (2026-12-11)

The harness in `testing/server-harness/` ran NovaRelics 1.0.1 on throwaway servers:
- **Paper:** every published release from 1.20 through 26.4 (22 versions), each on the latest Paper build. Paper 26.4
  has only alpha builds so far; build 61 (alpha) was tested.
- **Spigot:** 1.20.1, 1.20.6, 1.21.11, 26.3 and 26.4, built with BuildTools.

Paper 26.4 and Spigot 26.4 were added on 2026-12-11, with the 1.1.0 jar; the other rows date from 2026-11-28.
Paper 26.4.1 came out later and is not in the table. The nightly run covers it: on 2026-12-23 all 28 servers passed,
including Paper 26.4.1 build 85 (alpha).

The project owner accepted the Minecraft EULA for these disposable servers on 2026-11-28. `eula.txt` was written only inside each server's throwaway directory, and each directory was deleted after its run.

Per-server evidence is in `docs/audit/test-results/real-server/<platform>-<version>/summary.json`: every scenario with its details, the exact server build, the Java version and the startup time. The full logs (`latest.log`, `console.log`, `bot.log`) are written next to it by each run. They are not committed (the repository ignores `*.log`), but the nightly CI job uploads them as artifacts. The design, the scenarios and the commands to reproduce the run are in [`testing/server-harness/README.md`](../../testing/server-harness/README.md).

| Server | Build | Java | Result | Enable | Relics | Reload | NR-015 | NR-023 | NR-007 | NR-006 | Log | Stop |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| paper 1.20 | paper-1.20-17 | 17 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.20.1 | paper-1.20.1-196 | 17 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.20.2 | paper-1.20.2-318 | 17 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.20.4 | paper-1.20.4-499 | 17 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.20.5 | paper-1.20.5-22 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.20.6 | paper-1.20.6-151 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21 | paper-1.21-130 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.1 | paper-1.21.1-133 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.3 | paper-1.21.3-83 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.4 | paper-1.21.4-232 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.5 | paper-1.21.5-114 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.6 | paper-1.21.6-48 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.7 | paper-1.21.7-32 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.8 | paper-1.21.8-60 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.9 | paper-1.21.9-59 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.10 | paper-1.21.10-130 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 1.21.11 | paper-1.21.11-132 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 26.1.1 | paper-26.1.1-29 | 25 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 26.1.2 | paper-26.1.2-74 | 25 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| paper 26.2 | paper-26.2-135 | 25 | **PASS** | pass | pass | pass | pass | pass | skipped | skipped | pass | pass |
| paper 26.3 | paper-26.3-264 | 25 | **PASS** | pass | pass | pass | pass | pass | skipped | skipped | pass | pass |
| paper 26.4 | paper-26.4-61 (alpha) | 25 | **PASS** | pass | pass | pass | pass | pass | skipped | skipped | pass | pass |
| spigot 1.20.1 | spigot-1.20.1 | 17 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| spigot 1.20.6 | spigot-1.20.6 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| spigot 1.21.11 | spigot-1.21.11 | 21 | **PASS** | pass | pass | pass | pass | pass | pass | pass | pass | pass |
| spigot 26.3 | spigot-26.3 | 25 | **PASS** | pass | pass | pass | pass | pass | skipped | skipped | pass | pass |
| spigot 26.4 | spigot-26.4 | 25 | **PASS** | pass | pass | pass | pass | pass | skipped | skipped | pass | pass |

27 of 27 servers passed.

**skipped** means the headless client has no protocol support for that version. As of mineflayer 4.39.0 / minecraft-data 3.119.0 that is 26.2, 26.3 and 26.4. The server-side scenarios still ran there. The death and anvil behaviour on 26.2 – 26.4 is covered only by MockBukkit 26.3 and the same code passing on 26.1.2.

## What this confirms

| Finding | Before | Now |
|---|---|---|
| NR-006 anvil pickup cost | fixed, waiting on a real server | **Confirmed** on Paper 1.20 – 26.1.2 and Spigot 1.20.1 / 1.20.6 / 1.21.11 (after the NR-053 fix). A survival player takes the repaired item, pays 1 level and uses up the wool. |
| NR-007 KEEP_ITEM on death | fixed, waiting on a real server | **Confirmed** on the same servers. With `keepInventory` off, the relic is not dropped, is back after respawn and is not on the ground. |
| NR-015 skull textures | fixed, waiting on a real server | **Confirmed** on all 25. The built head carries the exact skin URL through `PlayerProfile`, and identical relics stack. |
| NR-023 server-provided SQLite | fixed, waiting on a real server | **Confirmed** on all 25. Storage connects using the server's own `org.sqlite.JDBC` (Paper `libraries/`, Spigot `bundler/libraries/`). |
| NR-016 renamed constants / Commodore | MockBukkit used a test double | **Confirmed.** All 15 bundled relics load, and no linkage error appears in any log, on every server from 1.20 to 26.3. |
| NR-003 Spigot without Adventure | static link check only | **Confirmed** on four Spigot versions across all three Java levels. |

## Defects found by the harness

- **NR-052 (Medium), Paper 1.21.11.** The Mending Wool's success message passed the relic's §-coloured name to MiniMessage, which throws. The repair still happened, but the player got no message and every use logged a warning. MockBukkit ran both anvil phases in one context, so it could not see this. Fixed, with a regression test that follows the real two-phase flow.
- **NR-053 (High), Spigot 1.20.1.** CraftBukkit overwrites the anvil's cost with -1 after `PrepareAnvilEvent` for item pairs vanilla can't combine, so survival players could never take the repaired item on Spigot. Confirmed in the `ContainerAnvil` bytecode. Paper sets the cost before the event, so NR-006 had only been fixed on Paper. Fixed by re-applying the cost one tick later, with a regression test that reproduces the overwrite.

Every row in the table above was produced by the final plugin jar (both fixes) and the final harness.

## Harness problems found and fixed along the way (not plugin defects)

- The SQLite check matched "NovaRelics" in the repository path and reported a false failure.
- The log scan only looked for ERROR, SEVERE and Exception, so it missed NovaRelics' own warning lines. It now flags any `[NovaRelics]` warning, which is how NR-052 was found.
- On Windows, Paper 1.20 hung on shutdown inside JLine's native `isatty` when stdin was a pipe. The servers now run with `-Dterminal.jline=false`.
- mineflayer cannot connect to versions it has no entry for (1.21.7 fell back to "1.21" and was kicked). The bot now uses the tested release with the same protocol number.
- mineflayer's 1.20.5 / 1.20.6 item decoder sometimes drops a packet (`PartialReadError`), and a teleport right after respawn desynced the client. Each lost the anvil window once. The bot now retries opening the anvil, and the anvil is placed beside the player instead of teleporting the player.
- BuildTools on Windows needs a short, space-free work directory with `core.longpaths` on and `core.autocrlf` off. Partially deleted git checkouts must be removed despite their read-only files.

## Not covered

- **The other 20 Spigot versions.** 1.20, 1.20.2 – 1.20.5, 1.21 – 1.21.10, 26.1, 26.1.1, 26.1.2 and 26.2 have not been run on a real server. The nightly CI job builds the same five versions and can be extended. They link cleanly against their APIs.
- **Death and anvil scenarios on 26.2 – 26.4.** There is no client protocol support yet, as described above.
- **Behaviour that needs other plugins** (WorldGuard and other protection plugins, Vault economies, PlaceholderAPI on a real server) and **real players' clients.** The bot is a protocol client, not the vanilla game client.
- **Performance.** Startup times appear in `summary.json`. They come from one run on a desktop machine, are not benchmarks, and no performance claim is made.
