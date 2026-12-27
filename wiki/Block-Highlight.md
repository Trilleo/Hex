# Block highlight

Pick the block types you are looking for and every one of them in the loaded world gets a coloured box around it — a
Mithril vein, a gemstone pocket or a treasure chest stands out from across a cave. One rule can name as many block
types as you like, so Mithril's six different blocks are one rule in one colour.

Open the list from the **Block Highlight** tab of `/hexa config`, with `/hexa blocks edit`, or by binding **Open Block
Highlights** under Options → Controls → **Hex**.

## Making one

| Do this                                         | And                                                      |
|-------------------------------------------------|----------------------------------------------------------|
| Look at a block, press **Add this** in the list | A rule for that block, named after it, opens for editing |
| Look at a block, run `/hexa blocks add [name]`  | The same, from chat                                      |
| Bind **Highlight Block You Look At**            | The same, in one key                                     |
| Press **Presets…** and click one                | A ready-made rule is copied into your list               |
| Run `/hexa blocks preset <name>`                | The same, from chat — Tab completes the preset names     |
| Press **Add empty**                             | A blank rule, for when you know which blocks you want    |

A rule made from a block you are looking at starts on the island you are standing on; set **Location** to
**Anywhere** to make it work everywhere. If a rule already has that block, Hex opens that rule instead of making a second one.

## Choosing blocks

The **Blocks (n)…** row of a rule opens the block picker:

- Every block in the game is listed with its icon, its name in your language and its id.
- Type in the search box to filter by name or id — `wool`, `glass`, `prismarine`.
- **Click a block to add it**, click it again to remove it. A ✔ marks the ones the rule has.
- **Selected** shows only the rule's own blocks; **All blocks** shows everything.
- **Clear** removes every block from the rule.

Changes apply as you click, so the boxes in the world behind the screen update straight away. In the rule editor,
**Add this block** adds whatever your crosshair is on without opening the picker.

An id the rule holds that the game does not know — a typo in a hand-edited file, or a block from a mod you no longer
have — shows under **Selected** as *unknown block*, so you can click it away.

## Presets

| Group     | Presets                                                                                        |
|-----------|------------------------------------------------------------------------------------------------|
| Mining    | Mithril, Titanium, Glacite, Umber, Tungsten, Treasure chests                                   |
| Gemstones | Ruby, Amber, Sapphire, Jade, Amethyst, Topaz, Jasper, Opal, Onyx, Aquamarine, Citrine, Peridot |
| Ores      | Diamond, Emerald, Gold, Iron, Lapis lazuli, Redstone, Coal, Ancient debris                     |

[Live Skyblock data](Live-Skyblock-Data) adds a preset for every other material you can mine, such as Hard Stone,
Sulphur and the pure ores, and keeps the blocks and islands of all of them current.

Hover a preset to see its blocks. A ✔ marks one you have already added. Gemstone presets cover both the stained glass
and the glass pane of their colour. A preset is only a starting point — once added it is your rule, and nothing about it
is tied to the preset any more, updates included.

## Rule settings

| Setting                       | What it does                                                                        |
|-------------------------------|-------------------------------------------------------------------------------------|
| **Enabled**                   | Switch the rule on or off; the list's ✔ / ✖ button does the same                    |
| **Name**                      | How the rule is shown in the list and in chat                                       |
| **Blocks (n)…**               | Opens the block picker                                                              |
| **Location**                  | The islands or areas the rule works in, from the [location picker](Location-Picker) |
| **Outline colour**            | The box colour, or Chroma for one that flows through the rainbow                    |
| **Blocks close together**     | How a cluster is drawn — see [Clusters](#clusters). **Default** follows the tab     |
| **Range**                     | How far away a block is still outlined, 8 to 192 blocks                             |
| **See through walls (X-ray)** | Off by default — see [Visible blocks only](#visible-blocks-only)                    |
| **Alert on new blocks**       | Off by default — see [Alerts](#alerts)                                              |

The list shows each rule's colour swatch and how many of its blocks are in range right now (**×12**), which is the
quickest way to check a rule works.

## Clusters

A wall of Mithril with a box around every block is hard to look at. **Blocks close together** decides what happens to
matching blocks in a cluster:

| Choice          | What you see                                                              |
|-----------------|---------------------------------------------------------------------------|
| **A box each**  | Every block has its own box. This is the default                          |
| **One outline** | One line around the whole cluster, with nothing between blocks that touch |
| **One dot**     | One dot for the cluster, with the number of blocks above it (**×12**)     |

Set it for all rules in the **Block Highlight** tab, or for one rule in its editor, for example dots for Mithril and
boxes for treasure chests. Only blocks of the same rule are merged.

- **Walk up to a cluster and its blocks get a box each again**, so you can see which ones to mine. **Show each block
  within** sets how close that is.
- A dot keeps its size on your screen however far away it is. A dot for many blocks is a little larger.
- A dot sits on a block you can see. If no block of the cluster is in sight, there is no dot.
- A very wide vein gets several dots, one for each part of it.
- Small clusters and single blocks keep their boxes.

These settings in the tab fine-tune it:

| Setting                    | Default   | What it does                                                                                       |
|----------------------------|-----------|----------------------------------------------------------------------------------------------------|
| **Show each block within** | 8 blocks  | How close you have to be for boxes instead of a dot or an outline. **Never** keeps clusters merged |
| **Smallest cluster**       | 3 blocks  | Clusters with fewer blocks are not merged                                                          |
| **Cluster reach**          | 2         | How far apart two blocks of a cluster can be. 1 is only blocks that touch, corners included        |
| **Largest cluster**        | 16 blocks | A cluster wider than this gets more than one dot                                                   |
| **Dot size**               | 100%      | How large dots are                                                                                 |
| **Block count on dots**    | on        | The number above each dot                                                                          |

## Alerts

Turn on **Alert on new blocks** in a rule to be told when a matching block **appears** near you, such as Titanium in the
Mithril you are mining. It shows a title, plays a sound, or both:

| Setting             | What it does                                                        |
|---------------------|---------------------------------------------------------------------|
| **Message**         | What the title says. The rule's name if you leave it blank          |
| **Cooldown**        | How long the rule stays quiet after an alert, 10 seconds by default |
| **Show as a title** | On to begin with. **Title style…** opens the [title editor](Titles) |
| **Play a sound**    | Any sound or sequence from the [sound picker](Sound-Picker)         |

**Test alert** at the bottom of the editor runs it right away.

- Blocks that were there before you came are not announced, so warping somewhere is quiet.
- The alert waits until you could see the block, for up to 30 seconds. A block behind a wall is not announced, unless
  the rule sees through walls.
- Uncovering more of a vein you already found is not announced. Uncovering a new one is.

## Visible blocks only

By default a block is outlined only when at least one of its faces is open — next to air, water, glass, a slab or
anything else you can see past — and its box is hidden behind terrain exactly like the block. A vein buried in stone is
not outlined, and a buried cluster of gemstone glass stays buried even though glass is see-through. Nothing appears that
you could not already see; the feature only makes it easier to notice.

**See through walls (X-ray)** turns both of those off: hidden blocks count, and boxes draw on top of everything. That is
X-ray. **Hypixel's rules forbid it and you can be banned for it**, so leave it off on Hypixel.

## Tab settings

| Setting                                                 | Default    | What it does                                                                                                |
|---------------------------------------------------------|------------|-------------------------------------------------------------------------------------------------------------|
| **Enabled**                                             | on         | Master switch. Off hides every box but keeps your rules                                                     |
| **Default colour**                                      | cyan       | Used by a rule with no colour of its own. Chroma works here too                                             |
| **Fill opacity**                                        | 20%        | How solid the inside of each box is. 0% draws the edges only                                                |
| **Outline width**                                       | 2.0        | How thick the edges are                                                                                     |
| **Fit to block shape**                                  | on         | Boxes follow the real shape of glass panes, chests and slabs. Off draws whole blocks                        |
| **Fade with distance**                                  | 50%        | How much fainter blocks at the end of a rule's range are. 0% draws them all alike                           |
| **Blocks close together** and the six settings below it | a box each | See [Clusters](#clusters)                                                                                   |
| **Most drawn at once**                                  | 512        | Only the nearest this many blocks are drawn, and a dot counts as one. Everything is still found and counted |
| **Chroma speed**                                        | —          | One trip through the rainbow, shared by every chroma rule                                                   |
| **Skyblock only**                                       | off        | Ignore every rule unless the scoreboard looks like Skyblock's                                               |

## Limits

- Only loaded chunks can be searched, so nothing past your render distance is found — a bigger **Range** than that
  shows nothing more.
- A chunk with more than 1024 matching blocks keeps only the first 1024. The list says so when it happens; it means a
  rule is catching a very common block.
- When two rules name the same block, the rule higher in the list wins it.
- **One outline** goes around whole blocks, also where the blocks are panes or slabs.

## Commands

```
/hexa blocks add [name]       — a rule for the block under your crosshair, then opens it
/hexa blocks preset <name>    — add a ready-made rule, e.g. mithril or ruby
/hexa blocks presets          — open the presets screen
/hexa blocks list             — every rule, and how many of its blocks are in range
/hexa blocks edit             — open the rules list
/hexa blocks toggle           — turn all block highlights on or off
```

**Toggle Block Highlights** under Options → Controls → **Hex** does the same as `/hexa blocks toggle` with one key.

Rules are stored in `config/hex/block_highlights.json` and follow your [config profile](Config-Profiles). See also
[Entity highlight](Entity-Highlight) for mobs.
