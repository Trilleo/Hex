# Block protection

Choose block types you never want to break by accident, and Hex refuses to start breaking them — whether you click one
or your crosshair slides onto one while you hold attack. Melon stems while farming melons, the chest beside your
minion, farmland under your crops: they stay put however wild the swing.

A rule can also protect [the ground below your feet](#ground-protection), so that powder grinding in the Crystal Hollows
leaves no holes in your path.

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

A rule made from a block you are looking at starts on the island you are standing on; set **Location** to
**Anywhere** to protect the block everywhere. If a rule already has that block, Hex opens that rule instead of making a second one.

The presets are **Crop stems** (melon and pumpkin stems, attached or not), **Farmland**, **Storage** (chests, trapped
chests, barrels, ender chests, hoppers), and [**Ground**](#ground-protection) (every block below your feet, in the Crystal
Hollows).

## Settings per rule

| Setting                | What it does                                                                                 |
|------------------------|----------------------------------------------------------------------------------------------|
| **Blocks (n)…**        | Opens the block picker — the same one [Block highlight](Block-Highlight) uses. Search, click to add or remove |
| **Only below your feet** | The rule only protects blocks lower than your feet. With no blocks chosen, that is every block down there. Off by default |
| **Location**           | The islands or areas the rule protects in, from the [location picker](Location-Picker)       |
| **Only while holding** | The rule only protects while your main hand holds one of these items. With none, it protects whatever you hold |

**Only while holding** opens the [item picker](Item-Picker). Choose every copy of an item, one copy of yours, or a Minecraft
item such as any diamond hoe. The **Add held item** button in the rule editor adds whatever is in your hand. Use it to
protect stems only while farming with your melon tool and leave them breakable otherwise.

The editor's **Add this block** adds the block under your crosshair to the rule without leaving the screen.

## Ground protection

When you grind powder, you tunnel through Hard Stone and open the treasure chests that turn up. A block you break in the
Crystal Hollows stays broken, so one swing at the floor leaves a hole to fall into.

Add the **Ground** preset, from **Presets…** or with `/hexa protect preset ground`, and you cannot break any block lower
than your feet:

- That covers the block you stand on and the floor further ahead. Blocks level with your feet and above break as usual.
- On a slab or another low block, the block you stand on is protected and the full block beside it is not.
- If you step up onto a block you are already breaking, Hex stops breaking it.

The preset works in the Crystal Hollows only. Edit the rule to change its **Location**, to protect only some blocks, or to
have it work only while you hold your drill.

### Digging down

Bind **Hold To Dig Down** under Options → Controls → **Hex** and hold it: the floor breaks normally until you let go. It
ships unbound. It can share a key with **Sneak**, so that sneaking lets you dig down; Minecraft marks the two in yellow as
a conflict, but both work.

The key lifts only rules with **Only below your feet**. Your other rules and lock-on mining still apply. Without a key,
switch the rule off with ✔/✖ in the list.

> **Mining Spread and Pickobulus are not covered.** Hex can only stop breaks you start yourself, and these break blocks
> for you. Mining Spread leaves the blocks beneath your feet alone as long as you are not looking downwards, so keep your
> crosshair level or higher where you can.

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
/hexa protect preset <name>   — add a ready-made rule: stems, farmland, storage or ground
/hexa protect presets         — open the presets screen
/hexa protect list            — every rule, and whether lock-on mining is on
/hexa protect edit            — open the rules list
```

Rules are stored in `config/hex/block_protection.json` and follow your [config profile](Config-Profiles).
