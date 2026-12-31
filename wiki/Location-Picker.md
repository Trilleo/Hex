# Location picker

Every place in Hex is chosen on one screen. A setting that holds a place shows a button with its name. Click it and the
picker opens with every island in Skyblock and the areas on each.

You will find it in:

| Setting                                                                            | More than one? | Areas? |
|------------------------------------------------------------------------------------|----------------|--------|
| [Reminders](Reminders) → **Arriving at** / **Leaving location**, and those conditions | yes          | yes    |
| [Entity highlight](Entity-Highlight), [Block highlight](Block-Highlight), [Block protection](Block-Protection) and [Chat highlight](Chat-Highlight) → **Location** | yes | yes |
| [Command rings](Command-Rings) → **Only in**                                       | yes            | yes    |
| [Config profiles](Config-Profiles) → **a Skyblock island**                         | yes            | no     |
| [Regions](Regions) → **Island**                                                    | no             | no     |

## Islands and areas

An **island** is the whole place: the Hub, the Dwarven Mines, your Garden. An **area** is a part of it, by the name on your
scoreboard: the Village on the Hub, or the Royal Mines in the Dwarven Mines.

- Click an island to choose all of it.
- Click **29 areas ▶** on the right to see its areas right below it, and choose one of those instead. Click it again to
  hide them.
- Where a setting takes more than one place, choose as many as you like. It then applies in any of them.
- **Anywhere** takes every place out again, so the setting applies everywhere.

## Finding a place

Type part of a name. Islands and areas are searched together, `royal` finds the Royal Mines, and small typos are forgiven.
Islands are also found by the names they used to have, such as Galatea for the Moonglade Marsh.

The list on the left has **Where I am**, with the areas of the island you are on, **Recent** with the places you chose last,
and **Chosen** with what the setting holds now. The button **Where I am** chooses the island you are on, or with **Shift** only
the area you are in.

**Enter**, the arrow keys, **Ctrl+Enter** and **Esc** work as in the [item picker](Item-Picker).

## When Hypixel renames an island

Your settings go on working. Hex knows which names belong to one island, so a rule made for Galatea applies in the
Moonglade Marsh, and shows the new name.

## A place that isn't listed

The islands and areas come from the [live Skyblock data](Live-Skyblock-Data). Without it Hex still knows every island, but only
the areas you have been to: each new one is remembered as you walk into it.

You can also type the name, as your scoreboard has it, and choose **Use "…"** at the end of the list. Write `hub/village` for one
area of an island. Names are in English, because that is what Hypixel sends.

## Limits

- Areas are read from your scoreboard, so a setting for one takes effect a moment after you walk in.
- Areas are as large as Hypixel made them. For a place of your own, draw a [region](Regions).

## See also

- [Item picker](Item-Picker): the same for items
- [Regions](Regions): places you draw yourself
- [Config files](Config-Files): where `pickers.json` lives
