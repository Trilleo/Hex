# Item picker

Every item in Hex is chosen on one screen, as every colour is on the [colour picker](Colour-Picker) and every sound on the
[sound picker](Sound-Picker). A setting that holds an item shows the item's icon and a button with its name. Click it and
the picker opens.

You will find it in:

| Setting                                                                | One copy? | Minecraft items? |
|------------------------------------------------------------------------|-----------|------------------|
| [Per-item swing](Per-Item-Swing) → **Choose items…**                   | yes       | no               |
| [Reminders](Reminders) → **Holding an item**, and that condition       | yes       | yes              |
| [Block protection](Block-Protection) → **Only while holding**          | yes       | yes              |
| [Item customization](Item-Customization) → **Choose an item…**         | only      | no               |
| The icon of a [note](Notebook) or a [ring slice](Command-Rings)        | no        | yes              |

## What an item setting can be

| Choice               | What it means                                                                                     |
|----------------------|---------------------------------------------------------------------------------------------------|
| **An item**          | Every copy of a Skyblock item, however it is reforged or upgraded, and the ones you get later     |
| **One of your own**  | One single copy, told apart by its UUID. A second Hyperion is not it                              |
| **A Minecraft item** | Anything that is this item underneath, such as every diamond hoe                                  |
| **No item**          | Offered where a setting works without one                                                         |

## Finding an item

Type a name, an ID, or initials such as `aotv`. The words can be in any order, and small typos are forgiven. Your own items
that match are listed first, under **Your items**, also by what they are called: `heroic` finds what you have reforged to
Heroic.

The list on the left narrows it down:

- **Recent** has what you chose last, in any setting.
- **Your items** has everything Hex knows you own.
- **Weapons**, **Tools**, **Armor**, **Accessories**, **Pets**, **Books** and **Other items** go by what the item is.
- **Minecraft** has the game's own items, in settings that take them.
- **Chosen** has what the setting holds now, in settings that take more than one.

Hover an item's icon or name for its tooltip.

## Choosing one of your own

Items you own say how many there are on the right, such as **2 of yours ▶**. Click that, and each of them is listed right
below with its name, its upgrades and the place it is in. Choose one, and the setting is about that copy and no other. It
stays the same copy when you rename, reforge or upgrade it.

Only items that don't stack have a UUID, so only those can be told apart.

What you own comes from the [item finder](Item-Finder), which remembers what is in the containers you open. What you carry is
always there, even with the item finder off.

**Held item** chooses what is in your main hand: that one copy, or with **Shift** every copy of it.

## An item that isn't listed

Type its Skyblock ID and choose **Use "…"** at the end of the list. That also works without the
[live Skyblock data](Live-Skyblock-Data), which is where the list of all items comes from. `PET`, `ENCHANTED_BOOK`, `RUNE`,
`POTION` and `ATTRIBUTE_SHARD` stand for every pet, every enchanted book and so on.

## Mouse and keys

| Do this                          | And                                                                   |
|----------------------------------|-----------------------------------------------------------------------|
| Click an item                    | It is chosen. Where a setting takes more than one, a second click removes it |
| Double-click                     | Chooses it and closes the picker, where a setting takes only one      |
| **↑** / **↓**                    | Go through the list while you type                                    |
| **Enter**                        | Chooses the marked item, and closes the picker where a setting takes only one |
| **→** at the end of your text    | Shows your copies of the marked item, or hides them                   |
| **Ctrl+Enter** (**⌘+Enter**)     | The same as **Done**                                                  |
| **Esc**                          | The same as **Cancel**: the setting stays as it was                   |

## See also

- [Location picker](Location-Picker): the same for islands and areas
- [Item finder](Item-Finder): where your items are
- [Live Skyblock data](Live-Skyblock-Data): where the list of items comes from
- [Config files](Config-Files): where `pickers.json` lives
