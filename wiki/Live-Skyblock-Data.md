# Live Skyblock data

Skyblock gets new warps, islands, items and mobs all the time. Hex downloads current lists of them, so its features know
about an update without waiting for a new version of the mod.

> **It is on by default and needs no setup.** Without it, Hex uses the lists it ships with, and everything still works.

## What uses it

| Feature                                                      | What the live data adds                                                                                 |
|--------------------------------------------------------------|---------------------------------------------------------------------------------------------------------|
| [Item finder](Item-Finder), [Crafting helper](Crafting-Helper) | Every item in Skyblock, how it looks and how to get it                                                |
| [Command suggestions](Command-Suggestions)                   | New `/warp` places, items for `/gfs` and `/viewrecipe`, contacts for `/call`, and what your held item is for |
| [Chat corrections](Chat-Corrections)                         | Corrects towards new warps, and never takes the name of an item, mob or place for a typo                |
| [Block highlight](Block-Highlight)                           | Presets for every material you can mine, with the blocks and islands it is found on                     |
| [Block protection](Block-Protection)                         | Lock-on mining knows what a block is on the island you are on                                           |
| [Entity highlight](Entity-Highlight)                         | Completes the names of mobs and NPCs                                                                    |
| [Per-item swing](Per-Item-Swing), [Reminders](Reminders)     | Complete Skyblock item IDs                                                                              |
| Every setting that takes an island                           | Completes the names of all islands, not only the ones you have used                                     |
| [trilleo.net sync](Trilleo-Sync)                             | Recognises shards when the site's own list cannot be read                                               |

Rules you already made are never changed by an update.

## Looking up an item

```
/hexa repo item <name>
```

Finds an item's Skyblock ID by name, by ID or by initials, such as `aotv`. Click the ID to copy it, or **Wiki** to open
its page. **Tab** completes the name.

## Where it comes from

| Source                                                                                      | Gives                                                                  | First download |
|---------------------------------------------------------------------------------------------|------------------------------------------------------------------------|----------------|
| [NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO)               | Items, sacks, recipes, shards, contacts, mining materials, mobs, NPCs  | About 23 MB    |
| [SkyHanni](https://github.com/SkyHanniStudios/SkyHanni-REPO)                                | The `/warp` list and the current names of the islands                  | About 1 MB     |

Both are kept up by players and shared under the MIT licence. You do not need either mod installed. Thank you to
everyone who maintains them.

Hex keeps only the parts it uses, about 5 MB, in `config/hex/repo/`.

## Updating

Hex looks for newer data shortly after the game starts and every three hours while you play. When little has changed it
downloads only the changed files; after a long break, or when a new version of Hex uses more of it, it downloads
everything again. All of it happens in the background,
and the new data is used at once, without a restart.

If GitHub can't be reached, Hex keeps using what it downloaded last and tries again half an hour later.

```
/hexa repo          — what is loaded, and when it was last checked
/hexa repo update   — look for newer data now
```

## Settings

On the **Skyblock Data** tab of `/hexa config`:

| Setting                  | Default | What it does                                                              |
|--------------------------|---------|---------------------------------------------------------------------------|
| **Live Skyblock data**   | on      | Off means Hex only knows what this version shipped with                   |
| **Update automatically** | on      | Off keeps using what was last downloaded                                  |
| **Use NotEnoughUpdates** | on      | Turn it off to avoid the large first download                             |
| **Use SkyHanni**         | on      | The warp list and island names                                            |
| **Update now**           | —       | The same as `/hexa repo update`                                           |

These belong to your installation, not to a [config profile](Config-Profiles).

## Privacy

Hex only downloads. Nothing about you or your game is sent, but GitHub sees your IP address, as any website does.
[Privacy mode](Privacy-Mode) stops the downloads; what is already on your computer is still used.

## Limits

- The data is only as current as the two projects. A brand-new warp or item can take them a few days.
- Some lists have no live source and still change only with a new version of Hex: Skyblock's events, the
  [reminder](Reminders) presets, and the [Water Board](Dungeon-Puzzles) solutions.
- A warp Hex ships with that the live list doesn't have is suggested last rather than removed, in case the list is the
  one that is wrong.
