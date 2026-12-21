# Scatha tunnels

For scatha mining in the Crystal Hollows: Hex finds fresh Hard Stone for your next 1×2 tunnel with no gemstones in the
way, and marks any gemstone ahead of the one you're digging.

A Topaz or Ruby block in your tunnel takes many times longer to break than Hard Stone and can't spawn a worm, so every
one you hit is time you could have been spawning. Hex remembers the floor of the Hollows as you see it, and points you at
rock that's clean all the way through.

Turn it on from the **Scatha Tunnels** tab of `/hexa config`. It is **off by default** and does nothing outside the
Crystal Hollows.

> **Warning.** Everything here is drawn through walls, and gemstones are found inside solid rock. That is X-ray in all
> but name. **Hypixel's rules forbid X-ray and you can be banned for it.** Use this on Hypixel at your own risk.

## What you see

| Shown                         | Means                                                                       |
|-------------------------------|-----------------------------------------------------------------------------|
| An outlined 1×2 box           | The suggested next tunnel, drawn through the rock                           |
| A thinner box leading into it | A short turn to the side to dig first, so the new tunnel has a wall between it and the last one |
| A beam with a label           | Where the suggestion starts, how far away it is, and how many gemstones it has |
| A shrinking outline           | What's left of the tunnel you're digging                                    |
| Marked blocks                 | Gemstones in the way: in a suggestion that allows some, or ahead of you     |

## How it works

1. While you're in the Hollows, Hex records the floor up to Y 79 as it loads, through the [world cache](World-Cache).
   It keeps it after you walk away, and for the next visit if you come back to the same lobby.
2. Every few seconds it searches around you for tunnels that are:
   - **fresh**: every block is rock, and they never cross another tunnel;
   - **closed in**: no open cave beside or above, and no lava or water next to them;
   - **walkable**: there's a floor, and you can get there through the tunnels and caves already dug, sometimes after a
     short turn to the side;
   - **low enough**: the head-height row stays at or below **Highest block** (64 is the top of the Magma Fields);
   - **clean**: no more than **Gemstones allowed** gemstones.
3. Suggestions are ranked by how much Hard Stone you break for the time it takes to walk there and dig through. A clean
   tunnel close by beats a clean one far away, and a gemstone counts for as much time as **Gemstone cost** says.
4. **Step into the suggestion** and it becomes the tunnel you're digging. Hex starts looking for the next one straight
   away, and when you reach the end, chat tells you where it is and which way it runs.

The suggestion stays put while you walk. It only changes when it stops being valid (another player dug into it, or a
gemstone turned up) or when a clearly better one appears.

## Skipping

Don't like the suggestion? Press the unbound **Skip Suggested Scatha Tunnel** key (bind it under Options → Controls →
**Hex**), or run `/hexa scatha skip`. Hex moves on to another and won't suggest that one again in this lobby.

## Gemstones ahead

With **Mark gemstones ahead** on, any gemstone in line with where you face is marked, at feet and head height, up to the
**Look ahead** distance. Hex looks through the open tunnel in front of you and on into the rock until the next open
space, so you see what you're about to dig into in time to turn. This works whether or not you're following a
suggestion.

## Settings

| Setting                  | What it does                                                                                 |
|--------------------------|----------------------------------------------------------------------------------------------|
| **Enabled**              | Master switch. Off by default                                                                |
| **Tunnel direction**     | Along X (default), along Z, or either. Along X is the scatha community's convention, so tunnels in a shared lobby run alongside each other instead of crossing |
| **Tunnel length**        | How long a suggested tunnel is, 8–100 blocks (30 by default)                                 |
| **Gemstones allowed**    | The most gemstones a suggestion may hold. 0 finds clean tunnels only                         |
| **Gemstone cost**        | How many Hard Stone blocks' worth of time one gemstone takes you. Higher steers harder around them |
| **Highest block**        | The highest Y a tunnel's head-height row may reach (64 by default)                           |
| **Search radius**        | How far around you to look                                                                   |
| **Outline tunnels**      | The outlines, and their colour                                                               |
| **Start beacon**         | The beam and label, and their colour                                                         |
| **Mark gemstones ahead** | Gemstones ahead of you, how far to look, and the colour gemstones are marked in              |
| **Announce next tunnel** | Say in chat where the next tunnel is when you finish one                                     |
| **Chroma speed**         | For any colour here set to Chroma                                                            |

Every colour uses the [colour picker](Colour-Picker) and can be Chroma.

## Commands

```
/hexa scatha                  — where the suggested tunnel starts, or how much of the floor is recorded
/hexa scatha skip             — move on to another tunnel
```

## Limits

- **Hex only knows what it has seen.** Just after you arrive, nothing is suggested. Walk around the floor and a
  suggestion appears once enough of it is recorded.
- Hard Stone is matched as stone, and gemstones as stained glass and glass panes. Topaz is yellow and Ruby is red, and
  every other colour counts as a gemstone too. Any other solid block, like a structure or bedrock, is treated as
  something to go around.
- A suggestion is a straight line. Hex doesn't plan around corners or up and down.

## Related

- [World cache](World-Cache): how the floor is remembered
- [Block highlight](Block-Highlight): outline gemstones you can see, without X-ray
