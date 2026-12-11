## What this changes

<!-- What the change does and why. Link the issue it fixes: "Fixes #123". -->

## How it was tested

<!-- Tests added or changed, and any manual test on a real server (software and version). -->

- [ ] `mvn -B package` builds
- [ ] `mvn -B -f testing/pom.xml verify` passes (coverage gate included)
- [ ] Bug fixes come with a test that fails without the fix

## Checklist

- [ ] Works on Spigot as well as Paper (no Paper-only API)
- [ ] No Java 18+ API (the plugin targets Java 17)
- [ ] New config keys, messages or relic options are documented (README, wiki or `CHANGELOG.md`)
- [ ] New messages are added to `en.yml` (and `es.yml` / `ru.yml` if you can)
- [ ] `CHANGELOG.md` has an entry under the next version
