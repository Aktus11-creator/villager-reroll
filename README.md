# Villager Trade Reroller — master project

This is the main project for future development. One shared source tree builds every supported release and a single universal Fabric JAR.

## Supported Minecraft releases

The five selected older releases are supported alongside every stable release from 1.21.11 through 26.3:

| Minecraft | Java minimum | Fabric Loader minimum |
| --- | --- | --- |
| 1.20.1 | 17 | 0.18.4 |
| 1.21.1 | 21 | 0.18.4 |
| 1.21.5 | 21 | 0.18.4 |
| 1.21.8 | 21 | 0.18.4 |
| 1.21.10 | 21 | 0.18.4 |
| 1.21.11 | 21 | 0.18.4 |
| 26.1 | 25 | 0.19.2 |
| 26.1.1 | 25 | 0.19.2 |
| 26.1.2 | 25 | 0.19.2 |
| 26.2 | 25 | 0.19.3 |
| 26.3 | 25 | 0.19.5 |

Only the releases listed above are supported. Other 1.20.x/1.21.x patches, snapshots, pre-releases and release candidates are not included. The release list is checked against [Fabric's game-version metadata](https://meta.fabricmc.net/v2/versions/game).

## Install

Use **VillagerReroll-Universal-4.1.2.jar** for any supported release. Install the Fabric API, YACL and Mod Menu downloads appropriate for your Minecraft version, plus their required dependencies. Mod Menu 17 on 1.21.11 also requires Text Placeholder API. YACL on 1.20.1 requires Fabric Language Kotlin; a mod manager can install its declared dependency automatically.

Install either the universal JAR or the individual JAR for your Minecraft version. Do not keep a second Villager Reroll JAR in the same mods folder.

Fabric chooses the matching implementation inside the universal file. The individual implementations have exact Minecraft constraints and keep the original `villager-reroll` mod ID and config filename, so existing searches/settings remain compatible. The wrapper contains no game classes and does not force the newer versions' Java or Loader requirements on older Minecraft releases.

For release upload settings and confusing Fabric version errors, see [PUBLISHING.md](PUBLISHING.md).

## Features

- Multiple book or regular item targets, with quantity/level and payment limits; any matching active target can stop the reroller.
- Search inside the villager trade menu, with profession-specific novice suggestions and workstation selection.
- Saved best offers, searching for better prices, acquired/ignored statuses, reset and reactivation.
- Scrollable searches, named wishlists and import/export.
- Pause/resume preserving attempts and active elapsed time, with interruption reasons.
- Compact or detailed HUD with target status, requested prices and saved offers.
- Movable HUD with separate overall, width and height sizing (50–150% per control), plus optional edge/center snapping. Detailed mode combines information into wider, shorter rows; see [HUD-SCALING.md](HUD-SCALING.md).
- Rebindable controls and configurable found sound/notifications.

Only unlocked novice trades can be rerolled. Automatic workstation pairing uses nearby candidates; the client cannot prove a multiplayer villager's jobsite ownership. Custom searches remain available for servers with modified trades.

## Singleplayer only

**This mod is meant for singleplayer.** Automating trades breaks the rules of many servers. Only use it on a server if its owner has said you may.

While rerolling, the mod turns the camera like a person would (varied speed, slight misses and corrections, a small tremor, the odd glance away) and takes small idle steps back and forth. This human-like movement is on in singleplayer and **off on servers**. Rerolling itself still works on servers, just without it. You can turn it off completely under Settings > Human-like movement.

To use the human-like movement on a server, you need an unlock code. Codes are only given out once the server's owner has given permission. A code only works for the one server address and player name it was made for. Paste it into Settings > Human-like movement > Multiplayer unlock codes.

For the maintainer: make your key pair once with `java tools/unlock-codes/UnlockCodes.java keygen` and put the printed public key in `MultiplayerUnlock.java`. Then make each code with `java tools/unlock-codes/UnlockCodes.java sign <server address> <player name>`. The private key is stored in `%USERPROFILE%\.villager-reroll-unlock\private.key`. Never commit or share it, and keep a backup.

## Open in IntelliJ

Open this folder as a Gradle project and select **JDK 25 or newer** for the Gradle JVM. Reload the Gradle project after changing the build configuration. The root project coordinates builds. Every Minecraft release, including 26.3, has its own `mc...` module under `versions/`.

The run menu includes **Build all releases**, **Test universal on all versions**, and **Minecraft (version)** launch shortcuts. Terminal commands also require `JAVA_HOME` to point to JDK 25 or newer.

Edit `shared/src/main/java` and `shared/src/main/resources` in this master project. All modules' Java sources are generated under their `build/generated/version-source` folders. Do not edit those generated files or copy features back into the old standalone projects.

## Build and test

From IntelliJ's terminal on Windows:

```powershell
.\gradlew.bat buildAll
```

This compiles every target marked `release: true` in `versions.json`, runs its unit tests and creates `build/releases/` containing the universal JAR and the individual release JARs. There are eleven supported releases. The output folder is synchronized on every build so removed targets and stale JARs cannot remain in the release set. The ordinary root `build` task does the same. No separate Python script or old project folder is needed.

```powershell
.\gradlew.bat testUniversalAll
```

This launches each supported Minecraft release sequentially with the **same packaged universal JAR**, verifies its selected implementation and runs the client feature tests. Test worlds/settings are isolated under each module's `build/run/universal-test` directory. The tests exercise mouse input, so leave the test windows alone while they run. Automated test profiles mute Minecraft before launch. Normal play profiles keep their own audio settings.

Game launches and packaged-release tests use Java 17 for Minecraft 1.20.1, Java 21 for 1.21.x and Java 25 for 26.x. Install all three JDKs for the full test command; Gradle itself still runs on JDK 25 or newer.

For one version, use `:mc26.1:testUniversalClient` or `:mc26.3:testUniversalClient`. Development runs use `:mc26.1:runClient` or `:mc26.3:runClient`. `testAllClients` runs the development client suites instead of the packaged release.

## Project layout

- `shared/src/`: shared mod, resources, unit tests and client tests, currently written against the 26.3 API.
- `versions.json`: single list of Minecraft targets, pinned dependencies, Java levels, compatibility families, remapping and release eligibility.
- `versions/<minecraft>/`: one module per Minecraft version; its `src/` holds only overrides and version-specific resources.
- `gradle/compatibility/`: an explicit source adapter for each API family. Existing families share translations in `gradle/version-sources.gradle`; new families can define their own adapter without changing older ones.
- `gradle/version.gradle`: common compilation, dependency, metadata and resource configuration.
- `gradle/production-tests.gradle`: individual and universal packaged-release testing.
- `compat-tests/`: compatibility tests and vanilla trade probes for the added older releases. 1.20.1 and 1.21.1 use a separate client runner because their Fabric API predates client gametests.
- `REFERENCES.md`: reference index and locations.
- `versions/<minecraft>/src/main/resources/`: verified vanilla trade catalogs and access wideners for that target. These override shared resources.
- `references/`: local source references and downloaded compatibility metadata; excluded from new Git additions.

Shared features are changed once. If a new feature calls an API that differs between Minecraft releases, update the compatibility translations and test all supported versions. Keep exact Minecraft constraints in the generated release metadata so the universal JAR cannot select the wrong implementation.

## Adding future versions

Follow [ADDING-VERSIONS.md](ADDING-VERSIONS.md) when a new Minecraft version and its required dependencies/references are available. There is no 26.4 implementation or compatibility claim yet.

New targets start with `release: false`. They are excluded from ordinary Gradle configuration, builds, universal metadata, and release downloads. Enable work on them explicitly with `-PincludeDevelopment=true`; a broken or unavailable development dependency then cannot interfere with a normal release build.

Modules, release packaging and test targets are derived from `versions.json`. Run `generateIdeRuns` after adding a version to refresh IntelliJ shortcuts; `buildAll` also refreshes them. Release candidates are promoted only after their version-specific validation, followed by tests of the actual universal JAR across every supported release.

`org.gradle.jvmargs=-Xmx3G` limits the Gradle build JVM's heap. It does not change Minecraft's memory allocation or the memory settings of players installing the mod.
