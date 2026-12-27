# Structure finder

Finds the structures of the Crystal Hollows as you move around, and shows you where they are. That includes the small
ones the scoreboard never names, like Key Guardian towers and Boss Corleone's hideout.

Other mods learn a location from the scoreboard or from chat, so someone has to be standing in it first. Hex looks at the
blocks and the NPCs around you instead, so a structure turns up as soon as it's in your render distance, even if it's
behind rock.

Turn it on from the **Structure Finder** tab of `/hexa config`. It is **off by default** and does nothing outside the
Crystal Hollows.

> **Warning.** Structures are found and shown through walls. That is X-ray in all but name. **Hypixel's rules forbid
> X-ray and you can be banned for it.** Use this on Hypixel at your own risk.

## What it finds

| Structure              | Where                | Good to know                                            |
|------------------------|----------------------|---------------------------------------------------------|
| Key Guardian           | Jungle               | Up to two in a lobby. The guardian drops the Jungle Key |
| Boss Corleone          | Mithril Deposits     | Comes in two shapes, and Hex knows both                 |
| Odawa                  | Jungle               | The village where Odawa lives                           |
| Xalx                   | Goblin Holdout       |                                                         |
| Three Bears            | Goblin Holdout       | Ede, Keith and Pete                                     |
| King Yolkar            | Goblin Holdout       | You need him to get into the Goblin Queen's Den         |
| Dragon's Lair          | Anywhere             | Most lobbies don't have one                             |
| Fairy Grotto           | Anywhere             | Up to three. Found by the Jasper in it                  |
| Worm fishing spot      | Precursor Remnants   | Open lava high up. Off until you turn it on             |
| Jungle Temple          | Jungle               |                                                         |
| Mines of Divan         | Mithril Deposits     |                                                         |
| Goblin Queen's Den     | Goblin Holdout       |                                                         |
| Lost Precursor City    | Precursor Remnants   |                                                         |
| Khazad-dûm             | Magma Fields         |                                                         |
| **Unknown structures** | Anywhere             | See [below](#unknown-structures)                        |
| **Your own**           | Anywhere             | See [Teaching Hex a structure](#teaching-hex-a-structure) |

**Structures to Show** picks which of them you want, and the colour of each.

## How it finds them

1. While you're in the Hollows, Hex records the blocks it sees through the [world cache](World-Cache), and keeps them
   after you walk away.
2. It looks through what it recorded for arrangements of blocks that only one structure has.
3. It reads the names over the heads of NPCs and mobs. Odawa's name tag is proof, where blocks are only very good
   evidence, so the find changes from **likely** to **confirmed**. Where someone always stands in the same place, the
   waypoint moves to them.
4. When the scoreboard names one of the big structures, that counts as confirmation too.

If you come back to a lobby you were in before, what you had found is back as soon as Hex is sure it's the same lobby.

## What you see

- **A line in chat and a sound** for each new find. Click the coordinates to copy them, or **[Guide]** to be shown the
  way. Many finds at once share one line.
- **A waypoint**: a box and a label with the distance, at any range. Structures within 160 blocks also get a **beam**.
- Once you've been there, the waypoint is dimmed. **Visited structures** can keep it as it was or hide it instead.

## The finder

`/hexa structures`, or the unbound **Open Structure Finder** key, opens the map of the lobby and a list of what's on it.

- **Guide** draws a line to a structure until you get there. Clicking it on the map does the same.
- **✔** hides a structure in this lobby, and shows it again.
- **Not found yet** lists what's missing, with the part of the Hollows it belongs to and how much of that you've seen, so
  you know where to look.

## The Hollows map

A small map on your screen shows the lobby from above, north up:

- the four parts of the Hollows, **brighter where you've been**, with the Nucleus in the middle;
- every structure found, in its colour. An unknown one is a hollow square, and the one you're guided to has a yellow
  edge;
- you, with a line in the direction you're looking;
- the part you're in, and how much of it you've explored.

**Move Map** drags it anywhere, **Map size** resizes it, and the unbound **Toggle Hollows Map** key turns it on and off.

## Unknown structures

The Hollows have many small places without a name: a copy of an old tavern, a ruined forge, a skull with a chest in it.
Hex marks those too, as **Unknown structure**.

It works out what the ground is made of in each part of the Hollows, then looks for spots with a good number of blocks
that are rare there and that somebody must have placed. This is a guess, so it's never announced, and now and then it's
wrong. It needs to see about 20 chunks of an area before it says anything.

Turn **Unknown structures** off if you only want the ones with a name.

## Teaching Hex a structure

Found something you'd like to find again?

- Stand in the middle of it and press **Learn This** in the finder, or run `/hexa structures learn <name>`.
- For an unknown structure, press **Name** beside it in the list.

Hex remembers up to 64 of the most distinctive blocks around that spot and looks for the same arrangement in every lobby,
whichever way round it stands. A few missing blocks don't matter. If there's too little there to tell the place apart, Hex
says so and learns nothing.

**This also fixes a structure Hex no longer recognises.** If Hypixel rebuilds the Key Guardian's tower, stand in the new
one and teach Hex the name `Key Guardian`. It then counts as a Key Guardian, with its colour and settings.

Learning a name again replaces what was learned before. Up to 32 structures can be learned. Remove one with **✕** in the
finder or `/hexa structures forget <name>`. They're kept in a file of their own, so resetting the tab or switching
[profiles](Config-Profiles) doesn't touch them.

## Settings

| Setting                      | What it does                                                             |
|------------------------------|--------------------------------------------------------------------------|
| **Enabled**                  | Master switch. Off by default                                            |
| **Structures to Show**       | Which kinds to show, and the colour of each                              |
| **Unknown structures**       | Also mark places Hex has no name for, and their colour                   |
| **Learned structure colour** | The colour of the structures you taught Hex                              |
| **Waypoints**                | The boxes and labels. The one you're guided to is always marked          |
| **Beams**                    | A line up from structures within 160 blocks                              |
| **Visited structures**       | Keep, dim (default) or hide a waypoint once you've been there            |
| **Announce finds**           | The line in chat                                                         |
| **Found sound**              | The sound, or none. See [Sound picker](Sound-Picker)                     |
| **Hollows map**              | The map on your screen, its size and its place                           |
| **Chroma speed**             | For any colour here set to Chroma                                        |

Every colour uses the [colour picker](Colour-Picker) and can be Chroma.

## Commands

```
/hexa structures                  — open the finder
/hexa structures status           — what has been found and what has not, in chat
/hexa structures guide <number>   — be shown the way; the [Guide] links in chat do this
/hexa structures guide            — stop being shown the way
/hexa structures learn <name>     — learn the structure you are standing in
/hexa structures forget <name>    — forget one you taught Hex
```

## Limits

- **Hex only finds what has loaded for you.** It doesn't know the whole lobby, and it doesn't share locations with other
  players.
- Hypixel can rebuild a structure at any time, and Hex then stops recognising it by its blocks. NPC names keep working,
  and you can [teach Hex](#teaching-hex-a-structure) the new one.
- A Fairy Grotto that has been mined out disappears from the list, unless you've been there.
- The map is flat. Structures above and below each other are in the same place on it, so check the height in the list.

## Credits

The block arrangements for the named structures follow those in [Stray](https://github.com/camberX/Stray) (CC0) and
[Odin](https://github.com/skies-starred/OdinClient) (BSD 3-Clause) before it.

## Related

- [World cache](World-Cache): how the lobby is remembered
- [Scatha tunnels](Scatha-Tunnels): the other feature for the Crystal Hollows
