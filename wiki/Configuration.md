# Configuration

Everything Hex can be told to do lives in one menu. There is no scattering of settings across screens, and no separate
"advanced" config file you are expected to edit — though [the files are there](Config-Files) if you prefer them.

## Opening the menu

Four ways in, all equivalent:

- **`/hexa config`** in chat.
- **The □ button** next to **Done** on Minecraft's Options screen.
- **A keybind** — bind *Open Hex Config* under Options → Controls → **Hex**. It ships unbound.
- **Mod Menu's settings button**, if you have [Mod Menu](https://modrinth.com/mod/modmenu) installed. Closing the menu
  takes you back to the mod list.

The **□** button is on the Options screen wherever you open it from — the pause menu *or the title screen*. From the
title screen it is the only way in, since the command needs a chat box and the keybind needs a world.

## How the menu is laid out

- **Groups down the side**, holding one tab per feature. Click a group to see its tabs. One group is open at a time, so
  the list stays short; click the open one to close it. The group your current tab is in stays lit, even when closed.
  If the window is too short for the list, scroll the wheel over it to reach the rest.
- **A search box** filters settings across *all* tabs at once, so you can find a setting without knowing which feature
  owns it. Each result says which group and tab it is on, such as **World › Regions**.
- **A reset button on every row**, restoring that one setting to its default.
- **A link to the Keybinds screen** for [keybind shortcuts](Keybind-Shortcuts) and [control switches](Control-Switches).

Settings apply **as you change them** — drag a slider and watch the result behind the menu. There is no Apply button and
no need to reopen anything.

## Resetting

- **Reset tab** (footer) restores everything on the current tab to its defaults, including that feature's own on/off
  switch. It asks first.
- **Reset all** (on the [Profiles](Config-Profiles) screen) restores every Hex setting to its default.

Both touch **live settings only**. Your saved profile is not rewritten, so **Discard** on the Profiles screen brings
everything back. A mis-clicked reset is never the end of a setup.

A few lists are deliberately not caught by a tab reset, because they are data rather than settings — the
[per-item swing list](Per-Item-Swing) survives a **Hand** tab reset, for instance.

## What each tab covers

### General

| Tab                  | Covers                                                                                                                   |
|----------------------|--------------------------------------------------------------------------------------------------------------------------|
| **Privacy**          | [Privacy mode](Privacy-Mode), which cuts Hex off from every external service — per installation, never part of a profile |
| **Skyblock Data**    | [Live Skyblock data](Live-Skyblock-Data): sources and updates — per installation, never part of a profile                |
| **trilleo.net Sync** | [trilleo.net sync](Trilleo-Sync): linking and uploads — per installation, never part of a profile                        |
| **Updates**          | The [auto-updater](Updating) — per installation, never part of a profile                                                 |

### Controls

| Tab               | Covers                                                                                          |
|-------------------|-------------------------------------------------------------------------------------------------|
| **Keybinds**      | Master switch for [keybind shortcuts](Keybind-Shortcuts), and the way into their editor         |
| **Command Rings** | The [ring](Command-Rings) list, size, colours, labels, tap to repeat, sub-ring delay and sounds |
| **Freecam**       | Movement speed, sensitivity and behaviour of the [freecam](Freecam)                             |
| **Sensitivity**   | Wheel step and snap-on-press for the [sensitivity hold](Mouse-Sensitivity)                      |

### Items

| Tab                    | Covers                                                                                                        |
|------------------------|---------------------------------------------------------------------------------------------------------------|
| **Hand**               | First-person [hand position, scale, rotation and swing](Hand-Display), plus the per-item swing list           |
| **Item Customization** | The [customized items](Item-Customization) list, the ✎ slot marker, and [chroma](Chroma-Text) speed and width |
| **Item Finder**        | What the [Item Finder](Item-Finder) remembers, its marker, and forgetting everything it knows                 |

### World

| Tab                  | Covers                                                                                                         |
|----------------------|----------------------------------------------------------------------------------------------------------------|
| **Regions**          | [Region](Regions) drawing, names, through-walls, colours and chroma speed, default radius, exit margin         |
| **Entity Highlight** | The [highlight rules](Entity-Highlight) list, scan interval, default glow colour, chroma speed                 |
| **Block Highlight**  | The [block rules](Block-Highlight) list, presets, default colour, fill, outline width, block shape, fading, clusters and dots, box limit, chroma speed |
| **Block Protection** | The [protected blocks](Block-Protection) list, presets (the ground below your feet included) and lock-on mining |
| **World Cache**      | Whether and for how long the [world cache](World-Cache) remembers lobbies, and clearing it                     |

### Dungeons & Mining

| Tab                 | Covers                                                                                          |
|---------------------|-------------------------------------------------------------------------------------------------|
| **Scatha Tunnels**  | [Scatha tunnel](Scatha-Tunnels) direction, length, gemstones, search radius, colours and beacon |
| **Structure Finder** | [Which structures to find](Structure-Finder) in the Crystal Hollows, waypoints, alerts and the map |
| **Dungeon Puzzles** | The [Water Board solver](Dungeon-Puzzles): steps shown, colours, sounds, blocking wrong clicks  |

### Chat

| Tab                     | Covers                                                                                                         |
|-------------------------|----------------------------------------------------------------------------------------------------------------|
| **Share to Chat**       | Master switch for [sharing to chat](Share-to-Chat), its inventory button, and the way into the panel           |
| **Command Suggestions** | Everything about [command suggestions](Command-Suggestions), and the dashboard                                 |
| **Chat Highlight**      | The [chat highlight rules](Chat-Highlight) list, default colour, and its [chroma](Chroma-Text) speed and width |

### Alerts & Notes

| Tab           | Covers                                                                                                             |
|---------------|--------------------------------------------------------------------------------------------------------------------|
| **Sounds**    | Master switch and volume, the [feedback sounds](Sound-Picker), and the way into [sound sequences](Sound-Sequences) |
| **Titles**    | Masters, fallback colours and chroma for every alert [title](Titles); the timings a new one starts with            |
| **Reminders** | The [reminder](Reminders) panel's position, scale, colours and row count; chroma speed; snooze length              |
| **Notebook**  | The way into the [notebook](Notebook), sorting, editor layout, previews and line spacing                           |

## Profiles

Whole settings setups can be saved, named, switched, shared and auto-applied per server or island. See
[Config profiles](Config-Profiles).

## Editing by hand

Settings are plain JSON under `config/hex/` — see [Config files](Config-Files) for the map. Hex writes those files as
you play, so edit them with the game closed.

**A file Hex cannot read is kept, not thrown away.** It is renamed to `<name>.json.broken` and that config starts from
its defaults for the session, so a typo costs you those settings until you fix it rather than costing you the data — the
rules, regions or reminders in the file are still there, in the `.broken` copy, to be corrected and renamed back.
Nothing is ever written over it: if a `.broken` file is already there, the older one is the one kept.
