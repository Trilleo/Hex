# Config files

Hex keeps everything under **`config/hex/`** in your Minecraft folder, as plain, pretty-printed JSON. You never have to
touch these — the [config menu](Configuration) covers everything — but they are readable, portable, and safe to back up.

## The files

| File                  | Holds                                                                              | In a [profile](Config-Profiles)? |
|-----------------------|------------------------------------------------------------------------------------|----------------------------------|
| `profiles.json`       | Which profiles exist, which is active, their auto-switch rules                     | — (owns the system)              |
| `profiles/<name>/`    | One directory per profile: a copy of the files below                               | —                                |
| `keybinds.json`       | [Keybind shortcuts](Keybind-Shortcuts) and [control switches](Control-Switches)    | ✅                               |
| `command_rings.json`  | [Command rings](Command-Rings), their slices, and the ring's look and sounds       | ✅                               |
| `freecam.json`        | [Freecam](Freecam) settings                                                        | ✅                               |
| `sensitivity.json`    | [Mouse sensitivity](Mouse-Sensitivity) settings and sticky angles                  | ✅                               |
| `hand.json`           | [Hand display](Hand-Display) settings                                              | ✅                               |
| `swing_items.json`    | The [per-item swing](Per-Item-Swing) list                                          | ✅                               |
| `sounds.json`         | [Sound sequences](Sound-Sequences), the feedback sounds, and the sound settings    | ✅                               |
| `titles.json`         | The shared [title](Titles) settings — masters, fallback colours, new-title timings | ✅                               |
| `reminders.json`      | [Reminders](Reminders) and their panel settings                                    | ✅                               |
| `regions.json`        | [Regions](Regions) and their settings                                              | ✅                               |
| `highlights.json`     | [Entity highlight](Entity-Highlight) rules and their settings                      | ✅                               |
| `block_highlights.json` | [Block highlight](Block-Highlight) rules and their settings                      | ✅                               |
| `block_protection.json` | [Block protection](Block-Protection) rules and lock-on mining                    | ✅                               |
| `scatha.json`         | [Scatha tunnels](Scatha-Tunnels) settings                                          | ✅                               |
| `structures.json`     | [Structure finder](Structure-Finder) settings                                      | ✅                               |
| `puzzles.json`        | [Dungeon puzzles](Dungeon-Puzzles) settings                                        | ✅                               |
| `chathighlights.json` | [Chat highlight](Chat-Highlight) rules and their settings                          | ✅                               |
| `chat_share.json`     | [Share to chat](Share-to-Chat) settings and the panel's last choices               | ✅                               |
| `suggest.json`        | [Command suggestions](Command-Suggestions) *settings*, and [Chat corrections](Chat-Corrections) with your own words | ✅                               |
| `notebook.json`       | [Notebook](Notebook) *display settings* — sort, previews, layout, spacing, opacity | ✅                               |
| `item_finder.json`    | [Item finder](Item-Finder) *settings*                                              | ✅                               |
| `vanilla_keys.json`   | Minecraft's own key bindings, when **MC keys** is on                               | ✅                               |
| `taught_structures.json` | The structures you [taught Hex](Structure-Finder#teaching-hex-a-structure)       | ❌ per installation              |
| `item_custom.json`    | [Item customizations](Item-Customization)                                          | ❌ per installation              |
| `colors.json`         | The [colour picker](Colour-Picker)'s recent colours                                | ❌ per installation              |
| `pickers.json`        | What you chose recently in the [item](Item-Picker) and [location picker](Location-Picker), and the areas you have been to | ❌ per installation              |
| `update.json`         | [Auto-updater](Updating) settings                                                  | ❌ per installation              |
| `privacy.json`        | Whether [privacy mode](Privacy-Mode) is on                                         | ❌ per installation              |
| `repo.json`           | [Live Skyblock data](Live-Skyblock-Data) settings                                  | ❌ per installation              |
| `repo/`               | The downloaded data, about 5 MB. Safe to delete; Hex downloads it again            | ❌ per installation              |
| `trilleo-sync.json`   | [trilleo.net sync](Trilleo-Sync) settings                                          | ❌ per installation              |
| `trilleo-account.json` | Your trilleo.net link token — **keep it private**, never share this file           | ❌ never                         |
| `reminder_state.json` | Every reminder's live countdown                                                    | ❌ per installation              |
| `suggest/model.json`  | What command suggestions has learned                                               | ❌ per installation              |
| `suggest/model.v1.json` | What an older Hex had learned, kept from before the upgrade. Safe to delete        | ❌ per installation              |
| `notebook/index.json` | A summary of your [notes](Notebook), so the list opens without reading them all    | ❌ per installation              |
| `notebook/notes/`     | One `.md` file per note — **the notes themselves**                                 | ❌ per installation              |
| `item-finder/`        | What the [item finder](Item-Finder) recorded, one file per account and profile     | ❌ per installation              |
| `world_cache.json`    | [World cache](World-Cache) settings                                                | ❌ per installation              |
| `world-cache/`        | Saved [lobbies](World-Cache), one file per feature and server, deleted when old    | ❌ per installation              |
| `update/`             | A downloaded jar waiting to be applied on exit                                     | ❌ transient                     |
| `*.json.broken`       | A file Hex could not read, kept so nothing overwrites it — see below               | ❌ never                         |

## When a file cannot be read

A config Hex fails to parse is **renamed to `<name>.json.broken`** rather than left in place, and that config starts
from its defaults for the session. The rename is the point: without it the fallback defaults would be written straight
back over the file, and the rules, regions or reminders inside would be gone before you had read the error.

So a typo in a hand-edit — or a file written by a build that stored something differently — costs you those settings
until you fix it, never the data. Correct the `.broken` copy and rename it back with the game closed. An existing
`.broken` file is never replaced, since it is the copy that holds your data.

## Why some files stay out of profiles

The distinction is **loadout versus installation**:

- A **loadout** is how you want the mod to behave — panel position, hand scale, which reminders exist. Switching
  profiles should swap all of it.
- An **installation** property describes *you and your machine*, not a setup. Whether Hex updates itself, which of your
  items you have reskinned, how far into a four-day cookie you are, which commands you personally type, which colours
  and items you have reached for lately, and what you have written down are all in this group.

Swapping those on a profile switch would be actively wrong: it would silently turn the updater off, hand your command
history and your notes to anyone you shared settings with, and reset a countdown you were relying on. So they stay put.

The same split decides what **Copy to clipboard** contains: profiled files only.

## Editing by hand

- **Close the game first.** Hex writes these files as you play (on a short debounce, and again on shutdown), so an edit
  made while the game is running will be overwritten.
- **A broken file costs you that file, not your client.** If a config cannot be read, Hex logs it and falls back to
  defaults rather than crashing — which also means a JSON syntax error silently resets those settings the next time they
  are saved.
- **Unknown fields are ignored**, and missing ones are repaired to sane values, so a file from a slightly different
  version usually loads fine.

## How items and places are written

Settings that hold an item or a place keep it as text, which is useful to know when you edit a file:

| Text                                     | Means                                                             |
|------------------------------------------|-------------------------------------------------------------------|
| `HYPERION`                               | Every copy of a Skyblock item, by its ID                          |
| `AMMONITE;4`, `SHARPNESS;7`              | A pet of one rarity, or a book with one enchantment and level     |
| `PET`                                    | Every pet                                                         |
| `uuid:3f2a…\|Heroic Hyperion`            | One single copy. What follows the bar is only there to be read    |
| `minecraft:diamond_hoe`                  | Anything that is this Minecraft item underneath                   |
| `dwarven mines`                          | A whole island                                                    |
| `hub/village`                            | One area of an island                                             |
| `hub, the end/dragon's nest`             | Any of several places                                             |

Files from before Hex had the [item picker](Item-Picker) and the [location picker](Location-Picker) are still read. They are
brought into this form by themselves, as are old profiles and settings pasted from the clipboard. `swing_items.json` is the
one file that changed its shape: its `rules` are now a plain list of `items`.

## Backing up and moving between machines

Copy the whole `config/hex/` directory. That carries everything — profiles, regions, reminders and their countdowns,
item customizations, your notes, what the item finder recorded, and what suggestions has learned.

Your notes are the one part of that you can also move a piece at a time: `notebook/notes/` is a directory of ordinary
`.md` files. Copy one across, or drop a Markdown file in from anywhere, and Hex picks it up. See [Notebook](Notebook).

To move only your *settings*, use **Copy to clipboard** on the Profiles screen instead: it is one blob of text, it can
be pasted on any machine running the same Hex version or newer, and it deliberately leaves your personal data behind.

## Resetting

- One setting — the reset button on its row.
- One tab — **Reset tab** in the footer.
- Everything — **Reset all** on the Profiles screen.
- Absolutely everything, including profiles and learned data — delete `config/hex/` with the game closed.

The first three touch live settings only and are undone by **Discard**. The fourth is not undoable.
