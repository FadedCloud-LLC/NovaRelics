# NovaRelics

[![CI](https://github.com/FadedCloud-LLC/NovaRelics/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/FadedCloud-LLC/NovaRelics/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/FadedCloud-LLC/NovaRelics)](https://github.com/FadedCloud-LLC/NovaRelics/releases/latest)
[![Spigot/Paper 1.20 – 26.3](https://img.shields.io/badge/Spigot%2FPaper-1.20%20%E2%80%93%2026.3-blue)](docs/audit/REAL_SERVER_TEST_RESULTS.md)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Sponsor](https://img.shields.io/badge/Sponsor-%E2%9D%A4-db61a2?logo=githubsponsors&logoColor=white)](https://github.com/sponsors/APonder-Dev)

**A custom relic and survival item framework for Spigot and Paper Minecraft servers.**

NovaRelics allows server owners to create fully custom relics, charms, artifacts, consumables, keys, and magical equipment — entirely through YAML configuration files. No Java required.

**📖 Full documentation: [the NovaRelics wiki](https://github.com/FadedCloud-LLC/NovaRelics/wiki)**

---

## Sponsor

NovaRelics is built and maintained by [APonder.dev](https://github.com/APonder-Dev). If it helps your
server, you can support its development on **GitHub Sponsors**:

<p align="center">
  <a href="https://github.com/sponsors/APonder-Dev">
    <img src="https://img.shields.io/badge/Sponsor%20APonder--Dev-%E2%9D%A4-db61a2?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="Sponsor APonder-Dev on GitHub Sponsors">
  </a>
</p>

---

## Features

- **50 built-in abilities** — from healing to vein mining to teleportation
- **28 trigger types** — right-click, anvil, mob kill, block break, movement, and more
- **14 aura styles** — spiral, double spiral, circle, ground ring, pulse, magic, fire, ice, nature, shadow, lightning, celestial, void, and totem
- **7 configurable rarities** — Common through Divine, each with unique colors, sounds, and particles
- **Full skull texture support** — Base64, URL, HeadDatabase, ItemsAdder, Oraxen, Nexo
- **SQLite & MySQL storage** — with HikariCP connection pooling
- **6 optional plugin integrations** — Vault, PlaceholderAPI, ItemsAdder, Oraxen, Nexo, HeadDatabase
- **Custom crafting recipes** — shaped, shapeless and furnace recipes declared in the relic file
- **3 languages** — English, Spanish and Russian message files
- **In-game GUI editor** — create and edit relics without touching files
- **PlaceholderAPI expansion** — 5+ placeholders out of the box
- **Performance-first aura system** — distance checks, chunk awareness, configurable intervals
- **bStats metrics** — anonymous usage statistics via [bStats](https://bstats.org/plugin/bukkit/NovaRelics/32075)

---

## Installation

1. Download `NovaRelics-1.0.1.jar` from the [latest release](https://github.com/FadedCloud-LLC/NovaRelics/releases/latest)
2. Drop it into your `plugins/` folder
3. Restart the server
4. Edit relics in `plugins/NovaRelics/relics/`

**Requirements:** Spigot or Paper, Minecraft 1.20 – 26.3, with the Java version your server needs (17 for 1.20–1.20.4, 21 for 1.20.5–1.21.11, 25 for 26.x).

> Compatibility status: tested on real servers for every Paper release from 1.20 to 26.3 and for Spigot 1.20.1, 1.20.6, 1.21.11 and 26.3 (25 of 25 pass). The plugin also links against every Spigot and Paper API in that range. See `docs/audit/REAL_SERVER_TEST_RESULTS.md`.

---

## Commands

| Command | Description | Permission |
|---------|-------------|------------|
| `/nr help` | Show help | — |
| `/nr list` | List all relics | — |
| `/nr info <id>` | Show relic info | — |
| `/nr give <player> <id> [amount]` | Give relic | `novarelics.give` |
| `/nr take <player> <id>` | Remove relic | `novarelics.take` |
| `/nr editor [id]` | Open GUI editor | `novarelics.editor` |
| `/nr create <id>` | Create blank relic | `novarelics.create` |
| `/nr delete <id>` | Delete relic | `novarelics.delete` |
| `/nr import <file>` | Import relic YAML | `novarelics.import` |
| `/nr export <id>` | Export relic YAML | `novarelics.export` |
| `/nr reload` | Reload configs | `novarelics.reload` |

Aliases: `/relics`, `/nr`

---

## Creating a Relic

Create a file in `plugins/NovaRelics/relics/my_relic.yml`:

```yaml
id: my_relic
display-name: "<gradient:#AA55FF:#55FFFF>My Relic</gradient>"
material: AMETHYST_SHARD
rarity: rare
glow: true

lore:
  - ""
  - "<gray>Right-click to teleport."
  - ""

aura:
  enabled: true
  type: SPIRAL_EFFECT
  particle: ENCHANT
  radius: 1.2
  update-ticks: 5
  only-when-held: true

triggers:
  RIGHT_CLICK:
    - type: TELEPORT
      mode: RANDOM
      radius: 50
    - type: SOUND
      sound: ENTITY_ENDERMAN_TELEPORT
      volume: 1.0

cooldown:
  type: PER_PLAYER
  duration: 30
```

Reload with `/nr reload` and give with `/nr give <player> my_relic`.

---

## Bundled Relics (15)

| Relic | Rarity | Trigger | Effect |
|-------|--------|---------|--------|
| Mending Wool | Uncommon | Anvil | Fully repairs any item |
| Teleport Crystal | Rare | Right-click | Random teleport |
| Vampire Fang | Rare | Kill mob | Heal on kill |
| Ore Charm | Uncommon | Break block | Double ore drops |
| Harvest Charm | Common | Break block | Auto-replant crops |
| Storm Caller | Legendary | Right-click | AoE lightning + shockwave |
| Phoenix Feather | Epic | Player death | Prevent death + heal + launch |
| Berserker Blood | Rare | Kill mob | Strength + lifesteal |
| Shadow Shroud | Rare | Shift+right-click | Invisibility + speed + charge |
| Gravity Gem | Epic | Right-click | Pull nearby enemies + shockwave |
| Vitality Locket | Uncommon | Equip | Passive Regeneration I |
| Void Dagger | Mythic | Shift+right-click | Phantom strike + void explosion |
| Web Weaver | Uncommon | Shift+right-click | Ensnare enemies in cobwebs |
| Angler's Charm | Common | Fish | Money + XP on every catch |
| Swift Talisman | Common | Equip | Passive Speed I |

---

## PlaceholderAPI

| Placeholder | Description |
|-------------|-------------|
| `%novarelics_equipped%` | Name of held relic |
| `%novarelics_rarity%` | Rarity of held relic |
| `%novarelics_cooldown_<id>%` | Remaining cooldown seconds |
| `%novarelics_relic_count%` | Total loaded relics |
| `%novarelics_discovered%` | Player's discovered relics |

---

## Building from source

```bash
mvn -B package          # plugin jar in target/
```

The test suite is a separate Maven project; see [`testing/README.md`](testing/README.md). Real-server
tests live in [`testing/server-harness/`](testing/server-harness/README.md).

---

## License

NovaRelics is released under the [MIT License](LICENSE).
