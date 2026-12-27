# Item finder

Remembers what is in every container you open, and searches all of them at once. Instead of opening chest after chest,
type the name of an item and Hex tells you where it is and takes you there.

> Hex never opens a container or clicks in one. It reads what you open yourself, and everything it records stays on your
> computer.

## Opening it

- `/hexa find`, or `/hexa find <item>` to search right away
- **Search Items** on the **Item Finder** tab of `/hexa config`
- Bind **Search Your Items** under Options → Controls → **Hex** (unbound by default)

Type a name, and press Enter to go to the first result.

## What it covers

- Chests, trapped chests, barrels, hoppers, dispensers and droppers on your private island
- Minions, and the storage chests next to them
- Ender chest pages, backpacks and Rift storage
- Sacks
- The personal vault in your bank
- Armor and equipment wardrobes, and the equipment you are wearing
- Accessory bag, quiver, potion bag and fishing bag
- What you are carrying and wearing

Each kind has its own switch on the settings tab. A kind that is off is neither recorded nor shown.

Hex records a container when you close it, so **each one has to be opened once** before its items can be found. It never
opens or clicks anything by itself.

## Going to an item

Each result shows the item, where it is, how long ago Hex last saw it, how many are there, and how many you have in
total when there are more elsewhere. Hover the name for the item's tooltip.

- **Open** runs the command for that place, such as `/ec 3`, `/bp 5` or `/wd 2`, and marks the slots that hold the item.
  Sacks and the personal vault have no command of their own, so there Hex opens the menu before it and marks what to
  click next.
- **Show** marks a chest or minion on your island with an outline you can see through walls, a line and a label with the
  distance. If you are somewhere else it runs `/warp home` first. With **Warp to your island** off, the chest is marked
  when you get there yourself. The mark goes away once you have opened the chest, after the time set on the tab, or with
  `/hexa find stop`.

## Taking items out of sacks

Items in sacks also have **Take**, which gets them with `/getfromsacks` without opening anything:

| Press       | Takes                                                                 |
|-------------|-----------------------------------------------------------------------|
| Click       | A stack                                                               |
| Shift-click | As many as fit in your inventory                                      |
| Right-click | The amount you type. `2k` works, and **All That Fits** fills it in   |

Hypixel's answer appears at the bottom of the search. Runes can't be taken out this way.

## Keeping sacks up to date

Open each sack once. From then on Hex follows the `[Sacks]` messages in chat, which say what went in and out, so the
amounts stay right without opening the sacks again. This needs the sack messages to be on in your Skyblock settings.

When a lot changes at once, Hypixel shortens the message to "other items". Hex can't tell what those were, so it marks
the amounts in your sacks with **~** and **may be off** until you open them again.

## Naming chests

Press **✎** next to a result, or look at a chest and run `/hexa find label <name>`. The name is shown in place of
"Chest", and searching for it lists what is in the chest. `/hexa find label` without a name removes it. A chest keeps its
name when you turn it into a double chest, or break one half of it.

## Searching

The search looks at names, Skyblock IDs, initials such as `aotv`, the enchantment on a book, the names of your chests and
the words in tooltips. The words can be in any order. Misspelled words are matched when nothing else is found. The list on
the left narrows the results to one kind of place.

A reforge, stars or enchantments don't make it another item: `hyperion` finds a Heroic Hyperion ✪✪✪✪✪ first, and the
total counts every copy. You can search for those too, such as `recombobulated`.

## Items you don't have

Below your own items, the search lists every other item in Skyblock that matches, and **Not owned** on the left shows
only those. **Recipe** opens the [crafting helper](Crafting-Helper), which shows what the item is made of and how much
of that you have. On your own items **⚒** does the same. An item without a recipe has a link to its wiki page instead.

This needs the [live Skyblock data](Live-Skyblock-Data), which is on by default.

## Choosing your items elsewhere

What Hex has recorded is also what the [item picker](Item-Picker) offers as **Your items**, so that a
[reminder](Reminders) or a [block protection](Block-Protection) rule can be about one copy of yours.

## Limitations

- Hex only knows what it has seen. If a co-op member empties a chest, or a minion fills up, the search shows the old
  contents until you open it again. The age next to each result tells you how old that is.
- A broken chest is forgotten once you are near enough for that part of the island to be loaded.
- `/hexa find label` and the chest records only work on your own island, not while visiting.
- Some of the bag commands need an active Booster Cookie, and Rift storage only opens in the Rift. That is up to Hypixel.

What Hex records stays on your computer, separately for each account and profile, and is not part of a
[config profile](Config-Profiles). **Forget Everything** or `/hexa find forget` deletes it for the profile you are on.

## Commands

| Command                    | What it does                                                          |
|----------------------------|-----------------------------------------------------------------------|
| `/hexa find`               | Open the search                                                       |
| `/hexa find <item>`        | Open it with that search. Tab completes the name                      |
| `/hexa find label <name>`  | Name the chest you are looking at, or remove its name without a name  |
| `/hexa find stop`          | Stop marking                                                          |
| `/hexa find status`        | How much is recorded, by kind of place                                |
| `/hexa find forget`        | Delete everything recorded for this profile, after asking             |
| `/hexa craft <item>`       | Open the [crafting helper](Crafting-Helper)                           |

## Settings

On the **Item Finder** tab of `/hexa config`:

| Setting                                | What it does                                                              |
|----------------------------------------|---------------------------------------------------------------------------|
| **Item Finder**                        | The main switch                                                           |
| **Warp to your island**                | **Show** runs `/warp home` when you are somewhere else                    |
| **Marker color**                       | The outline, the line and the marked slots. [Chroma](Chroma-Text) works   |
| **Mark chests for**                    | How long a chest stays marked if you don't open it                        |
| **Line to the chest**, **Mark slots**  | Switch those two off separately                                           |
| **Island chests** … **Your inventory** | Which kinds of place are recorded and shown                               |
| **Forget Everything**                  | Deletes everything recorded for the profile you are playing               |
