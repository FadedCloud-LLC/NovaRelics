<p align="center">
  <img src="docs/assets/icon.png" width="160" alt="NovaRelics icon">
</p>

# NovaRelics

[![Version](https://img.shields.io/badge/version-1.1.1-green.svg)](CHANGELOG.md)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.20%20%E2%80%93%2026.4-orange.svg)](docs/audit/REAL_SERVER_TEST_RESULTS.md)
[![Java](https://img.shields.io/badge/Java-17%2B-blue.svg)](#which-jar-do-i-need)
[![CI](https://github.com/FadedCloud-LLC/NovaRelics/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/FadedCloud-LLC/NovaRelics/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Sponsor](https://img.shields.io/badge/Sponsor-GitHub-ea4aaa.svg?logo=githubsponsors)](https://github.com/sponsors/APonder-Dev)

A relic and custom item plugin for Spigot and Paper servers, Minecraft 1.20 to 26.4. Relics are items with
triggers (right-click, kill a mob, break a block, die, use an anvil…) that run abilities (heal, teleport, vein mine,
prevent death, lightning…), with particle auras, cooldowns, rarities and crafting recipes. Everything is set up in
YAML files or the in-game editor; no Java needed.

It ships with 50 abilities, 28 triggers, 14 aura styles, 7 rarities and 15 ready-made relics. Full documentation:
[the wiki](https://github.com/FadedCloud-LLC/NovaRelics/wiki).

---

## Which jar do I need?

There is one jar for every supported version: `NovaRelics-1.1.1.jar` from the
[latest release](https://github.com/FadedCloud-LLC/NovaRelics/releases/latest). It runs on Spigot and Paper from
Minecraft 1.20 to 26.4, on the Java your server already uses: 17 for 1.20–1.20.4, 21 for 1.20.5–1.21.11, 25 for
26.x.

### Tested status

| Version | Status |
|---|---|
| Paper 1.20 – 26.1.2 (19 versions) | Real server: starts, loads all 15 bundled relics, reloads, builds skull textures, connects storage, and stops cleanly. A bot player repairs a sword with Mending Wool in a real anvil and keeps a `KEEP_ITEM` relic through death |
| Paper 26.2, 26.3, 26.4 | Same server checks; the bot can't connect to these versions yet, so the anvil and death tests are skipped. Paper 26.4 was tested on build 61, from Paper's alpha channel (no stable build yet). Paper 26.4.1 passes the same checks in the nightly run |
| Spigot 1.20.1, 1.20.6, 1.21.11 | Same as Paper 1.20 – 26.1.2 |
| Spigot 26.3, 26.4 | Same as Paper 26.3 |
| Other Spigot versions from 1.20 to 26.2 | Not yet run on a real server; the jar is checked in CI against every Spigot and Paper API in the range |
| Older than 1.20 | Not supported; the server refuses to load the plugin (`api-version: 1.20`) |

All 27 real-server runs pass. Details and known gaps:
[REAL_SERVER_TEST_RESULTS.md](docs/audit/REAL_SERVER_TEST_RESULTS.md).

---

## What changed in 1.1.1

- **Minecraft 26.4 is in the tested range**, on Paper and Spigot.
- **Bundled Adventure (MiniMessage) and HikariCP updated.** Nothing to change when upgrading from 1.1.0.

## What changed in 1.1.0

Highlights. The full list is in [CHANGELOG.md](CHANGELOG.md).

- **Spigot support, Minecraft 1.20 to 26.3.** The version allowlist is gone, and renamed sounds, potion effects,
  particles and attributes are resolved on every version.
- **Exploits closed.** Ore Charm can no longer duplicate items (NR-001). Vein Mine, Tree Feller and Web Trap respect
  protection plugins (NR-004). Full Repair can't be used for free (NR-005). Relic ids can't escape the relics
  folder (NR-012).
- **No lost data.** Saving a relic in the editor keeps every field and your comments (NR-008). `KEEP_ITEM` returns
  the relic after respawn instead of destroying it (NR-007). Reconnecting no longer resets cooldowns (NR-010).
- **No database work on the main thread** (NR-011), and **MySQL storage works** (it never created its tables, NR-050).
- **Mending Wool works in survival** on both Paper and Spigot (NR-006, NR-053).
- **Smaller fixes.** Armour `EQUIP`/`UNEQUIP`, the `COMMAND` trigger, `COOLDOWN_REDUCTION`, random teleport (no
  Nether roof, no lava), skull textures on 1.20.5+, `&` colour codes, and relic recipes now work as documented.
- **A 1.2 MB jar** instead of 14.5 MB: the server's own SQLite driver is used.

> **Upgrading from 1.0.x:** your relic files and `config.yml` keep working. Config keys that did nothing were
> removed and are ignored if left in. `/nr export` now writes to `plugins/NovaRelics/exports/` instead of
> overwriting the live relic file.

---

## Configuration and commands

Relics live in `plugins/NovaRelics/relics/`, one YAML file each. Settings are in `config.yml`, rarities in
`rarities.yml`, and messages in `language/` (English, Spanish, Russian). Full documentation:
[the wiki](https://github.com/FadedCloud-LLC/NovaRelics/wiki).

A small relic:

```yaml
id: teleport_crystal
display-name: "<gradient:#AA55FF:#55FFFF>Teleport Crystal</gradient>"
material: AMETHYST_SHARD
rarity: rare

triggers:
  RIGHT_CLICK:
    - type: TELEPORT
      mode: RANDOM
      radius: 50
    - type: SOUND
      sound: ENTITY_ENDERMAN_TELEPORT

cooldown:
  type: PER_PLAYER
  duration: 30
```

Commands (`/nr`, also `/novarelics` and `/relics`):

```
/nr list | info <id> | help
/nr give <player> <id> [amount] | take <player> <id>
/nr editor [id] | create <id> | delete <id> | import <file> | export <id> | reload
```

Every admin command has its own permission, all granted by `novarelics.admin` (ops by default). See
[Commands and Permissions](https://github.com/FadedCloud-LLC/NovaRelics/wiki/Commands-and-Permissions).

Optional integrations: Vault, PlaceholderAPI, ItemsAdder, Oraxen, Nexo and HeadDatabase. See
[Integrations](https://github.com/FadedCloud-LLC/NovaRelics/wiki/Integrations) and
[Placeholders](https://github.com/FadedCloud-LLC/NovaRelics/wiki/Placeholders).

---

## Getting help

- **Questions:** [Discussions Q&A](https://github.com/FadedCloud-LLC/NovaRelics/discussions/categories/q-a)
- **Bugs:** [bug report form](https://github.com/FadedCloud-LLC/NovaRelics/issues/new?template=bug_report.yml)
- **Version or plugin conflicts:** [compatibility form](https://github.com/FadedCloud-LLC/NovaRelics/issues/new?template=compatibility.yml)
- **Ideas:** [Discussions Ideas](https://github.com/FadedCloud-LLC/NovaRelics/discussions/categories/ideas), or a [feature request](https://github.com/FadedCloud-LLC/NovaRelics/issues/new?template=feature_request.yml) when it's ready to build
- **Show your relics:** [Discussions Show and tell](https://github.com/FadedCloud-LLC/NovaRelics/discussions/categories/show-and-tell)
- **Exploits:** [report privately](https://github.com/FadedCloud-LLC/NovaRelics/security/advisories/new); see the [security policy](SECURITY.md)
- **Docs:** [the wiki](https://github.com/FadedCloud-LLC/NovaRelics/wiki)

Everyone is welcome to help: answering questions, reporting bugs, improving the wiki, translating messages or sending pull requests. See
[CONTRIBUTING.md](CONTRIBUTING.md) and the [code of conduct](CODE_OF_CONDUCT.md).

## Supporting the project

NovaRelics is free and open source. If it helps your server, you can support its development through
[GitHub Sponsors](https://github.com/sponsors/APonder-Dev). Every contribution helps keep it updated for new
Minecraft versions.

## Usage statistics

NovaRelics reports anonymous usage statistics to [bStats](https://bstats.org/plugin/bukkit/NovaRelics/32075):
server and player counts, server software and version, and which storage type (SQLite or MySQL) is used. Server
owners can turn this off for every plugin by setting `enabled: false` in `plugins/bStats/config.yml`.

[![bStats](https://bstats.org/signatures/bukkit/NovaRelics.svg)](https://bstats.org/plugin/bukkit/NovaRelics/32075)

## Building from source

### Requirements

- Maven 3.9+
- JDK 17 or newer to build the plugin (the jar is Java 17 bytecode)
- JDK 21 and JDK 25 to run the tests on both MockBukkit generations

### Build the jar

```bash
mvn -B package
```

The jar is written to `target/NovaRelics-<version>.jar`.

### Tests

The tests are a separate Maven project in `testing/`, run against the unchanged plugin classes. See
[testing/README.md](testing/README.md).

```bash
mvn -B package -DskipTests
mvn -B -f testing/pom.xml verify                     # MockBukkit 1.21, JDK 21
mvn -B -f testing/pom.xml clean verify -Pmb-26.3     # MockBukkit 26.3, JDK 25
```

The build fails below 90 % line and 85 % branch coverage. Real-server tests live in
[testing/server-harness/](testing/server-harness/README.md). CI runs the build, both test suites and a live MySQL
test on every push and pull request, and the real-server matrix nightly.

---

## Project layout

| Path | Contents |
|---|---|
| `src/main/java/dev/aponder/novarelics` | The plugin: `ability`, `trigger`, `aura`, `relic`, `cooldown`, `storage`, `gui`, `hook`, `command` |
| `src/main/resources` | `config.yml`, `rarities.yml`, the 15 bundled relics and the language files |
| `testing/` | MockBukkit test suite, API compatibility check and mutation testing |
| `testing/server-harness/` | Real-server test runner, test-only plugin and headless bot |
| `docs/audit/` | Audit reports, findings (`NR-xxx`) and test results |

Documentation: [the wiki](https://github.com/FadedCloud-LLC/NovaRelics/wiki).

---

## Licence

NovaRelics is licensed under the **MIT License**; see [`LICENSE`](LICENSE). The bundled and relocated libraries keep
their own licences: Adventure and bStats (MIT), HikariCP (Apache 2.0).

## Credits

Made by [Anthony Ponder](https://github.com/APonder-Dev) for [FadedCloud](https://github.com/FadedCloud-LLC).
