# Block protection

Choose block types you never want to break by accident, and Hex refuses to start breaking them — whether you click one
or your crosshair slides onto one while you hold attack. Melon stems while farming melons, the chest beside your
minion, farmland under your crops: they stay put however wild the swing.

Lock-on mining goes further without any list: once you start mining one kind of block, holding attack breaks only
that kind until you let go.

Open the list from the **Block Protection** tab of `/hexa config`, with `/hexa protect edit`, or by binding **Open
Block Protection** under Options → Controls → **Hex**.

## Making a rule

| Do this                                          | And                                                         |
|--------------------------------------------------|-------------------------------------------------------------|
| Look at a block, press **Add this** in the list  | A rule for that block, named after it, opens for editing    |
| Look at a block, run `/hexa protect add [name]`  | The same, from chat                                         |
| Bind **Protect Block You Look At**               | The same, in one key                                        |
| Press **Presets…** and click one                 | A ready-made rule is copied into your list                  |
| Run `/hexa protect preset <name>`                | The same, from chat — Tab completes the preset names        |
| Press **Add empty**                              | A blank rule, for when you know which blocks you want       |

A rule made from a block you are looking at starts on the island you are standing on; clear the **Island** field to
protect the block everywhere. If a rule already has that block, Hex opens that rule instead of making a second one.

The presets are **Crop stems** (melon and pumpkin stems, attached or not), **Farmland**, and **Storage** (chests,
trapped chests, barrels, ender chests, hoppers).

## Settings per rule

| Setting                | What it does                                                                                 |
|------------------------|----------------------------------------------------------------------------------------------|
| **Blocks (n)…**        | Opens the block picker — the same one [Block highlight](Block-Highlight) uses. Search, click to add or remove |
| **Island**             | The islands the rule works on, separated by commas. Blank means everywhere. Tab completes    |
| **Only while holding** | Item IDs, separated by commas. The rule only protects while your main hand holds one of them. Blank means whatever you hold |

**Only while holding** takes Skyblock item IDs like `MELON_DICER`, and Minecraft IDs like `minecraft:diamond_hoe` for
vanilla items. The **Add held item** button in the rule editor adds whatever is in your hand, so you never have to type
an ID; if you do, it completes as you type. Use it to protect stems only while farming with your melon tool and leave
them breakable otherwise.

The editor's **Add this block** adds the block under your crosshair to the rule without leaving the screen.

## Lock-on mining

Turn on **Lock-on mining** in the tab. The first block you start breaking after pressing attack decides the kind of
block this press may break; every other kind is refused until you release attack.

Some blocks count as one kind, so lock-on does not get in the way of mining a mixed vein:

- Mithril's six blocks (grey and light blue wool, cyan terracotta, the three prismarines)
- each gemstone's stained glass and its pane
- each ore and its deepslate form (and its storage block)
- the other mining blocks from [Block highlight](Block-Highlight)'s presets — Titanium, Glacite, Umber, Tungsten

With [live Skyblock data](Live-Skyblock-Data) this goes by the island you are on: grey wool is Mithril in the Dwarven
Mines and Hard Stone in the Crystal Hollows, where it mines together with stone.

Every other block is its own kind. Lock-on works with Minecraft's **Toggle** attack mode too: it releases when you
toggle attack off.

## Tab settings

| Setting                  | Default | What it does                                                         |
|--------------------------|---------|----------------------------------------------------------------------|
| **Enabled**              | on      | Master switch. Off breaks everything normally but keeps your rules   |
| **Protected blocks…**    | —       | Opens the rule list                                                  |
| **Presets…**             | —       | Opens the presets screen                                             |
| **Lock-on mining**       | off     | See above                                                            |
| **Skyblock only**        | off     | Protect nothing unless the scoreboard looks like Skyblock's          |

## Good to know

- A refused break is silent: the block simply does not start breaking. Turn the rule off (✔/✖ in the list) or the
  whole tab off when you do want to break it.
- Only *breaking* is stopped. Right-clicking, placing blocks and hitting mobs are untouched.
- It all happens on your client: Hex never sends the start-breaking packet, so the server never sees an attempt.

## Commands

```
/hexa protect add [name]      — protect the block under your crosshair, then open the rule
/hexa protect preset <name>   — add a ready-made rule: stems, farmland or storage
/hexa protect presets         — open the presets screen
/hexa protect list            — every rule, and whether lock-on mining is on
/hexa protect edit            — open the rules list
```

Rules are stored in `config/hex/block_protection.json` and follow your [config profile](Config-Profiles).
