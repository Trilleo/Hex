# Crafting helper

Look up any item in Skyblock and see how to get it: the recipe, everything that goes into it, how much of that you
already have, and which chest, backpack or sack it is in.

## Opening it

- In the [item finder](Item-Finder), press **Recipe** on an item you don't have, or **⚒** on one you do
- `/hexa craft <item>`, by name, Skyblock ID or initials such as `aotv`
- `/hexa craft` goes back to the craft you looked at last, which is the quickest way back after fetching something

## What it shows

On the left is the recipe, and what you need to have unlocked for it. If there are several recipes, the arrows beside it
switch between them. It covers:

- Crafting recipes
- The Forge, with how long it takes
- Pet upgrades at Kat, with the cost and the time
- Trades, and what NPCs sell

On the right is everything the recipe takes, how many of it you have, and where:

| Count  | Means                                                         |
|--------|---------------------------------------------------------------|
| Green  | You have it                                                   |
| Yellow | You don't have it, but you have what it is made of            |
| Red    | Something is missing                                          |
| Gold   | Coins, bits and the like. Hex doesn't know how many you have  |

**+** unfolds an ingredient into what it is made of in turn, down to the raw materials. Set how many you want at the top
right. **Show Totals** adds it all up instead: what is still missing, what you have to pay, and what you already have.

Hex counts every item once. Enchanted Coal that goes into one part of the recipe is not counted again for another, and
what a recipe makes too much of is used for the next part. Storage blocks are only taken apart if you have some.

Click an ingredient to see how to get that one. **Escape** goes back.

## Getting the materials

- **Take** gets exactly the missing amount out of your sacks with `/getfromsacks`, or as many as fit
- **Open** and **Show** take you to the ender chest page, backpack or chest, as in the item finder
- **Open Recipe** opens Hypixel's own recipe menu with `/viewrecipe`, where you can craft with Supercraft

Every button sends one command, and nothing is crafted by itself. When everything is in your inventory, sacks, ender
chest and backpacks, the bottom line says that Supercraft can reach all of it. Supercraft itself needs a rank.

## Upgraded items

A recipe takes an item however it has been reforged, starred, enchanted or recombobulated, so a Fabled Necron's Blade
counts as a Necron's Blade. Pets, enchanted books, runes, potions and attribute shards are told apart by their kind and
level.

If you have several copies, Hex counts the plainest one first. **⚠** warns you before a good one is used up:

- **You only have an upgraded copy.** Hover the row to see what is on it. Hypixel's menu shows what carries over.
- **Supercraft might take the wrong copy.** It picks one at random when you have several, so put the good one away first.

## Limitations

- The amounts are the item finder's, so a container has to be opened once before its items count.
- Recipes come from the [live Skyblock data](Live-Skyblock-Data). Without a download there are none, and a brand-new
  item can take a few days to appear.
- Drops and rewards have no recipe. Those items have a **Wiki** button when a wiki page is known.
- Some icons are part of Hypixel's resource pack. Without it, those items look like the Minecraft item they are made from.
- Hex can't see whether you have unlocked a recipe, or how many coins you have.

## Commands

| Command               | What it does                                          |
|-----------------------|-------------------------------------------------------|
| `/hexa craft <item>`  | Show how to get an item. Tab completes the name       |
| `/hexa craft`         | Go back to the craft you looked at last               |
