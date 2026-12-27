# Privacy mode

Privacy mode cuts Hex off from **every external service**. While it is on, nothing Hex does leaves your computer: no
update checks, no downloads, no [trilleo.net sync](Trilleo-Sync). It is for players who would rather Hex never talk to
anything on the internet.

## Turning it on

Open `/hexa config`, go to the **Privacy** tab and switch on **Privacy mode**. It takes effect at once — there is no
need to restart.

The setting is stored at `config/hex/privacy.json`. It belongs to your installation, not to a
[config profile](Config-Profiles): switching, saving or pasting a profile never turns it off, so a profile shared by a
friend cannot quietly bring network access back.

## What stops

| Feature                           | While privacy mode is on                                                                 |
|-----------------------------------|------------------------------------------------------------------------------------------|
| [Auto-update](Updating)           | No check on startup and no downloads. `/hexa update` says privacy mode stopped it.       |
| [Live Skyblock data](Live-Skyblock-Data) | No downloads, so no recipes for the [crafting helper](Crafting-Helper) until there was one. What was downloaded before is still used. `/hexa repo update` says privacy mode stopped it. |
| [trilleo.net sync](Trilleo-Sync)  | Hex reads nothing and uploads nothing. Linking and `/hexa sync now` say why they stopped. |

Anything sync had already read but not yet uploaded waits; once privacy mode is off, `/hexa sync now` sends it.
`/hexa sync unlink` still forgets your token on this computer, but cannot revoke it on the site — revoke Hex from the
**Apps** page on trilleo.net yourself.

**New features are covered automatically.** Every network request in Hex goes through one gate that refuses to send
anything while privacy mode is on, and the build fails if any code tries to go around it. A feature added in a later
version that needs the internet stops in privacy mode without you doing anything.

## What it does not cover

- **Hypixel itself.** Privacy mode is about Hex's own connections. Your connection to the server you are playing on is
  Minecraft's, and chat lines you send with [Share to chat](Share-to-Chat) go to that server as usual.
- **Minecraft's own downloads.** A custom player-head skin set with [Item customization](Item-Customization), and the
  many items in the [Item finder](Item-Finder) and [Crafting helper](Crafting-Helper) that are player heads, are drawn
  by Minecraft, which fetches their skins from Mojang's skin server exactly as it does for every other player head you
  see.
- **Links you click.** A link in chat (such as the trilleo.net link code) opens in your browser only when you click it.
