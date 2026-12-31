# Keybinds

Hex registers its keys under **Options → Controls → Key Binds**, in their own **Hex** category, so they group together
instead of scattering into Misc.

**Every key in the table below ships unbound.** Nothing is taken from you on install, and nothing fires until you have chosen a key for
it. Anything you never bind simply does nothing.

## The keys

| Key                            | What it does                                    | More                                     |
|--------------------------------|-------------------------------------------------|------------------------------------------|
| **Open Hex Config**            | Opens the settings menu                         | [Configuration](Configuration)           |
| **Open Hex Keybinds**          | Opens the Keybinds screen                       | [Keybind shortcuts](Keybind-Shortcuts)   |
| **Toggle Freecam**             | Detach / reattach the camera                    | [Freecam](Freecam)                       |
| **Hold To Adjust Sensitivity** | Hold, then scroll to change how fast you turn   | [Mouse sensitivity](Mouse-Sensitivity)   |
| **Cycle Attack Mode**          | Flip Attack/Destroy between Hold and Toggle     | [Attack mode switch](Attack-Mode-Switch) |
| **Toggle Swing For Held Item** | Add or remove the held item from the swing list | [Per-item swing](Per-Item-Swing)         |
| **Customize Hovered Item**     | Open the editor for the item under the cursor   | [Item customization](Item-Customization) |
| **Open Reminders**             | Opens the reminders list                        | [Reminders](Reminders)                   |
| **Dismiss Reminder**           | Silence whatever is firing                      | [Reminders](Reminders)                   |
| **Snooze Reminder**            | Push the firing reminder back                   | [Reminders](Reminders)                   |
| **Open Regions**               | Opens the regions list                          | [Regions](Regions)                       |
| **Region Here**                | A region centred on where you stand             | [Regions](Regions)                       |
| **Mark Region Corner**         | Set one corner, then the opposite one           | [Regions](Regions)                       |
| **Walk Region**                | Start/stop recording the outline you walk       | [Regions](Regions)                       |
| **Toggle Region Preview**      | Draw every region on the island in the world    | [Regions](Regions)                       |
| **Open Entity Highlights**     | Opens the highlight rules list                  | [Entity highlight](Entity-Highlight)     |
| **Highlight What You Look At** | A rule for the entity under your crosshair      | [Entity highlight](Entity-Highlight)     |
| **Open Block Highlights**      | Opens the block highlight rules list            | [Block highlight](Block-Highlight)       |
| **Highlight Block You Look At** | A rule for the block under your crosshair      | [Block highlight](Block-Highlight)       |
| **Toggle Block Highlights**    | Turns all block highlights on or off            | [Block highlight](Block-Highlight)       |
| **Open Block Protection**      | Opens the protected blocks list                 | [Block protection](Block-Protection)     |
| **Protect Block You Look At**  | Protects the block under your crosshair         | [Block protection](Block-Protection)     |
| **Hold To Dig Down**           | Hold to break the floor despite a ground rule   | [Block protection](Block-Protection)     |
| **Skip Suggested Scatha Tunnel** | Moves on to another suggested tunnel        | [Scatha tunnels](Scatha-Tunnels)         |
| **Open Structure Finder**      | Opens the map and list of structures found      | [Structure finder](Structure-Finder)     |
| **Toggle Hollows Map**         | Shows or hides the Crystal Hollows map          | [Structure finder](Structure-Finder)     |
| **Restart Puzzle Solver**      | Reads the puzzle room again from scratch        | [Dungeon puzzles](Dungeon-Puzzles)       |
| **Open Chat Highlights**       | Opens the chat highlight rules list             | [Chat highlight](Chat-Highlight)         |
| **Open Share To Chat**         | Opens the share to chat panel                   | [Share to chat](Share-to-Chat)           |
| **Open Notebook**              | Opens the notebook                              | [Notebook](Notebook)                     |
| **Search Your Items**          | Opens the item search                           | [Item finder](Item-Finder)               |

## Two different things called "keybinds"

This trips people up, so it is worth stating plainly:

- **Hex's own keys** — the table above. Bound in Minecraft's own Controls screen, one key each, no modifiers.
- **[Keybind shortcuts](Keybind-Shortcuts)** — a Hex *feature*, where a key combo (optionally with Ctrl/Shift/Alt) runs
  a sequence of commands or chat messages. Configured on the Hex Keybinds screen, not in Minecraft's Controls.

Hex also has [control switches](Control-Switches), which let a key combo *rebind* one of Minecraft's own controls
mid-game, and [command rings](Command-Rings), whose keys are held to show a ring of commands. Both are set on their own
screens, not in Minecraft's Controls.

One key works without being set first: the **Correction key** of [Chat corrections](Chat-Corrections), the backtick by
default. It only does anything while the chat box is open and shows a correction, and types its normal character
otherwise. Change it in the **Command Suggestions** tab of `/hexa config`.

## Choosing keys that work

- **Customize Hovered Item** fires inside Hypixel's menus, where most letters already do something to the menu. Pick a
  key you do not otherwise use in a chest — a function key or a numpad key is a safe choice. It ships unbound for this
  reason.
- **Region Here**, **Mark Region Corner** and **Walk Region** are pressed while moving around the world, so avoid
  anything near WASD that you might catch by accident.
- **Hold To Adjust Sensitivity** is *held* rather than pressed, and it is held while you are aiming — so it wants
  somewhere your hand already rests. A mouse side button or a key you can hold with the thumb beats anything you would
  have to reach for.
- **Hold To Dig Down** is held too, while you mine. Your sneak key suits it: Minecraft marks the two in yellow as a
  conflict, but both work.
- [Command ring](Command-Rings) keys are held too, while you keep moving — a key under your thumb or little finger
  (`V`, `C`, `Z`) suits them. Ctrl, Shift and Alt make a second ring on the same key.
- **Dismiss Reminder** and **Snooze Reminder** are worth binding somewhere reachable if you use reminders at all —
  otherwise the only way to silence one is `/hexa remind dismiss`.

## Keybinds and profiles

Hex's own key bindings live in Minecraft's `options.txt` like every other mod's, not in Hex's config. By default a
[config profile](Config-Profiles) does **not** carry them. Turning on **MC keys** on the Profiles screen makes profiles
carry Minecraft's key bindings too — read that section first, because it carries *every* mod's bindings, not just Hex's.
