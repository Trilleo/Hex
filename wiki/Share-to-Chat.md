# Share to chat

Tell your party, guild or a friend where you are without typing it out: tick what to share, pick a channel, press
**Send**.

## Opening the panel

- **The inventory button.** Open your inventory and press the small **✉** in its top-right corner, above the crafting
  output. Closing the panel takes you back to the inventory.
- **`/hexa share`** from chat.
- **Open Share To Chat**, a key you bind under Options → Controls → **Hex**. It ships unbound, like every Hex key.

The button is on your own inventory only, never on chests or Hypixel menus: opening another screen there would close the
menu on the server.

## What you can share

| Item              | Example in the message               |
|-------------------|--------------------------------------|
| **Coordinates**   | `x: 12, y: 70, z: -34`               |
| **Island & area** | `Location: Hub (Village)`            |
| **Server**        | `Server: m12AB`                      |
| **Held item**     | `Holding: 64x Enchanted Diamond`     |
| **Skyblock date** | `Date: Late Summer 14th, 3:40am`     |

Ticked items are joined with ` | `, always in the order above. An item with nothing to show right now — no scoreboard
yet, an empty hand — is **greyed out** and left out of the message. Hover an item to see exactly what it would add.

The labels (`Location:`, `Holding:`) follow your game language. Island names, server ids and the Skyblock date are
Hypixel's own English text, as your scoreboard shows them.

## Channels

Click the channel button to cycle through them:

| Channel             | Sent as              |
|---------------------|----------------------|
| **All**             | `/ac <message>`      |
| **Party**           | `/pc <message>`      |
| **Guild**           | `/gc <message>`      |
| **Officer**         | `/oc <message>`      |
| **Co-op**           | `/cc <message>`      |
| **Private message** | `/msg <name> <message>` |

Every channel is a command, **All** included, so the message goes where you chose even if `/chat` has you set to party.
Private message asks for a player name; **Send** stays greyed out until it is a valid one.

## Sending

The **preview** shows the exact command, with a counter against Hypixel's **256-character** limit. A longer message is
cut to fit rather than refused by the server.

- **Send** — sends it now and closes the panel.
- **Edit in chat** — opens the chat box with the command typed in, so you can add a word before pressing Enter.
- **Copy** — copies the message without the channel command, for Discord or a [note](Notebook).

The panel **remembers** what you ticked, the channel and the player name, so the next share is one click.

## Settings

The **Share to Chat** tab of `/hexa config`:

| Setting               | What it does                                             |
|-----------------------|----------------------------------------------------------|
| **Enabled**           | Switches off the button, the key and `/hexa share`        |
| **Inventory button**  | Hides just the ✉ button; the key and command still work  |
| **Open share panel…** | Opens the panel from the menu                            |

Everything is saved in `config/hex/chat_share.json` and follows [config profiles](Config-Profiles).
