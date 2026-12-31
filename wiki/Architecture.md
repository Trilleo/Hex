# Architecture

How Hex is put together, for anyone reading or extending the code.

Two rules shape everything below:

1. **Client only.** There is no common or server side. `fabric.mod.json` declares `"environment": "client"` and a single
   `client` entrypoint; `hex.mixins.json` has an empty `"mixins"` array and lists everything under `"client"`. Never add
   a `main` entrypoint or server-side logic.
2. **Features do not touch the plumbing.** Event wiring, command roots, config persistence and the settings menu are all
   owned centrally. A feature declares what it wants; it never registers a Fabric callback itself.

## The entrypoint

`net.trilleo.Hex` (`src/main/kotlin/net/trilleo/Hex.kt`) is the whole entrypoint:

```kotlin
Features.register(KeybindsFeature)
Features.register(FreecamFeature)
…
Features.bootstrap()
```

Adding a feature is **one `register` line**. Registration order matters where features interact — `RegionFeature` is
registered ahead of `ReminderFeature` so a region crossing detected this tick is drained by the reminder dispatch in the
*same* tick, and a region-armed reminder starts counting without a tick of lag.

`Hex.KEY_CATEGORY` is the shared **Hex** keybind category, registered once here so every feature's keys group together
under Options → Controls instead of scattering into Misc.

## Features

`net.trilleo.feature.Feature` is the module interface. Every hook is a no-op by default, so a feature overrides only
what it needs:

| Member                          | Purpose                                                                                 |
|---------------------------------|-----------------------------------------------------------------------------------------|
| `id`                            | Stable identifier; also the `/hexa <id>` subcommand namespace                           |
| `enabled`                       | When false, the feature receives **no** dispatch — the single toggle point for a module |
| `onInit()`                      | Once at startup, in registration order: register keymappings, load config               |
| `registerCommands(hex)`         | Add subcommands under the shared `/hexa` root                                           |
| `settingsCategory()`            | Contribute a tab to the config menu, or `null`                                          |
| `onClientTick(client)`          | Every client tick                                                                       |
| `onHudRender(extractor, delta)` | Draw the feature's HUD overlay, once per frame                                          |
| `onWorldJoin` / `onWorldLeave`  | Connection lifecycle                                                                    |
| `onChunkLoad` / `onChunkUnload` | A chunk arrived on or left the client                                                   |
| `onUseBlock(client, hit)`       | The player right-clicked a block; return `false` to stop the click                      |
| `onUseEntity(client, entity)`   | The player right-clicked an entity; only to observe                                     |
| `onChatReceive(message)`        | Return `false` to swallow the message                                                   |
| `onChatModify(message)`         | Return a replacement for a message every feature has allowed                            |
| `onShutdown()`                  | Flush unsaved config                                                                    |

The two chat hooks are separate because Fabric's two events are: `ALLOW_GAME` can only swallow a message and
`MODIFY_GAME` can only replace it. They fire in that order, so a swallowed message never reaches `onChatModify`.

Features are Kotlin `object`s, one package each: `attack`, `blockhighlight`, `blockprotect`, `chat`, `chatshare`,
`finder`, `freecam`, `hand`, `highlight`, `itemcustom`, `keybind`, `notebook`, `privacy`, `puzzle`, `region`, `reminder`,
`repo`, `ring`, `scatha`, `sensitivity`, `sound`, `structure`, `suggest`, `sync`, `title`, `update`, `worldcache`.

## The event hub

`net.trilleo.feature.Features` wires each underlying Fabric callback **exactly once** and fans it out. This is the only
place event wiring lives.

Ordering inside the tick is deliberate and documented in the source:

1. `ConfigRegistry.tick()` — debounced writes, **outside** the enabled check, so a disabled feature's pending write
   still lands.
2. `VanillaKeysConfig.tick()` — bindings read from a profile at startup wait for the options to exist.
3. `Sidebar` → `TabList` → `SkyblockEvents` → `SkyblockProfile` → `IslandResolver` — the shared Skyblock readers, before
   anything that reads them.
4. `PickerConfig.tick()` — learns the areas the player walks through, for the [location picker](Location-Picker).
5. `ProfileAutoSwitch.tick()`
6. `HeldItem.tick()` — one cache, several consumers.
7. `WorldCache.tick()` — the world cache, after the resolver whose server id it keys saved lobbies by.
8. `ServerClock.tick()` — counts the server's ticks from its ping packets, for anything that keeps time with it.
9. Feature dispatch.

Two details worth knowing:

- **HUD overlays are attached before the vanilla chat element**, not added first or last. Attaching relative to a
  vanilla element inherits its render condition, which means **F1 hides Hex's overlays** without a single feature
  checking for it. The element is registered once and gated at dispatch, never re-registered — a feature toggling
  `enabled` at runtime must not be able to move itself in the draw order.
- **Chat goes through `IslandResolver` first**, so it can swallow the reply to its own `/locraw` request before any
  reminder pattern — or the chat log — sees the raw JSON.

## Commands

Everything is nested under one root, **`/hexa`** — the bare `hex` name is a Skyblock command. `Features` owns the root
and `config` subcommand; each feature contributes its own subtree through `registerCommands`.

`net.trilleo.command.Commands` is thin sugar over Fabric's client command API (`literal`, `argument`, `feedback`,
`error`), plus a `registerStandalone` escape hatch that should stay unused.

Bare parent commands print their subcommands rather than guessing at one.

## Configuration

Three layers:

| Layer             | Does                                                                                                                                                                                                                                                              |
|-------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `JsonConfig<T>`   | One `<name>.json`, round-tripped with GSON. Errors never propagate: a failed load degrades to defaults, a failed save is logged and swallowed. A `normalizer` hook repairs GSON's reflection gaps (an absent field arrives as the JVM default, e.g. a null list). |
| `ConfigHandle<T>` | Debounced writes, reload, reset, and the `global` flag.                                                                                                                                                                                                           |
| `ConfigRegistry`  | The set of user-facing configs, so they can be flushed, reloaded, snapshotted and exported as a group without any caller knowing which features exist.                                                                                                            |

**Registration is opt-in.** Only *settings* join the registry; transient machine state that happens to use `JsonConfig`
— `UpdateStaging`'s record of a downloaded jar, for instance — stays out, because it is not something a user would want
captured in a profile or pasted to a friend. **User-authored content stays out for the same reason and more strongly**:
`suggest/model.json` (what commands you type) and the [notebook](Notebook)'s notes are documents, not a loadout, so
neither is captured by a profile switch or handed over in a clipboard export.

Three stores sit outside the registry entirely and share a discipline worth copying if another ever needs it: writes are
**debounced, dispatched on a single daemon thread, atomic** (`AtomicWrite` — temp sibling plus `ATOMIC_MOVE`, with a
plain-replace fallback for filesystems that refuse it), and **version-guarded**, so a file written by a newer Hex is
read around rather than overwritten. `ModelStore` established it; `NotebookStore` follows it, and adds one file per note
so a single bad write costs one note rather than the notebook. The [item finder](Item-Finder)'s `ItemStore` keeps one file per
account and Skyblock profile, and holds back what is read before Hypixel has said which profile is being played.

`global = true` marks a config that belongs to the **installation** rather than to a loadout — `update.json` and
`item_custom.json`. Globals are excluded from profile snapshots and clipboard exports. This is not hypothetical
tidiness: the updater's "check on startup" toggle used to be captured, so a profile snapshotted while it was off turned
it back off on every switch, with nothing in the menu to explain why.

`ConfigProfiles` keeps live files exactly where they always were (`config/hex/<name>.json`) and stores a profile as a
*copy* under `config/hex/profiles/<profile>/` — never a redirected config root, so nothing about the on-disk layout
changes for someone who never opens the Profiles screen.

## The settings menu

`ConfigCategory.build(id, group) { … }` is a small DSL producing `ConfigEntry` rows — `toggle`, `slider`, `text`, `cycle`,
`enumOf`, `keybind` and `action`, plus `color`, `sound`, `item`, `items` and `location`, which open the shared pickers.
Labels are **translation keys derived from the ids**, so call sites never repeat a prefix:

```
hex.config.group.<id>             a sidebar group's name
hex.config.category.<id>          the tab title
hex.config.<id>.<key>             an entry's label
hex.config.<id>.<key>.tooltip     its tooltip, if the lang file defines one
```

A tooltip exists exactly when the language file defines one — adding help text is a lang-file edit with no code change.

`ConfigGroup` is the list of sidebar groups, in the order they are shown. A tab names the one it belongs to, and
`gui.ConfigSidebar` lists it there, in registration order. Only one group is open at a time, which keeps the sidebar short
as features are added.

The GUI itself is **in-house**: no Cloth Config, no Mod Menu backend. `ModMenuIntegration` is a soft integration only,
compiled against a `compileOnly` dependency and loaded lazily by Fabric, so nothing resolves those types unless Mod Menu
is installed.

### Colours

`net.trilleo.color` is the one place colours live. `ColorValue` defines what a colour setting may hold — a hex string,
`"chroma"`, or nothing — and resolves any of the three into a packed ARGB without failing; `ColorConfig` persists the
recent colours shared across the mod; `gui.ColorPickerScreen` is the [picker](Colour-Picker) that every `color(...)` row
opens.

There is deliberately **one** way to ask for a colour, so a feature added later inherits the palettes, the recent
colours and chroma without doing anything. `chroma = true` belongs only on settings whose render path re-reads the value
every frame or every tick: a colour written into a component that is then cached cannot animate.

### Sounds

`net.trilleo.sound` is the one place audio lives, and `SoundPlayer` is the **only** object in the mod that builds a
sound instance. `SoundValue` defines what a sound setting may hold — a sound id, `"@a-sequence"`, or nothing — in the
same one-field, three-cases shape `ColorValue` uses, which is what let sequences be added without any config file
changing shape. `SoundScheduler` holds steps that are due later against a monotonic clock, advanced from the client
tick, the HUD frame callback and the sequence editor's own render, because no one of the three fires in every case.
`gui.SoundPickerScreen` is the [picker](Sound-Picker) that every `sound(...)` row opens.

There is deliberately **one** way to ask for a sound, exactly as there is for a colour, so a feature added later
inherits browsing, search, preview and sequences without doing anything. The per-feature master switches stay at their
own call sites rather than moving into `SoundPlayer`: the Reminders switch is named for reminders and must not silence
the rest of the mod.

### Items and places

`net.trilleo.picker` is the one place items and places are chosen. `ConfigCategory.Builder.item` and `items` open the
[item picker](Item-Picker), and `location` the [location picker](Location-Picker). What there is to choose from is worked out in
`ItemCatalogue` and `LocationCatalogue`, which need no running game and are covered by tests; the screens only draw it.
The same item or island can be on two lines of one list, so a line is known by its `RowKey`, never by its value alone.

What a setting stores is again one string with several forms, defined by `skyblock.item.ItemValue` and
`skyblock.LocationValue`: `HYPERION`, `uuid:3f2a…|Heroic Hyperion`, `minecraft:diamond_hoe`, and `dwarven mines`, `hub/village`,
or several with commas in between. Compare with `ItemValue.matches` and `LocationValue.allows`, never with `==`: an island can
be renamed, and `Islands` knows which names mean the same one. Every config that holds such a value passes it through
`normalize` when it is loaded, which is also what brings files, profiles and clipboard exports of older versions along.

## Shared Skyblock readers

`net.trilleo.skyblock` is state that belongs to no single feature, ticked centrally so it stays live regardless of which
features are enabled:

| Object             | Reads                                                                                                     |
|--------------------|-----------------------------------------------------------------------------------------------------------|
| `Sidebar`          | The scoreboard: area, Skyblock date, some events                                                          |
| `TabList`          | The player list, including the `Event:` widget                                                            |
| `SkyblockEvents`   | Merges event claims from the sidebar, tab list, boss bar and chat                                         |
| `SkyblockProfile`  | Which Skyblock profile is being played: its ID, name and game mode                                        |
| `IslandResolver`   | Asks Hypixel via `/locraw` which **island** this is — the scoreboard line is the sub-area, not the island |
| `SkyblockLocation` | Where the player is, as an island and an area: `here`                                                     |
| `Islands`          | Every island and its areas, and which names mean the same one                                             |
| `PlaceEdges`       | Tells arriving somewhere from leaving it, also across a change of server                                  |
| `SkyblockCalendar` | Season and Skyblock time of day                                                                           |
| `item.HeldItem`    | Everything the main-hand item can be recognised by, cached                                                |

All of them are reset on disconnect, so an item, island or date from one server cannot go on matching into the next.
`SkyblockLocation.server` also holds the server id `/locraw` reported, with a `serverEpoch` that changes on every
answer, so a reader can tell a fresh id from the last server's.

## Live Skyblock data

`net.trilleo.repo` keeps what is true of Skyblock itself, such as its warps, islands and items, current from the
[NotEnoughUpdates and SkyHanni repositories](Live-Skyblock-Data). **Read a list like that from here instead of writing
one down**; if it has to work without a download, ship a small one and lay the live one over it.

| Class          | Job                                                                                             |
|----------------|-------------------------------------------------------------------------------------------------|
| `RepoSource`   | The two repositories, which of their files Hex wants, and how much of each it keeps             |
| `RepoFetcher`  | Asks GitHub for the newest commit, then fetches the changed files or the whole archive          |
| `RepoStore`    | One zip for each source under `config/hex/repo/`                                                |
| `SlimItem`     | Cuts an item file down to its name, looks, lore and recipes before it is stored                 |
| `SlimGraph`    | Cuts a map of an island down to the names of its areas                                          |
| `RepoParser`   | Turns the files into a `SkyblockData`. A file it can't read costs that one list, never the rest |
| `SkyblockRepo` | Owns the thread, and hands out the current data                                                 |

`SkyblockRepo.data` is never null and safe to read from any thread, but empty until the first download, so a feature
needs an answer for that. One that builds something out of the data registers with `onChange`: the first step runs in
the background, and what it returns runs on the client thread.

A change to what a `RepoSource` keeps means raising its `format`. A copy in an older format is still
read, so nobody without a connection loses what they had, and is replaced as soon as Hex may download.

`SkyblockData.items` has every item and `SkyblockData.book` how to get each. `LiveItemStacks` turns one into a stack
that can be drawn. Which item a stack in the game is, whatever has been done to it, is `ItemType`, and what has been
done to it is `Upgrades`. **Use `ItemType` rather than the `id` tag to compare items**: every pet has the `id` `PET`.

`LiveRepoTest` checks all of this against the real repositories. It downloads about 25 MB, so it only runs on request;
do that before a release:

```
HEX_REPO_LIVE=1 ./gradlew test --rerun --tests '*LiveRepoTest*'
```

## World cache

`net.trilleo.worldcache` remembers blocks after their chunks unload, for any feature that needs more of the world than
is loaded. It is ticked centrally like the readers above, so one feature being off cannot stop it recording for another.

A feature describes what it wants as a `CacheLayer` and registers it in `onInit`:

```kotlin
val view = WorldCache.register(
    CacheLayer(
        id = "my_layer",              // save folder name; never change it
        version = 1,                  // bump when classify changes meaning
        minY = 0, maxY = 79,          // whole 16-high sections are recorded
        persist = true,               // save per server id, load back on return
        active = { onMyIsland() },    // record only while this is true
        isOpen = { it == OPEN },      // which classes are empty space
        classify = ::myClassOf,       // BlockState → 1..255, memoised per state
    ),
)
```

It stores one byte per block — the *class* the layer chose, never the block state — in 16³ sections, with a uniform
section folded to a single byte. `view.classAt(x, y, z)` reads it, returning `BlockGrid.UNKNOWN` (0) for anything never
seen, and `view.revision` changes on every write. Reads are safe from any thread, so a search can run on a worker
against the live cache. Write search code against `BlockGrid` rather than the view, so it can be unit tested on a grid
built by hand, as `TunnelSearch` is.

Chunks are read within a 2 ms budget per tick and block changes are written through from `ClientLevelMixin`. A
persisting layer is saved, gzipped, to `config/hex/world-cache/<layer>/<server>.bin.gz` when the player leaves and
every two minutes while it changes. Hypixel reuses server ids, so a loaded file is checked by `LobbyCheck`: every
section read fresh is compared with its saved copy, and a lobby where open space was filled in or one solid class
became another is a different lobby, so its records and file are dropped. Until the check has an answer, the saved file
is left as it is, so the records of two lobbies never end up in one file.

A layer can ask for more:

- `trackChanges = true` keeps a list of the sections that changed, which `view.takeChanged()` hands out. A search can then
  look at those alone instead of at everything again.
- `newCheck` gives the lobby check other limits. A layer of rare blocks has little to compare, and most of it differs
  between two lobbies. It also needs a `maxMined`, because a structure that isn't in this lobby at all looks just like one
  that was mined out.
- `alike` names the sections that look the same in every lobby. They are left out of the check.

`view.trusted(key)` says whether a section was seen on this visit or has been vouched for by the lobby check, and
`view.generation` changes when everything is forgotten at once.

## Structure finder

`net.trilleo.structure` finds the [structures](Structure-Finder) of the Crystal Hollows. Everything that decides anything
is in `scan`, which has no Minecraft types and is unit tested on worlds built by hand:

- `Palette` sorts block ids into classes. The ground is a single class, so most sections are one byte.
- `Signatures` holds a `Template` for each known structure. **To add a structure**, add a `StructureKind`, a signature, its
  two strings (`hex.structures.kind.<id>` and `.about`), and the names of whoever lives there to `NameTags`.
- `Scanner` looks for templates, jasper, open lava and unknown builds. It only looks at sections that changed, and runs on
  a worker thread.
- `Teaching` makes a template out of the blocks around the player.
- `Ledger` decides what is the same structure, whatever it was found by.

`StructureTracker` feeds them from the world cache, the entities and the sidebar. `Palette.version` is worked out from its
contents, so a changed palette drops saved lobbies by itself.

## Puzzle solvers

`net.trilleo.puzzle` holds the [dungeon puzzle](Dungeon-Puzzles) solvers, one package per puzzle. `DungeonRoom` turns
positions written relative to a room's template into world positions, for all four ways a room can be turned.

The Water Board is a closed loop, split so that everything but the ends is free of Minecraft and unit tested:

| Class                        | Job                                                                                          |
|------------------------------|----------------------------------------------------------------------------------------------|
| `WaterRoom`                  | Finds the room, reads blocks and clicks, runs the coach on its own thread                    |
| `WaterTracker`               | Keeps a simulation in step with the real board, so it also knows what the blocks don't show  |
| `WaterSim`                   | Minecraft 1.8's water, tick by tick, on the board's plane                                    |
| `WaterBoards`                | The four known boards and their timed plans                                                  |
| `WaterPlanner`               | Shortest route over *resting* boards to one with nothing shut; no step of it has a deadline  |
| `WaterCoach`                 | Runs every reading forward, and decides between carrying on, re-timing and correcting        |
| `WaterRenderer` / `WaterHud` | Draw the resulting `WaterGuide`                                                              |

The rule that keeps it honest: **progress is only ever read from the world.** A click is a hint that something may be on
its way, used to show the next step without waiting for the round trip, and dropped if the board does not follow.

`WaterCoachTest` plays whole rooms against `LaggyRoom`, a server with latency, jitter, freezes, lost clicks and doors that
do not move, and requires every single one to end with all doors open. The timed plans come from `WaterPlanSearch` in the
test sources; rerun it if a board ever changes.

## Mixins

Java, under `src/main/java/net/trilleo/mixin/`, registered in the **`"client"`** array of `hex.mixins.json`.
`net.trilleo.duck` holds duck interfaces for state added to vanilla classes.

Roughly: `Camera`/`ClientInput`/`KeyboardInput`/`MouseHandler` for the freecam (`MouseHandler` also lends the wheel to
the [sensitivity hold](Mouse-Sensitivity)), `FirstPersonHandsAndItemsRenderer` for the hand,
`ItemStack`/`ItemModelResolver` for item customization, `ClientCommonPacketListenerImpl` to count the server's ticks,
`ChatScreen` + `CommandSuggestions` (with an accessor) + `ClientSuggestionProvider` for command suggestions,
`EditBox` (with an accessor) for [chat corrections](Chat-Corrections),
`ChatComponent`'s two drawing graphics accesses for animated [chroma](Chroma-Text) in [chat highlights](Chat-Highlight), `OptionsScreen` for the **□** button, and accessors
where vanilla state is otherwise private.

Keep mixins minimal — prefer a Fabric API hook where one exists. Item customization uses Fabric's screen API rather than
a mixin on `AbstractContainerScreen` for exactly this reason: it gives both the key hook and the draw hook for any
screen and leaves vanilla input handling alone.

## Conventions

- `gradle.properties` is the **single source of truth** for versions; `fabric.mod.json` gets them expanded at build
  time.
- Mod code is Kotlin; mixins are Java.
- Every colour goes through the [colour picker](Colour-Picker), every sound through the [sound picker](Sound-Picker), every
  item through the [item picker](Item-Picker) and every place through the [location picker](Location-Picker). None has a
  second way in.
- Every user-visible string goes through a translation key — see [Translating](Translating).
- Commit messages follow `<tag>: <message>` — see [Contributing](Contributing).

## Next

- [Adding a feature](Adding-a-Feature)
- [Building from source](Building-from-Source)
