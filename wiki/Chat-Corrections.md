# Chat corrections

Hex spots typos and mistakes in the chat box while you type, in commands and in messages, and offers the corrected line.
One key puts it in.

> **Nothing is changed unless you press the key**, and **nothing is ever sent for you**. Your messages are checked on your
> own computer and never stored.

## How it works

When Hex is sure something is wrong, the word gets a wavy underline and the corrected line appears above the chat box,
with the changes in green.

| Key                                  | Does                                                      |
|--------------------------------------|-----------------------------------------------------------|
| **Backtick** (the key above **Tab**) | Puts the whole correction in                              |
| **Backtick** again                   | Takes it out again, as long as you haven't typed since    |
| **Click** on the correction          | The same as the key                                       |

With nothing to correct, the key types its normal character. You can choose another key under **Correction key**.

A red underline is a word or a command that doesn't exist. A blue one is a real word in the wrong place.

The word you are typing is left alone until you finish it or pause for a moment. If you send a line without taking the
correction, Hex won't offer that correction again until you restart the game.

## What it corrects

### Commands

| You type                 | Hex offers              |                                             |
|--------------------------|-------------------------|---------------------------------------------|
| `/wrap dungeon_hub`      | `/warp dungeon_hub`     | A mistyped command                          |
| `/warp dungoen_hub`      | `/warp dungeon_hub`     | A warp or subcommand that doesn't exist     |
| `/warp crystal hollows`  | `/warp crystals`        | A place by its name instead of its warp     |
| `/warphub`               | `/warp hub`             | A missing space                             |
| `warp hub`, `.warp hub`  | `/warp hub`             | A missing or mistyped slash, also `、`      |

It knows the Skyblock commands Hex ships with, the ones the server and your mods announce, and the ones
[Command suggestions](Command-Suggestions) has learned from you. On other servers than Hypixel, only what that server
announces and what you have used there counts. New warps come from the [live Skyblock data](Live-Skyblock-Data).

### Messages

| You type                    | Hex offers                    |                                             |
|-----------------------------|-------------------------------|---------------------------------------------|
| `teh boss is dead becuase`  | `the boss is dead because`    | Misspelled words                            |
| `i should of known`         | `i should have known`         | A wrong word: also your/you're, then/than, their/there, to/too and others |
| `thats a easy boss`         | `thats an easy boss`          | Small slips: a/an, a word typed twice       |

This covers ordinary chat and the text in `/pc`, `/gc`, `/msg` and the like.

## What it leaves alone

- **Player names**, spelled right or not, in messages and in commands such as `/msg` or `/party invite`. Hex never guesses
  which player you meant.
- **Skyblock words.** Items, mobs, places and the community's abbreviations are built in. Hex also picks up the names
  and lore of what you carry and wear, the scoreboard, the player list and the server's own announcements, until you
  close the game, and knows every item, mob and place in the [live Skyblock data](Live-Skyblock-Data). A misspelled item
  name is left as it is, too.
- **Casual typing**: `im`, `dont`, `u`, `lol`, `nooooo`, no capitals, no full stops.
- **Other languages.** Only English is corrected. A message mostly made of words Hex doesn't know is left alone.

If Hex keeps stopping at a word you use, add it with `/hexa suggest words add <word>`.

## Settings

In the **Command Suggestions** tab of `/hexa config`. With **Enabled** off there, corrections are off as well.

| Setting                  | Notes                                                                                                    |
|--------------------------|----------------------------------------------------------------------------------------------------------|
| **Correct commands**     | On by default                                                                                            |
| **Correct messages**     | **Off**, **Spelling** only, **Clear mistakes** (the default: spelling and wrong words), or **Apostrophes too**, which also turns `dont` into `don't` and `i` into `I` |
| **Correction key**       | Backtick by default. Modifiers such as Ctrl work too                                                     |
| **Correction threshold** | How sure Hex must be, 90% by default. Higher means fewer corrections, and fewer wrong ones               |

```
/hexa suggest words                 — list the words you added
/hexa suggest words add <word>      — never correct a word
/hexa suggest words remove <word>   — let it be corrected again
```

Your words are saved with the settings, so they are part of [config profiles](Config-Profiles).

## The dictionary

The English words come from [SCOWL](http://wordlist.aspell.net) by Kevin Atkinson and are part of the mod, so nothing is
downloaded. Its licence is in the mod file, next to the list.
