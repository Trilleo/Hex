# Building from source

## Requirements

- **JDK 25** (the project compiles and targets Java 25)
- Git
- Nothing else — the Gradle wrapper fetches its own Gradle, Loom, Minecraft and the mappings

## Build

```bash
git clone https://github.com/Trilleo/Hex.git
```

```bash
./gradlew build
```

The mod jar lands in `build/libs/hex-<version>.jar`, alongside a `-sources` jar. The first build downloads and remaps
Minecraft, so it takes a while; later builds are fast.

On Windows use `gradlew.bat` in cmd/PowerShell, or `./gradlew` in Git Bash.

## Run a development client

```bash
./gradlew runClient
```

The dev client's game directory is `run/`, which is gitignored — so its `config/hex/` is separate from your real
Minecraft install and you can experiment freely.

## Run the tests

```bash
./gradlew test
```

Hex is a client mod, so much of it can only be verified by running the game. The test source set covers the parts that
are pure logic and touch no Minecraft runtime, such as the [notebook](Notebook)'s note files, the
[Water Board](Dungeon-Puzzles) solver, the ranking of [command suggestions](Command-Suggestions) and the values settings
store. `./gradlew build` runs them too.

## Project layout

```
src/main/kotlin/net/trilleo/     mod code, one package per feature
src/main/java/net/trilleo/mixin/ mixins (Java), registered in hex.mixins.json
src/main/java/net/trilleo/duck/  duck interfaces for mixin-added state
src/main/resources/
  fabric.mod.json                mod metadata; versions are expanded at build time
  hex.mixins.json                mixin config — the "client" array
  assets/hex/lang/               one language file per locale
  assets/hex/reminders/          shipped reminder presets
  assets/hex/sounds/             shipped sound sequence presets
  assets/hex/suggest/            the shipped command catalogue, vocabulary and word list
src/test/kotlin/net/trilleo/     unit tests for the Minecraft-free logic
tools/                           scripts that generate shipped files
docs/                            contributor documentation
wiki/                            the source of this wiki
```

## Versions live in one place

**`gradle.properties` is the single source of truth** for every version — `mod_version`, `minecraft_version`,
`loader_version`, `fabric_api_version`, `fabric_kotlin_version`, `loom_version`, `modmenu_version`, `junit_version`.

`fabric.mod.json` receives `version`, `minecraft_version` and `loader_version` through Gradle's `processResources`, so
**never hardcode a version there**.

Current values:

| Property                | Value                        |
|-------------------------|------------------------------|
| `minecraft_version`     | 26.3                         |
| `loader_version`        | 0.19.5                       |
| `fabric_api_version`    | 0.170.0+26.3                 |
| `fabric_kotlin_version` | 1.13.13+kotlin.2.4.10        |
| `modmenu_version`       | 21.0.3 (compile-only)        |

Mod Menu is `compileOnly`: it is never bundled, never listed in `depends`, and the only class that touches its API is
the entrypoint — which Fabric loads lazily, so nothing resolves those types unless Mod Menu is actually installed.

## Continuous integration

`.github/workflows/build.yml` runs `./gradlew build` on **every push and pull request** with JDK 25, validates the
Gradle wrapper, and uploads `build/libs/` as an artifact. A red build blocks nothing automatically, but a PR is not
ready while it is failing.

`.github/workflows/release.yml` fires on a `v*` tag — see [Releasing](Releasing).

`.github/workflows/wiki.yml` publishes `wiki/` to this wiki when a push to `master` changes it.

## IDE notes

IntelliJ IDEA is the usual choice: open the folder, let it import the Gradle project, and use the generated **Minecraft
Client** run configuration. The Gradle **configuration cache is deliberately disabled** in
`gradle.properties` because IDEA is not yet fully compatible with it.

## Next

- [Architecture](Architecture) — how the pieces fit together
- [Adding a feature](Adding-a-Feature) — the checklist for a change that ships
- [Contributing](Contributing) — commits and pull requests
