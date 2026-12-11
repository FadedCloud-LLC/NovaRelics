# Contributing to NovaRelics

Thanks for helping. Answering questions in [Discussions](https://github.com/FadedCloud-LLC/NovaRelics/discussions), bug reports, ideas, wiki fixes, translations and
pull requests are all welcome.

## Reporting bugs and asking for features

Use the [issue forms](https://github.com/FadedCloud-LLC/NovaRelics/issues/new/choose). They ask for the details
needed to reproduce a problem: NovaRelics version, server software and version, Java version, the relic file and the
log. Check the [wiki](https://github.com/FadedCloud-LLC/NovaRelics/wiki) and existing issues first. Questions go in
[Discussions Q&A](https://github.com/FadedCloud-LLC/NovaRelics/discussions/categories/q-a).

Exploits (item duplication, permission or protection bypasses) go through the [security policy](SECURITY.md), not
public issues.

## Pull requests

1. Fork the repository and branch from `main`.
2. Make the change, with a test (see below).
3. Run the build and tests.
4. Open a pull request and fill in the template.

Keep a pull request to one change. Larger features are best discussed in an issue first.

### Requirements

- Maven 3.9+
- JDK 17 or newer to build the plugin; JDK 21 and 25 to run both test suites

### Build and test

```bash
mvn -B package                                       # plugin jar in target/
mvn -B -f testing/pom.xml verify                     # MockBukkit 1.21 (JDK 21)
mvn -B -f testing/pom.xml clean verify -Pmb-26.3     # MockBukkit 26.3 (JDK 25)
```

The build fails below 90 % line and 85 % branch coverage. More detail, including the API compatibility check and
mutation testing, is in [testing/README.md](testing/README.md). Real-server tests are in
[testing/server-harness/](testing/server-harness/README.md); CI runs them nightly.

### Rules the code follows

- **Spigot and Paper.** The plugin compiles against `spigot-api 1.20.1`. Paper-only API is a compile error, and the
  bytecode is checked against every Spigot and Paper API from 1.20 to 26.3.
- **Java 17.** `maven.compiler.release=17` keeps out Java 18+ APIs, which would break 1.20–1.20.4 servers.
- **Version differences** go through `dev.aponder.novarelics.util.Compat` (sounds, potion effects, particles,
  attributes resolved by key), never through constants that were renamed between versions.
- **No blocking work on the main thread.** Storage runs on the `NovaRelics-Storage` thread.
- **Players' actions go through events,** so protection plugins can deny them (for example `Player#breakBlock`
  instead of `Block#breakNaturally`).
- **Bug fixes need a test** that fails without the fix. Name it after the issue or finding it fixes.

### Adding an ability, trigger or aura

- Ability: implement `ability.Ability` in `ability/impl/` and register it in `AbilityRegistry`.
- Trigger: add the value to `trigger.TriggerType` and a listener in `trigger/impl/`.
- Aura: implement `aura.AuraRenderer` in `aura/impl/` and register it in `AuraManager`.

Document new options on the matching wiki page and add a `CHANGELOG.md` entry.

### Translations

Message files are in `src/main/resources/language/`. To add a language, copy `en.yml` to `<code>.yml` and translate
the values. Keep the keys and placeholders as they are.

## Code of conduct

Everyone taking part is expected to follow the [code of conduct](CODE_OF_CONDUCT.md).

## Licence

By contributing, you agree that your contribution is licensed under the project's [MIT License](LICENSE).
