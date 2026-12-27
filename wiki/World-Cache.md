# World cache

Minecraft forgets a chunk as soon as it leaves your render distance. The world cache is Hex's own memory of the blocks
it has seen, for the features that need more of the world than is loaded. Right now those are
[Scatha tunnels](Scatha-Tunnels) and the [structure finder](Structure-Finder).

You don't switch it on. It records only what a feature that is turned on asks for, at the heights that feature asks
for, so with none of them on it does nothing at all.

## What it remembers

- Blocks stay remembered after their chunks unload, until you leave the lobby.
- A chunk that loads again is read again, so what you see now always replaces what was remembered.
- A block that changes in front of you, like one you mine, is updated straight away.

Hex doesn't keep the blocks themselves, only what the feature needs to know about each one: "Hard Stone", "gemstone",
"open". That's one byte a block, so the whole floor of the Crystal Hollows takes a few megabytes in memory and a
megabyte or two on disk. The structure finder records the Hollows from top to bottom, but only blocks that aren't part of
the ground, and stretches of plain ground take next to no room.

## Coming back to a lobby

With **Remember lobbies** on, a lobby's records are saved when you leave it, and every couple of minutes while you're
there. If you come back to the same server, they're loaded back.

Hypixel reuses server ids, so the same id can be a completely different lobby a few hours later. Hex doesn't take the id
on trust. It compares what it loaded with what it sees as chunks arrive. Mining since your last visit is expected, but
open space that has been filled in, or blocks of one kind that have become another, are not. A lobby that doesn't match
is forgotten, and its file is deleted. Parts that are the same in every lobby, like the Crystal Nucleus, aren't counted.

## Settings

The **World Cache** tab of `/hexa config`:

| Setting               | What it does                                                                                   |
|-----------------------|------------------------------------------------------------------------------------------------|
| **Remember lobbies**  | Save lobbies to disk and load them back on return. On by default                               |
| **Keep for**          | How long a saved lobby is kept, 1–48 hours (6 by default). Older files are deleted at startup  |
| **Clear World Cache** | Forget everything, in memory and on disk                                                       |

These are installation settings, not part of a [config profile](Config-Profiles).

## Commands

```
/hexa cache                   — what is recorded per feature, and how much is saved on disk
/hexa cache clear             — forget everything, in memory and on disk
```

## Files

Saved lobbies are in `config/hex/world-cache/<feature>/<server>.bin.gz`. They are safe to delete at any time, with
the game open or closed. See [Config files](Config-Files).

## For developers

A feature that wants the cache registers a layer in its `onInit`. See [Architecture](Architecture#world-cache).
