# Commands

Every Hex command is a subcommand of **`/hexa`**. They are *client* commands: they never reach Hypixel, they work in
singleplayer, and they cannot collide with a server command of the same name — the root is `hexa` rather than `hex`
precisely because `/hex` is a Skyblock command.

Run `/hexa` on its own to see the mod version and which subcommands exist. Running a parent command such as
`/hexa region` with no subcommand prints its own subcommands rather than guessing at one.

## Overview

| Command             | What it does                                  |
|---------------------|-----------------------------------------------|
| `/hexa`             | Version and the list of subcommands           |
| `/hexa config`      | Open the [config menu](Configuration)         |
| `/hexa keybinds`    | Open the [Keybinds](Keybind-Shortcuts) screen |
| `/hexa ring …`      | [Command rings](Command-Rings)                |
| `/hexa hand …`      | [Per-item swing](Per-Item-Swing) list         |
| `/hexa item …`      | [Item customization](Item-Customization) list |
| `/hexa remind …`    | [Reminders](Reminders)                        |
| `/hexa region …`    | [Regions](Regions)                            |
| `/hexa highlight …` | [Entity highlight](Entity-Highlight)          |
| `/hexa blocks …`    | [Block highlight](Block-Highlight)            |
| `/hexa protect …`   | [Block protection](Block-Protection)          |
| `/hexa scatha …`    | [Scatha tunnels](Scatha-Tunnels)              |
| `/hexa structures …` | [Structure finder](Structure-Finder)         |
| `/hexa cache …`     | [World cache](World-Cache)                    |
| `/hexa puzzle …`    | [Dungeon puzzles](Dungeon-Puzzles)            |
| `/hexa chat …`      | [Chat highlight](Chat-Highlight)              |
| `/hexa share`       | Open the [share to chat](Share-to-Chat) panel |
| `/hexa note …`      | [Notebook](Notebook)                          |
| `/hexa find …`      | [Item finder](Item-Finder)                    |
| `/hexa craft …`     | [Crafting helper](Crafting-Helper)            |
| `/hexa suggest …`   | [Command suggestions](Command-Suggestions)    |
| `/hexa repo …`      | [Live Skyblock data](Live-Skyblock-Data)      |
| `/hexa sync …`      | [trilleo.net sync](Trilleo-Sync)              |
| `/hexa update`      | Check for a [mod update](Updating) now        |

## Config and keybinds

```
/hexa config
```

Opens the settings menu. See [Configuration](Configuration) for the other three ways in.

```
/hexa keybinds
```

Opens the Hex Keybinds screen, where [keybind shortcuts](Keybind-Shortcuts) and
[control switches](Control-Switches) are configured.

## Hand

```
/hexa hand swing     — open the per-item swing list
/hexa hand toggle    — add the held item to the list, or remove it if already there
```

`toggle` is the same action as the **Toggle Swing For Held Item** keybind, for when you would rather not spend a key on
it. See [Per-item swing](Per-Item-Swing).

## Item customization

```
/hexa item list      — open the Customized items screen
```

The screen lists everything you have customized, so you can edit or delete an entry without going to find the item
first. See [Item customization](Item-Customization).

## Reminders

```
/hexa remind in <duration> <text>   — a one-off reminder
/hexa remind list                   — what is counting down
/hexa remind dismiss                — silence the one that is firing
/hexa remind snooze                 — push the firing one back
/hexa remind edit                   — open the reminders list
/hexa remind hud                    — open the panel position screen
/hexa remind presets                — open the presets catalogue
```

`<duration>` is a single word: `0`, `45s`, `20m`, `2h30m`, `4d`. `<text>` is the rest of the line, spaces and all:

```
/hexa remind in 5m check the forge
```

A reminder made this way fires once and then removes itself. See [Reminders](Reminders).

## Regions

```
/hexa region here [radius] [name]   — a region centred on where you stand
/hexa region mark                   — set a corner (the freecam's position when it is flying)
/hexa region walk [name]            — start/stop recording the outline you walk
/hexa region cancel                 — abandon the capture in progress
/hexa region list                   — the regions on this island
/hexa region preview                — draw every region in the world
/hexa region edit                   — open the regions list
```

`radius` is in blocks, between `1` and `256`; leave it out and the tab's default radius is used. `name` is the rest of
the line:

```
/hexa region here 20 dragon nest
```

Every capture ends by opening the region for editing. See [Regions](Regions).

## Entity highlight

```
/hexa highlight add [name]   — a rule for the entity under your crosshair, then opens it
/hexa highlight nearby       — the type ids and names of everything within 24 blocks
/hexa highlight list         — every rule, and how many entities each is matching now
/hexa highlight edit         — open the highlights list
```

`name` is the rest of the line and only labels the new rule; what it matches is read off the entity you are looking at:

```
/hexa highlight add slayer boss
```

`nearby` prints names as Hex reads them, with Hypixel's colour codes and invisible padding stripped — those are the
strings a rule matches against, so it is what to copy from. See [Entity highlight](Entity-Highlight).

## Block highlight

```
/hexa blocks add [name]       — a rule for the block under your crosshair, then opens it
/hexa blocks preset <name>    — add a ready-made rule (Tab completes the names)
/hexa blocks presets          — open the presets screen
/hexa blocks list             — every rule, and how many of its blocks are in range now
/hexa blocks edit             — open the block rules list
/hexa blocks toggle           — turn all block highlights on or off
```

`name` only labels the new rule; the block is the one you are looking at. If a rule already has that block, it is
opened instead:

```
/hexa blocks add mithril
/hexa blocks preset ruby
```

See [Block highlight](Block-Highlight).

## Scatha tunnels

```
/hexa scatha                  — where the suggested tunnel starts, or how much of the floor is recorded
/hexa scatha skip             — move on to another tunnel, and don't suggest this one again in this lobby
```

See [Scatha tunnels](Scatha-Tunnels).

## Structure finder

```
/hexa structures                  — open the finder: the map of this lobby and everything found in it
/hexa structures status           — what has been found and what has not, in chat
/hexa structures guide <number>   — be shown the way to a structure; the [Guide] links in chat do this
/hexa structures guide            — stop being shown the way
/hexa structures learn <name>     — learn the structure you are standing in, to find it in other lobbies
/hexa structures forget <name>    — forget one you taught Hex
```

See [Structure finder](Structure-Finder).

## Dungeon puzzles

```
/hexa puzzle                  — which board this is, which doors are shut and how many steps are left
/hexa puzzle restart          — forget everything and read the room again
```

See [Dungeon puzzles](Dungeon-Puzzles).

## World cache

```
/hexa cache                   — what is recorded per feature, and how much is saved on disk
/hexa cache clear             — forget everything, in memory and on disk
```

See [World cache](World-Cache).

## Command rings

```
/hexa ring        — open the ring list
/hexa ring list   — every ring, its key, how many slices it has, and whether it is on
```

See [Command rings](Command-Rings).

## Block protection

```
/hexa protect add [name]      — protect the block under your crosshair, then open the rule
/hexa protect preset <name>   — add a ready-made rule (Tab completes the names)
/hexa protect presets         — open the presets screen
/hexa protect list            — every rule, and whether lock-on mining is on
/hexa protect edit            — open the protected blocks list
```

`name` only labels the new rule; the block is the one you are looking at. If a rule already has that block, it is
opened instead:

```
/hexa protect add my stems
/hexa protect preset storage
/hexa protect preset ground
```

See [Block protection](Block-Protection).

## Chat highlight

```
/hexa chat add [name]    — a new rule, opened for editing
/hexa chat list          — every rule, what it catches, and whether it is on
/hexa chat test <line>   — run a line of your own past your rules
/hexa chat edit          — open the chat highlights list
```

`name` is the rest of the line and only labels the new rule; what it looks for is typed into the editor that opens.

`test` is the counterpart of `/hexa highlight nearby`. Chat has no crosshair to point at something with, so instead you
supply the line yourself and Hex prints it exactly as chat would show it — repainted, marked, chroma and all — followed
by which rules claimed it and whether they would have hidden it:

```
/hexa chat test Party > Steve: rare drop!
```

See [Chat highlight](Chat-Highlight).

## Share to chat

```
/hexa share              — open the share to chat panel
```

The same panel as the **✉** button on your inventory. See [Share to chat](Share-to-Chat).

## Notebook

```
/hexa note                        — the list of subcommands
/hexa note list                   — every note you have
/hexa note new [title]            — start a note and open it
/hexa note open <title>           — open a note for editing
/hexa note search <text>          — notes matching, with the line each one matched
/hexa note export <title>         — copy a note to the clipboard
/hexa note import                 — take the clipboard as a new note
```

`<title>` is the rest of the line, spaces and all, and is matched loosely — an exact title first, then ignoring case,
then by prefix — so `/hexa note open mining` finds "Mining routes":

```
/hexa note new dungeon checklist
```

`import` never overwrites an existing note, even if the titles match. See [Notebook](Notebook).

## Item finder

```
/hexa find                    — open the search
/hexa find <item>             — open it with that search (Tab completes the name)
/hexa find label [name]       — name the chest you are looking at, or remove its name
/hexa find stop               — stop marking
/hexa find status             — how much is recorded, by kind of place
/hexa find forget             — delete everything recorded for this profile, after asking
```

The search's own buttons send Hypixel's commands for you, one for each press: `/ec 3`, `/bp 5`, `/warp home`,
`/getfromsacks`. See [Item finder](Item-Finder).

## Crafting helper

```
/hexa craft <item>            — what an item is made of, and how much of that you have (Tab completes the name)
/hexa craft                   — go back to the craft you looked at last
```

`<item>` can be a name, a Skyblock ID or initials, such as `aotv`. Its buttons send `/viewrecipe` and `/getfromsacks`,
one for each press. See [Crafting helper](Crafting-Helper).

## Command suggestions

```
/hexa suggest stats               — a summary of what has been learned
/hexa suggest dashboard           — open the "What Hex has learned" screen
/hexa suggest why <text>          — what it would suggest for <text>, and the full arithmetic
/hexa suggest forget <command>    — forget one command line
/hexa suggest refused             — what is being held back for being wrong, and why
/hexa suggest allow <command>     — let a held back command be suggested again
/hexa suggest refuse <command>    — keep a command out of the suggestions
/hexa suggest clear confirm       — forget everything (settings are kept)
/hexa suggest pause               — keep the suggestions, record nothing new
/hexa suggest resume              — start learning again
/hexa suggest words               — list the words you added for chat corrections to leave alone
/hexa suggest words add <word>    — never correct a word
/hexa suggest words remove <word> — let it be corrected again
```

`/hexa suggest clear` without `confirm` refuses and tells you what it would have done — it is not undoable. See
[Command suggestions](Command-Suggestions) and, for `words`, [Chat corrections](Chat-Corrections).

## Live Skyblock data

```
/hexa repo               — what is loaded, and when it was last checked
/hexa repo update        — look for newer data now
/hexa repo item <name>   — an item's Skyblock ID and wiki page (Tab completes the name)
```

`item` also takes an ID or initials, such as `aotv`. See [Live Skyblock data](Live-Skyblock-Data).

## trilleo.net sync

```
/hexa sync          — which account is linked, which profile Hex sees, when it last synced
/hexa sync status   — the same
/hexa sync link     — link an account (shows a code in chat), or show the code again
/hexa sync unlink   — revoke the token and stop uploading
/hexa sync now      — upload what was read from the menus right away
```

See [trilleo.net sync](Trilleo-Sync).

## Update

```
/hexa update
```

Checks GitHub for a newer release immediately instead of waiting for the next startup check. See [Updating](Updating).

## Notes

- Command output currently prints in **English** regardless of your Minecraft language; menus and HUD text are
  translated. See [Languages](Languages).
- Command *arguments* that are matched against Hypixel — island names, Skyblock item IDs — are always English, because
  they are compared to what the server says.
