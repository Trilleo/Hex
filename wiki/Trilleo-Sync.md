# trilleo.net sync

Hex can upload your **attribute levels** and your **Hunting Box** to your [trilleo.net](https://www.trilleo.net)
account. The site's shard collection, fusion calculator and hunting planner then work from what you actually have,
without you typing it in. Each Skyblock profile gets its own collection on the site.

## Linking your account

1. Run `/hexa sync link`, or press **Link trilleo.net account** in the **trilleo.net Sync** tab of `/hexa config`.
2. A code and a link appear in chat. **Click the link** (or open it yourself), sign in on trilleo.net and confirm that
   the code matches. Click the code in chat to copy it.
3. Hex says **Linked to trilleo.net as @you**. That's it.

The code expires after 10 minutes. Run `/hexa sync link` again for a new one, or to show the current code again.

You never type your trilleo.net password into Minecraft. Hex gets a token that can only read and update your Skyblock
collection; it cannot sign in to the site, see your email or change your account.

## Syncing

Hex keeps your collection up to date three ways. You do not have to do anything special for any of them.

### Syphoning shards

Most progress happens in the Hunting Box: you syphon shards and your attributes level up. Each time, Hypixel posts a
line in chat such as

> +2 Essence of Ice Attribute (Level 2) - 1 more to upgrade!

Hex reads the new level from that line and syncs it. **You never need to open `/attributemenu` just to update your
levels.**

When you syphon a lot at once, Hypixel lists only the first few attributes and ends with *and 7 more...*. Those levels
are not in chat, so Hex says so and offers a clickable `/attributemenu` to pick them up.

### The Hunting Box

Open `/huntingbox` and page through it. Hex reads how many of each shard you hold, **and** the attribute level each
shard's tooltip shows, so one look at the box updates both.

### The Attribute Menu

Open `/attributemenu` and page through it for a full check of every attribute, including ones whose shards you no
longer hold.

### When it uploads

A few seconds after you syphon or close a menu, Hex uploads what it read. Open both menus one after the other and they
go up together. While a shard menu is open, Hex waits: syphoning your way through the Hunting Box goes up as **one**
sync when you close it. Hex syncs at most once a minute, so closing and reopening a menu does not flood the site.

A line in chat says how many levels and Hunting Box counts changed. **Hover over it** to see each change, such as
*Grove: 3 → 4*.

### Whole list or just what you saw

- If you looked at **every page** of a menu and did not search, Hex sends the **whole list**. Anything the menu no
  longer shows is set to 0 on the site, for example a shard you have fused away.
- If you **skipped a page**, or **searched** the Hunting Box, Hex sends **only the shards you saw** and leaves
  everything else on the site as it was.

So a quick look at page one never wipes the rest of your collection.

One exception: if you syphon **the last** of a shard while the Hunting Box is open, its item disappears from the box.
Hex saw it go, so it sets that count to 0 even when you did not look at every page.

Attribute levels only ever go up, so a quick look never lowers one either.

Attributes you have disabled in the menu are uploaded at their real level.

## Settings

All on the **trilleo.net Sync** tab of `/hexa config`:

| Setting                   | What it does                                                                     |
|---------------------------|----------------------------------------------------------------------------------|
| **Link / Unlink**         | Link an account, or revoke the token and stop uploading.                         |
| **Read attribute menus**  | Off stops Hex from reading the menus and syphon messages at all.                 |
| **Read syphon messages**  | Off stops Hex taking levels from the syphon message in chat.                     |
| **Sync automatically**    | Off means nothing goes up until you run `/hexa sync now` or press **Sync now**.  |
| **Show changes in chat**  | The summary line after each sync.                                                |
| **Sync now**              | Upload what was read right away.                                                 |
| **API address**           | Leave this alone. Only for testing against a local copy of the site.             |

These settings, and the link itself, belong to your installation, not to a [config profile](Config-Profiles). Switching
profiles never changes them, and **Copy to clipboard** never contains your token.

## Commands

```
/hexa sync          — which account is linked, which profile Hex sees, when it last synced
/hexa sync link     — link an account, or show the code again
/hexa sync unlink   — revoke the token and stop uploading
/hexa sync now      — upload right away
```

## Unlinking

`/hexa sync unlink` (or **Unlink** in the settings) revokes the token on trilleo.net and stops uploading. What is
already on the site stays there. You can also revoke Hex from the **Apps** page on trilleo.net. Hex notices the next
time it talks to the site, forgets the token and tells you.

## Good to know

- **Hex must know which profile you are on.** It learns the profile's ID from the `Profile ID:` line Hypixel sends when
  you join Skyblock. A menu read before that line arrives waits for it. If another mod hides that chat line before Hex
  sees it, syncing cannot work.
- **Nothing is read until you link an account.**
- **[Privacy mode](Privacy-Mode) stops sync entirely.** While it is on, Hex reads nothing and uploads nothing, and
  `/hexa sync link` and `/hexa sync now` say why. Unlinking then only forgets the token on this computer — revoke Hex
  from the site's **Apps** page yourself.
- **Syphon levels need the shard list.** Hex matches the attribute in the syphon message to its shard with
  trilleo.net's shard list, or with the [live Skyblock data](Live-Skyblock-Data) when the site's list cannot be read. A
  shard in neither is skipped; open `/attributemenu` later.
- **Hiding the syphon message hides it from Hex too.** If another mod removes it from chat before Hex sees it, only the
  menus can update your levels.
- **Up to 10 profiles per account.** If you hit the limit, Hex tells you; delete a profile on the site to make room.
- **Your token is private.** It is stored in `config/hex/trilleo-account.json`. Never share that file. Hex never writes
  the token to its log. See [Config files](Config-Files).
- **Offline or the site is down?** Hex retries a few times, then tells you. Open the menu again later to resend.
