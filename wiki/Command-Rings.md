# Command rings

Hold a key and a ring of commands appears around your crosshair. Move the mouse towards the one you want and let go of
the key: it runs. Warps, storage, your pets menu, a party command you type ten times a session — each is one flick
away, without opening chat or remembering which key does what.

The camera stays still while the ring is open and you can keep walking with WASD. The mouse moves a small pointer out
from the centre instead, and the slice it points at lights up and is named in the middle of the ring.

Open the ring list from the **Command Rings** tab of `/hexa config`, or with `/hexa ring`.

## Making your first ring

1. Run `/hexa ring` and press **Add warps ring**. You get a ring of Skyblock warps — Hub, Island, Garden, Barn, Forge
   and Dungeon Hub — to try out or change.
2. In the ring editor, click **Key** and press the key you want to hold. A key you can hold with your thumb or little
   finger works best — see [Choosing a key](#choosing-a-key).
3. Close the screens, hold the key, flick towards **Hub** and let go.

**Add ring** makes an empty ring instead. Add slices to it with **Add slice**.

## Using a ring

| Do this                                                   | And                                                   |
|-----------------------------------------------------------|-------------------------------------------------------|
| Hold the key, move towards a slice, let go                | That slice runs                                       |
| Let go with the pointer in the middle                     | Nothing runs — the ring just closes                   |
| Tap the key quickly, without moving the mouse             | The slice you last chose on that ring runs again      |
| Rest the pointer on a sub-ring slice                      | That ring opens in its place, starting with **Back**  |
| Rest the pointer on **Back**                              | The previous ring comes back                          |
| Open a menu, chat or the pause screen                     | The ring closes without running anything              |

You only need the direction, not the distance: with four slices, anything roughly upwards picks the top one.

A tap never shows the ring, so it costs nothing to keep a favourite one tap away. Tap to repeat remembers the last
slice for each ring until you close the game.

## Slices

Each ring holds up to 12 slices, arranged clockwise from the top in the order the ring editor lists them. Use
**Earlier** and **Later** in the slice editor to move one round the ring.

| Setting             | What it does                                                                                         |
|---------------------|------------------------------------------------------------------------------------------------------|
| **Label**           | What the slice says. Blank shows its first command instead                                           |
| **Icon**            | An item drawn on the slice, from the [item picker](Item-Picker). Skyblock items work too              |
| **Does**            | **Run commands**, or **Open a ring**                                                                 |
| **Commands (n)…**   | The commands and chat lines to run, each with its own delay — the same editor as [Keybind shortcuts](Keybind-Shortcuts) |
| **Ring to open**    | For **Open a ring**: the ring this slice opens. Tab completes ring names                             |
| **Colour**          | The slice's own fill, through the [colour picker](Colour-Picker). **None** uses the ring background  |
| **Only in**         | Islands or areas from the [location picker](Location-Picker). The slice is hidden anywhere else       |

A line starting with `/` is sent as a command; anything else is sent as chat. Delays are in ticks (20 ticks = 1
second), counted from the step before.

### Sub-rings

A slice set to **Open a ring** opens another of your rings in place while you keep holding the key. Use it like a
folder: one key for a "Menus" ring whose slices open "Warps", "Storage" and "Party". A ring with no key of its own can
still be opened this way, so folders do not use up keys.

### Slices for one place

**Only in** lets one ring change with where you are. Choose the Garden for your pest and composter commands, and the Dwarven
Mines and Crystal Hollows for your forge and commission ones, and each shows up only where it is useful. The ring looks at
where you are every time it opens.

## Tab settings

| Setting             | Default        | What it does                                                                  |
|---------------------|----------------|-------------------------------------------------------------------------------|
| **Enabled**         | on             | Master switch. Off makes ring keys do nothing but keeps your rings            |
| **Rings…**          | —              | Opens the ring list                                                           |
| **Size**            | 90             | The ring's outer radius, in GUI pixels                                        |
| **Background**      | dark, see-through | The colour of a slice with no colour of its own. Chroma works              |
| **Highlight**       | blue, see-through | The colour of the slice under the pointer. Chroma works                    |
| **Show labels**     | on             | Write each slice's name on the ring when it has no icon                       |
| **Tap to repeat**   | on             | See above                                                                     |
| **Sub-ring delay**  | 350 ms         | How long the pointer rests on a sub-ring slice or **Back** before it opens    |
| **Hover sound**     | a soft click   | Played as the pointer moves onto a slice, through the [sound picker](Sound-Picker) |
| **Run sound**       | a pling        | Played when a slice runs                                                      |

## Choosing a key

A ring key is *held*, so it wants somewhere your hand already rests: a mouse side button cannot be used, but a key
under your thumb or little finger — `V`, `C`, `Z`, Caps Lock — works well. Ctrl, Shift and Alt can be added for a
second ring on the same key: `R` and `Shift + R` are two different rings.

Ring keys are set per ring in the ring editor, not in Minecraft's Controls screen, because you can make as many rings as
you like. The key still does whatever Minecraft has bound to it, so pick one that is otherwise unused.

## Good to know

- F1 hides the ring like the rest of the HUD, but the ring still works.
- Clicking while a ring is open still attacks or uses as normal.
- Commands are sent by your client, exactly as if you had typed them. Hex never runs anything on the server's behalf.

## Commands

```
/hexa ring        — open the ring list
/hexa ring list   — every ring, its key, how many slices it has, and whether it is on
```

Rings are stored in `config/hex/command_rings.json` and follow your [config profile](Config-Profiles).
