# Freecam

Detach the camera from your player and fly it around to look at things — the top of a room, the far side of an arena,
your own build from outside. **Your character stays exactly where it was.**

## Using it

Bind **Toggle Freecam** under Options → Controls → **Hex** (unbound by default), then press it. Press it again to snap
back into your body.

While the camera is detached:

| Input             | Does                         |
|-------------------|------------------------------|
| **WASD**          | Move the camera horizontally |
| **Space / Shift** | Up / down                    |
| **Mouse**         | Look around                  |
| **Scroll wheel**  | Fine-tune the fly speed      |

## While you fly

- **Your body glows**, seen through walls, so you can always find your way back to it. The colour is yours to pick
  (chroma included), or switch it off.
- **The camera panel** hangs just under the crosshair and reads out:
    - **XYZ** — the camera's exact position, and **Block** — the block it is in;
    - **Facing** — North/South/East/West, the axis that is (`-Z`, `+X`, …), and the yaw / pitch;
    - **From player** — how far the camera is from your eyes;
    - **Speed** — blocks per second, including whatever the scroll wheel did.

  The panel hides with the rest of the HUD on **F1**.
- **Flying through blocks is steady.** Inside solid stone the camera sees the world the way vanilla spectator mode
  does, so terrain does not flicker in and out as you pass through walls and floors.

## Settings

The **Freecam** tab of `/hexa config`:

| Setting       | Notes                                                                                                       |
|---------------|-------------------------------------------------------------------------------------------------------------|
| **Enabled**   | Master switch. With it off, the keybind is inert.                                                           |
| **Fly speed** | Base speed: **Slow**, **Normal**, **Fast** or **Turbo**. The scroll wheel scales around whichever you pick. |
| **Glow player** | Outline your body while the camera is away from it. On by default.                                        |
| **Glow colour** | The outline's colour, from the [colour picker](Colour-Picker). Chroma works here.                         |
| **Show camera panel** | The readout panel just under the crosshair. On by default.                                           |

Turning the feature off — by hand, or by switching to a [profile](Config-Profiles) that has it off — while the camera is
detached returns you to your body first, so you are never stranded outside it. The same happens when you **warp**,
switch servers or respawn: the camera's spot belongs to the world you just left, so it snaps back to you, and one
press of the key starts a new flight where you landed.

## What it is and is not

The freecam moves **your view**, nothing else. Your player does not move, does not act, and is as visible and as
vulnerable as it was before you pressed the key. It shows you what your client already knows — nothing is revealed that
the server has not already sent.

## It doubles as a region tool

While the freecam is flying, the [regions](Regions) **Mark Region Corner** key places the corner **at the camera**
rather than at your feet. Fly to the top corner of a room and pin it there instead of building a tower to stand on. With
the freecam off, the same key marks your feet as usual.
