# Dungeon puzzles

Hex solves the **Water Board**, the Catacombs puzzle with seven levers, five coloured doors and a wall of running water.
It shows you which lever to flip and when, and it **keeps going until every door is really open**.

That last part is the point. Other solvers give you a list of clicks and stop when you reach the end of it. If the server
lagged, a click got lost or a door didn't move, the list is finished and the puzzle isn't. Hex never counts your clicks. It
reads the water, the blocks and the doors, and when they aren't going where they should, it works out new steps from
where the board is now.

It's **on by default** and does nothing outside a Water Board room. Change it on the **Dungeon Puzzles** tab of
`/hexa config`.

## What you see

| Shown                       | Means                                                                          |
|-----------------------------|--------------------------------------------------------------------------------|
| A green lever, **Click**    | Flip it now. Before the water is on, several can be green: any order is fine   |
| An orange lever, `1.8s`     | The next lever, and how long until you should flip it                          |
| A grey lever, `2` or `3`    | A later step. With a time beside the number, that's when it's due               |
| A line between two levers   | Where to go after this one                                                     |
| The panel under your crosshair | The next step, how many are left, and the five doors                        |
| A filled square             | A door that's still shut. An outline is one that's open                        |

A sound plays when a lever you were waiting for is due, and a different one when a correction starts.

## The first solution

1. Flip the green levers, then open the water.
2. Flip each lever as its countdown reaches zero.

There's a plan for each of the four boards Hypixel uses and every set of three doors that can start shut. They take about
11 seconds of water on average. They're Hex's own, picked for being forgiving as well as quick, so a click that's a few
ticks off usually still works.

While the water runs, Hex keeps checking ahead:

- **Countdowns follow the server.** They're counted in the server's ticks, so when the server freezes, so do they.
- **Your ping is allowed for.** Hex measures how long your clicks take to do something and tells you to click that much
  earlier.
- **Late? The plan moves.** If the next lever still works a bit later, its countdown changes. You don't have to start over.
- **A lost click is noticed.** If a click does nothing, the panel says so and asks for it again.

Prefer not to race a countdown? Set **First solution** to **Steady**. Every step then has the same easy timing as a
correction. It takes longer, about 20 seconds, but suits a bad connection.

## Corrections

When Hex sees that the plan won't open every door, it says so in chat and starts a **correction**. Often that's several
seconds before you could have noticed yourself. It also happens when a door didn't move although the water reached it.

A correction is made to survive whatever broke the first attempt:

- **No tight timing.** Once the water rests, a step works whenever you get to it. While it's still moving, Hex only gives a
  step that has well over a second to spare, and works it out again if you take longer. A countdown in a correction only
  tells you the earliest moment.
- **It starts from what's there**: the levers as they are, the water still in the board, and the doors still shut. You
  never have to empty the board and begin again.
- **It repeats.** If a correction doesn't work out either, the next one starts from there and avoids the move that let you
  down.
- **It isn't fooled by a door that opens for a moment.** Leftover water can shut a door again and reopen it. Until nothing
  will move any more, the panel tells you to wait instead of saying it's solved.
- **It keeps watching.** If a door shuts again after everything was open, it carries on.

From any lever positions, and with any doors shut, there's always a way to open them all.

## Joining half way, and other people

Hex doesn't need to see the start. Walk in while a teammate is half way through and it takes over from there. If someone
else flips a lever, it's treated like any other change to the board.

## Settings

| Setting                       | What it does                                                                              |
|-------------------------------|-------------------------------------------------------------------------------------------|
| **Water Board solver**        | The master switch. On by default                                                          |
| **First solution**            | **Fast** (timed, the default) or **Steady** (easy timing). Corrections are always steady   |
| **Only in dungeons**          | Turn it off to practise in a copy of the room somewhere else                              |
| **Steps shown**               | How many steps to mark at once, 1–8                                                       |
| **Line to the next lever**    | The line from this lever to the one after                                                 |
| **Panel under the crosshair** | The next step and the doors                                                               |
| **Click now / Waiting / Later colour** | The three lever colours                                                          |
| **Click now sound**, **Correction sound** | What each one plays, or nothing                                               |
| **Say it in chat**            | Corrections and the final time. Only you see them                                         |
| **Block wrong clicks**        | Off by default. Stops your clicks on any lever that isn't the next step, or is far too early. Sneak to click anyway |
| **Chroma speed**              | For any colour here set to Chroma                                                         |

Colours use the [colour picker](Colour-Picker) and sounds the [sound picker](Sound-Picker).

## Commands and keys

```
/hexa puzzle                  — which board this is, which doors are shut and how many steps are left
/hexa puzzle restart          — forget everything and read the room again
```

The unbound **Restart Puzzle Solver** key does the same as the second one. You shouldn't normally need it.

## Limits

- It needs to see the whole room. Hex starts once the room is loaded and you're in it.
- A board Hypixel adds later has no timed plan. Hex still solves it, with steady steps, if it uses the same levers and
  doors.
- Everything is worked out from how water behaves in Minecraft 1.8, which Hypixel's dungeons still use. If the server ever
  does something else, the board is read again and a correction follows.
- Hex only shows you what to do. It never clicks for you.

> Hypixel doesn't endorse any mod. Use this at your own risk.

## Related

- [Titles](Titles) and [Reminders](Reminders), for the rest of the run
