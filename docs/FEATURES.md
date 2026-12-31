# Features

Every feature Hex ships, and how to use it. This is the reference the README's feature list points at — see the
[change log](../CHANGELOG.md) for what changed in each release.

*Hex is in early development — more features will be added here as they land.*

## Config menu

A single, categorized menu for the mod's settings. Open it with `/hexa config`, with the small **□** button next to
**Done** on Minecraft's Options screen, or with a rebindable keybind under Options → Controls → **Hex**. Each feature
has its own tab, a search box filters settings across all of them at once, every row has a reset button, and a button
links straight to the Keybinds screen. Settings apply as you change them, so you can drag a slider and watch the result.

The tabs are sorted into groups down the left side:

- **General** — Privacy, Skyblock Data, trilleo.net Sync, Updates
- **Controls** — Keybinds, Command Rings, Freecam, Sensitivity
- **Items** — Hand, Item Customization, Item Finder
- **World** — Regions, Entity Highlight, Block Highlight, Block Protection, World Cache
- **Dungeons & Mining** — Scatha Tunnels, Structure Finder, Dungeon Puzzles
- **Chat** — Share to Chat, Command Suggestions, Chat Highlight
- **Alerts & Notes** — Sounds, Titles, Reminders, Notebook

Click a group to see its tabs. One group is open at a time, so the list stays short; click the open one to close it. If
the window is still too short, scroll the wheel over the list. Search results say which group and tab each setting is
on, such as **World › Regions**.

The **□** button is on the Options screen wherever you open it from — the pause menu or the title screen. From the title
screen it is the only way in, since the command needs a chat box and the keybind needs a world.

If you have [Mod Menu](https://modrinth.com/mod/modmenu) installed, its settings button on Hex's entry in the mod list
opens the same menu, and closing it takes you back to the mod list. Mod Menu is entirely optional — Hex does not require
it, does not bundle it, and behaves the same whether or not it is there.

**Reset tab** in the footer restores everything on the current tab to its defaults, including that feature's own on/off
switch. It asks first, and it only changes your live settings — your saved profile is untouched, so **Discard** on the
Profiles screen brings them back.

Settings live as plain JSON under `config/hex/` and can be edited by hand with the game closed. **A file Hex cannot read
is kept rather than thrown away**: it is renamed to `<name>.json.broken` and that config starts from its defaults for
the session, so a typo — or a file written by a build that stored something differently — costs you those settings until
you fix it rather than costing you the rules, regions or reminders inside.

## Colour picker

Every colour in Hex is chosen the same way. Any setting that holds a colour shows the value as text with a **swatch**
beside it; click the swatch and the colour picker opens.

It offers four ways to reach a colour, because people arrive knowing different things:

- The **square** picks saturation and brightness by eye, and the **bar** under it picks the hue.
- The **#RRGGBB** field takes a colour copied from somewhere else. `#` is optional and case does not matter.
- The **R**, **G** and **B** fields take one written down as numbers, `0`–`255` each.
- The **swatches** are the colours worth having a name for.

There are three rows of swatches:

- **Minecraft colours** — the sixteen `&0`–`&f` colours, named. Hypixel writes every rarity, stat and broadcast in one
  of them, so "the same gold the legendary items use" is a click rather than a look-up.
- **Presets** — a dozen colours Minecraft has no code for: orange, amber, lime, mint, teal, sky, violet, magenta, pink,
  coral, crimson and slate.
- **Recent** — the last twelve colours you picked *anywhere in the mod*. This is the row that makes two features match:
  a colour chosen for a region is one click away when a highlight needs the same one. The **×** at the end of the row
  forgets them all.

**Copy** puts the current colour on the clipboard and **Paste** reads one back, accepting `#RRGGBB`, `RRGGBB` and
`0xRRGGBB`.

The picker applies as you drag, exactly as a settings row does, so a region box or the reminder panel behind it
recolours while you choose. **Done** keeps the colour and remembers it; **Cancel**, Escape, or closing the screen any
other way puts the original back.

### Chroma

Where a colour is allowed to move, the picker has a **Chroma** button. Chroma is not a colour but a mode — it flows
through the rainbow — and it lives in the same setting as a colour because it answers the same question. It is available
for:

- item names, and chat highlights ([chroma text](#chroma-text));
- the [entity highlight](#entity-highlight) glow outline;
- [block highlight](#block-highlight) boxes, outlines and dots;
- [region](#regions) boxes;
- the [reminder](#reminders) panel's background, text and flash colours;
- alert [titles](#titles), both lines.

Each of those tabs has its own **Chroma speed** slider.

### None

Settings where "leave it alone" is a real answer — an item's name colour and dye, a note's colour — also have a **None**
button, which clears the colour rather than replacing it with another one.

### Transparency

A few settings carry transparency as well as a colour, written `#AARRGGBB` with the opacity first: region boxes, and the
reminder panel's colours. There is no transparency slider — type the value in the hex field, or leave it alone and it is
carried through everything else you change. A chroma region or panel takes the stock transparency for that setting,
since a flowing colour has none of its own.

## Sound picker

Every sound in Hex is chosen the same way, exactly as every colour is. Any setting that holds a sound shows a **▶**
preview button and a button naming the current choice; click the name and the sound picker opens.

- **Browse or search every sound the game has**, including any another mod added. The filter button narrows the list to
  one kind — `block`, `entity`, `ui`, `music` and so on — or to your own sequences.
- **Search understands sound ids.** Nobody types `minecraft:`, so a search matches the part after the colon first:
  `note_block.pl` finds the pling.
- **Every row plays.** Press **▶** on a row to hear it without choosing it; choosing one plays it too.
- **Pitch** and **Volume** are on the same screen, so nudging a pitch and hearing the result is one action rather than
  two rows apart.
- **Sequences…** goes straight to the [sound sequence](#sound-sequences) library and back, keeping your choice while you
  are away.
- **None** is offered where making no sound is a real answer — a title that only appears, or a feedback click you would
  rather not hear.

**Done** keeps what you chose. **Cancel**, Escape, or closing the screen any other way leaves the setting exactly as it
was.

If a setting names a sound this client does not have, or a sequence that has since been deleted, the row says so
underneath and the mod falls back to a plain click rather than going silent — a missed alert is a worse failure than a
wrong one.

## Item picker

Every item in Hex is chosen the same way. A setting that holds an item shows its icon and a button with its name. Click it
and the item picker opens, with every item in Skyblock.

- **Search** by name, ID or initials such as `aotv`, with the words in any order. Small typos are forgiven.
- **Your own items come first**, and are also found by what they are called, such as `heroic`.
- **Choose one copy.** Items you own say **2 of yours ▶**. Click that to see each of them right below, with its upgrades and
  where it is, and choose the one you mean. The setting is then about that copy only, by its UUID, and stays so when you
  reforge or upgrade it. Only items that don't stack have a UUID.
- **Filters** on the left: what you chose recently, your items, weapons, tools, armor, accessories, pets, books, and
  Minecraft's own items in settings that take them.
- **Held item** chooses what is in your main hand: that copy, or every copy of it with **Shift**.
- **An item that isn't listed** can be chosen by typing its ID and pressing **Use "…"**. `PET` or `ENCHANTED_BOOK` stand for all
  of them.

The arrow keys go through the list while you type, **Enter** chooses, **→** shows your copies, and **Ctrl+Enter** is the same as
**Done**. **Cancel** or Escape leaves the setting as it was.

The items come from the [live Skyblock data](#live-skyblock-data), and what you own from the [item finder](#item-finder). With
the item finder off, only what you carry is known.

It is used by [per-item swing](#per-item-swing), [reminders](#reminders), [block protection](#block-protection), [item
customization](#item-customization), and for the icons in the [notebook](#notebook) and on [command rings](#command-rings).

## Location picker

Every place in Hex is chosen the same way, too. The location picker has all of Skyblock's islands and the areas on them.

- **An island** is the whole place, such as the Hub. **29 areas ▶** shows its areas right below it, such as the Village, to
  choose one of those instead. [Regions](#regions) and [profiles](#switching-automatically) take whole islands only.
- **Several places** can be chosen in every setting but a region's island. The setting then applies in any of them.
- **Anywhere** makes the setting apply everywhere.
- **Where I am** chooses the island you are on, or only the area you are in with **Shift**.
- **Search** finds islands and areas together, and islands by the names they used to have.

When Hypixel renames an island, your settings go on working. One made for Galatea applies in the Moonglade Marsh.

The list comes from the [live Skyblock data](#live-skyblock-data). Without it Hex knows every island and the areas you have
been to. For any other place, type its name as your scoreboard has it and press **Use "…"**, with `hub/village` for one area.

Areas are read from the scoreboard, so a setting for one takes effect a moment after you walk in.

## Sound sequences

A sequence is a sound made of several of the game's sounds, with an order and a delay: four insistent notes, a rising
chime, a two-note coin flick. Anywhere Hex can play a sound it can play a sequence instead, so a reminder, a region, an
entity highlight, a block highlight, a chat highlight, a title, or one of the mod's own feedback clicks can be a phrase
rather than a beep.

Open them from the **Sounds** tab of the config menu with **Sound sequences**, or from the **Sequences…** button in the
sound picker. **Add** builds one from scratch; **Presets** offers five ready-made ones.

### The editor

The editor is a timeline. A ruler runs along the top, eight tracks sit under it, and each sound in the sequence is a
**clip** placed where its time puts it.

- **Drag a clip** sideways to change when it plays, or up and down to move it to another track. Tracks are only a way of
  arranging the picture — two sounds at the same moment play together whichever tracks they are on.
- **Drag on empty space** to select several clips at once, or **Ctrl+click** to add one to the selection. Everything
  selected moves together.
- **Drag on the ruler** to move the playhead. **Play** starts from wherever it is.
- **A clip's fill height is its volume**, so a quiet sound reads as a short block without having to select it.

### The grid

The ruler is marked in seconds, because that is what the times are, and ruled in beats at a **tempo** you set — so
anything rhythmic lands where you want it. **Snap** chooses 1/4, 1/8 or 1/16 of a beat, or off. Hold **Alt** while
dragging to ignore snapping for that drag.

Changing the tempo re-rules the grid and never moves a sound you have already placed.

### Notes instead of numbers

Note block sounds are tuned instruments, so when a step uses one its pitch is set as a **note** — F#3 up to F#5, the
twenty-five notes a note block actually has — and the clip labels itself with the note. Every other sound in the game is
a recording rather than an instrument, and keeps a plain pitch number.

### Keyboard

| Key | Does |
| --- | --- |
| Space | Play / stop |
| Delete | Remove the selection |
| Ctrl+D | Duplicate the selection one grid step later |
| Ctrl+A | Select everything |
| Ctrl+Z | Undo |
| ← → | Nudge the selection by one grid step |
| ↑ ↓ | Move the selection between tracks |
| Ctrl+scroll | Zoom about the pointer |
| scroll | Scroll along the timeline |

### The panel on the right

Selecting one clip shows its settings: its **sound** (chosen with the [sound picker](#sound-picker)), its **note** or
**pitch**, its **volume**, its **time** in seconds, and its **track**. With nothing selected — or several things — the
panel shows the sequence itself instead: its **name**, its **tempo**, and whether it **loops** and how many times.

A step cannot name another sequence. A sequence containing itself would play forever, so the picker inside the editor
offers sounds only.

### Presets

Five sequences ship with the mod and can be added and then edited freely:

| Preset | What it is |
| --- | --- |
| **Alarm** | Four insistent notes. Hard to miss. |
| **Chime** | A soft rising triad, for something you want noticed rather than shouted. |
| **Fanfare** | A short rising run with a bass note under it. |
| **Countdown** | Three ticks and a chime, one every half second. |
| **Coin** | Two quick high notes. |

As with reminder presets, a later version of the mod can improve a preset you have not edited without touching one you
have.

### Feedback sounds

The short clicks Hex makes as you use it are settings too, on the same **Sounds** tab: **Switched on**, **Switched
off**, **Refused**, **Captured** and **Control switched**. Each is a full sound setting, so any of them can be a
sequence. They start on exactly the sounds and pitches the mod always made, so nothing changes until you change it.

**Master volume** on that tab scales everything Hex plays, and **Enabled** silences all of it at once — alerts still
fire and titles still appear, they just do it quietly.

## Config profiles

A profile is a complete set of Hex settings under a name. Open **Profiles…** from the config menu footer to see them
all, each with its description and when it was last saved.

Per profile you can **Switch** to it, copy it (**⧉**), rename or describe it (**✎**), or delete it (**✕**, with a
confirmation; the last remaining profile cannot be deleted). **New** creates one from the settings you have now.

**Saving is explicit.** Changing a setting takes effect immediately but does *not* write it into your profile — a
`*` next to the profile's name means your settings have moved away from what it holds. **Save** folds them in;
**Discard** reloads the profile as it was last saved. Switching to another profile while that `*` is showing asks
whether to save or discard first, so nothing disappears without you choosing it.

> Changed in this release: profiles used to be saved automatically whenever you switched away from one.

### Switching automatically

A profile can activate by itself when you arrive somewhere. Open **✎** on the profile and pick what it activates on:

- **a server** — matches the address you connected to. `hypixel.net` also matches `mc.hypixel.net`.
- **singleplayer** — any single-player world.
- **a Skyblock island** — matches while you are on one of the islands you choose in the
  [location picker](#location-picker). Hex asks Hypixel which island it is, so it resolves a moment after joining.

If two profiles claim the same place, the one higher in the list wins. Switching to a profile by hand turns
auto-switching off until you disconnect, so it never overrides a deliberate choice. It is also skipped entirely while
you have unsaved changes — you get a message instead, rather than losing them.

### Minecraft's key bindings

**MC keys** on the Profiles screen makes profiles carry Minecraft's own key bindings too, so a profile is a whole
control setup rather than just the Hex half of one.

It is **off by default**, because Minecraft keeps every mod's bindings in one place and Hex cannot tell them apart. With
it on, a profile saved while another mod was bound to `G` will put that mod back on `G` when the profile is restored —
even if you have since rebound it in that mod's own screen. Leave it off unless you want that.

Note that with this on, using a control-switch shortcut counts as changing your settings, so it will mark the profile as
having unsaved changes.

### Sharing and backups

**Copy to clipboard** copies every profile-carried Hex setting as text you can send to someone else or keep as a backup.
The **Updates** tab is left out — it is a property of your install, not of a loadout. **Paste from clipboard** takes one
back, either **as a new profile** (keeping your current settings intact) or **over this profile**. A paste that came
from a newer Hex than you are running is refused rather than partly applied, and one from a different version says so.

**Reset all** restores every Hex setting to its default. Like the per-tab reset, it leaves your saved profiles alone, so
**Discard** undoes it.

## Keybind shortcuts

Bind a key (optionally with Ctrl/Shift/Alt) to run a sequence of commands/chat messages, where each action has its own
delay and the command inputs offer chat-style tab-completion. Configure bindings in-game via the Hex Keybinds screen;
open it with the rebindable keybind under Options → Controls, from the config menu, or by running `/hexa keybinds`.

## Command rings

Hold a key and a ring of commands appears around the crosshair; move the mouse towards a slice and let go of the key to
run it. Letting go in the middle cancels. While the ring is open the camera stays still and WASD keeps working — mouse
motion moves a pointer out from the centre, and the direction it goes picks the slice.

- Make as many rings as you like, each with its own key (optionally with Ctrl/Shift/Alt), up to 12 slices each, from
  `/hexa ring` or the **Command Rings** tab of `/hexa config`. **Add warps ring** starts from a ready-made ring of
  Skyblock warps.
- A slice runs a sequence of commands or chat lines with per-step delays (the Keybind shortcuts editor), or opens
  another ring in place, like a folder — rest the pointer on it, and on **Back** to return. A ring with no key can be
  reached only this way.
- Each slice can have a label, an icon from the [item picker](#item-picker), its own colour, and the
  [locations](#location-picker) it is limited to; elsewhere it is hidden.
- A quick tap of the key without moving the mouse repeats the last slice chosen on that ring, without showing it.
- The tab sets the size, the background and highlight colours (chroma works), labels, tap to repeat, the sub-ring
  delay, and the hover and run sounds.
- Limitations: ring keys are keyboard keys only, the key keeps any vanilla action bound to it, and clicking while a
  ring is open still attacks.

## Control switch shortcuts

Bind a key combo to cycle one of Minecraft's own controls between two or more keys, without leaving the game to rebind
it. For example, switch **Attack/Destroy** between **Left Button** and **J** so your clicks stop swinging. Mouse buttons
work as well as keyboard keys; each switch is announced in chat, plays a short sound, and is saved to your Minecraft
options. Add one with **Add Switch** on the Hex Keybinds screen.

## Attack mode switch

Press a keybind to flip **Attack/Destroy** between **Hold** and **Toggle**, so you can switch mid-session instead of
opening Options → Controls — hold to break a long line of blocks, toggle for a sustained fight. Each switch is announced
in chat and plays a short sound, higher for **Toggle** and lower for **Hold**, so you can tell which mode you landed on
without reading chat.

This drives Minecraft's own **Attack/Destroy** mode setting, so the change shows up in the vanilla Controls screen and
is saved to your Minecraft options. Switching always leaves you not attacking, even if the button was latched down at
the time. Bind it under Options → Controls → **Hex**; while it is unbound the feature does nothing.

## Freecam

Press a keybind to detach the camera from your player and fly it around freely to observe your surroundings (WASD to
move, Space/Shift for up/down, the mouse to look, and the scroll wheel to change speed); press it again to return. Your
character stays in place. Bind it under Options → Controls → **Hex** and tune it in the **Freecam** tab of
`/hexa config`.

While flying, your body glows so you can find it through walls (colour configurable, chroma included, or off), and a
panel just under the crosshair shows the camera's coordinates, block position, facing, distance from you and current
speed (can be hidden). Flying through solid blocks keeps the view steady, the same as vanilla spectator mode.

Warping, switching servers or respawning returns the camera to your body — the camera's position means nothing in the
new world. Press the key again to fly there.

## Mouse sensitivity

Hold a keybind and the scroll wheel changes your mouse sensitivity; let go and your normal sensitivity comes back. A
long bow shot, a click on a small NPC and a spin to face something behind you all want a different sensitivity, and the
vanilla answer is three trips into Options → Controls → Mouse Settings.

Bind **Hold To Adjust Sensitivity** under Options → Controls → **Hex** (unbound by default), then hold it and scroll:
up is faster, down is slower. The hotbar does not scroll while the key is held. Nothing is written to your Minecraft
options — the sensitivity you had before the key went down is the one you get back.

While you hold the key, a small panel under the crosshair shows where the wheel has taken you, as a percentage of your
normal sensitivity. **Show readout** turns it off.

The **Sensitivity** tab of `/hexa config` has two numbers:

- **Wheel step** — how much one notch changes the sensitivity, as a percentage of its current value (10% by default).
  Because it is a percentage rather than a fixed amount, a notch is worth the same wherever you are: a step down from
  100% lands on 90%, and a step down from 10% lands on 9% rather than on nothing.
- **Snap on press** — a multiplier applied the instant the key goes down, before you scroll at all, as a percentage of
  your normal sensitivity. At 40% the key is instant precision aim and the wheel only fine-tunes it; at 100% (the
  default) it changes nothing and the wheel does all the work.

The key is only read while you are in the world with no screen open, so the wheel still belongs to your inventory and to
Hypixel's menus. While the [freecam](#freecam) is flying it keeps the wheel for its own fly speed.

### Sticky angles

Holding the key also sticks your view to round angles. Yaw is a decimal — "facing south" is exactly 180.000, and no
amount of slowing the mouse down lets you land on it by hand — so while the key is held, each of yaw and pitch is drawn
towards the nearest round angle it is *already close to*, and settles on it exactly.

It never redirects you. The pull exists only near an angle, fades to nothing at the edge of its reach, and a turn faster
than it carries straight on through; it is speed that breaks you free, not distance. At the defaults a deliberate turn
passes an angle without noticing it, and slowing down to place a shot hands the angle control.

By default the view sticks every 45° on both axes. Everything about it is in the same **Sensitivity** tab:

- **Sticky angles** — the master switch. Off leaves the sensitivity hold exactly as it was.
- **Yaw angles** / **Pitch angles** — which angles catch: every 90°, 45°, 30° or 15°, or **Off** for none but your own.
  For pitch, every 90° means level, straight up and straight down.
- **Reach** — how close you have to come, in degrees, before an angle pulls at all (6° by default).
- **Pull strength** — how hard it pulls once you are inside that reach (50% by default).
- **Stickier as you slow down** — grows both as the wheel takes you further below your normal sensitivity, so scrolling
  down to aim carefully also makes the angles easier to land on. On by default.
- **Custom angles…** — opens a list for angles of your own, on top of the regular ones.

When the view settles on an angle, the readout under the crosshair names it (`Yaw 180°`, `Pitch 0°`) — which is how you
tell "close to south" from "on south".

Custom angles are for what the intervals cannot cover: the dungeon wall that runs off true, the direction one NPC stands
in. The editor's **Capture yaw** and **Capture pitch** buttons record the direction you are facing right now, which is
the only practical way to name such an angle; **Add** gives you an empty row to type one into instead. Each row can be
switched off without being deleted, and angles are written in Minecraft's own units — the ones F3 shows.

## Hand display

Reposition your held item in first person and change how it swings. The **Hand** tab of `/hexa config` has sliders for
the main hand's position, scale and rotation, a swing-speed multiplier, and a switch to hide the swing animation
entirely. Everything is cosmetic: your attack cooldown, mining speed and reach are untouched.

To hide the swing for only certain items rather than all of them, see [Per-item swing](#per-item-swing).

## Per-item swing

Some items look better swinging and some do not, and the Hand tab's swing switch is all or nothing. Per-item swing is
the exception list: while you hold a listed Skyblock item in your main hand, the swing animation is hidden. Hold
anything else and your normal hand settings apply again.

Open the list with **Per-item swing…** in the **Hand** tab of `/hexa config`, or with `/hexa hand swing`. Each entry
matches one of two ways:

- **Every copy** of an item, including one you buy later.
- **One copy only**, so a second Hyperion is unaffected. Only unique (non-stackable) items can be told apart.

**Choose items…** opens the [item picker](#item-picker), where you add and remove as many as you like. **Add held item** adds
what is in your hand: the one copy if it is unique, and every copy otherwise. Faster still, bind **Toggle Swing For Held
Item** under Options → Controls → **Hex**: pressing it adds whatever you are holding, or removes it if it is already listed,
and says which in chat. `/hexa hand toggle` does the same thing without a keybind.

The list has its own switch and works whether or not the Hand tab's master switch is on, so you can keep it running with
the rest of the hand settings off. It needs Skyblock's own item data, so it does nothing for vanilla items or on other
servers. Resetting the **Hand** tab leaves the list alone; it is stored separately at
`config/hex/swing_items.json` if you would rather edit it by hand.

## Item customization

Skyblock hands you the same sword everyone else has, called the same thing and drawn the same way. Item customization
changes how one particular item looks **on your own client**: what it is called, what colour that name is, whether it
shimmers, and what model or skin it is drawn with.

Nothing here leaves your computer. Your real item is untouched, Hypixel is never told anything, and other players see
the item exactly as it always was — this only changes what your client draws.

**Customizing an item.** Hover it in any menu — your inventory, a chest, the auction house — and press **Customize
Hovered Item**, which you bind under Options → Controls → **Hex**. It ships unbound on purpose, because the key fires
inside Hypixel's own menus where most letters already mean something. You can also open the **Item Customization** tab
of `/hexa config`, press **Customized items…**, and use **Add held item**. **Choose an item…** there lists every unique
item Hex knows you own, so you can customize one without going to get it. See [Item picker](#item-picker).

The editor shows the item before and after side by side, with its live name underneath, and offers:

- **Name** — what to call it. Use `&` followed by a colour or format code, such as `&6` for gold or `&l` for bold, and
  `&z` for chroma. Leave it blank to keep Hypixel's own name.
- **Name colour** — colours the whole name, through the [colour picker](#colour-picker). With **Name** blank this
  recolours Hypixel's name, which means dropping the colours it came with — that is the only way a recolour can show at
  all. Press **Chroma** in the picker and the whole name flows through the rainbow instead; press **None** to leave the
  name's own colours alone. See [Chroma text](#chroma-text).
- **Enchant glint** — always, never, or unchanged. Cosmetic only; the item's enchantments are untouched.
- **Item model** — a model to draw instead, such as `minecraft:diamond_sword`. Any model your resource packs provide
  works too.
- **Head texture** — a player-head skin. Paste a texture hash, a `textures.minecraft.net` link, or the base64 value
  copied out of an item. Setting one draws the item as a head unless **Item model** says otherwise.
- **Dye colour** — recolours a dyeable model, such as leather armour. It does nothing on a model that cannot be dyed.

Every field is "blank means leave it alone", so an item you only renamed keeps everything else about its appearance.
Each customization also has its own switch, for turning one off without losing what you set up.

**Only unique items can be customized.** A customization is keyed on the item's UUID, which Hypixel gives to
non-stackable items alone — that is what makes it follow *your* Hyperion rather than every Hyperion in the game. Press
the keybind on a stackable or a vanilla item and Hex says so rather than storing something that could never apply.

**Finding them again.** Slots holding a customized item are marked with a small **✎**, which can be switched off on the
settings tab. The **Customized items** screen — the same one `/hexa item list` opens — lists every entry with the item's
original name, so you can edit or delete one without going to find the item first.

Two things worth knowing:

- **Opening the editor closes the Hypixel menu you were in.** Minecraft tells the server a container is closed the
  moment another screen replaces it, so you lose your place in a chest or an auction page. Nothing else is lost — the
  customization is already saved against the item's UUID.
- **Customizations belong to your installation, not to a config profile.** Switching or pasting a profile leaves them
  alone, since they describe items you own rather than a settings loadout. They are stored at
  `config/hex/item_custom.json` if you would rather edit them by hand.

## Chroma text

Chroma is colour that flows through the rainbow, the same effect other Skyblock mods offer. It is a choice in the
[colour picker](#colour-picker) rather than a setting of its own, so anything that can flow is switched to chroma the
same way any other colour is chosen: open the swatch and press **Chroma**.

Hex can flow [item names](#item-customization), [chat highlights](#chat-highlight), the
[entity highlight](#entity-highlight) glow, [region](#regions) boxes, the [reminder](#reminders) panel and both lines of
an alert [title](#titles).

For text there is a second, finer way in: write **`&z`** in the **Name** field of an item, in a [title](#titles), or in
a [note](#notebook), and chroma starts at that point — `&7Old &zHyperion` leaves the first word grey and flows the
second. Any colour code, or `&r`, ends it. This is the same code NotEnoughUpdates and SkyHanni use, so a name copied
from either works here unchanged.

Each feature that can flow has its own **Chroma speed** on its tab of `/hexa config`, applying to every chroma value in
that feature at once — one item flowing at a different rate from the item beside it reads as a glitch rather than a
choice:

- **Chroma speed** — how long one full trip through the rainbow takes, from half a second to twenty. Lower is faster.
- **Chroma width** — how many characters one full rainbow spans, on the three tabs that colour *text* (Item
  Customization, Chat Highlight and Titles). Set it low and a short name holds every colour at once; set it high and the
  name drifts through one colour at a time. A glow, a box and a panel are one colour rather than a run of characters, so
  those tabs have no width to set.

The colours move on their own, so a chroma name animates wherever it appears: in a tooltip, on a container slot, and in
the item-name popup above the hotbar. It costs a little more to draw than a plain colour, which is why it is off by
default and set per item, per rule or per region rather than applied to everything.

## Titles

A **title** is the big line of text across the middle of the screen, the way the game announces a boss or a new
advancement. Five features can show one — [reminders](#reminders), [regions](#regions),
[entity highlight](#entity-highlight), [block highlight](#block-highlight) and [chat highlight](#chat-highlight) — and
all five configure it in the same place, through one **Title style…** button in their editor.

### The style editor

You **write** a title rather than configuring one. The screen is a live editor, the same shape the
[notebook](#notebook) uses: two text boxes, a formatting toolbar over them, and the title itself drawn above, updating
as you type.

**The preview is the real thing.** It is built by the same code that builds the title when the alert fires and redrawn
every frame, so colours, styles and flowing [chroma](#chroma-text) all look here exactly as they will in play.

**The toolbar writes `&` codes for you.** **B**, **I**, **U**, **S** and **K** put bold, italic, underline,
strikethrough and obfuscated at the cursor; **&** opens a palette with Minecraft's sixteen colours, chroma, a reset, the
colours you have picked recently anywhere in the mod, and a field for any `#RRGGBB` you like. A code applies from where
you put it, so one line can carry several colours: `&fBOSS &c&lINCOMING` is white, then bold red. You can type the codes
by hand instead — the boxes are just text.

**The big line usually needs no words.** The alert already has a message, so a title line of nothing but codes *styles*
that message: `&c&l` means "my message, in bold red". Type words and they replace it instead. The box shows the alert's
own message as its hint, so which one you have written is visible before you leave the screen.

**Three timings, not one.** **Fade in**, **Time on screen** and **Fade out** are set separately, from instant up to
thirty seconds of dwell — enough for a warning you want up until you have dealt with it.

**A sound of its own.** Turn on **Play a sound**, then choose one from the [sound picker](#sound-picker) — a single
sound or a whole [sequence](#sound-sequences) — and it plays the moment the title appears. This is separate from the
alert's own **Play a sound** action, so an alert can have both, either, or neither.

**Presets.** The **Preset** row writes a ready-made set of codes at the front of both lines and sets a sound, in one
click — **Info**, **Success**, **Warning**, **Alert** or **Chroma**. A starting point rather than a mode: the codes it
wrote are ordinary text you can then edit, your words and timings are untouched, and the row reads **Custom** again once
they no longer match.

**Preview** fires the title for real, behind the open menu, so the fades and the sound can be judged too.

### The Titles tab

`/hexa config` → **Alerts & Notes** → **Titles** holds what is true of every title at once.

- **Enabled** — master switch. With it off, reminders, regions and highlights still fire; they just say nothing in the
  middle of the screen.
- **Sounds** — master switch for the sound a title plays.
- **Default colour** and **Default subtitle colour** — the colour a line starts from when its own codes do not set one,
  chosen through the [colour picker](#colour-picker). Read every time a title appears, so changing one restyles every
  such title at once.
- **Chroma speed** and **Chroma width** — shared by every chroma title, because two alerts flowing at different rates
  read as a glitch rather than a choice.
- **New title fade in / time / fade out** — the timings a *newly created* title starts with. Titles you have already set
  up keep their own, so tuning these never silently retimes an alert you had got right.
- **Preview** — a sample title with nothing but these defaults on it.

Settings are stored in `config/hex/titles.json`. Each title's own style is stored with the alert that owns it, so it
travels with that reminder, region or rule.

## Reminders

Skyblock is full of things that quietly run out — a booster cookie, a potion, a forge slot, an ability cooldown — and
the only warning is a chat line that scrolls away seconds later. Reminders let you say "when *this* happens, tell me
*then*", and shows what is pending on a panel you can put wherever you like.

Open the list with **Reminders…** in the **Reminders** tab of `/hexa config`, or with `/hexa remind edit`. Each reminder
has three parts.

**What starts it.** Every reminder counts down, and the trigger decides when the countdown begins:

- **Timer** — you start it, or it repeats on its own.
- **Chat message** — a line of chat starts it. This is the powerful one: it can watch for "your potion has expired" or
  "this ability is on cooldown for 30s" and start counting from there.
- **Arriving at** / **Leaving location** — you reach or leave an island, such as the Dwarven Mines, or a single area of one.
- **Entering** / **Leaving a region** — you walk into or out of an area you drew yourself. See [Regions](#regions).
- **Joining a world** — you log in.
- **Holding an item** — you put a particular item in your main hand: any copy of it, or one of your own.

Locations and items are chosen in the [location picker](#location-picker) and the [item picker](#item-picker), here and in
the conditions. You can choose several, and any of them counts. Going from one chosen location straight to another does not
start the reminder again.

**When it speaks up.** *Remind me after* is the gap between the trigger and the reminder firing — write `0` to fire
straight away, or something like `45s`, `20m`, `2h30m`, `4d`. Turn on **Repeat** for a reminder that starts itself again
each time. **Conditions…** limit where it is allowed to fire, so a reminder that only matters in the Dwarven Mines stays
quiet everywhere else; conditions are checked at the moment it fires, not when it started, so leaving an island silences
its reminders rather than losing them. A condition can test a [region](#regions) as well as an island or area, so a
reminder can be limited to one room.

**What it does.** Show on the panel, play a sound, show the message as a big centred title, or any combination. With
**Show as a title** on, **Title style…** opens the [title](#titles) editor — a live editor where you type the two lines
and style them from a toolbar, plus the three fade timings and a sound of its own. Press **Test** in the reminder editor
to see and hear the whole thing before committing to it.

Countdowns are real time, not game time. They keep running while you are logged out, so a four-day cookie is still
counting when you come back — and anything that came due while you were away fires once, marked overdue, rather than
firing every interval it missed.

### Chat patterns

A chat trigger matches with a regular expression unless you turn on **Plain text**, which compares it as ordinary text
instead and is the easier choice when you just want to match some words. A pattern is case-sensitive; put `(?i)`
at the start to ignore case.

Anything you capture with `(…)` can be put in the message: `$1` is the first captured part, up to `$9`, and `$0` is the
whole match. So a pattern of `on cooldown for (\d+)s` with the message `Ability ready in $1s` fills in the actual
number. Write `$$` for a literal dollar sign; a `$5` the pattern has no fifth group for is left alone, so prices in your
reminder text survive untouched.

If a pattern turns out to be so expensive to match that it would slow the game down, Hex switches that reminder off and
says which one in chat rather than letting it stutter every time you receive a message.

### The panel

**Panel position…** opens a screen where you drag the panel where you want it, or nudge it with the arrow keys — hold
Shift to move further. It is placed as a fraction of the screen, so it stays put when you change resolution, go
fullscreen, or change your GUI scale, and **Grow from** picks which corner stays anchored as reminders come and go. The
rest of the **Reminders** tab covers scale, colours — background, text and flash, each through the
[colour picker](#colour-picker) and each able to flow with **Chroma** — how many rows to show, and whether to hide the
panel off Skyblock. The panel hides with the rest of the HUD when you press F1.

Bind **Dismiss Reminder** under Options → Controls → **Hex** to silence whatever is flashing without opening anything;
**Snooze Reminder** pushes it back instead, by the amount set in the tab.

### Presets

**Presets…** is a small catalogue of ready-made reminders. Adding one copies it into your list, so you are free to edit
it afterwards. If a later version of Hex ships a corrected version of a preset you have *not* edited, yours is updated
in place — keeping its on/off state and any running countdown. If you *have* edited it, Hex leaves it alone and the
editor offers **Reset to preset** for whenever you want the newer version.

The catalogue is deliberately small: a preset whose chat pattern no longer matches is worse than no preset at all,
because there is no way to tell it apart from a broken feature, so only patterns confirmed against live Hypixel are
included.

### Commands and files

`/hexa remind in 5m check the forge` is the quickest way to set a one-off — it disappears by itself once it has fired.
`/hexa remind list` shows what is counting down, and `/hexa remind edit`, `hud` and `presets` open the three screens.
`/hexa remind dismiss` and `snooze` act on whatever is firing.

Reminders live in `config/hex/reminders.json` and take part in config profiles and clipboard sharing. Their countdowns
are kept separately in `config/hex/reminder_state.json`, which deliberately does *not* travel with a profile — switching
profiles changes which reminders you have without resetting the timers you have running, and sharing your settings does
not hand someone else your countdowns.

## Regions

An island is a big place, and "you are in the Hub" is rarely the thing worth saying. A region is an area you draw
yourself — a room, a boss arena, the patch of ground where you always forget something — that announces itself with a
title across the middle of the screen and a sound when you walk into it.

Open the list with **Regions…** in the **Regions** tab of `/hexa config`, or with `/hexa region edit`. It shows the
regions on the island you are standing on; **All islands** shows the rest. A region you are currently standing in is
marked *here*, so you can check one works without walking out and back in.

### Drawing one

Three ways, and none of them involve typing coordinates.

- **Around you.** Press **Region Here** (Options → Controls → **Hex**), or run `/hexa region here`. You get a region
  centred on where you stand, already named and already alerting. `/hexa region here 20 dragon nest`
  sets the radius and the name in the same breath. This is the one-keypress way, and it is usually enough.
- **Two corners, from the air.** Press **Mark Region Corner** once for one corner and again for the opposite one. **If
  the freecam is flying, the corner lands at the camera, not at you** — so you can fly up to the top of a room and pin
  the corner there instead of building a tower to stand on. With the freecam off it marks your feet. `/hexa region mark`
  does the same without a keybind.
- **Walk the outline.** Press **Walk Region**, walk around the edge of the area, and press it again. The region is the
  box your path fitted inside, given some height above and below. Good for a shape no two corners describe.

While you are drawing, a panel at the top of the screen says which corner you are on and how big the box is so far, and
the box itself is drawn in the world as it forms. `/hexa region cancel` abandons it.

Every capture ends by opening the region for editing, because the one thing Hex cannot guess is what you want it to say.

### Shapes

A region stores a box, and the **Shape** setting decides how that box is read:

- **Box** — the box itself. Rooms, platforms, corridors.
- **Cylinder** — a circle of the box's width, the box's height tall. The natural "anywhere near this spot".
- **Sphere** — a ball inside the box. True proximity, when height matters as much as distance.

Switching shape never asks you to draw the region again. A cylinder and a sphere take the largest size that fits
*inside* the box, so a cylinder is round rather than oval — the editor shows the radius you actually get.

### What it says

**Message** is the title. Turn on **Show as a title** for the big centred text, then **Title style…** for the
[title](#titles) editor — the two lines, a formatting toolbar, the fade timings and a sound of its own. **Play a sound**
adds a separate one, chosen from the [sound picker](#sound-picker) exactly as a reminder's is — **Test** in the editor
fires both so you can judge them without leaving the menu.

**Announce leaving** fires again on the way out, with its own message if you want a different one.

**Cooldown** is how long a region stays quiet after firing. It matters more than it sounds: without it a region across a
doorway announces itself every time you step through. Standing exactly on the edge cannot make one stutter either —
leaving takes a small **exit margin** beyond the boundary, set in the tab.

### Seeing them

**Preview** in the regions list — or the **Toggle Region Preview** keybind, or `/hexa region preview` — draws every
region on the island as a real shape in the world, labelled with its name, and stays on after you close the menu so you
can walk around and look. The **Regions** tab decides whether they draw through walls and whether names are shown, and
each region can have its own colour — chosen through the [colour picker](#colour-picker), **Chroma** included, at the
speed set on that tab.

The region you have open in the editor is always drawn, so a box you are typing sizes into changes shape behind the
menu.

### Regions and reminders

A region says its piece the moment you arrive. When you want more than that — a delay, a repeat, conditions, a row on
the reminder panel, a snooze key — **Add reminder** in the region editor creates a reminder armed by that region and
opens it. The trigger list also has **Entering a region** and **Leaving a region** for building one by hand, and **In
region** / **Not in region** are available as reminder conditions, so a reminder can be limited to one room rather than
a whole island.

Renaming a region updates every reminder that named it, so nothing breaks quietly.

### Where they live

Each region records the island it was made on, and only fires there — coordinates repeat across islands, so a region
without one would go off in places you have never been. A region made off Skyblock has no island and matches anywhere,
which is what makes them work in singleplayer.

Regions live in `config/hex/regions.json` and take part in config profiles and clipboard sharing, so a set of regions is
something you can hand to someone else.

## Entity highlight

Pick the entities you care about and they light up — a coloured outline drawn around the mob itself, visible across a
crowded room and through the wall in front of it. A rule can also announce itself: the first time a matching entity
turns up, a title appears in the middle of your screen and a sound plays.

Open the list from the **Entity Highlight** tab of `/hexa config`, with `/hexa highlight edit`, or by binding **Open
Entity Highlights** under Options → Controls → **Hex**.

### Making one

The easy way is to point at something. Look at the mob you want, then press **Add this** in the list, run
`/hexa highlight add`, or bind **Highlight What You Look At** to a key. Hex reads the entity's name and type off the
world and opens the new rule for you to give it a colour.

If you would rather type it, **Add empty** makes a blank rule. `/hexa highlight nearby` prints everything within 24
blocks — its type id, and its name exactly as Hex reads it, with Hypixel's colour codes and invisible padding already
stripped out. Those printed strings are the ones a rule matches against, so it is the place to copy a name from rather
than guessing at one.

### Matching

A rule matches one of two ways, chosen with **Match by**:

- **Name** — the entity's name contains what you typed, ignoring colours and capitals. Any fragment will do, which
  matters because Hypixel decorates names with levels, health bars and rarity colours that change from one mob to the
  next while the middle of the name stays put.
- **Type** — the entity is of a given kind, written as an entity id such as `minecraft:zombie`. Every one of them
  matches. A typo here is reported in the editor rather than leaving you with a rule that quietly catches nothing.

The entity id field completes as you type, the way the chat box completes a command. Type `zomb` and a list of
everything matching drops down; **Tab** takes the highlighted one, and **↑** / **↓** walk the list. Leave the field
empty and the list is every entity the game knows, so you can browse the whole set without knowing a name to start from.
The list is read from the game's own registry, so anything another mod adds is in it too.

A name completes the same way, from the mobs, bosses and NPCs in the [live Skyblock data](#live-skyblock-data): type
`jaw` for `Lord Jawbus`. It only helps with spelling, and any other text works too.

**On Hypixel, a mob's name is not on the mob.** It floats on a separate invisible marker a head above it. Hex follows
that link, so a name rule lights up the *mob* rather than the marker — which is what you want, since an invisible marker
has nothing to draw an outline around. A hologram that labels nothing still matches on its own name, so signs and
floating text remain findable.

Two more limits are worth knowing. **Range** decides how far away a match still counts; past it the entity neither glows
nor announces itself. **Location** restricts a rule to the islands or areas you choose in the
[location picker](#location-picker), in case the same name means something different elsewhere. With **Anywhere** the rule
works everywhere, which is the normal case.

### Seeing them

**Glow colour** is the outline's colour, chosen through the [colour picker](#colour-picker), and every rule can have its
own — **Chroma** included, which walks the outline through the rainbow at the speed set on the **Entity Highlight** tab.
The outline is vanilla's own glowing effect, so it draws through terrain and follows the mob smoothly however fast it
moves.

One thing it cannot do is outline an entity that is invisible — there is no model to draw around. That is exactly why a
name rule targets the mob and not the marker above it.

**Far away, the name is marked instead.** Hypixel does not send a distant mob at all — only the floating name that sits
where it will be — so until you are close enough there is nothing to draw an outline around. A rule that matches one of
those marks the name itself instead, wrapping it in arrows in the rule's colour: `▶ ✦ Lapis Zombie 100/100❤ ◀`. The name
is left exactly as Hypixel wrote it, so its own colours and health bar are still readable. Walk closer, the mob arrives,
and it glows the ordinary way with no arrows — nothing to switch on, and nothing to switch off. This is a **name**
rule's doing; a **type** rule cannot match a mob that has not been sent, since the only thing there is its name.

A marked name is drawn bigger than the game would draw it, because at that range an ordinary name tag is a few pixels
tall. **Marked name size**, on the settings tab, sets how much bigger for every rule at once — `1.00×` is the size the
game draws it, it starts at half again as big, and it goes to `4.00×`. The name grows about the point it hangs from, so
it stays over the spot the mob will appear at rather than climbing away from it as you turn the setting up.

**Show label** floats the rule's name over everything it matches, in the rule's colour, and **Label distance** adds how
far away it is. A label never covers up a name the game was already showing — including a marked one, so a distant mob
shows its own name rather than the rule's.

### Being told

Turn on **Announce new ones** and the rule speaks up the first time it sees each matching entity — a title, a sound, or
both. **Title style…** opens the same [title](#titles) editor reminders and regions use, and the sound is chosen from the
same [sound picker](#sound-picker). **Test** fires it on the spot so you can judge the sound without waiting for a
mob.

"New" means an entity Hex has not seen before, not one that has merely come back into range: a mob that wanders behind a
hill and returns stays quiet. Leaving the world forgets everything, so arriving somewhere is always announced.
**Cooldown** keeps a pack that spawns together down to a single announcement rather than one per mob.

### Where they live

Highlights live in `config/hex/highlights.json` and take part in config profiles and clipboard sharing, so a set of
rules for an island is something you can hand to someone else.

The **Scan interval** setting decides how often the world is checked. Raising it costs less and only delays how quickly
a mob that has just spawned starts glowing — nothing already matched flickers, because a match is remembered for as long
as the entity exists.

Note that a glow drawn through terrain shows you where something is before you can see it. That goes a little further
than most of what Hex does, which is why it is opt-in per rule rather than on by default; see the note on Hypixel's
rules in the [README](../README.md).

## Block highlight

Pick the block types you are looking for and every one of them in the loaded world gets a coloured box around it, so a
vein of Mithril or a gemstone pocket stands out from across a cave. A rule can name as many block types as you like:
Mithril is six different blocks, and one rule outlines all of them in one colour.

Open the list from the **Block Highlight** tab of `/hexa config`, with `/hexa blocks edit`, or by binding **Open Block
Highlights** under Options → Controls → **Hex**.

### Making one

- **Look at a block** and press **Add this** in the list, run `/hexa blocks add`, or bind **Highlight Block You Look
  At**. Hex makes a rule for that block, named after it and set to the island you are on, and opens it. If a rule
  already has that block, that rule opens instead.
- **Presets…** offers ready-made rules: Mithril, Titanium, Glacite, Umber, Tungsten and treasure chests for mining, the
  twelve gemstones, and the vanilla ores. Clicking one copies it into your rules, where you can change it like any
  other. `/hexa blocks preset mithril` does the same from chat. [Live Skyblock data](#live-skyblock-data) adds every
  other material you can mine, such as Hard Stone, Sulphur and the pure ores, and keeps their blocks and islands
  current.
- **Add empty** makes a blank rule for you to fill in.

### Choosing blocks

The **Blocks** row of a rule opens the block picker: every block in the game with its icon, searchable by name or id.
Click a block to add it to the rule, click it again to take it out. **Selected** shows only the rule's own blocks.
Inside the rule editor, **Add this block** adds whatever your crosshair is on without leaving the screen.

### Settings per rule

- **Location** — the islands or areas the rule works in, from the [location picker](#location-picker).
- **Outline colour** — the box colour, or Chroma for one that flows through the rainbow.
- **Blocks close together** — how a cluster is drawn. See below.
- **Range** — how far away a block is still outlined.
- **See through walls (X-ray)** — off by default. See below.
- **Alert on new blocks** — off by default. See below.

The list shows each rule's colour and how many of its blocks are in range right now, so you can tell a rule works
without walking around looking for one.

### Clusters

A wall of Mithril with a box around every block is hard to look at. **Blocks close together** decides how matching
blocks in a cluster are drawn, for all rules in the **Block Highlight** tab or for one rule in its editor:

- **A box each** — every block has its own box. This is the default.
- **One outline** — one line around the whole cluster, with nothing between blocks that touch.
- **One dot** — one dot for the cluster, with the number of blocks above it.

Walk up to a cluster and its blocks get a box each again, so you can see which ones to mine; **Show each block within**
sets how close that is, or **Never**. A dot keeps its size on your screen, and sits on a block you can see: if none is in
sight, there is no dot. Only blocks of the same rule are merged.

**Smallest cluster** is how many blocks it takes to be merged, **Cluster reach** how far apart they can be, and **Largest
cluster** how wide a vein can be before it gets more than one dot. **Dot size** and **Block count on dots** are for the
dots themselves.

### Alerts

Turn on **Alert on new blocks** in a rule to get a title, a sound or both when a matching block appears near you, such as
Titanium in the Mithril you are mining. **Test alert** in the editor runs it right away.

What was there before you came is not announced, and neither is more of a vein you already found. The alert waits until
you could see the block, for up to 30 seconds. **Cooldown** is how long the rule then stays quiet.

### Visible blocks only, unless you say otherwise

By default only a block with at least one face open to the world is outlined — next to air, water, glass, a slab or
anything else you can see past — and the box is hidden behind terrain like the block itself. A vein buried in stone is
not shown, and nothing appears that you could not already see.

**See through walls** changes both: hidden blocks count, and boxes draw through everything. That is X-ray. Hypixel's
rules forbid it and can get you banned, so leave it off there.

### Tab settings

**Default colour** for rules without one, **Fill opacity** (0% draws the edges only), **Outline width**, **Fit to block
shape** — boxes follow the real shape of glass panes, chests and slabs — **Fade with distance**, which makes blocks far
away fainter (0% turns it off), the cluster settings above, **Most drawn at once** — only the nearest this many are
drawn, so a rule for a common block cannot flood the screen, and a dot counts as one — **Chroma speed**, and **Skyblock
only**.

**Toggle Block Highlights** under Options → Controls → **Hex**, or `/hexa blocks toggle`, turns all of it on or off.

### Limits

Only loaded chunks can be searched, so nothing past your render distance is found. A chunk holding more than 1024
matching blocks keeps only the first 1024; the list says so when that happens.

## Block protection

Choose block types you never want to break by accident, and Hex refuses to start breaking them — whether you click one
or your crosshair slides onto one while you hold attack. Melon stems while farming, the chest beside your minion,
farmland under your crops stay put however wild the swing. A rule can also protect the ground below your feet, so that
powder grinding leaves no holes in your path.

Open the list from the **Block Protection** tab of `/hexa config`, with `/hexa protect edit`, or by binding **Open
Block Protection** under Options → Controls → **Hex**.

### Making a rule

- **Look at a block** and press **Add this** in the list, run `/hexa protect add`, or bind **Protect Block You Look
  At**. Hex makes a rule for that block, named after it and set to the island you are on, and opens it. If a rule
  already has that block, that rule opens instead.
- **Presets…** offers **Crop stems**, **Farmland**, **Storage** (chests, barrels, ender chests, hoppers) and
  [**Ground**](#ground-protection). `/hexa protect preset stems` does the same from chat.
- **Add empty** makes a blank rule for you to fill in.

### Settings per rule

- **Blocks** — opens the same block picker as block highlight: search, click to add or remove.
- **Only below your feet** — the rule only protects blocks lower than your feet. With no blocks chosen, that is every
  block down there. Off by default.
- **Location** — the islands or areas the rule protects in, from the [location picker](#location-picker).
- **Only while holding** — the rule only protects while your main hand holds one of these items, chosen in the
  [item picker](#item-picker): every copy of an item, one copy of yours, or a Minecraft item such as any diamond hoe. With
  no item it protects whatever you hold. **Add held item** in the editor adds what is in your hand.

### Ground protection

A block you break in the Crystal Hollows stays broken, so one swing at the floor leaves a hole to fall into. The
**Ground** preset stops that: while its rule is on, you cannot break any block lower than your feet, whether it is the one
you stand on or the floor further ahead. Blocks level with your feet and above break as usual, and a block you are already
breaking is let go once you step up onto it.

The preset works in the Crystal Hollows only. Change its **Location** to use it elsewhere, or add your drill under **Only
while holding**.

To dig down, bind **Hold To Dig Down** under Options → Controls → **Hex** (unbound by default) and hold it: the floor
breaks normally until you let go. It can share a key with **Sneak**. Only rules with **Only below your feet** are lifted;
your other rules and lock-on mining still apply. Without a key, switch the rule off with ✔/✖ in the list.

Hex can only stop breaks you start yourself. **Mining Spread** and **Pickobulus** break blocks for you, and may still take
some of the floor. Mining Spread leaves the blocks beneath your feet alone as long as you are not looking downwards.

### Lock-on mining

With **Lock-on mining** on, the first block you start breaking after pressing attack decides what that press may break:
every block of another kind is refused until you let go. Mithril's six blocks, a gemstone's glass and pane, and an ore
with its deepslate form each count as one kind, so a mixed vein still mines normally. It works with the **Toggle**
attack mode too. With [live Skyblock data](#live-skyblock-data) it goes by the island you are on: grey wool is Mithril
in the Dwarven Mines and Hard Stone in the Crystal Hollows.

### Tab settings

**Enabled**, **Lock-on mining** (off by default) and **Skyblock only**, which turns off rules and lock-on alike away
from Skyblock.

### Limits

A refused break is silent — the block simply does not start breaking; switch the rule or the tab off to break it. Only
breaking is stopped: right-clicking, placing and hitting mobs are untouched.

## Scatha tunnels

For scatha mining in the Crystal Hollows: Hex finds fresh Hard Stone for your next 1×2 tunnel with no gemstones in the
way. A Topaz or Ruby block takes many times longer to break than Hard Stone and can't spawn a worm, so a tunnel that
runs into one wastes time you could be spawning in.

Turn it on from the **Scatha Tunnels** tab of `/hexa config`. It is off by default and does nothing outside the
Crystal Hollows.

### How it works

- While you are in the Hollows, Hex records the floor up to Y 79 as it loads (see [World cache](#world-cache)), and
  searches the area around you every few seconds.
- The **suggested tunnel** is outlined through the rock, and a **beam** with a label shows where it starts, how far
  away it is and how many gemstones it has.
- A suggestion is a straight 1×2 cut of fresh rock: it never crosses another tunnel, never opens onto lava, water or
  open cave, has a floor to walk on, and stays at or below the **Highest block** you set. You reach it by walking
  through the tunnels and caves already there, sometimes followed by a short turn to the side. That turn is how you
  dig back alongside the tunnel you just finished, with a wall left between the two.
- Suggestions are ranked by how much Hard Stone you break for the time spent getting there and digging, so a clean
  tunnel nearby beats a clean one far away, and a gemstone costs as much time as you say it does.
- **Step into the suggestion** and it becomes the tunnel you are digging: only what is left of it stays outlined, and
  Hex starts looking for the next one. When you reach the end, chat tells you where the next one is.
- The suggestion stays put while you walk. It changes only when it stops being valid (someone dug into it, or a
  gemstone appeared) or when a clearly better one turns up. **Skip** moves on and won't suggest that tunnel again in
  this lobby. Skip with the unbound **Skip Suggested Scatha Tunnel** key or `/hexa scatha skip`.
- **Mark gemstones ahead** marks any gemstone in line with where you face, at feet and head height, up to the **Look
  ahead** distance, so you can turn before you hit it.

`/hexa scatha` says where the current suggestion is, or how much of the floor has been recorded so far.

### Settings

**Tunnel direction** (along X by default, the scatha community's convention, so tunnels in a shared lobby run
alongside each other; or Z, or either), **Tunnel length**, **Gemstones allowed** (0 = clean tunnels only), **Gemstone
cost** (how many Hard Stone blocks' worth of time a gemstone takes you), **Highest block** (64 is the top of the Magma
Fields), **Search radius**, **Outline tunnels** and its colour, **Start beacon** and its colour, **Mark gemstones
ahead**, **Look ahead** and the gemstone colour, **Announce next tunnel**, and **Chroma speed**. Every colour can be
Chroma.

### Limits and a warning

- Hex can only suggest what it has seen. Walk around the floor first, and a suggestion appears once enough of it is
  recorded.
- Hard Stone is matched as stone and gemstones as stained glass and panes. Any other solid block, like a structure or
  bedrock, is treated as something to go around.
- **Everything is drawn through walls, and gemstones are found inside solid rock.** That is X-ray in all but name.
  Hypixel's rules forbid X-ray and can get you banned for it. Use this on Hypixel at your own risk.

## Structure finder

Finds the structures of the Crystal Hollows by the blocks and NPCs around you, including the small ones the scoreboard
never names, and shows you where they are.

Turn it on from the **Structure Finder** tab of `/hexa config`. It is off by default and does nothing outside the Crystal
Hollows.

### What it finds

- Key Guardian towers (up to two), Boss Corleone (both shapes), Odawa, Xalx, the Three Bears, King Yolkar, the Dragon's
  Lair and Fairy Grottos (up to three).
- The large ones: Jungle Temple, Mines of Divan, Goblin Queen's Den, Lost Precursor City and Khazad-dûm.
- Worm fishing spots, which are off until you turn them on.
- **Unknown structures**: places where something was built that Hex has no name for. They are marked but never announced.
- **Structures you taught Hex** yourself.

**Structures to Show** picks which kinds to show and the colour of each.

### How it works

- While you are in the Hollows, Hex records the blocks it sees (see [World cache](#world-cache)) and looks for
  arrangements that only one structure has. A structure is found once it is in render distance, even behind rock.
- The name tag of an NPC or mob who lives there, or the name of the place on the scoreboard, turns a **likely** find into a
  **confirmed** one.
- Each new find gets a line in chat and a sound. Click the coordinates to copy them, or **[Guide]** to be shown the way.
- Every find gets a **waypoint** with its distance, and a **beam** when it is within 160 blocks. Once you have been there it
  is dimmed, or kept or hidden if you prefer.
- What you found in a lobby comes back when you do, once Hex is sure that it is the same lobby.

### The finder and the map

`/hexa structures`, or the unbound **Open Structure Finder** key, opens a map of the lobby with a list of what was found
and what is still missing, along with how much of its part of the Hollows you have seen. From there you can be guided to a
structure, hide it, or name it.

The **Hollows map** shows the same map on your screen while you play. It is brighter where you have been. Drag it with
**Move Map**, resize it with **Map size**, and turn it on and off with the unbound **Toggle Hollows Map** key.

### Teaching Hex a structure

Stand in the middle of a structure and press **Learn This** in the finder, or run `/hexa structures learn <name>`. For an
unknown structure, press **Name** beside it. Hex remembers its most distinctive blocks and finds it in every lobby from then
on, whichever way round it stands.

Give it the name of a structure Hex already knows to teach it a new look, should Hypixel rebuild one. Remove what you taught
with **✕** in the finder or `/hexa structures forget <name>`.

`/hexa structures status` lists everything in chat.

### Settings

**Structures to Show**, **Unknown structures** and their colour, **Learned structure colour**, **Waypoints**, **Beams**,
**Visited structures** (keep, dim or hide), **Announce finds**, **Found sound**, **Hollows map**, its size and place, and
**Chroma speed**. Every colour can be Chroma.

### Limits and a warning

- Hex only finds what has loaded for you, and does not share locations with other players.
- Unknown structures are a guess, and some guesses are wrong. Hex has to see about 20 chunks of an area first.
- When Hypixel rebuilds a structure, Hex no longer knows it by its blocks. Name tags still work, and you can teach it the
  new one.
- **Structures are found and shown through walls.** That is X-ray in all but name. Hypixel's rules forbid X-ray and can get
  you banned for it. Use this on Hypixel at your own risk.

## World cache

Remembers the blocks Hex has seen after they leave your render distance, for the features that need more of the world
than is loaded. Right now those are [Scatha tunnels](#scatha-tunnels) and the [structure finder](#structure-finder). It
records only what a feature that is switched on asks for, so it does nothing unless one of them is on.

- **Remember lobbies**: a lobby's records are saved when you leave and loaded back if you return to the same server.
  Hypixel reuses server ids, so Hex compares what it loads with what it sees. A lobby that turns out to be a different
  one is forgotten, and its file is deleted.
- **Keep for**: saved lobbies older than this are deleted at startup (6 hours by default; Hypixel closes lobbies long
  before that).
- **Clear World Cache** forgets everything, in memory and on disk.

`/hexa cache` shows how much is recorded and saved, and `/hexa cache clear` clears it. Saved lobbies live in
`config/hex/world-cache/`, a megabyte or two each.

## Dungeon puzzles

Hex solves the **Water Board** in the Catacombs: it marks which lever to flip and when, and **keeps going until every door
is really open**. Other solvers stop at the end of their list of clicks, even when lag means the doors didn't open. Hex
never counts clicks. It reads the water, the blocks and the doors, and works out new steps when they don't go where they
should.

It is on by default and does nothing outside a Water Board room. Its settings are on the **Dungeon Puzzles** tab of
`/hexa config`.

### How it works

- **Green** levers are for now, the **orange** one is next with a countdown, and **grey** ones come later, numbered in
  order. A panel under the crosshair shows the next step and the five doors: a filled square is shut, an outline is open.
- **The first solution** is a timed one: set the green levers, open the water, and flip each lever as its countdown ends.
  There is one for each of Hypixel's four boards and every set of three shut doors, taking about 11 seconds on average.
- Countdowns run on the server's ticks, so they freeze when it does, and allow for how long your clicks take to arrive.
  If you are late and the plan still works a little later, the countdown moves. If a click never arrived, the panel says
  so and asks for it again.
- **A correction** starts as soon as Hex can tell that not every door will open, often seconds before you could, or when a
  door did not move although the water reached it. Chat says so, and new steps begin from where the board is. **None of
  them needs tight timing**: with the water at rest a step works whenever you get to it, and while it moves a step has
  well over a second to spare and is worked out again if you take longer. If that does not work out either, another
  correction follows.
- It keeps watching after the doors are open, picks up a run a teammate left half way, and takes other players' clicks
  into account.

`/hexa puzzle` says which doors are shut and how many steps are left. `/hexa puzzle restart`, or the unbound **Restart
Puzzle Solver** key, reads the room again from scratch.

### Settings

**Water Board solver**, **First solution** (**Fast**, or **Steady** for steps without tight timing, which takes
about 20 seconds), **Only in dungeons** (turn it off to practise in a copy of the room), **Steps shown**, **Line to the next
lever**, **Panel under the crosshair**, the **Click now**, **Waiting** and **Later** colours, the **Click now** and
**Correction** sounds, **Say it in chat**, **Block wrong clicks** (off by default; stops your clicks on any lever that is
not the next step, unless you sneak), and **Chroma speed**.

### Limits

- The whole room has to be loaded, and you have to be in it.
- A board Hypixel adds later has no timed solution. Hex solves it with steady steps instead, as long as it uses the same
  levers and doors.
- Hex only shows you what to do; it never clicks for you. No mod is endorsed by Hypixel, so use it at your own risk.

## Chat highlight

The words you care about, picked out of chat in a colour you choose. A rule watches for a piece of text, and when a
message contains it the matching words are repainted — the sibling of entity highlight, for the half of Skyblock that
arrives as text rather than as a mob.

The rule list opens from the **Chat Highlight** tab of `/hexa config`, from `/hexa chat edit`, or from the **Open Chat
Highlights** keybind, which is unbound by default. **Add** makes a blank rule and opens it; the only field it really
needs is **Text to find**.

**Text to find** is plain text rather than a pattern: a message counts when it contains that text anywhere, and capitals
are ignored unless **Match capitals** is on. Reminders already cover the pattern-shaped job, and keeping this one
literal means no rule anyone writes can misbehave.

**Channel** restricts a rule to public, party, guild, officer, co-op or private chat, or **Any**, which also covers the
server's own broadcasts. A line only counts as a channel's when somebody is actually speaking on it, so `Guild > Steve:
hi` is guild chat while `Guild > Steve joined.` belongs to no channel.

**Location** restricts a rule to the islands or areas you choose in the [location picker](#location-picker). With
**Anywhere** it works everywhere.

**Paint** covers either the words that matched or the whole message. On top of the **Colour** — chosen through the
[colour picker](#colour-picker), where **Chroma** flows the text through the rainbow — come **Bold**, **Italic**,
**Underline**, **Strikethrough** and **Scrambled**. **Mark before** and **Mark after** put text such as `»` and `«`
either side of the match, which stays visible in a screenshot and to a colour-blind player in a way a colour does not.

**Hide the message** drops a matching line from chat. It still counts as a match, so a rule can silence spam and keep
its sound, and a hidden line still reaches reminders and command suggestions.

**Announce matches** fires a title and a sound, with the same message, [title style](#titles), sound and cooldown
settings reminders, regions and entity highlights use. The cooldown matters more here: a chat line has no identity to
remember, so without one a rule watching a busy channel would fire on every message that mentions its word.

The editor previews the rule on a sample line as it is written, chroma and all, and `/hexa chat test <line>` runs a line
of the player's own past every rule and prints what they made of it. Between them they replace the crosshair an entity
rule is made with — chat cannot be pointed at.

Where two rules claim the same words, the first in the list wins them; both still count as having matched. Clicking and
hovering survive a repaint, because the words are painted inside Hypixel's own message rather than the message being
rebuilt from its text. The one consequence is that a rule whose text would span Hypixel's invisible padding does not
match.

Rules live in `config/hex/chathighlights.json` and take part in config profiles and clipboard sharing. Messages already
in the chat log keep whatever styling they arrived with: chat is styled once, on arrival, so switching a rule on changes
the next message rather than the ones above it.

## Share to chat

Tell your party, guild or a friend where you are without typing it out. Open your inventory and press the small **✉**
button in its top-right corner, above the crafting output, and the share panel opens.

**What to include.** Tick any of these; the message joins them with ` | `:

- **Coordinates** — your block position, `x: 12, y: 70, z: -34`.
- **Island & area** — the island and the part of it you are in, such as `Hub (Village)`.
- **Server** — the server id from the top of the scoreboard, such as `m12AB`, so a friend can tell whether they are in
  the same lobby.
- **Held item** — the name of the item in your hand, with the stack size for more than one.
- **Skyblock date** — the in-game date and time as the scoreboard shows them, such as `Late Summer 14th, 3:40am`.

An item that has nothing to show right now — no scoreboard yet, an empty hand — is greyed out and left out of the
message. Hover any item to see exactly what it would add.

**Where to send it.** Click the channel button to cycle through **All**, **Party**, **Guild**, **Officer**, **Co-op**
and **Private message**. Private message asks for the player's name. Each channel is sent with its Hypixel command
(`/ac`, `/pc`, `/gc`, `/oc`, `/cc`, `/msg`), so the message goes where you chose even if `/chat` has you set to another
channel.

**Sending.** The preview shows the exact command, with a counter against Hypixel's 256-character limit — a longer
message is cut to fit. Then:

- **Send** sends it straight away and closes the panel.
- **Edit in chat** opens the chat box with the command typed in, so you can add to it before pressing Enter.
- **Copy** copies the message without the channel command, for pasting into Discord or a note.

The panel remembers what you ticked, the channel and the player name, so next time it is one click.

**Other ways in.** `/hexa share` opens the panel, and so does the **Open Share To Chat** key, which you bind under
Options → Controls → **Hex**. The **Share to Chat** tab of `/hexa config` can switch the feature off or hide just the
inventory button.

The labels in the message (`Server:`, `Holding:`) follow your game language. Island names, server ids and the Skyblock
date are Hypixel's own English text, as the scoreboard shows them.

## Notebook

Somewhere to write things down without leaving the game — a dungeon checklist, a mining route, prices you keep
forgetting, what you were in the middle of doing when you logged off. Notes are written in Markdown, kept between
sessions, and stored as ordinary `.md` files you can open in any text editor.

Open it with **Open notebook…** in the **Notebook** tab of `/hexa config`, with `/hexa note`, or by binding **Open
Notebook** under Options → Controls → **Hex**.

### Finding a note

The browser lists every note you have, newest edit first. Down the left is a sidebar of filters — **All notes**,
**Pinned**, then one entry per folder and one per tag you have used. The search box searches everything at once:
titles, folders, tags, and the text of the notes themselves, showing the line it matched under each result.

Folders and tags are never created or deleted. They exist exactly as long as a note uses them, so filing a note
somewhere new makes that folder appear and moving the last note out makes it go away again.

### Writing

**New** creates a note and opens it. There is no save button — what you type is kept, written a couple of seconds after
you stop typing and again when you close the screen.

Notes are Markdown, so headings, bullet and numbered lists, task checkboxes, quotes, tables and code blocks all work,
and a note pasted in from anywhere else already looks right.

You do not have to type any of that syntax by hand. Above the text is a **formatting toolbar** that works the way a word
processor's does: select some text and press **B**, *I*, strikethrough or code; press **H1**, **H2**, a bullet, a
number, a check box or a quote to change the line; drop in a divider or a link. Every button is a toggle — pressing
**B** on text that is already bold takes it off again — and with nothing selected it leaves the cursor where you need to
type. **Ctrl+B**, **Ctrl+I** and **Ctrl+E** do bold, italic and code from the keyboard.

The **&** button opens Minecraft's sixteen colours — the same sixteen the [colour picker](#colour-picker) offers, with
the same names — plus **chroma**, the flowing colour, and a swatch that returns to plain. Under them is a row of the
colours you have picked recently anywhere in Hex, and under that a field that takes **any** colour: type `#RRGGBB` and
press the swatch next to it, and it joins that shared row. Colours are written into the note as `&c` or `&#RRGGBB`
codes, so they survive export and work anywhere in the text.

The palette is a panel here rather than the full colour picker on purpose: leaving the editor for another screen would
lose the cursor and the selection the colour is meant to apply to.

Beside the source is a **live preview**: the note as it reads, updated as you type, with headings at their own size,
real bullets and check boxes, a bar down quotes, code on a slab, and every colour and chroma run in colour. The button
at the right of the toolbar switches between **Source**, **Split** and **Preview**, and remembers your choice.

The preview covers headings, lists, task boxes, quotes, fenced code, dividers, tables, bold, italic, strikethrough,
inline code and links. Tables get aligned columns and a bold header, and honour the `:---:` alignment markers; a cell
too wide for its column wraps onto as many lines as it needs, so nothing you wrote is ever hidden. The **⊞** button
inserts an empty table to fill in. Anything more exotic than that is shown as the plain text you typed; the note is
still valid Markdown either way. Two lines of prose in a row stay two lines rather than being joined into a paragraph,
because that is what pressing Enter means when you are writing a note in a game.

### Reading a note

**View** on a note's row opens it full width with no toolbar and no source pane — the note as it reads, as large as the
screen allows, for following directions or a checklist while you play.

It is not quite read-only: **check boxes still tick**. Clicking a task line writes the `x` into the note's markdown, the
same edit as typing it yourself, so the list is one you can actually use. **Edit** in the footer opens the same note in
the editor. A note written by a newer Hex is shown but cannot be ticked, for the same reason its editor is read-only.

Editing the styled text directly — with clickable item and coordinate chips — is still to come. Notes written now carry
over untouched, because the text is the note either way.

**Details…** covers the rest of a note: its folder, its tags, the colour of the bar down its row, its icon, which can be any
item in the [item picker](#item-picker), and whether it is pinned to the top of the list.

### How it looks

The **Notebook** tab of `/hexa config` has three display settings. **Sort by** sets the order of the list — last edited,
newest, title, or by hand — with pinned notes always at the top. **Show previews** draws the first line of each note
under its title. **Background opacity** sets how solid the notebook and the editor are: turn it down to see the game
through them, up for a flat backdrop behind the text. The outline of the writing area stays visible at any setting, so
you can always tell where the text ends and the world begins.

Note icons are drawn from the item registry, which the game only fills in once a world is loaded. Open the notebook from
the title screen and the rows show no icons; everything else works, and the icons are back the moment you are in a
world.

### How it looks

The **Notebook** tab of `/hexa config` has five display settings. **Sort by** sets the order of the list — last edited,
newest, title, or by hand — with pinned notes always at the top. **Editor layout** is the same choice the editor's own
button makes: source, preview, or both. **Show previews** draws the first line of each note under its title. **Line
spacing** adds space between the lines of a rendered note, in the preview and the reading screen — raise it for prose
you read while playing, lower it to fit a long checklist on one screen; the editing pane uses Minecraft's own fixed line
height and is not affected. **Background opacity** sets how solid the notebook and the editor are: turn it down to see
the game through them, up for a flat backdrop behind the text. The outline of the writing area stays visible at any
setting, so you can always tell where the text ends and the world begins.

Note icons are drawn from the item registry, which the game only fills in once a world is loaded. Open the notebook from
the title screen and the rows show no icons; everything else works, and the icons are back the moment you are in a
world.

### Sharing

**Export** copies a note to your clipboard and **Import** takes whatever is on your clipboard as a new note. An exported
note carries its folder, tags, colour and icon along with its text, in a small header at the top, so a note you send
someone arrives exactly as you filed it. Plain Markdown from anywhere else imports fine too — it just arrives unfiled,
titled after its first heading. Importing always creates a new note and never overwrites one you already have.

### Where they live

Notes live in `config/hex/notebook/notes/`, one `.md` file each, with `config/hex/notebook/index.json` as a summary so
the list opens without reading every file. Because each note carries its own details in its header, that index is
disposable — delete it and the notebook is rebuilt by reading the files. It also means **dropping a `.md` file into
`notes/` imports it**, whatever wrote it.

Notes are **not** part of a config profile and are not included when you copy settings to the clipboard: they are things
you wrote, not a settings loadout, and switching profiles should not swap out what you have written down. Only the
notebook's display settings, in `config/hex/notebook.json`, travel with a profile.

Writes go to a temporary file and are then moved into place, so a crash mid-save leaves either the old version or the
new one and never half of either. A note written by a newer version of Hex than you are running is shown read-only
rather than saved over.

## Item finder

Remembers what is in every container you open, and searches all of them at once. Instead of opening chest after chest,
type the name of an item and Hex tells you where it is and takes you there.

Open the search with `/hexa find`, with `/hexa find <item>` to search right away, with **Search Items** on the **Item
Finder** tab of `/hexa config`, or by binding **Search Your Items** under Options → Controls → **Hex**. Type, and press
Enter to go to the first result.

### What it covers

- Chests, trapped chests, barrels, hoppers, dispensers and droppers on your private island
- Minions, and the storage chests next to them
- Ender chest pages, backpacks and Rift storage
- Sacks
- The personal vault in your bank
- Armor and equipment wardrobes, and the equipment you are wearing
- Accessory bag, quiver, potion bag and fishing bag
- What you are carrying and wearing

Each kind has its own switch on the settings tab. A kind that is off is neither recorded nor shown.

Hex records a container when you close it, so **each one has to be opened once** before its items can be found. It never
opens or clicks anything by itself.

### Going to an item

Each result shows the item, where it is, how long ago Hex last saw it, how many are there, and how many you have in
total when there are more elsewhere. Hover the name for the item's tooltip.

- **Open** runs the command for that place, such as `/ec 3`, `/bp 5` or `/wd 2`, and marks the slots that hold the item.
  Sacks and the personal vault have no command of their own, so there Hex opens the menu before it and marks what to
  click next.
- **Show** marks a chest or minion on your island with an outline you can see through walls, a line and a label with the
  distance. If you are somewhere else it runs `/warp home` first. With **Warp to your island** off, the chest is marked
  when you get there yourself. The mark goes away once you have opened the chest, after the time set on the tab, or with
  `/hexa find stop`.

### Taking items out of sacks

Items in sacks also have **Take**, which gets them with `/getfromsacks` without opening anything:

| Press       | Takes                                                                 |
|-------------|-----------------------------------------------------------------------|
| Click       | A stack                                                               |
| Shift-click | As many as fit in your inventory                                      |
| Right-click | The amount you type. `2k` works, and **All That Fits** fills it in   |

Hypixel's answer appears at the bottom of the search. Runes can't be taken out this way.

### Keeping sacks up to date

Open each sack once. From then on Hex follows the `[Sacks]` messages in chat, which say what went in and out, so the
amounts stay right without opening the sacks again. This needs the sack messages to be on in your Skyblock settings.

When a lot changes at once, Hypixel shortens the message to "other items". Hex can't tell what those were, so it marks
the amounts in your sacks with **~** and **may be off** until you open them again.

### Naming chests

Press **✎** next to a result, or look at a chest and run `/hexa find label <name>`. The name is shown in place of
"Chest", and searching for it lists what is in the chest. `/hexa find label` without a name removes it. A chest keeps its
name when you turn it into a double chest, or break one half of it.

### Searching

The search looks at names, Skyblock IDs, initials such as `aotv`, the enchantment on a book, the names of your chests and
the words in tooltips. The words can be in any order. Misspelled words are matched when nothing else is found. The list on
the left narrows the results to one kind of place.

A reforge, stars or enchantments don't make it another item: `hyperion` finds a Heroic Hyperion ✪✪✪✪✪ first, and the
total counts every copy. You can search for those too, such as `recombobulated`.

### Items you don't have

Below your own items, the search lists every other item in Skyblock that matches, and **Not owned** on the left shows
only those. **Recipe** opens the [crafting helper](#crafting-helper), which shows what the item is made of and how much
of that you have. On your own items **⚒** does the same. An item without a recipe has a link to its wiki page instead.

This needs the [live Skyblock data](#live-skyblock-data), which is on by default.

### Limitations

- Hex only knows what it has seen. If a co-op member empties a chest, or a minion fills up, the search shows the old
  contents until you open it again. The age next to each result tells you how old that is.
- A broken chest is forgotten once you are near enough for that part of the island to be loaded.
- `/hexa find label` and the chest records only work on your own island, not while visiting.
- Some of the bag commands need an active Booster Cookie, and Rift storage only opens in the Rift. That is up to Hypixel.

What Hex records stays on your computer, separately for each account and profile, and is not part of a
[config profile](#config-profiles). **Forget Everything** or `/hexa find forget` deletes it for the profile you are on.

## Crafting helper

Look up any item in Skyblock and see how to get it: the recipe, everything that goes into it, how much of that you
already have, and which chest, backpack or sack it is in.

### Opening it

- In the [item finder](#item-finder), press **Recipe** on an item you don't have, or **⚒** on one you do
- `/hexa craft <item>`, by name, Skyblock ID or initials such as `aotv`
- `/hexa craft` goes back to the craft you looked at last, which is the quickest way back after fetching something

### What it shows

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

### Getting the materials

- **Take** gets exactly the missing amount out of your sacks with `/getfromsacks`, or as many as fit
- **Open** and **Show** take you to the ender chest page, backpack or chest, as in the item finder
- **Open Recipe** opens Hypixel's own recipe menu with `/viewrecipe`, where you can craft with Supercraft

Every button sends one command, and nothing is crafted by itself. When everything is in your inventory, sacks, ender
chest and backpacks, the bottom line says that Supercraft can reach all of it. Supercraft itself needs a rank.

### Upgraded items

A recipe takes an item however it has been reforged, starred, enchanted or recombobulated, so a Fabled Necron's Blade
counts as a Necron's Blade. Pets, enchanted books, runes, potions and attribute shards are told apart by their kind and
level.

If you have several copies, Hex counts the plainest one first. **⚠** warns you before a good one is used up:

- **You only have an upgraded copy.** Hover the row to see what is on it. Hypixel's menu shows what carries over.
- **Supercraft might take the wrong copy.** It picks one at random when you have several, so put the good one away first.

### Limitations

- The amounts are the item finder's, so a container has to be opened once before its items count.
- Recipes come from the [live Skyblock data](#live-skyblock-data). Without a download there are none, and a brand-new
  item can take a few days to appear.
- Drops and rewards have no recipe. Those items have a **Wiki** button when a wiki page is known.
- Some icons are part of Hypixel's resource pack. Without it, those items look like the Minecraft item they are made from.
- Hex can't see whether you have unlocked a recipe, or how many coins you have.

## Command suggestions

Hex watches which commands you run, learns your habits, and offers them back the next time you open chat. Nothing is
sent anywhere — it all lives on your computer — and nothing is ever run for you: it fills in the box, you press Enter.

### The three ways it helps

**The list.** Start typing a command and a ranked list appears above the chat box, ordered by what you actually use
rather than alphabetically. **↑/↓** move through it, **Tab** or **→** takes the highlighted one — whichever you have set
under **Accept with** — **Escape** dismisses it without closing chat, **Tab** brings it back, and clicking a row picks
it. Each row carries a small note on the right — *here*, *next*, *often*, *holding* — saying in one word why it made the list. A line too long
for the chat box is shortened with an ellipsis; what gets typed in is always the whole thing.

There is often more than fits: keep pressing **↓**, or use the mouse wheel over the list, and it scrolls. A dotted edge
means there is more in that direction.

**The arrow keys share.** With a list open, **↓** goes down it and **↑** comes back up. Press **↑** on the first
suggestion, or in an empty chat box, and you are in your chat history, exactly as in vanilla: keep pressing to go further
back, **↓** to come forward again. The list stays out of the way until you are back at the line you were typing, or
change the one you found. Type the start of a command first, such as `/warp`, and history only stops at lines that begin
with it.

**Inline completion.** As you type, the rest of the line appears greyed out ahead of the cursor; **Tab** or **→**
accepts it. It follows the list: arrow down to another suggestion and the greyed-out text becomes that one, so what is
highlighted and what is written ahead of the cursor are never two different answers. This is where it beats Hypixel's
own tab-completion, which knows the command `/warp` exists but has no idea that when *you* type `/warp d` you mean
`dungeon_hub`. It only appears when the guess is a confident one — how confident is the **Inline threshold** slider.

**Just a slash.** Type `/` on its own and it offers what you are most likely to want *right now*. That is a real
prediction, not a most-used list: it changes with where you are standing, what you are holding, what you last ran, and
what chat said in the last few seconds. A party invite thirty seconds ago moves `/party accept` to the top; the same
slash in the Dwarven Mines while holding a drill offers something else entirely.

### Player names

Hex completes the names of the players in your lobby, together with anyone you often party with, visit or message:

- **In commands that take a player**, such as `/visit`, `/msg` and `/party invite`, they are in the list as you type.
- **After `/party `**, which can be followed by a subcommand or a name, the list shows some of both. Type the first letter
  to narrow it down, or scroll to see everyone.
- **In a message**, press **Tab**: in ordinary chat, and in `/pc`, `/gc`, `/msg` and the like. Press it again to take the
  highlighted name.

Skyblock's player list is built from made-up entries, which is why Minecraft's own Tab offers `!A-a` there instead of
names. Hex reads the real names out of the list's **Players** widget, and adds the players it can see around you if you
have turned that widget off. Names read this way aren't saved. Hex only remembers a player once you use their name in a
command, and not at all with **Learn player names** off.

### Warps, items and contacts

With [live Skyblock data](#live-skyblock-data), Hex also completes things you have never typed before: new `/warp`
places, items in `/gfs` and `/viewrecipe` after the first two letters, and contacts in `/call`. It also knows from the
data what the item in your hand is for, so a new drill counts as mining once it is in there.

### What it pays attention to

Where you are (island and the patch of ground you are on), what is in your hand and what kind of thing it is, your
hotbar and armour, how full your inventory is, how long you have been online, the last two commands you ran, and whether
chat has just asked you something. It learns which of those actually predict *your* commands and ignores the rest — and
it learns how much to trust each one from which suggestions you pick, so it gets better at being useful to you
specifically rather than to players in general.

- **Your current grind.** What you have used a lot in the last hour counts for more, and something you run every twenty
  minutes comes up again when it is about time.
- **Your routine.** What you usually run after the last two commands. It carries over when you change islands and is
  forgotten after ten minutes.
- **Offers in chat.** A message with a button that runs a command, such as a party invite, puts that exact command first
  for a minute.
- **People.** Someone you party with often is offered for `/msg` and `/visit` too.
- **Where you already are.** Warping to the island you are standing on is not worth suggesting first.
- **Two names for one thing.** `/bz` and `/bazaar` count together, and only the one you use is listed.

**It reads Skyblock's own calendar too:**

- **The season.** A Skyblock year passes in a little over five real days, so autumn comes round often enough to learn
  from — which is what makes the Spooky Festival commands start appearing before you have thought of them. Read off the
  scoreboard.
- **Skyblock time of day.** Not your clock — Skyblock's, which runs a full day every twenty real minutes. What you do
  when it is dark on Skyblock has nothing to do with what you do at night where you live, and both get learned
  separately. It takes the sun/moon marker as the answer when Hypixel shows one, rather than guessing from the hour.
- **The running event.** The strongest signal of the lot. When the Dark Auction starts counting down, `/warp da` is very
  nearly something you have already announced — and after a couple of auctions Hex knows it.

**Where the event comes from.** Hypixel scatters this one, so Hex looks everywhere it is stated: the **player list**'s
`Event:` widget, which names the Skyblock-wide event on every island and how long is left; the **boss bar**, which is
the only place a mining event (`2X POWDER`, `GOBLIN RAID`) shows up; the **scoreboard**, for the island events that
reach it; and **chat**, which shouts an event's start before anything else knows. The player list is the best of the
four, so if you have turned Hypixel's tab-list widgets off, turning them back on makes this noticeably sharper. An event
Hex has never heard of still counts, under whatever name Hypixel used. When two events overlap, the one ending soonest
is the one credited — the mining event with four minutes left, not the festival with three days. One that has not
started yet counts only inside the last ten minutes of its countdown.

Rows in the list say which of these did the work, so a suggestion that turns up during a Dark Auction is labelled *dark
auction*, and one that turns up because it is dark is labelled *night*.

Suggestions the server offers are kept and re-ranked, never thrown away, so a command Hypixel added last week still
appears — just in the right place in the list. The Skyblock commands Hex ships with are only offered on Hypixel.

### Wrong commands and typos

Hex waits for the server's answer before it learns a command. If the answer is an error, the command is held back
instead: not learned, and not suggested, even when the server's own list offers it.

- **Unknown commands** (`/wrap hub`) take everything typed after them along.
- **Wrong arguments** (`/warp dugneon_hub`) only hold back that one line. `/warp` itself is unaffected.
- **Players that don't exist** are held back for a month, and **places you haven't unlocked** for a week.
- **Bad timing is not a mistake.** `/party list` without a party, a player who is offline, or sending commands too fast
  never counts against a command.
- **Near-misses.** If a server says nothing at all, a line that is one slip away from something you use often is held
  back until you have used it again.

**Did you mean.** When a command is turned down and Hex can tell what you meant, it says so in chat. Click the suggestion
to put it in the chat box; it is never run for you. Typing the same mistake again offers the right line in the list.

**Nothing is held back for good.** Unknown commands and wrong arguments come back after 90 days, and a command that works
for you is only hidden after failing repeatedly, so a warp you use every day survives one odd error. What is held back,
and why, is under **Showing: held back** in the dashboard and in `/hexa suggest refused`. **✓** there, or
`/hexa suggest allow <command>`, lets one back in; `/hexa suggest refuse <command>` keeps one out until you use it again.

### What it never records

**Message text is never learned.** For `/msg`, `/w`, `/r`, `/pc` and the like, Hex records the command and who you sent
it to, and throws away what you said before anything is written to disk. A command Hex has never heard of records at
most its first word, plus the fixed subcommands of a mod's own commands, so this holds even for commands from a mod or a
server it knows nothing about. The held back list follows the same rules. Turn **Learn player
names** off and the names go too.

What it has learned lives in `config/hex/suggest/model.json` and is deliberately **not** part of config profiles:
switching profiles never swaps it, and **Copy to clipboard** never contains it. Nobody gets a copy of your command
history by asking for your settings.

**Coming from an older Hex.** What you taught it carries over the first time you start this version: every command, how
often you used it, your pins and your blocks. Lines that look like typos of something you use more are set aside in the
held back list rather than deleted. The old file is kept next to the new one as `model.v1.json`; to go back to an older
Hex, rename it to `model.json`.

### Seeing and changing what it knows

**What it has learned…** in the **Command Suggestions** tab (or `/hexa suggest dashboard`) lists every command line it
holds, with how often you use it, when you last did, and what it has associated the command with — *island:
dwarven mines*, *holding: TITANIUM_DRILL*. Anything wrong can be fixed on the spot:

- **☆** pins a command to the top of every list it appears in.
- **○** blocks one, so it is never suggested and never recorded again.
- **✕** forgets it.
- **?** shows the full arithmetic — every signal, what it was worth, and how much it counted for. `/hexa suggest why
  <text>` prints the same thing in chat, for the situation you are actually in.
- **Forget everything** wipes the lot. Your settings are kept.

### Settings

All in the **Command Suggestions** tab of `/hexa config`:

- **Enabled**, and a switch for each of the three surfaces separately.
- **↑ opens history** — off makes **↑** on the first suggestion wrap around to the bottom of the list instead.
- **Match history to the line** — off makes the arrows go through everything you sent, whatever is typed, as vanilla does.
- **Did you mean…** — off keeps the correction out of chat. Wrong commands are still held back.
- **Keep learning** — pause to keep the suggestions you have while recording nothing new. Also `/hexa suggest pause`.
- **List length** and **Inline threshold**.
- **Adapts** — how fast old habits fade. *Quickly* suits play that changes week to week; *slowly* suits a settled
  routine.
- **Accept with** — Tab, the right arrow, or either.
- **Suggest known commands** — Hex ships knowing the common Skyblock commands so your first session is not blank. Your
  own use overtakes that within a few dozen commands. Switch it off to start from a completely clean slate.

Turn the feature off and the chat box behaves exactly as vanilla again, server tab-completion included.

## Chat corrections

Hex spots typos and mistakes in the chat box while you type, in commands and in messages, and offers the corrected line.
Nothing is changed unless you press the key, and nothing is ever sent for you. Messages are checked on your own computer
and never stored.

When Hex is sure something is wrong, the word gets a wavy underline, red for a word or command that doesn't exist and blue
for a real word in the wrong place, and the corrected line appears above the chat box with the changes in green. Press
**backtick** (the key above **Tab**) or click it to put it in. Pressing the key again before typing anything else takes it
out. With nothing to correct, the key types its normal character. The word you are typing is left alone until you finish it
or pause for a moment, and a correction you ignore by sending the line anyway isn't offered again until you restart the
game.

### What it corrects

- **Commands**: a mistyped command (`/wrap hub`), a warp or subcommand that doesn't exist (`/warp dungoen_hub`), a place
  by its name instead of its warp (`/warp crystal hollows`), a missing space (`/warphub`), and a missing or mistyped
  slash (`warp hub`, `.warp hub`). It goes by the Skyblock commands Hex ships with, the ones the server and your mods
  announce, and the ones it has learned from you. New warps come from the [live Skyblock data](#live-skyblock-data). On
  other servers than Hypixel, the shipped and live ones don't count.
- **Spelling**: `teh` and `becuase`, in ordinary chat and in the text of `/pc`, `/gc`, `/msg` and the like.
- **Wrong words**: `should of`, `your welcome`, `better then mine`, `a easy boss`, a word typed twice.

### What it leaves alone

- **Player names**, spelled right or not, in messages and in commands. Hex never guesses which player you meant.
- **Skyblock words**, and misspelled ones too. Items, mobs, places and the community's abbreviations are built in, and Hex
  picks up the names and lore of what you carry and wear, the scoreboard, the player list and the server's announcements
  until you close the game. Every item, mob and place in the [live Skyblock data](#live-skyblock-data) counts too.
- **Casual typing**: `im`, `dont`, `u`, `lol`, `nooooo`, no capitals.
- **Other languages.** Only English is corrected, and a message mostly made of words Hex doesn't know is left alone.

`/hexa suggest words add <word>` makes Hex leave a word of yours alone, `/hexa suggest words remove <word>` undoes that,
and `/hexa suggest words` lists them.

### Settings

In the **Command Suggestions** tab of `/hexa config`. With **Enabled** off there, corrections are off as well.

- **Correct commands** — on by default.
- **Correct messages** — **Off**, **Spelling** only, **Clear mistakes** (the default: spelling and wrong words), or
  **Apostrophes too**, which also turns `dont` into `don't` and `i` into `I`.
- **Correction key** — backtick by default.
- **Correction threshold** — how sure Hex must be, 90% by default. Higher means fewer corrections, and fewer wrong ones.

The English dictionary is [SCOWL](http://wordlist.aspell.net) by Kevin Atkinson. It is part of the mod, so nothing is
downloaded.

## Live Skyblock data

Skyblock gets new warps, islands, items and mobs all the time. Hex downloads current lists of them from the data
repositories of [NotEnoughUpdates](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) and
[SkyHanni](https://github.com/SkyHanniStudios/SkyHanni-REPO), so its features know about an update without waiting for a
new version of the mod. It is on by default, and you don't need either mod installed.

**What uses it.** The [item finder](#item-finder) and the [crafting helper](#crafting-helper) get every item in
Skyblock, how it looks and how to get it. [Command suggestions](#command-suggestions) and [chat
corrections](#chat-corrections) get new warps, items and contacts. [Block highlight](#block-highlight) presets and
[lock-on mining](#lock-on-mining) get every material you can mine and where it is found. The [item
picker](#item-picker) and the [location picker](#location-picker) get every item, island and area, and entity highlights
complete the names of mobs. Rules you already made are never changed.

**Looking up an item.** `/hexa repo item <name>` finds an item's Skyblock ID by name, ID or initials such as `aotv`.
Click the ID to copy it, or **Wiki** to open its page.

**Updating.** Hex looks for newer data shortly after the game starts and every three hours while you play, in the
background, and uses it without a restart. The first download is about 24 MB. After that it usually fetches only the
files that changed; a version of Hex that uses more of it downloads everything once more. `/hexa repo` shows what is loaded, and `/hexa repo update` looks right now.

**Settings**, in the **Skyblock Data** tab of `/hexa config`:

- **Live Skyblock data** — off means Hex only knows what this version shipped with.
- **Update automatically** — off keeps using what was last downloaded.
- **Use NotEnoughUpdates** — items, sacks, recipes, shards, contacts, mining materials, mobs and NPCs. This is the large
  download, about 23 MB the first time.
- **Use SkyHanni** — the warp list, the current names of the islands and the areas on them.
- **Update now** — the same as `/hexa repo update`.

They belong to your installation, not to a profile.

**Limitations.**

- The data is only as current as the two projects. A brand-new warp or item can take them a few days.
- Skyblock's events, the reminder presets and the Water Board solutions have no live source, and still change only with
  a new version of Hex.
- Without the data, or without a connection, Hex uses what it downloaded last, or the lists it ships with.

## trilleo.net sync

Hex can upload your **attribute levels** and your **Hunting Box** to your [trilleo.net](https://www.trilleo.net)
account, where the shard collection, fusion calculator and hunting planner use them. Each Skyblock profile gets its own
collection on the site.

**Linking.** Run `/hexa sync link`, or press **Link trilleo.net account** in the **trilleo.net Sync** tab of
`/hexa config`. A code and a link appear in chat. Click the link, sign in on the site and confirm the code. Hex then says
which account it is linked to. You never type a password into Minecraft, and you can revoke the link from the site's
Apps page or with `/hexa sync unlink`.

**Syncing.** Hex picks up your progress three ways:

- **Syphoning.** When you syphon shards, Hypixel says in chat what each attribute is now at, and Hex sends that level.
  You do not need to open any menu. If Hypixel cuts a long list short (*and 7 more...*), Hex offers a clickable
  `/attributemenu` so you can pick up the rest.
- **The Hunting Box** (`/huntingbox`). Hex reads how many of each shard you hold, and the attribute level shown in
  each shard's tooltip.
- **The Attribute Menu** (`/attributemenu`). Every attribute's level, including ones whose shards you no longer hold.

A few seconds after you syphon or close a menu, Hex uploads what it read, at most once a minute. While a shard menu is
open it waits, so syphoning a whole Hunting Box goes up as one sync when you close it. A chat line says how many levels
and Hunting Box counts changed. Hover over it to see each one.

- If you looked at **every page** and did not search, Hex sends the whole list, and anything not shown is set to 0 on
  the site (for example a shard you have fused away).
- If you **skipped a page or searched**, Hex sends only the shards you saw, and leaves the rest on the site alone.
  A shard you syphoned the last of while the box was open is the exception: it is set to 0.
- Disabled attributes are sent at their real level.

**Settings** (in the **trilleo.net Sync** tab):

- **Read attribute menus** — off stops reading and syncing entirely.
- **Read syphon messages** — off stops Hex taking levels from the syphon message in chat.
- **Sync automatically** — off means nothing is uploaded until you run `/hexa sync now`.
- **Show changes in chat** — the summary line after each sync.
- **API address** — leave this alone. It exists only for testing against a local copy of the site.

`/hexa sync` shows which account you are linked to, which profile Hex sees, and when it last synced.

**Limitations.**

- Hex learns the profile's ID from the `Profile ID:` line Hypixel sends when you join Skyblock. A menu read before that
  line arrives waits for it. If another mod hides that chat line before Hex sees it, syncing cannot work.
- Nothing is read until you have linked an account.
- Syphon levels are matched to their shards with trilleo.net's shard list, or with the [live Skyblock
  data](#live-skyblock-data) when the site's list cannot be read. A shard in neither is skipped. A syphon message
  another mod hides from chat is never seen.
- A trilleo.net account holds up to 10 profiles. Hex tells you if you hit that limit; delete a profile on the site to
  make room.
- These settings, and the link itself, belong to your installation: profiles never switch them, and **Copy to
  clipboard** never contains your token.

## Auto-update

Hex checks its [GitHub releases](https://github.com/Trilleo/Hex/releases) on startup and, when a newer version is out,
downloads it and applies it automatically the next time you close the game. Run `/hexa update` to check on demand, or
manage it from the **Updates** tab of `/hexa config`. See [Updating](../README.md#updating) for the full details.

The **Updates** tab belongs to your installation rather than to a profile: switching, saving or pasting a profile never
changes whether Hex updates itself, and the tab is not part of a **Copy to clipboard** blob.

The result of the startup check reaches you in chat once you are in a world — including when a slow download means that
is a while after you joined.

## Privacy mode

Privacy mode cuts Hex off from every external service. Switch on **Privacy mode** in the **Privacy** tab of
`/hexa config`; it takes effect at once.

While it is on:

- **Auto-update** does not check on startup and downloads nothing. `/hexa update` and **Check for updates now** say that
  privacy mode stopped them.
- **Live Skyblock data** downloads nothing. What was downloaded before is still used, and `/hexa repo update` says that
  privacy mode stopped it. The [crafting helper](#crafting-helper) has no recipes until they have been downloaded once.
- **trilleo.net sync** reads nothing and uploads nothing. `/hexa sync link` and `/hexa sync now` say why. Reads that
  were waiting to upload are kept, and `/hexa sync now` sends them once privacy mode is off. Unlinking still forgets the
  token on this computer but cannot revoke it on the site.
- Any feature added later that needs the internet is covered too: every request Hex makes goes through the same gate.

The setting belongs to your installation, not to a profile: switching, saving or pasting a profile never turns it off.

**Limitations.** Privacy mode covers Hex's own connections only. Your connection to Hypixel is Minecraft's, and a
custom player-head skin from item customization is fetched by Minecraft from Mojang's skin server like any other
player head, and so are the skins of items shown in the item finder and the crafting helper.

## Language

Hex speaks **English** and **简体中文 (Simplified Chinese)**. There is no setting to change: the mod follows Minecraft's
own language, so picking a language in Options → Language switches Hex's menus, tooltips, keybind names and reminder
presets along with the rest of the game. Anything a translation has not caught up with falls back to English rather than
going blank.

Three kinds of text stay in English on purpose, because they are matched against Hypixel rather than read:

- **Island and area names**, in the [location picker](#location-picker) and wherever a chosen place is shown. They are
  Hypixel's own, and Hypixel only has them in English. Search for `dwarven mines`, not the translated name.
- **Skyblock items and their IDs**, in the [item picker](#item-picker), for the same reason. Minecraft's own items are in your
  language.
- **Chat patterns** for a chat-triggered reminder, which have to match the message as the server sent it.

Region and reminder *names* are yours — they are stored as you type them, in any language, and the panel and titles
render them as-is.

Two things are still English everywhere, and will be translated in a later release: the **keybind editor**
screens reached from **Edit keybinds…**, and the lines Hex prints into chat, including the `/hexa` command output.

Adding another language means dropping a translated file into the mod; see
[Translations](TRANSLATIONS.md) if you want to contribute one.

---

## Adding a feature to this file

When a new feature lands, add a `##` section for it here, in the same style as the ones above: what it does, how the
player turns it on or configures it, and any limitation worth stating up front. Write for a player, not a developer —
implementation notes belong in the changelog's **Technical Details**. Then add a matching one-line bullet to the
[README](../README.md) feature list.
