# Command suggestions

Hex watches which commands you run, learns your habits, and offers them back the next time you open chat.

> **Nothing is sent anywhere** — it all lives on your computer — and **nothing is ever run for you**: it fills in the
> box, you press Enter.

## The three ways it helps

### The list

Start typing a command and a ranked list appears above the chat box, ordered by what you actually use rather than
alphabetically.

| Key              | Does                                                               |
|------------------|--------------------------------------------------------------------|
| **↑ / ↓**        | Move through the list                                              |
| **Tab** or **→** | Take the highlighted one (whichever you set under **Accept with**) |
| **Escape**       | Dismiss the list without closing chat; **Tab** brings it back      |
| **Click**        | Pick that row                                                      |

Each row carries a small note on the right — *here*, *next*, *often*, *holding* — saying in one word why it made the
list. A line too long for the chat box is shortened with an ellipsis; what gets typed in is always the whole thing.

There is often more than fits: keep pressing **↓**, or use the mouse wheel over the list, and it scrolls. A dotted edge
means there is more in that direction.

### Chat history

With a list open, **↓** goes down it and **↑** comes back up. Press **↑** on the first
suggestion, or in an empty chat box, and you are in your chat history, exactly as in vanilla: keep pressing to go further
back, **↓** to come forward again. The list stays out of the way until you are back at the line you were typing, or
change the one you found. Type the start of a command first, such as `/warp`, and history only stops at lines that begin
with it.

### Inline completion

As you type, the rest of the line appears greyed out ahead of the cursor; **Tab** or **→** accepts it.

It follows the list: arrow down to another suggestion and the greyed-out text becomes that one, so what is highlighted
and what is written ahead of the cursor are never two different answers.

This is where it beats Hypixel's own tab-completion, which knows the command `/warp` exists but has no idea that when
*you* type `/warp d` you mean `dungeon_hub`. It only appears when the guess is a confident one — how confident is the
**Inline threshold** slider.

### Just a slash

Type **`/`** on its own and it offers what you are most likely to want *right now*.

That is a real prediction, not a most-used list: it changes with where you are standing, what you are holding, what you
last ran, and what chat said in the last few seconds. A party invite thirty seconds ago moves `/party accept` to the
top; the same slash in the Dwarven Mines while holding a drill offers something else entirely.

## Player names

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

## Warps, items and contacts

With [live Skyblock data](Live-Skyblock-Data), Hex also completes things you have never typed before:

- **Warps**: a new `/warp` place is offered once it is in the data, without waiting for a new version of Hex.
- **Items** in `/gfs` and `/viewrecipe`, after the first two letters. `/gfs` offers what fits in a sack, `/viewrecipe`
  what can be crafted.
- **Contacts** in `/call`.

It also knows from the data what the item in your hand is for, so a new drill counts as mining once it is in there.

## What it pays attention to

Where you are (island, and the patch of ground you are on), what is in your hand and what kind of thing it is, your
hotbar and armour, how full your inventory is, how long you have been online, the last two commands you ran, and whether
chat has just asked you something.

It learns **which of those actually predict *your* commands** and ignores the rest — and it learns how much to trust
each one from which suggestions you pick, so it gets better at being useful to you specifically rather than to players
in general.

- **Your current grind.** What you have used a lot in the last hour counts for more, and something you run every twenty
  minutes comes up again when it is about time.
- **Your routine.** What you usually run after the last two commands. It carries over when you change islands and is
  forgotten after ten minutes.
- **Offers in chat.** A message with a button that runs a command, such as a party invite, puts that exact command first
  for a minute.
- **People.** Someone you party with often is offered for `/msg` and `/visit` too.
- **Where you already are.** Warping to the island you are standing on is not worth suggesting first.
- **Two names for one thing.** `/bz` and `/bazaar` count together, and only the one you use is listed.

### It reads Skyblock's own calendar too

- **The season.** A Skyblock year passes in a little over five real days, so autumn comes round often enough to learn
  from — which is what makes the Spooky Festival commands start appearing before you have thought of them. Read off the
  scoreboard.
- **Skyblock time of day.** Not your clock — Skyblock's, which runs a full day every twenty real minutes. What you do
  when it is dark on Skyblock has nothing to do with what you do at night where you live, and both are learned
  separately. It takes the sun/moon marker as the answer when Hypixel shows one, rather than guessing from the hour.
- **The running event.** The strongest signal of the lot. When the Dark Auction starts counting down, `/warp da` is very
  nearly something you have already announced — and after a couple of auctions Hex knows it.

### Where the event comes from

Hypixel scatters this one, so Hex looks everywhere it is stated:

| Source                            | Gives                                                                                |
|-----------------------------------|--------------------------------------------------------------------------------------|
| **Player list** (`Event:` widget) | The Skyblock-wide event on every island, and how long is left — the best of the four |
| **Boss bar**                      | The only place a mining event (`2X POWDER`, `GOBLIN RAID`) shows up                  |
| **Scoreboard**                    | The island events that reach it                                                      |
| **Chat**                          | Shouts an event's start before anything else knows                                   |

If you have turned Hypixel's tab-list widgets off, **turning them back on makes this noticeably sharper.**

An event Hex has never heard of still counts, under whatever name Hypixel used. When two events overlap, the one ending
soonest is credited — the mining event with four minutes left, not the festival with three days. One that has not
started yet counts only inside the last ten minutes of its countdown.

Rows in the list say which signal did the work, so a suggestion that turns up during a Dark Auction is labelled *dark
auction*, and one that turns up because it is dark is labelled *night*.

Suggestions the **server** offers are kept and re-ranked, never thrown away, so a command Hypixel added last week still
appears — just in the right place in the list. The Skyblock commands Hex ships with are only offered on Hypixel.

## Wrong commands and typos

To have a mistyped command corrected before you send it, see [Chat corrections](Chat-Corrections). This section is about
what happens to a wrong command that was sent.

Hex waits for the server's answer before it learns a command. If the answer is an error, the command is held back
instead: not learned, and not suggested, even when the server's own list offers it.

- **Unknown commands** (`/wrap hub`) take everything typed after them along.
- **Wrong arguments** (`/warp dugneon_hub`) only hold back that one line. `/warp` itself is unaffected.
- **Players that don't exist** are held back for a month, and **places you haven't unlocked** for a week.
- **Bad timing is not a mistake.** `/party list` without a party, a player who is offline, or sending commands too fast
  never counts against a command.
- **Near-misses.** If a server says nothing at all, a line that is one slip away from something you use often is held
  back until you have used it again.

### Did you mean

When a command is turned down and Hex can tell what you meant, it says so in chat. Click the suggestion
to put it in the chat box; it is never run for you. Typing the same mistake again offers the right line in the list.

### Nothing is held back for good

Unknown commands and wrong arguments come back after 90 days, and a command that works
for you is only hidden after failing repeatedly, so a warp you use every day survives one odd error. What is held back,
and why, is under **Showing: held back** in the dashboard and in `/hexa suggest refused`. **✓** there, or
`/hexa suggest allow <command>`, lets one back in; `/hexa suggest refuse <command>` keeps one out until you use it again.

## What it never records

> **Message text is never learned.**

For `/msg`, `/w`, `/r`, `/pc` and the like, Hex records the command and who you sent it to, and **throws away what you
said before anything is written to disk**. A command Hex has never heard of records at most its first word, plus the
fixed subcommands of a mod's own commands, so this holds even for commands from a mod or a server it knows nothing about.
The held back list follows the same rules. Turn **Learn player names** off and the names go
too.

What it has learned lives in `config/hex/suggest/model.json` and is deliberately **not** part of
[config profiles](Config-Profiles): switching profiles never swaps it, and **Copy to clipboard** never contains it.
Nobody gets a copy of your command history by asking for your settings.

### Coming from an older Hex

What you taught it carries over the first time you start this version: every command, how
often you used it, your pins and your blocks. Lines that look like typos of something you use more are set aside in the
held back list rather than deleted. The old file is kept next to the new one as `model.v1.json`; to go back to an older
Hex, rename it to `model.json`.

## Seeing and changing what it knows

**What it has learned…** in the **Command Suggestions** tab (or `/hexa suggest dashboard`) lists every command line it
holds, with how often you use it, when you last did, and what it has associated the command with — *island: dwarven
mines*, *holding: TITANIUM_DRILL*. Anything wrong can be fixed on the spot:

| Control               | Does                                                                               |
|-----------------------|------------------------------------------------------------------------------------|
| **☆**                | Pin a command to the top of every list it appears in                               |
| **○**                 | Block one — never suggested, never recorded again                                  |
| **✕**                | Forget it                                                                          |
| **?**                 | Show the full arithmetic: every signal, what it was worth, how much it counted for |
| **Forget everything** | Wipe the lot. Your settings are kept.                                              |

`/hexa suggest why <text>` prints the same arithmetic in chat, for the situation you are actually in.

## Settings

All in the **Command Suggestions** tab of `/hexa config`:

| Setting                    | Notes                                                                                                                                                                                            |
|----------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Enabled**                | Plus a switch for each of the three surfaces separately                                                                                                                                          |
| **↑ opens history**        | Off makes **↑** on the first suggestion wrap around to the bottom of the list instead                                                                                                            |
| **Match history to the line**| Off makes the arrows go through everything you sent, whatever is typed, as vanilla does                                                                                                          |
| **Did you mean…**          | Off keeps the correction out of chat. Wrong commands are still held back                                                                                                                         |
| **Keep learning**          | Pause to keep the suggestions you have while recording nothing new. Also `/hexa suggest pause`                                                                                                   |
| **List length**            | How many rows the list shows                                                                                                                                                                     |
| **Inline threshold**       | How confident a guess must be before it is written ahead of your cursor                                                                                                                          |
| **Adapts**                 | How fast old habits fade. *Quickly* suits play that changes week to week; *slowly* suits a settled routine                                                                                       |
| **Correct …**, **Correction …** | See [Chat corrections](Chat-Corrections)                                                                                                                                                    |
| **Accept with**            | Tab, the right arrow, or either                                                                                                                                                                  |
| **Suggest known commands** | Hex ships knowing the common Skyblock commands so your first session is not blank. Your own use overtakes that within a few dozen commands; switch it off to start from a completely clean slate |
| **Learn player names**     | Off means the recipient of a `/msg` is not recorded either                                                                                                                                       |

Turn the feature off and the chat box behaves **exactly as vanilla** again, server tab-completion included.

## Commands

```
/hexa suggest stats             — a summary of what has been learned
/hexa suggest dashboard         — open the dashboard
/hexa suggest why <text>        — what it would suggest, and why
/hexa suggest forget <command>  — forget one command line
/hexa suggest refused           — what is being held back, and why
/hexa suggest allow <command>   — let a held back command be suggested again
/hexa suggest refuse <command>  — keep a command out of the suggestions
/hexa suggest clear confirm     — forget everything (settings are kept)
/hexa suggest pause | resume    — stop or start learning
/hexa suggest words             — the words chat corrections leave alone
```
