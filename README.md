# Hex

![build](https://github.com/Trilleo/Hex/actions/workflows/build.yml/badge.svg)

A client-side utility mod for [Hypixel Skyblock](https://hypixel.net/), built on [Fabric](https://fabricmc.net/) for
Minecraft 26.3.

Hex runs entirely on your client — it never needs to be installed on a server.

## Features

- **Config menu** — one categorized settings menu, opened with `/hexa config`, the **□** button on Minecraft's Options
  screen, a keybind, or Mod Menu's settings button.
- **Config profiles** — named setups you can switch between by hand or automatically per server, plus sharing via the
  clipboard.
- **Keybind shortcuts** — bind a key combo to a delayed sequence of commands or chat messages.
- **Command rings** — hold a key, flick the mouse towards a slice of a ring around your crosshair, and let go to run
  its commands; slices can open sub-rings and appear only in chosen places.
- **Control switch shortcuts** — cycle one of Minecraft's own controls between two or more keys in-game.
- **Attack mode switch** — a keybind that flips Minecraft's Attack/Destroy between hold and toggle in-game.
- **Freecam** — detach the camera and fly it around while your character stays put.
- **Mouse sensitivity** — hold a key and scroll to change how fast you turn; let go and your normal sensitivity is back.
- **Sticky angles** — while that key is held, the view settles exactly onto round angles it comes near, plus any of your
  own.
- **Hand display** — reposition and restyle your held item in first person, cosmetically.
- **Per-item swing** — hide the swing animation only while holding chosen Skyblock items, or one single copy.
- **Item customization** — rename, recolour, reskin or de-glint one specific Skyblock item, on your client only.
- **Colour picker** — one picker for every colour in the mod: a hue/shade field, hex and RGB entry, Minecraft's sixteen
  colours, presets, and the colours you picked recently shared across every feature.
- **Sound picker** — one picker for every sound in the mod: browse or search every sound the game has, hear any of
  them before you keep it, and set pitch and volume where you can hear them.
- **Item picker** — one picker for every item in the mod: search all of Skyblock's items by name, ID or initials, or
  single out one copy you own.
- **Location picker** — one picker for every place in the mod: all of Skyblock's islands and the areas on them.
- **Sound sequences** — build a sound out of several of the game's own, with an order and a delay, on a multitrack
  timeline with a beat grid and note-block notes. Usable anywhere a single sound is.
- **Chroma text** — flowing rainbow colour, chosen like any other colour: item names, chat highlights, entity glows,
  region boxes, the reminder panel and alert titles, whole or from a `&z` part-way through.
- **Titles** — one live editor for every alert title: type the two lines, style them from a toolbar, and watch the real
  title update as you go. Chroma, three fade timings, a sound of its own, and ready-made presets. Shared by reminders,
  regions and both highlights.
- **Reminders** — timers, chat triggers and location alerts on a movable HUD panel, with ready-made presets.
- **Regions** — draw areas on an island that announce themselves with a title and a sound when you walk in.
- **Entity highlight** — light up the mobs you care about in a colour you pick, matched by name or by type, with a title
  and a sound the moment a new one turns up.
- **Block highlight** — outline every block of the types you pick in the loaded world — Mithril, gemstones, ores —
  with ready-made presets and a block picker. Clusters can be merged into one outline or a single dot, and a rule can
  alert you when a new block appears. Visible blocks only unless you opt in.
- **Block protection** — pick blocks a stray swing must never break, per island or only while holding a chosen item,
  protect the ground below your feet while powder grinding, and use lock-on mining to keep a held attack on the kind of
  block it started on.
- **Scatha tunnels** — in the Crystal Hollows, find fresh Hard Stone for your next scatha tunnel with no gemstones in
  the way, and mark the gemstones ahead of the one you're digging
- **Structure finder** — finds Crystal Hollows structures by the blocks and NPCs around you, small ones like Key Guardian
  towers and Corleone included, with waypoints, a map, and a way to teach it your own
- **World cache** — remembers the blocks Hex has seen after they unload, and keeps a lobby for when you come back
- **Dungeon puzzles** — solves the Water Board, and keeps giving you new steps until every door is really open, even when
  lag ruins the first try.
- **Chat highlight** — pick out words in chat in a colour you choose, chroma included, restricted by channel and island,
  with an optional title, sound, or hiding the message entirely.
- **Share to chat** — a ✉ button on your inventory that sends your coordinates, island, server, held item or Skyblock
  date to all, party, guild, officer, co-op or a private message.
- **Notebook** — Markdown notes with a formatting toolbar and live preview, folders, tags and full-text search, stored
  as plain `.md` files you can edit, share and drop in from anywhere.
- **Crafting helper** — look up any item in Skyblock and see its recipe, what you already have for it and where, and what is
  still missing
- **Item finder** — remembers what is in every chest, backpack, sack and bag you open, searches them all at once, and
  opens the place, marks the chest on your island or takes the item out of your sacks.
- **Command suggestions** — learns the commands you use and completes them in chat, ranked by where you are, what you
  are holding and what you just ran, and leaves out typos and commands the server refused. All on your machine; message
  text is never recorded.
- **Chat corrections** — spots typos and wrong words in commands and messages as you type, and one key puts the fix in.
  Leaves player names and Skyblock words alone.
- **Live Skyblock data** — keeps warps, items, islands and mobs current from the
  [NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) and
  [SkyHanni](https://github.com/SkyHanniStudios/SkyHanni-REPO) data repositories, so new Skyblock content shows up
  without a mod update.
- **trilleo.net sync** — uploads your attribute levels and Hunting Box to your
  [trilleo.net](https://www.trilleo.net) account, per profile, as you syphon shards or after you close the menu.
- **Auto-update** — Hex downloads new [releases](https://github.com/Trilleo/Hex/releases) itself and applies them on
  exit. See [Updating](#updating).
- **Privacy mode** — one switch that cuts Hex off from every external service: no update checks, no data
  downloads, no sync.
- **Languages** — English and 简体中文, following Minecraft's own language setting.

*Hex is in early development — more features will land over time. See [Features](docs/FEATURES.md) for what each one
does and how to configure it, and the [change log](CHANGELOG.md) for what's new in each release.*

## Installation

1. Install the [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.3.
2. Download the following mods and drop them into your `mods` folder:
    - [Fabric API](https://modrinth.com/mod/fabric-api)
    - [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin)
    - Hex, from the [releases page](https://github.com/Trilleo/Hex/releases)
3. Launch the game with the Fabric profile.

[Mod Menu](https://modrinth.com/mod/modmenu) is optional: install it and its settings button opens Hex's config menu.
Hex works exactly the same without it.

## Updating

Hex updates itself from its [GitHub releases](https://github.com/Trilleo/Hex/releases):

- On startup it checks for a newer release in the background. If one exists, it downloads the new jar and shows a chat
  notice; the swap into your `mods` folder happens automatically when you next close Minecraft.
- Run `/hexa update` to check immediately.
- Manage it from the **Updates** tab of `/hexa config`: disable the startup check, opt in to prerelease builds, or check
  for an update on the spot. (These are persisted to `config/hex/update.json` if you prefer to edit them by hand.)
- These settings belong to your installation, not to a config profile — switching or pasting a profile leaves them
  alone.

If the automatic swap ever fails, the downloaded jar is left in `config/hex/update/` — drop it into your `mods`
folder (and delete the old one) to update manually.

## Hypixel rules

Hex is designed to comply with the [Hypixel Server Rules](https://hypixel.net/rules) on allowed modifications. Features
are limited to displaying information the game already gives you and quality-of-life improvements — no automation, no
unfair advantages. That said, use at your own risk: no third-party mod is officially endorsed by Hypixel.

## Building from source

Requires Java 25. Clone the repository and run:

```
./gradlew build
```

The mod jar is written to `build/libs/`.

To launch a development client:

```
./gradlew runClient
```

## Documentation

- [Wiki](https://github.com/Trilleo/Hex/wiki) — the player-facing guide, one page per feature
- [Features](docs/FEATURES.md)
- [Change log](CHANGELOG.md)
- [Translations](docs/TRANSLATIONS.md)
- [Writing the changelog & releasing](docs/RELEASING.md)
- [Commit structure](docs/COMMIT_STRUCTURE.md)
- [Maintaining the wiki](docs/WIKI.md)

## License

Hex is released into the public domain under [CC0 1.0](LICENSE).

The English word list behind chat corrections is derived from [SCOWL](http://wordlist.aspell.net) by Kevin Atkinson and
keeps [its own licence](src/main/resources/assets/hex/suggest/words.LICENSE.txt).
