# Languages

Hex speaks **English** and **简体中文 (Simplified Chinese)**.

**There is no setting to change.** The mod follows Minecraft's own language, so picking a language in **Options →
Language** switches Hex's menus, tooltips, keybind names and reminder presets along with the rest of the game. Anything
a translation has not caught up with falls back to English rather than going blank.

## What stays in English on purpose

Three kinds of text are Hypixel's own, and Hypixel only has them in English:

| Where                                                                                              | Example                  | Why                                                |
|----------------------------------------------------------------------------------------------------|--------------------------|----------------------------------------------------|
| **Islands and areas** — the [location picker](Location-Picker), and wherever a chosen place is shown | `Dwarven Mines`        | Compared to what Hypixel reports                   |
| **Skyblock items** — the [item picker](Item-Picker), and wherever a chosen item is shown           | `Hyperion`, `HYPERION`   | Hypixel's own names and identifiers                |
| **Chat patterns** — a chat-triggered [reminder](Reminders)                                         | `on cooldown for (\d+)s` | Must match the message as the server sent it       |

Region and reminder **names** are yours: they are stored exactly as you type them, in any language, and the panel and
titles render them as-is.

## Still English everywhere

Two things are not yet translated and will be in a later release:

- The **keybind editor** screens reached from **Edit keybinds…**.
- The lines Hex prints into **chat**, including all `/hexa` command output.

## Contributing a translation

Adding another language means dropping a translated file into the mod — no code change, no registration step. See
[Translating](Translating) for the rules (every locale carries the same key set, in the same order) and the parity check
you run before opening a pull request.
