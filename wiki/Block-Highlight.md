# Block highlight

Pick the block types you are looking for and every one of them in the loaded world gets a coloured box around it — a
Mithril vein, a gemstone pocket or a treasure chest stands out from across a cave. One rule can name as many block
types as you like, so Mithril's six different blocks are one rule in one colour.

Open the list from the **Block Highlight** tab of `/hexa config`, with `/hexa blocks edit`, or by binding **Open Block
Highlights** under Options → Controls → **Hex**.

## Making one

| Do this                                           | And                                                         |
|---------------------------------------------------|-------------------------------------------------------------|
| Look at a block, press **Add this** in the list   | A rule for that block, named after it, opens for editing    |
| Look at a block, run `/hexa blocks add [name]`    | The same, from chat                                         |
| Bind **Highlight Block You Look At**              | The same, in one key                                        |
| Press **Presets…** and click one                  | A ready-made rule is copied into your list                  |
| Run `/hexa blocks preset <name>`                  | The same, from chat — Tab completes the preset names        |
| Press **Add empty**                               | A blank rule, for when you know which blocks you want       |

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

| Group     | Presets                                                                                       |
|-----------|-----------------------------------------------------------------------------------------------|
| Mining    | Mithril, Titanium, Glacite, Umber, Tungsten, Treasure chests                                  |
| Gemstones | Ruby, Amber, Sapphire, Jade, Amethyst, Topaz, Jasper, Opal, Onyx, Aquamarine, Citrine, Peridot |
| Ores      | Diamond, Emerald, Gold, Iron, Lapis lazuli, Redstone, Coal, Ancient debris                    |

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
| **Range**                     | How far away a block is still outlined, 8 to 192 blocks                             |
| **See through walls (X-ray)** | Off by default — see below                                                          |

The list shows each rule's colour swatch and how many of its blocks are in range right now (**×12**), which is the
quickest way to check a rule works.

## Visible blocks only

By default a block is outlined only when at least one of its faces is open — next to air, water, glass, a slab or
anything else you can see past — and its box is hidden behind terrain exactly like the block. A vein buried in stone is
not outlined, and a buried cluster of gemstone glass stays buried even though glass is see-through. Nothing appears that
you could not already see; the feature only makes it easier to notice.

**See through walls (X-ray)** turns both of those off: hidden blocks count, and boxes draw on top of everything. That is
X-ray. **Hypixel's rules forbid it and you can be banned for it**, so leave it off on Hypixel.

## Tab settings

| Setting                | Default | What it does                                                                     |
|------------------------|---------|----------------------------------------------------------------------------------|
| **Enabled**            | on      | Master switch. Off hides every box but keeps your rules                          |
| **Default colour**     | cyan    | Used by a rule with no colour of its own. Chroma works here too                  |
| **Fill opacity**       | 20%     | How solid the inside of each box is. 0% draws the edges only                     |
| **Outline width**      | 2.0     | How thick the edges are                                                          |
| **Most drawn at once** | 512     | Only the nearest this many blocks get a box. Everything is still found and counted |
| **Chroma speed**       | —       | One trip through the rainbow, shared by every chroma rule                        |
| **Skyblock only**      | off     | Ignore every rule unless the scoreboard looks like Skyblock's                    |

## Limits

- Only loaded chunks can be searched, so nothing past your render distance is found — a bigger **Range** than that
  shows nothing more.
- A chunk with more than 1024 matching blocks keeps only the first 1024. The list says so when it happens; it means a
  rule is catching a very common block.
- When two rules name the same block, the rule higher in the list wins it.

## Commands

```
/hexa blocks add [name]       — a rule for the block under your crosshair, then opens it
/hexa blocks preset <name>    — add a ready-made rule, e.g. mithril or ruby
/hexa blocks presets          — open the presets screen
/hexa blocks list             — every rule, and how many of its blocks are in range
/hexa blocks edit             — open the rules list
```

Rules are stored in `config/hex/block_highlights.json` and follow your [config profile](Config-Profiles). See also
[Entity highlight](Entity-Highlight) for mobs.
