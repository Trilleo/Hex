# Hex - Change Log

## Unreleased

## Version 1.16.1

### Improvements

#### Block Protection

+ Added **Only below your feet** to block protection rules: a stray swing no longer digs a hole in the floor you walk on.
    + The new **Ground** preset turns it on for every block in the Crystal Hollows, for powder grinding. You can change
      where it applies, or have it work only while you hold your drill.
    + It also stops a block you are already breaking once you step up onto it.
    + Hold **Hold To Dig Down** to break the floor anyway. Set a key for it under Options → Controls → **Hex**; it can be
      the one you sneak with.
    + Blocks that Mining Spread or Pickobulus break for you are not covered.

### Fixes

#### Item Picker

+ Fixed **2 of yours ▶** opening the copies in two places when the item is also listed under **Chosen lately**. They now
  open only below the line you click.
+ Fixed **Held item** leading to a page without the item when it is a plain Minecraft item.

#### Location Picker

+ Fixed **29 areas ▶** showing the areas under **All islands** when you clicked it under **Where you are** or **Chosen
  lately**. They now open right below the line you click, and the list no longer jumps.
    + In the **Recent** and **Chosen** filters they open there too, instead of taking you to **All islands**. The **Where I am**
      filter has no arrow any more, since it lists the areas of your island anyway.
+ Fixed the picker offering to use an area's name as if it were an island when you searched in **Recent**, **Chosen** or
  **Where I am**. A setting with such a place did not apply; choose the area again if you have one.

#### Item Picker & Location Picker

+ Fixed the marked line changing to a different one when the list was updated while open, such as when you walked into
  another area, so that **Enter** could choose the wrong thing.
+ Fixed two quick clicks on different lines counting as a double click, which chose the second one and closed the picker.
+ Fixed **Held item** and **Where I am** showing an empty list when something was still typed in the search box.

### Technical Details

#### Documentation

+ `CLAUDE.md` now tells agents to look up Skyblock facts on the community wiki or the web instead of relying on what a
  model remembers, and lists which sources are current.
+ `CLAUDE.md` now tells agents to end every change with a commit message and to leave the commit to the maintainer.
+ Corrected docs that had fallen behind: how the wiki is published, the release commit message, what the unit tests cover,
  and the feature packages, tick order and setting rows in the architecture page.
+ The wiki's home page no longer says that Hex never sends data anywhere. It does once a trilleo.net account is linked.

#### Pickers

+ Each line of the item and location pickers has a `RowKey`: its section of the list as well as its value. Unfolding goes by
  that key, and `PickList` keeps the cursor on the same key when its rows change.

## Version 1.16.0

### New Features

#### Item Picker

+ Added the **Item Picker**: one screen for every setting that is about an item. It lists every Skyblock item with its icon
  and tooltip, and finds them by name, ID or initials such as `aotv`, also with typos.
    + Where it matters which copy of an item you mean, you can choose **one of your own**, by its UUID. **2 of yours ▶**
      lists your copies with their names, upgrades and where they are.
    + Your own items come first, and there are filters for weapons, tools, armor, accessories, pets, books and what you
      chose recently.
    + **Held item** chooses what is in your hand, or every copy of it with Shift.
    + Used by per-item swing, reminders, block protection, item customization, note icons and command ring icons.

#### Location Picker

+ Added the **Location Picker**: one screen for every setting that is about a place, with all of Skyblock's islands and
  their areas.
    + Most settings that took an island now also take a **single area**, such as only the Village on the Hub.
    + Several places can be chosen in reminders, entity highlights and profiles too, which took only one.
    + **Where I am** chooses the island you are on, or only the area you are in with Shift.
    + Used by reminders, entity, block and chat highlights, block protection, regions, command rings and config profiles.

#### Structure Finder

+ Added the **Structure Finder** for the Crystal Hollows. It finds structures by the blocks and NPCs around you, including
  small ones the scoreboard never names. Turn it on under **Dungeons & Mining** in `/hexa config`; it is off by default.
    + Finds Key Guardian towers, Boss Corleone, Odawa, Xalx, the Three Bears, King Yolkar, the Dragon's Lair, Fairy Grottos,
      worm fishing spots and the five large structures. Choose which to show, and the colour of each.
    + Each find gets a waypoint, a sound and a line in chat, with coordinates to copy and **[Guide]** to be shown the way.
    + Marks **unknown structures** too: places where something was built that Hex has no name for.
    + **Teach Hex a structure**: stand in it and use `/hexa structures learn <name>`, and Hex finds it in every lobby.
    + The **Hollows map** on your screen shows what you have explored, what was found and where you are.
    + `/hexa structures` opens the finder, with the map, everything found and what is still missing.
    + It shows structures through walls. Hypixel forbids X-ray, so use it there at your own risk.

### Improvements

#### Config Menu

+ The tabs on the left are sorted into seven groups — **General**, **Controls**, **Items**, **World**, **Dungeons &
  Mining**, **Chat** and **Alerts & Notes** — in place of one long list. Click a group to see its tabs; one is open at a
  time.
+ Search results say which group and tab a setting is on, also when only one tab matches.

#### Item Finder

+ Typing in the search no longer makes the game stutter, even with thousands of items in your storage.
+ Words can be typed in any order.

#### Reminders

+ Reminders can wait for one of several items or locations, and for a Minecraft item.

#### Block Highlight

+ Blocks close together can be merged, so that a large vein no longer covers your screen in boxes. Choose **One outline**
  around the whole cluster or a single **One dot** with the number of blocks, under **Blocks close together** in the
  **Block Highlight** tab or for each rule. Every block keeps its own box until you change it.
    + Walk up to a cluster and its blocks get a box each again. You can set how close.
    + You can set how many blocks it takes, how far apart they can be, how wide a cluster can get, and the size of the dots.
+ Added **Alert on new blocks**: a rule can show a title and play a sound when a matching block appears near you, such as
  Titanium while you mine Mithril. It is off until you turn it on for a rule.
+ Boxes follow the real shape of glass panes, chests and slabs. Turn off **Fit to block shape** for whole blocks.
+ Blocks far away are fainter than those near you. Change it with **Fade with distance**, where 0% turns it off.
+ Added the **Toggle Block Highlights** key and `/hexa blocks toggle`.

#### Block Protection

+ **Only while holding** can be limited to one of your own copies of an item.

#### Per-Item Swing

+ The list shows each item with its icon and name, and **Choose items…** adds several at once.
+ Pets and enchanted books can be listed by kind, such as only your Ammonite.

#### Item Customization

+ **Choose an item…** customizes any item Hex knows you own, without going to get it first.

#### Notebook and Command Rings

+ Skyblock items can be used as icons.

#### Misc

+ What you set up in earlier versions is kept: items, UUIDs and islands carry over by themselves, also in your config profiles
  and in settings you paste from the clipboard.
+ Rules for an island keep working when Hypixel renames it. One made for Galatea applies in the Moonglade Marsh.
+ The messages about per-item swing in chat are translated.

### Fixes

#### Block Highlight

+ Fixed the message about chunks with too many matching blocks staying in the rules list after you left those chunks.
+ Fixed blocks keeping their old colour and range after switching to a config profile with the same rules.

#### Reminders

+ Fixed reminders for leaving an island hardly ever starting when you went to another one.
+ Fixed **Remind me after** showing delays from a minute up to an hour as `1:00` and calling that "Not a duration", and
  leaving out the minutes of delays longer than a day.
+ Fixed delays of whole days, such as `4d`, being taken for that many seconds, also in `/hexa remind in 4d`. If you set one
  before, please type it again.

#### Live Skyblock Data

+ Fixed the first download being given up after 20 seconds on Java 26 and later.

### Technical Details

#### Block Highlight

+ `BlockMarks` now decides what is drawn, and `BlockScanner` only what is found.
+ Added `net.trilleo.blockhighlight.cluster`. `ClusterIndex` follows single block changes instead of sorting everything
  again, so one mined block takes about 0.05 ms in a vein of 4,000.
+ Dots and outlines are `Gizmo`s of Hex's own, drawn by the game like the boxes. A dot is only put where a line of sight
  from the camera reaches a block of the cluster.

#### Structure Finder

+ Added `net.trilleo.structure`. Everything that decides anything is in its `scan` package, without Minecraft types.
+ The block arrangements follow those in Stray (CC0) and OdinClient (BSD 3-Clause).
+ Added `structures.json` and `taught_structures.json`. The latter is not part of a profile.

#### World Cache

+ A `CacheLayer` can track which sections changed, choose the limits of its `LobbyCheck`, and leave out sections that are
  the same in every lobby. `CacheView` says which records can be trusted.
+ A saved lobby is no longer written over before it is known to be the same one, so two lobbies cannot get mixed up.

#### Config Menu

+ `ConfigCategory.Builder.toggle` and `color` also take a label that is not a translation key of the tab.
+ Added `ConfigGroup`. A feature names the group its tab belongs to in `ConfigCategory.build`.
+ The sidebar is now `ConfigSidebar`, apart from `HexConfigScreen`.

#### Pickers

+ Added `net.trilleo.picker`. `ConfigCategory.Builder.item`, `items` and `location` are the only way to ask for an item or a
  place, like `color` and `sound`.
+ Added `ItemValue` and `LocationValue`, which define what such a setting may hold and how it is compared. Old values are
  brought into the new form by each config's normalizer, so profiles and clipboard exports are covered as well.
+ `swing_items.json` now has a list of `items` in place of `rules`. Old rules are read and converted. An older Hex does not
  read the new list.
+ Added `pickers.json`, with what was chosen recently and the areas you have been to. It is not part of a profile.
+ `Islands` replaces `IslandList` and knows islands by Hypixel's own mode, whatever they are called. `ItemRule` and
  `SkyblockNames` are gone.
+ `PlaceEdges` tells arriving from leaving across a change of server.

#### Item Finder

+ The search runs at most once a frame, and icons, tooltips and buttons are made only for the rows on screen. The item
  index is prepared in the background.

#### Live Skyblock Data

+ Each `RepoSource` has a format of its own, in place of `RepoArchive.FORMAT`, so that a change to one does not download
  the other again.
+ The areas of the islands come from SkyHanni's island graphs, of which `SlimGraph` keeps the names. That is about 1 MB to
  download once after this update.

## Version 1.15.1

### New Features

#### Item Finder

+ Added the **Item Finder**: Hex remembers what is in every container you open, and one search tells you where an item
  is. Open it with `/hexa find`, `/hexa find <item>` or the unbound **Search Your Items** key.
    + Covers chests and other containers on your private island, minions, ender chest, backpacks, sacks, personal vault,
      wardrobes, worn equipment, accessory bag, quiver, potion and fishing bag, Rift storage, and what you carry. Each
      kind can be switched off.
    + **Open** runs the command that opens the place, such as `/ec 3` or `/bp 5`, and marks the slot the item is in.
    + **Show** marks the chest on your island with an outline, a line and a label. If you are somewhere else, it runs
      `/warp home` first.
    + **Take** gets items straight out of your sacks with `/getfromsacks`: click for a stack, Shift-click for as many as
      fit, right-click to choose how many.
    + Sack amounts follow the `[Sacks]` chat messages, so a sack only has to be opened once.
    + Island chests can be given a name with **✎** or `/hexa find label <name>`, and the search finds them by it.
    + Searches names, IDs, initials such as `aotv`, enchantments and tooltips, and forgives typos.
    + Reforged, starred and recombobulated copies count as the same item, in the search and in the totals.
    + Also finds the items you don't have, with their icons. **Not owned** on the left shows only those.
    + Everything is kept on your computer, separately for each account and profile. Settings are on the **Item Finder**
      tab of `/hexa config`.

#### Crafting Helper

+ Added the **Crafting Helper**: look up any item and see its recipe, what you already have for it, where that is, and what
  is still missing. Open it with **Recipe** or **⚒** in the Item Finder, or with `/hexa craft <item>`.
    + Covers crafting, the Forge, Kat's pet upgrades, trades and NPC shops.
    + **+** unfolds an ingredient down to its raw materials, and **Show Totals** adds everything up.
    + **Take** gets the missing amount out of your sacks, **Open** and **Show** lead to the rest, and **Open Recipe** opens
      Hypixel's own recipe menu for Supercraft.
    + Warns you when a recipe would use an item you have upgraded, or when Supercraft might pick the wrong copy.
    + `/hexa craft` on its own goes back to the last one you looked at.

### Improvements

#### Live Skyblock Data

+ Hex now also downloads recipes and what items look like. The data is downloaded in full once more after this update,
  about 24 MB, unless updates are off or privacy mode is on.
+ `/hexa repo` shows how many recipes are loaded.

### Technical Details

#### Item Finder

+ Added `net.trilleo.finder`. Menus are read once, when they are closed; nothing is opened, clicked or requested by
  itself. The logic without Minecraft in it is in `finder.model` and covered by tests.
+ Records are saved to `config/hex/item-finder/<account>/<profile>.json.gz`, outside the config registry, so they are
  not part of a config profile.
+ Added the hook `Feature.onUseEntity`, which only observes.
+ `HexConfigScreens.create` takes the ID of the tab to open on.

#### Crafting Helper

+ Added `finder.craft`: `Stock` is what the player owns by item type, and `CraftPlan` works out a craft from it, level by
  level, with leftovers carried over and cycles cut off. Neither needs a running game, and both are covered by tests.
+ Added `ItemType`, which tells items apart that share an ID, such as pets and enchanted books, and `Upgrades`, which reads
  what has been put into an item. Both are saved with the Item Finder's records; older records are matched by name.

#### Live Skyblock Data

+ `SlimItem` now also keeps an item's recipes, looks and lore, and `RepoArchive.FORMAT` is 2. A copy in an older format is
  still read until there is a new one.
+ Added `SkyblockData.book` with every recipe, and `LiveItemStacks`, which draws an item from the data.

## Version 1.15.0

### New Features

#### Live Skyblock Data

+ Hex now keeps its Skyblock knowledge current by itself, from the data repositories of NotEnoughUpdates and SkyHanni.
  New warps, islands, items and mobs show up in its features without a mod update.
    + On by default, on the new **Skyblock Data** tab of `/hexa config`. The first download is about 24 MB, and later
      ones are usually well under 1 MB. Privacy mode stops it, and Hex then uses what it already has.
    + Rules you already made are never changed.
+ Added `/hexa repo item <name>`, which finds an item's Skyblock ID and wiki page by name, ID or initials such as
  `aotv`.
+ Added `/hexa repo`, which shows what is loaded, and `/hexa repo update`, which looks for newer data right away.

#### Chat Corrections

+ Added **chat corrections**: Hex underlines typos and mistakes in the chat box and shows the corrected line. Press
  **backtick** (the key above Tab) or click it to put it in, and press again to undo. Nothing changes or is sent on its
  own.
    + **Commands**: mistyped commands, warps and subcommands, missing spaces, and a missing or mistyped slash. `/wrap hub`,
      `/warp crystal hollows`, `/warphub` and `.warp hub` are all put right.
    + **Messages**: misspelled words, and wrong ones such as `should of`, `your welcome` and `better then mine`.
    + Player names are never touched, and neither are Skyblock words, misspelled or not. Hex knows the names of all
      items, mobs and places from the live Skyblock data, and learns the words on the items you carry. Casual typing and
      other languages are left alone.
    + Settings are on the **Command Suggestions** tab: what to correct, the key, and how sure Hex has to be.
    + `/hexa suggest words add <word>` adds a word of your own that is never corrected.

#### Dungeon Puzzles

+ Added a **Water Board solver** for the Catacombs that keeps going until every door is really open. It marks which lever
  to flip and when, with a countdown, a line to the next lever and a panel showing which doors are still shut.
    + **Corrections**: when lag, a lost click or a stuck door means the solution won't open everything, Hex notices, often
      before the water has even arrived, and gives you new steps from where the board is now. None of them needs tight
      timing, and if a correction doesn't work out, another follows.
    + Timed solutions for all four boards, about 11 seconds on average. Countdowns run on the server's ticks and allow for
      your ping, and move when you're a little late.
    + Set **First solution** to **Steady** for steps without tight timing, for a bad connection.
    + Picks up a run a teammate left half way, tells you when a click never arrived, and carries on if a door shuts again.
    + **Block wrong clicks** (off by default) stops your clicks on levers that aren't the next step.
    + On by default, only in a Water Board room. Settings are on the **Dungeon Puzzles** tab of `/hexa config`;
      `/hexa puzzle` shows the status, and `/hexa puzzle restart` or the unbound **Restart Puzzle Solver** key starts
      over.

#### Command Suggestions

+ Added **Did you mean**: when the server turns a command down, Hex says in chat what you probably meant. Clicking it
  fills in the chat box; it never runs anything.
+ Added **history search**: type the start of a command, and the arrow keys only bring back sent lines that begin with it.
+ Added a **held back** list to the dashboard and `/hexa suggest refused`, showing every command kept out of the
  suggestions for being wrong, and why. `/hexa suggest allow <command>` lets one back in, `/hexa suggest refuse
  <command>` keeps one out.
+ Commands offered in chat are now suggested first: a party invite with a button puts that exact `/party accept` at the
  top for a minute.
+ Added player names to **Tab** inside `/pc`, `/msg` and other chat commands, for mentioning someone in a message.
+ Three new settings on the **Command Suggestions** tab, all on by default: **↑ opens history**, **Match history to the
  line** and **Did you mean…**.

### Improvements

#### Block Highlight

+ Added presets for Hard Stone, Sulphur, Ender nodes and the pure ores. Presets for materials added to Skyblock later
  appear by themselves.
+ A rule can now work on several islands, separated by commas.

#### Block Protection

+ A rule can now work on several islands, separated by commas.
+ Lock-on mining now goes by the island you are on: grey wool is Mithril in the Dwarven Mines, and Hard Stone in the
  Crystal Hollows.

#### Command Suggestions

+ New `/warp` places are suggested as soon as they are in the live data.
+ Added completion for items in `/gfs` and `/viewrecipe`, and for contacts in `/call`.
+ Hex now knows what almost every Skyblock item is for, so suggestions fit what you are holding more often. Axes count
  as their own kind.
+ Rebuilt how suggestions are learned and ranked for Skyblock.
    + Where you are, what you carry, the time and events, what you were just doing and what chat said are now weighed
      separately, so Hex can learn which of them your commands really depend on.
    + It notices what you are using a lot right now, and what you run at regular intervals.
    + Warping to the island you are already on is no longer suggested first.
    + `/bz` and `/bazaar`, or `/is` and `/warp home`, count as the same thing and no longer take up two rows.
    + Players you party with, visit or message are recognised across all of those commands.
    + Your routine now survives changing islands, and is forgotten after ten minutes instead of never.
+ The suggestion list can now be scrolled past its last row with the arrow keys or the mouse wheel. A dotted edge shows
  there is more.
+ Rechecked the built-in Skyblock commands: added missing warps and removed ones Hypixel refuses. They are only
  suggested on Hypixel now, no longer in singleplayer or on other servers.
+ What Hex learned before this version is carried over, including pins and blocks. Likely typos in it are set aside, and
  the old file is kept as `config/hex/suggest/model.v1.json`.
+ The dashboard, the **?** screen and the `/hexa suggest` commands are now fully translated, and **?** shows everything
  that went into a suggestion.

#### Config Menu

+ Fields for an island now complete the names of all Skyblock's islands, not only the ones you have used.
+ Skyblock item IDs complete as you type in reminders, block protection and the per-item swing list, which also shows
  the item's name.
+ Entity highlight completes the names of mobs and NPCs.
+ Completion lists now put matches at the start of a word above matches in the middle of one.
+ A shortcut on the backtick key now says **Backtick** instead of a mark too small to see.

### Fixes

#### Block Highlight

+ Fixed presets missing islands. Onyx, Aquamarine, Citrine, Peridot and Opal were set to the Crystal Hollows, where they
  aren't found, and no mining or gemstone preset worked in mineshafts. Add a preset again to get the corrected version.

#### Command Suggestions

+ Fixed the suggestion list blocking chat history: **↑** and **↓** now go through everything you sent, as in vanilla.
+ Fixed player names not coming up for **Tab** in chat and in commands like `/party`, `/visit` and `/msg`.
    + `/party` now lists players next to its subcommands, which used to push them all out of the list.
    + Names on Skyblock come from the real players in your lobby, not the `!A-a` entries its player list is made of.
    + Names are offered even for commands Hypixel itself doesn't complete.
+ Fixed wrong commands being learned and suggested. Unknown commands, typos and wrong arguments such as a `/warp` that
  doesn't exist are recognised by the server's answer and left out.
+ Fixed Hex's own `/locraw` being counted as a command you typed.
+ Fixed turning the suggestion list off also turning off inline completion.
+ Fixed the greyed-out text and the highlighted row sometimes being different commands.
+ Fixed the server's own list opening after **Escape**, and its usage hint showing behind the suggestion list.
+ Fixed the mouse wheel moving the list when the pointer was nowhere near it.
+ Fixed upper and lower case spellings of the same command being learned separately.
+ Fixed forgotten commands still affecting the ranking, and blocked ones being able to come back.

### Technical Details

#### Live Skyblock Data

+ Added `net.trilleo.repo`. `SkyblockRepo.data` holds the current data for any feature to read, and `onChange` tells one
  when it is replaced. The lists that ship with Hex stay as the baseline that live data is laid over.
+ Updates compare commits through GitHub's API and fetch only the files that changed, falling back to the whole archive.
  Only the parts Hex uses are kept, about 3 MB, in `config/hex/repo/`.
+ Each file is read on its own, so a change of format upstream costs one list rather than all of them. A warp list that
  shares less than half its names with the bundled one is ignored.
+ Added `LiveRepoTest`, which checks all of it against the real repositories. It only runs with `HEX_REPO_LIVE=1`.
+ The trilleo.net sync falls back to the live shard list when the site's own can't be read.

#### Chat Corrections

+ `net.trilleo.suggest.correct` weighs every word near a typo, by a keyboard-aware edit distance and how common the word
  is, against the chance that nothing is wrong. Skyblock words and player names take part as rivals that are never
  offered, so a slip of one of those is left alone.
+ Wrong words are found by rules about their neighbours, in `Phrasing`. Commands are checked against the catalogue, the
  server's and mods' command trees, and what was learned.
+ `FixSession` runs it from the chat box and has its own failure guard, so an error there leaves suggestions working. The
  new `EditBoxMixin` stops the accept key from also typing itself, and `EditBoxAccessor` tells how far the box has
  scrolled.
+ Added `suggest/words.txt`, 131,513 words from SCOWL graded by how common they are, built by `tools/build_words.py`,
  and `suggest/vocabulary.json` with Skyblock words, chat slang and common typos. Together they add about 400 KB to the
  mod.

#### Dungeon Puzzles

+ `net.trilleo.puzzle.water` simulates Minecraft 1.8 water on the board tick by tick, keeps that simulation in step with
  the blocks in the world, and runs it forward to see how the doors will end up. Corrections are shortest paths over
  boards whose water is at rest, so their steps don't depend on timing. All of it runs on its own thread and is unit
  tested against a simulated laggy server.
+ The timed plans are Hex's own, found by `WaterPlanSearch` in the test sources.
+ Added `ServerClock`, which counts the server's ticks from its ping packets (`ClientCommonPacketListenerMixin`) and falls
  back to client ticks on servers that don't send them.
+ Added the `Feature.onUseBlock` hook for right-clicked blocks.

#### Command Suggestions

+ Commands wait in a `CommandLedger` until the server has had time to answer, and are only learned if it did not refuse
  them. `Refusals` reads the answers; player chat is told apart with `ChatChannels`.
+ `ChatScreenMixin` brackets vanilla's `moveInHistory`, so a recalled line no longer counts as typing. The new
  `CommandSuggestionsMixin` hides vanilla's usage hint while Hex's list covers it.
+ `OnlinePlayers` reads names from the player list's text, its account names and the players in sight. The new
  `ClientSuggestionProviderMixin` hands them to vanilla's own completion as well.
+ `suggest/model.json` is now version 2, with weights stored by name. `ModelMigration` upgrades version 1 files.
+ `suggest/commands.json` also describes servers, aliases, equivalent commands, islands and refusal messages.
+ Added unit tests for the suggestion system, which had none.

## Version 1.14.0

### Improvements

#### Minecraft 26.3

+ Hex now runs on **Minecraft 26.3**. It needs Fabric API built for 26.3 (`0.170.0+26.3` or newer) and Fabric Loader
  0.19.5 or newer. This build no longer loads on 26.2.
+ Your settings, keybind shortcuts, command rings and profiles carry over. Minecraft 26.3 numbers every key
  differently, so Hex converts the shortcuts and ring keys you saved before, including those inside profiles and in
  settings you copied from an older version. A shortcut on F25, which Minecraft no longer supports, becomes unbound.

#### Config Menu

+ The tabs down the side now scroll when they do not all fit in the window, so every tab can be reached at any size.

### Fixes

#### Block Highlight

+ Fixed blocks near X 0, Z 0 (the chunk from 0 to 15 on both) not being highlighted until something next to them
  changed.

#### World Cache

+ Fixed the chunk at X 0, Z 0 being recorded as empty, which could also make a saved lobby look like a different one.

### Technical Details

#### Minecraft 26.3

+ Moved to Minecraft 26.3, Fabric API 0.170.0+26.3, Fabric Loader 0.19.5 and the compile-only Mod Menu 21.0.3. Gradle,
  Loom, Kotlin and Fabric Language Kotlin are unchanged.
+ Minecraft moved from GLFW to SDL, which renumbers every key and makes 0 the unbound value. `Keybind` and
  `CommandRing` store a new `scancode`; the old `keyCode` is still read, converted by `LegacyKeyCodes` when a config is
  normalized, and cleared. An older Hex reading a converted file sees those shortcuts as unbound.
+ `ConfigHandle.matches` compares a profile's saved file after migration, so an old profile does not read as modified.
+ `ItemInHandRendererMixin` became `FirstPersonHandsMixin`, following the renderer's rename, and the swing speed mixin
  now targets `LivingEntity.getModifiedSwingDuration`.
+ 26.3 crashes when a widget's label lies wholly outside the window, which the config menu's overflowing tabs did; they
  are now hidden until scrolled to.

#### Block Highlight and World Cache

+ `ClientLevel.hasChunk` is always true, and unloaded chunks come back as one shared empty chunk at (0, 0). Both scanners
  now go through `ClientLevel.loadedChunk`, which returns null for a chunk the client does not have.

## Version 1.13.1

### New Features

#### Scatha Tunnels

+ Added **Scatha tunnels**: in the Crystal Hollows, Hex finds fresh Hard Stone for your next scatha tunnel, with no
  Topaz or Ruby in the way, so a gemstone never stalls the run.
    + The suggestion is outlined through the rock, with a beam and a label over where it starts. Step into it and Hex
      starts looking for the one after; finish it and chat tells you where the next one is.
    + Suggestions are fresh 1×2 tunnels that never cross another tunnel or open onto lava, reached through the tunnels
      and caves already there, or by a short turn to the side to dig back alongside the last one.
    + **Mark gemstones ahead** marks any gemstone in line with where you face, so you can turn before you hit one.
    + Choose the direction (along X by default), length, how many gemstones are allowed, how slow a gemstone is for
      you and the highest Y. **Skip** — the unbound **Skip Suggested Scatha Tunnel** key or `/hexa scatha skip` —
      moves on to another.
    + Off by default; turn it on from the **Scatha Tunnels** tab of `/hexa config`. Everything is drawn through walls,
      so read the warning in the docs before using it on Hypixel.

#### World Cache

+ Added the **World cache**, which remembers the blocks Hex has seen after they leave your render distance, and saves
  a lobby so it is still known if you come back to the same server. A lobby that turns out to be a different one is
  noticed and forgotten.
    + Settings, including how long saved lobbies are kept and a button to clear everything, are on the **World Cache**
      tab of `/hexa config`; `/hexa cache` shows what is recorded.

### Technical Details

#### World Cache

+ Added `net.trilleo.worldcache`, a general engine for remembering the world: a feature registers a `CacheLayer`
  (heights, a block → class function, whether to persist) and reads a thread-safe `CacheView`. Records are one byte a
  block in 16³ sections, uniform sections folded to one byte, and are saved gzipped per layer and server id under
  `config/hex/world-cache/`. `LobbyCheck` compares fresh reads against saved ones to catch a reused server id.
+ `SkyblockLocation.server` now holds the server id from `/locraw`, with an epoch so a reader can tell a fresh answer
  from the last server's.
+ `ClientLevelMixin` also feeds block changes to the world cache.

#### Scatha Tunnels

+ The tunnel search (`TunnelSearch`) is pure Kotlin over a `BlockGrid` and unit tested; it runs on a worker thread
  against the live cache.

## Version 1.13.0

### New Features

#### Block Protection

+ Added **Block protection**: choose block types you never want to break by accident, and Hex refuses to start
  breaking them — whether you click one or your crosshair slides onto one while you hold attack.
    + Rules work like block highlight's: pick blocks with the block picker, press **Add this** for the block you are
      looking at, or start from the **Crop stems**, **Farmland** and **Storage** presets. Each rule can be limited to
      one island.
    + **Only while holding** limits a rule to chosen items, by Skyblock ID or Minecraft ID — **Add held item** fills it
      in from your hand.
    + **Lock-on mining**: while you hold attack, only blocks of the kind you started on can break. Mithril's blocks,
      a gemstone's glass and pane, and an ore and its deepslate form each count as one kind.
    + Open it from the **Block Protection** tab of `/hexa config`, `/hexa protect`, or the unbound **Open Block
      Protection** and **Protect Block You Look At** keys.

#### Command Rings

+ Added **Command rings**: hold a key and a ring of commands appears around your crosshair. Move the mouse towards a
  slice and let go to run it; let go in the middle to cancel. The camera stays still and you keep walking while it is
  open.
    + Make as many rings as you like, each on its own key, with up to 12 slices. **Add warps ring** gives you a
      ready-made ring of Skyblock warps to start from.
    + A slice runs commands and chat lines with delays, or opens another ring in place like a folder.
    + Slices can show an item icon and their own colour, and can be limited to chosen islands.
    + Tap the key quickly to repeat the last slice you chose on that ring.
    + Hover and run sounds, size and colours are on the **Command Rings** tab of `/hexa config`. Open the rings with
      `/hexa ring`.

#### Privacy Mode

+ Added **Privacy mode**: one switch on the new **Privacy** tab of `/hexa config` that cuts Hex off from every external
  service. While it is on, Hex makes no update checks or downloads and does no trilleo.net sync — nothing leaves your
  computer.
    + Commands that would need the internet, such as `/hexa update` and `/hexa sync now`, say that privacy mode stopped
      them.
    + The setting belongs to your installation, so switching or pasting a config profile never turns it off.

### Improvements

#### Keybind Shortcuts

+ The action editor is now translated.

#### trilleo.net Sync

+ Syphoning shards now updates your attribute levels on trilleo.net: Hex reads the level from Hypixel's syphon
  message in chat, so you no longer need to open `/attributemenu` to sync your progress.
    + Turn it off with **Read syphon messages** on the **trilleo.net Sync** tab.
    + When Hypixel cuts a long syphon message short (*and 7 more...*), Hex offers a clickable `/attributemenu` to pick
      up the rest.
+ Opening the Hunting Box now also syncs the attribute level of every shard in it, read from each shard's tooltip.
+ Syphoning the last of a shard while looking at only part of the Hunting Box now sets its count to 0 on the site,
  instead of leaving the old count there.
+ Syphoning in the Hunting Box now sends one sync when you close it, rather than one a minute while it is open.

### Fixes

#### Freecam

+ Fixed the screen going blank (sky only, no input, not even Esc) for up to half a minute after warping with the
  freecam on. The freecam now snaps back to your body whenever you warp, switch servers or respawn.

### Technical Details

#### Privacy Mode

+ `HexNet` is now the only way the mod reaches the network: the updater and the trilleo.net API get their clients from
  `HexNet.client { … }`, whose `send` throws `PrivacyModeException` without connecting while privacy mode is on.
+ `NetworkGateTest` scans `src/main` and fails the build on any `HttpClient`, `URLConnection`, socket or HTTP library
  use outside `HexNet`, so a future feature cannot bypass privacy mode.

#### Command Rings

+ Ring segments are submitted to the GUI renderer as quads through a custom `GuiElementRenderState`, since the GUI
  toolkit only draws rectangles.
+ The mouse mixin hands look input to an open ring ahead of the freecam, and polls the ring keys once a frame so a ring
  opens before the first flick can turn the camera.
+ `KeybindManager.run` is public and `KeybindActionScreen` takes any action list, so rings share the shortcut runner and
  editor.

#### trilleo.net Sync

+ Reads are keyed by shard item ID as soon as they reach the sync thread, so a shard read by name in a menu and by
  attribute in a syphon message is one entry. The shard list's attribute names are kept apart from shard names
  (`Starborn` is both a shard and the Sun Fish's attribute).
+ A partial read never lowers a waiting attribute level, since levels only go up; a complete Attribute Menu read is
  still taken whole.
+ Hunting Box levels are kept only when the shard list confirms the tooltip's attribute belongs to that shard.

#### Block Highlight

+ The block picker now takes the list it edits and a callback instead of a block highlight rule, so block protection
  shares it.

## Version 1.12.4

### New Features

#### Share to Chat

+ Added **Share to chat**: press the **✉** button in the top-right corner of your inventory to open a panel that sends
  where you are to chat in one click.
    + Tick what to include: coordinates, island and area, server, held item, and the Skyblock date and time. Items with
      nothing to show right now are greyed out and left out of the message.
    + Pick the channel: all, party, guild, officer, co-op, or a private message to a player you name.
    + A live preview shows the exact command, with a length counter against Hypixel's 256-character limit.
    + **Send** sends it now, **Edit in chat** opens the chat box with it typed in, and **Copy** copies the message for
      pasting elsewhere.
    + Also opened with `/hexa share` or the unbound **Open Share To Chat** key. The panel remembers your last choices,
      and the **Share to Chat** settings tab can hide the inventory button.

### Improvements

#### Freecam

+ Your body now **glows** while the freecam is flying, so you can find it again through walls. Pick the colour (chroma
  included) or turn it off in the **Freecam** settings tab.
+ A **camera panel** just under the crosshair shows the camera's coordinates and block position, which way it faces
  (with the axis and yaw/pitch), how far it is from you, and its current speed. It can be hidden in the settings.

### Fixes

#### Freecam

+ Fixed terrain flickering in and out when the camera flies through solid blocks. The freecam now culls the world the
  way vanilla spectator mode does, so the view stays steady inside walls.

### Technical Details

#### Freecam

+ `CameraMixin` now answers `isSpectator()` as true inside `Camera.extractRenderState` while the freecam is active,
  which turns the section occlusion graph ("smart cull") off whenever the camera is in a solid render block — the same
  rule vanilla applies to spectators.
+ The player glow writes `outlineColor` from `EntityRenderDispatcherMixin` after the highlight rules, through the new
  `FreecamGlow`. `freecam.json` gains `glowPlayer`, `glowColor` and `showHud`.

#### Share to Chat

+ New `net.trilleo.chatshare` package. The inventory button is added through Fabric's `Screens.getWidgets` on
  `InventoryScreen` only, and follows the panel every frame so the recipe book cannot strand it. Every channel is sent
  as a Hypixel command (`/ac`, `/pc`, `/gc`, `/oc`, `/cc`, `/msg`), so `/chat` mode never changes where a message goes.
  Settings are saved in `config/hex/chat_share.json` and follow config profiles.

## Version 1.12.3

### New Features

#### Block Highlight

+ Added **Block highlight**: choose block types and every one of them in the loaded world gets a coloured box around
  it, so a Mithril vein or a gemstone pocket stands out from across a cave.
    + One rule can name any number of blocks, with its own colour (chroma included), island and range.
    + Pick blocks in a searchable block picker with icons, or look at a block and press **Add this**, run
      `/hexa blocks add`, or bind **Highlight Block You Look At**.
    + **Presets…** adds ready-made rules for Mithril, Titanium, Glacite, Umber, Tungsten, treasure chests, all twelve
      gemstones and the vanilla ores. `/hexa blocks preset <name>` does the same from chat.
    + Only blocks with a face open to the world are outlined, and terrain hides the boxes like the blocks themselves.
      A per-rule **See through walls (X-ray)** switch exists for places where that is allowed — not Hypixel.
    + Tab settings for the default colour, fill opacity, outline width, how many boxes to draw at once, chroma speed
      and Skyblock only. Rules are saved in `config/hex/block_highlights.json` and follow config profiles.

### Technical Details

#### Block Highlight

+ New `net.trilleo.blockhighlight` package. `BlockScanner` scans each chunk once on arrival, skipping any 16³ section
  whose palette cannot hold a wanted block, within a 3 ms budget per tick, nearest chunks first. It rescans only when a
  fingerprint of the live rules changes, so colour and range sliders never trigger a rescan.
+ New `ClientLevelMixin` hooks `ClientLevel.sendBlockUpdated`, so the changed block and its six neighbours are judged
  again on the next tick. Edge blocks of neighbouring chunks are judged again when a chunk loads.
+ `BlockHighlightRenderer` draws through the game's gizmo shapes, as region previews do, so there is no render code of
  its own. Boxes are depth tested unless the rule sees through walls.
+ `Feature` gains `onChunkLoad` / `onChunkUnload`, fed from Fabric's `ClientChunkEvents` in `Features`.

## Version 1.12.2

### New Features

#### trilleo.net Sync

+ Added **trilleo.net sync**: Hex reads your attribute levels and Hunting Box in game and uploads them to your
  [trilleo.net](https://www.trilleo.net) account, one collection per Skyblock profile.
    + Link once with `/hexa sync link`: Hex shows a code in chat and a link to confirm it on the site. No password is
      ever typed into Minecraft.
    + Open `/attributemenu` or `/huntingbox` and page through it. A few seconds after you close it, the changes go up,
      at most once a minute. A chat line says how many levels and counts changed; hover it for the list.
    + Reading every page sends the whole list. Skipping a page, or searching the Hunting Box, sends only the shards you
      saw, so nothing you did not look at is touched.
    + `/hexa sync` shows the link and the profile Hex sees, `/hexa sync now` uploads at once, and `/hexa sync unlink`
      revokes the token. All of it is also in the new **trilleo.net Sync** tab of `/hexa config`.

### Technical Details

#### trilleo.net Sync

+ New `net.trilleo.sync` package: `ShardReader` polls open container screens, `MenuSession` decides between the API's
  `replace` and `merge` modes, `SyncQueue` debounces, batches and retries on one background thread, and
  `TrilleoAccount` runs the device-code link flow.
+ The token is stored in `config/hex/trilleo-account.json`, keyed by API address. That file is deliberately not
  registered with `ConfigRegistry`, so profiles and the clipboard export never contain it. It is written owner-readable
  only where the filesystem supports that, and never logged.
+ Shard names are resolved to Hypixel item IDs with the site's `GET /v1/skyblock/shards` list, because 17 shards are
  named differently from their IDs. `SHARD_<NAME>` is the fallback.
+ New shared `skyblock.SkyblockProfile` reader: profile ID from the `Profile ID:` chat line, name from the profile chat
  messages or the tab list, game mode from the sidebar or tab list symbols. `Sidebar` now exposes its title.
+ Retries reuse the request's `syncKey`, so a sync whose answer was lost is never applied twice.

## Version 1.12.1

### Improvements

#### Minecraft 26.2

+ Hex now runs on **Minecraft 26.2**. It needs Fabric API built for 26.2 (`0.161.0+26.2` or newer). This build no
  longer loads on 26.1.2. Your settings, keybinds and profiles carry over unchanged.

### Technical Details

#### Minecraft 26.2

+ Moved to Minecraft 26.2 and Fabric API 0.161.0+26.2. The compile-only Mod Menu dependency moves to 20.0.2, which is
  the 26.2 line. The Gradle wrapper moves to 9.7.1. Fabric Loader, Kotlin and Fabric Language Kotlin are unchanged.
+ Screens now live on `Gui`: `minecraft.screen` / `minecraft.setScreen(...)` became `minecraft.gui.screen()` /
  `minecraft.gui.setScreen(...)`, and `Screen.minecraft` is non-null. Titles and the boss bar overlay moved to the new
  `Gui.hud`.
+ `ChatFormatting` no longer carries colours. The colour picker's vanilla palette and legacy `&` codes in chroma text
  read them from `TextColor.fromLegacyFormat`. The highlight editor checks entity types against the entity registry
  now that `EntityType.byString` is gone.
+ `ItemInHandRenderer.renderArmWithItem` was renamed `submitArmWithItem` with the same parameters, so the hand display
  mixin now targets that name.

## Version 1.12.0

### New Features

#### Sound Sequences

+ Added **sound sequences** — sounds made of several of the game's own sounds, with an order and a delay, built on a
  timeline. Anywhere the mod could play one sound, it can now play a whole phrase.
    + **A multitrack editor.** A ruler along the top, eight tracks under it, and one clip per sound sitting where its
      time puts it. Drag a clip to retime it, drag it up or down to move it between tracks, drag on empty space to
      select a group, and drag on the ruler to scrub. Each clip shows its volume as its fill height, so a quiet step
      reads as a short block without selecting anything.
    + **A grid you can build a rhythm on.** The ruler is marked in seconds and ruled in beats at a tempo you set, with
      snapping to 1/4, 1/8 or 1/16 of a beat — or off. Hold **Alt** while dragging to ignore it. Changing the tempo
      re-rules the grid and never moves a sound you have already placed.
    + **Note block sounds are set by note, not by number.** Choose a note block sound and its pitch row becomes
      F#3 to F#5, which is the range a note block actually has, and the clip labels itself with the note.
    + **Keyboard throughout** — Space plays and stops, Delete removes, Ctrl+D duplicates, Ctrl+A selects everything,
      Ctrl+Z undoes, the arrow keys nudge by one grid step, and Ctrl+scroll zooms about the pointer.
    + **The playhead tracks the audio** rather than approximating it, so a sixteenth-note pattern sounds even and looks
      even at the same time.
    + Sequences are reached from the new **Sounds** tab of the settings menu, and from the sound picker itself.

#### Sound Picker

+ Added the **sound picker** — one screen for choosing every sound in the mod, the way the colour picker is one screen
  for every colour.
    + **Browse or search every sound the game has**, including any another mod added, grouped by kind. Searching
      understands that nobody types the namespace, so `note_block.pl` finds the pling.
    + **Hear it before you keep it.** Every row has a play button, choosing a sound previews it, and the pitch and
      volume sliders are on the same screen — so setting a pitch and hearing it is one workflow instead of two.
    + **Choose a sequence instead**, or **None** where making no sound is a real answer.

#### Feedback Sounds

+ The short clicks the mod makes when you toggle something, capture something, or press a key that could not do anything
  are now **settings** rather than fixed. Five of them — switched on, switched off, refused, captured, control switched
  — each on the **Sounds** tab, and each able to hold a sequence like anything else. They start on exactly the sounds
  and pitches they made before, so nothing changes until you change it.

#### Sequence Presets

+ Added five ready-made sequences — **Alarm**, **Chime**, **Fanfare**, **Countdown** and **Coin** — that can be added
  and then edited freely. As with reminder presets, a later version can improve one you have not touched without
  overwriting one you have.

### Improvements

#### Reminders

+ The sound id, pitch and volume rows are now one **Sound** row that opens the sound picker. The id no longer has to be
  typed from memory, and a reminder can now play a sequence.

#### Regions

+ The sound id, pitch and volume rows are now one **Sound** row that opens the sound picker.

#### Entity Highlight

+ The sound id, pitch and volume rows are now one **Sound** row that opens the sound picker.

#### Chat Highlight

+ The sound id, pitch and volume rows are now one **Sound** row that opens the sound picker.

#### Titles

+ The sound id, pitch and volume rows are now one **Sound** row that opens the sound picker, so a title's sting can be a
  sequence.

### Technical Details

+ All audio now goes through one path, `net.trilleo.sound.SoundPlayer`. `Notify` no longer plays sounds at all and its
  `uiSound` overloads were deleted rather than deprecated, so the compiler named every remaining caller.
+ A sequence is named by a value rather than by a new field: a sound setting still holds one string, and `"@my-sequence"`
  is a third thing it can say alongside a sound id and an empty value — `net.trilleo.sound.SoundValue`, modelled on
  `ColorValue`. No config file changed shape, and an older build reading a newer config falls back to a click rather
  than failing.
+ Steps are scheduled against a monotonic clock and advanced from the client tick, the HUD frame callback and the
  editor's own render, because no one of the three fires in every case. A tick alone is 50 ms, which cannot express a
  sixteenth note at 120 BPM.
+ New `SoundEntry` config row type and `ConfigCategory.Builder.sound`, mirroring the colour row. The inspector in the
  sequence editor is a `ConfigEntryList` fed a throwaway category, the same way the other object editors work.
+ The sound picker commits on **Done** rather than applying live. It opens a sub-screen, and Minecraft calls `removed()`
  on every hand-off, so the colour picker's revert-on-removed idiom would have discarded the player's choice the moment
  they went to edit a sequence.
+ Sequences live in `config/hex/sounds.json` and travel with config profiles.

## Version 1.11.3

### New Features

#### Mouse Sensitivity

+ Added **sticky angles** to the sensitivity hold: while the keybind is held, your view is drawn onto round angles it
  comes near and settles on them exactly. Yaw is a decimal, so "facing south" is 180.000 and there is no landing on it
  by hand — which is a problem, because a wall, a portal or a row you want to build along is almost always on one of
  those angles.
    + **It pulls, it does not snap.** The pull exists only near an angle, fades to nothing at the edge of its reach, and
      is zero again once you are on the angle — so nothing ever jumps, and an angle you are turning past lets go as you
      leave it. What breaks you free is *speed*, not distance: at the default settings a deliberate turn passes an angle
      without noticing it, and slowing down to place a shot hands the angle control.
    + **Both axes, every 45° by default** — the four block faces and the diagonals for yaw, and level, straight up,
      straight down and the halfway looks for pitch. **Yaw angles** and **Pitch angles** each choose between every 90°,
      45°, 30°, 15°, or off.
    + **Reach** and **Pull strength** set how close an angle has to be before it pulls at all (6° by default) and how
      hard it pulls once you are inside that (50%).
    + **Stickier as you slow down** grows both as the wheel takes you further below your own sensitivity, so scrolling
      down to aim carefully also makes the angles easier to land on. On by default.
    + **Only while the key is held.** Let go and your aim is vanilla's, untouched, in every respect — and nothing sticks
      at all while the freecam is flying.
+ Added **Custom angles…**, an editor for angles of your own on top of the regular intervals — for the dungeon wall that
  runs off true, or the direction one particular NPC stands in.
    + **Capture yaw** and **Capture pitch** record the direction you are facing *right now*, which is the only practical
      way to name such an angle: the world is still behind the open screen and you have not turned. **Add** gives an
      empty row to type one into instead.
    + Each row carries a switch, a Yaw/Pitch button, the number and delete, and names the direction it points ("south",
      "level", "straight up") beside the angles that have one. A row switched off stays in the list without catching,
      which is how you find out which of several angles is the one getting in your way.
+ Added a **readout under the crosshair** while the key is held, showing where the wheel has taken your sensitivity as a
  percentage of your normal one — the hold was otherwise invisible, and there was no way back to a value you liked
  except by letting go and starting again. When the view settles on a sticky angle, the readout names it, which is how
  you tell "close to south" from "on south". Turned off with **Show readout**.

### Technical Details

#### Mouse Sensitivity

+ The magnet runs at the tail of `MouseHandler.turnPlayer`, on the rotation the mouse has just produced, and applies
  itself through `LocalPlayer.turn` — the one path that carries the previous-tick rotation along, so the camera never
  interpolates from where the view no longer is. It uses the real-time delta that method is already handed, so the pull
  is the same at 30 fps and at 300.
+ The three new switches are stored nullable and read as "absent means on", so a `sensitivity.json` written before this
  release does not load as a silently disabled feature.

## Version 1.11.2

### New Features

#### Titles

+ Added the **title helper**: one editor for every title in the mod, opened by **Title style…** in a reminder, region,
  entity highlight or chat highlight editor. All four used to carry their own three settings for a subtitle, a colour
  and a duration; they now share one editor, so every title has the same controls and a title set up in one feature
  looks the way it does in the next.
    + **You write a title rather than configuring one.** The screen is a live editor like the notebook's: two text
      boxes, a formatting toolbar over them, and the title itself drawn above and updating as you type. The preview is
      built by the same code that draws the real thing, so colours, styles and flowing chroma all look there exactly as
      they will in play.
    + **The toolbar writes the `&` codes for you.** **B**, **I**, **U**, **S** and **K** put bold, italic, underline,
      strikethrough and obfuscated at the cursor; **&** opens a palette with Minecraft's sixteen colours, chroma, a
      reset, the colours you picked recently anywhere in the mod, and a field for any `#RRGGBB`. A code applies from
      where you put it, so one line can carry several colours — `&fBOSS &c&lINCOMING` is white, then bold red.
    + **The big line usually needs no words.** The alert already has a message, so a line of nothing but codes *styles*
      that message: `&c&l` means "my message, in bold red". Type words and they replace it instead. The box shows the
      alert's own message as its hint, so which one you have written is visible before you leave.
    + **Chroma titles actually flow.** A title used to be drawn once from a fixed component, so a flowing colour in one
      could not move; it re-renders itself every frame now, and both lines can flow.
    + **All three fade timings, not just one.** Fade in, time on screen and fade out are set separately, from instant up
      to thirty seconds of dwell — enough for a warning you want up until you have dealt with it.
    + **A sound of its own**, with a sound id, pitch and volume, played the moment the title appears. Separate from the
      alert's own sound action, so an alert can have both, either, or neither.
    + **Presets** — Info, Success, Warning, Alert and Chroma — write a ready-made set of codes at the front of both
      lines and set a sound, in one click. A starting point rather than a mode: the codes are then ordinary text you can
      edit, your words and timings are left alone, and the row reads **Custom** again once they no longer match.
    + **Preview** fires the title for real behind the open menu, so the fades and the sound can be judged too.
+ Added the **Titles** tab to `/hexa config`, for what is true of every title at once: a master switch, a master switch
  for title sounds, the colour each line starts from when its own codes do not set one (through the universal colour
  picker, chroma included), the shared chroma speed and width, and the timings a newly created title starts with. The
  default colours are read every time a title appears, so changing one restyles every title that never set its own.

### Fixes

#### Config

+ **A config file Hex cannot read is no longer destroyed.** It fell back to defaults and logged the failure, and then
  the next save wrote those defaults straight over the file — so a single bad field cost you every rule, region or
  reminder in it, seconds later, without anyone touching anything. The unreadable file is now renamed to
  `<name>.json.broken` first, so the session starts from defaults but the data is still there to be corrected and
  renamed back. An existing `.broken` file is never replaced: it is the copy that holds your data.

### Improvements

#### Config

+ Config files no longer escape `&` as `&`. It was always valid JSON and always unreadable, and a title line is mostly
  `&` codes — so the field you are most likely to open the file to edit is now the one that reads plainly. Files already
  carrying the escapes load unchanged and come out plain on the next save.

### Technical Details

#### Titles

+ `net.trilleo.title` replaces `net.trilleo.util.Titles`. `TitleSpec` is the single model for "what a title looks and
  sounds like" — two lines of source, three timings and a sound — `Titles.show` is the only thing in the mod that calls
  `Gui.setTitle`, and `TitleEditScreen` is the only place a title's settings are spelled out.
+ A title line is one string of `&` codes and words rather than a colour field and five style flags. The codes already
  said all of it and said it *per segment*, which no arrangement of switches can: `&c&lBOSS &einbound` is one line in
  two colours. `TitleFormat` is the shared reading of that string, over a new public `Chroma.codeLengthAt` so what it
  calls a code is exactly what the parser will.
+ Chroma in a title needs no mixin: `Gui.setTitle` takes the `Component` *interface* and `Gui.extractTitle` re-reads the
  field every frame, so `Titles` hands it a component that rebuilds itself when asked. A title with nothing to animate
  still gets a plain component and pays nothing. The editor's preview calls the same builder.
+ Existing titles are migrated on load. `ReminderAction`'s `subtitle`, `titleColor` and `titleSeconds` are folded into
  the new `title` block and then dropped from the file, so `reminders.json`, `regions.json`, `highlights.json` and
  `chathighlights.json` come out clean on the next write. The old colour becomes a leading `&#RRGGBB` code, which is
  what it always meant — it could only tint the alert's message, never replace it. A hand-edited file still naming an
  old key goes on working.
+ `TitleSpecCompat` also reads the brief shape in which a title line was an object of a colour and five style flags —
  one that existed between two commits on `master` and never in a release. It is carried because the failure was not a
  title falling back to plain: GSON meets it as a type mismatch, so the *whole config file* failed to parse and took a
  set of rules with it.

## Version 1.11.1

### New Features

#### Mouse Sensitivity

+ Added the **sensitivity hold**: bind **Hold To Adjust Sensitivity** under Options → Controls → **Hex**, hold it, and
  the scroll wheel changes how fast you turn. Let go and your own sensitivity comes straight back — nothing is saved
  over, so the setting you had is the setting you keep.
    + **Steps are a percentage of the current value, not a fixed amount**, so one notch is worth the same wherever you
      are: at the default 10%, a step down from 100% lands on 90% and a step down from 10% lands on 9%, instead of
      hitting zero. Set the step on the **Sensitivity** tab of `/hexa config`.
    + **Snap on press** applies a multiplier the instant the key goes down, before you scroll at all. Set it to 40% and
      the key is instant precision aim for a long bow shot or a small NPC; leave it at 100% to start from where you
      already were.
    + The wheel is taken away from the hotbar while the key is held, so your slot does not change underneath you.

## Version 1.11.0

### New Features

#### Colour Picker

+ Added the **colour picker**: one screen for every colour in the mod, opened by the swatch beside any colour setting.
  Entity Highlight, Chat Highlight, Regions, Reminders, Item Customization and the Notebook all pick colours the same
  way now, instead of each offering a bare hex field.
    + **Four ways to find a colour**, because people arrive knowing different things: a saturation/value field with a
      hue bar to hunt by eye, a hex field for one copied from somewhere else, R/G/B fields for one written down as
      numbers, and swatches for the colours worth having a name for.
    + **Minecraft's sixteen** — the `&0`–`&f` colours, named — so "the same gold the legendary items use" is a click
      rather than a look-up.
    + **Twelve presets** Minecraft has no code for: orange, teal, violet, coral and the rest.
    + **Recent colours, shared across the whole mod.** A colour picked for a region is one click away the next time a
      highlight or a note needs it, which is what makes two features match without typing digits twice.
    + **Copy and paste**, accepting `#RRGGBB`, `RRGGBB` and `0xRRGGBB` — the three spellings a colour actually arrives
      in.
    + **It applies as you drag**, like every other settings row, so a region box or a HUD panel behind the screen
      recolours as you go. Cancel or Escape puts the original back.
+ **Chroma is now a colour, not a switch beside one.** The picker offers it wherever a colour can flow, and the separate
  "Chroma" toggles on a chat rule and an item customization are gone — one control instead of two that could disagree.
  Existing configs are migrated on load, so a rule or an item that was flowing goes on flowing.
+ **Chroma reaches four more places**: the entity glow outline, region boxes, the reminder panel's background, text and
  flash colours. Each of those tabs gains its own **Chroma speed** slider, matching the ones Item Customization and Chat
  Highlight already had.
+ Colour settings that mean "leave it alone" — an item's name colour and dye, a note's colour — now have a **None**
  button, so a colour set by mistake can be cleared instead of being stuck.

### Improvements

#### Notebook

+ The editor's colour palette reads the same colour table and the same recent colours as the picker, and gains a row of
  recent colours that writes `&#RRGGBB` for you.

### Technical Details

#### Colour Picker

+ Added `net.trilleo.color`: `ColorValue` defines what a colour setting may hold — a hex string, `"chroma"`, or
  nothing — plus the palettes and the parsing; `ColorConfig` persists the shared recent colours at
  `config/hex/colors.json`; `ColorPickerScreen` is the screen. `ColorValue.parse` is stricter than
  `HexColor.parse`, demanding exactly six or eight digits, so a half-typed value reads as "not a colour yet"
  rather than as a very dark blue.
+ `ColorEntry` gained `chroma` and `optional` flags and `ConfigEntryList.ColorRow` now opens the picker, so a feature
  asking for `color(...)` inherits every part of it. There is deliberately no second way to pick a colour: a new feature
  that calls `ConfigCategory.Builder.color` is consistent without trying to be.
+ Chroma migrated from a boolean to a value. `ChatHighlight.chroma` and `ItemCustomization.chroma` are read one last
  time through a `@SerializedName("chroma")` nullable, folded into the colour by each config's normalizer, and then
  dropped — GSON omits a null field, so the key leaves the file on the first write back.
+ `HighlightTracker.Match` carries the components whose colour follows a chroma rule and `HighlightLookup`
  recolours them **in place** each frame: `MutableComponent.withColor` mutates and returns the same object, so the name
  tag the scan published keeps its identity and the tracker's identity-keyed `markedTags` set goes on recognising it.
  Rebuilding them per frame would have quietly broken the marked-name scaling.
+ Region boxes resolve their colour on the tick they are emitted and the reminder panel on the frame it is drawn, so
  both flow without either caching a colour that changes.
+ Chroma has no alpha byte of its own, so each alpha-carrying consumer supplies one: a chroma region keeps the stock
  preview colour's transparency and a chroma panel background the stock background's, while panel text stays opaque.
+ `ColorConfig` is registered `global`, so config profiles neither capture nor restore the recent-colour list — it is a
  record of what the player has been doing, not a loadout.
+ `RegionEditScreen` drops its live preview in `onClose` rather than `removed`, so opening the picker from it leaves the
  box on screen; `RegionRenderer.tick` clears a stale focus when no screen is open at all.
+ The notebook's palette reads `ColorValue.VANILLA` instead of its own copy of the sixteen, which retires sixteen
  duplicated translation keys. It stays an inline panel rather than becoming a button that opens the picker: leaving the
  editor and coming back would lose the caret and selection the colour is meant to apply to.

## Version 1.10.3

### New Features

#### Chat Highlight

+ Added **Chat Highlight**: words you choose, picked out of chat in a colour you choose. A rule watches for a piece of
  text, and when a message contains it the matching words are repainted — the sibling of Entity Highlight, for the half
  of Skyblock that arrives as text rather than as a mob.
    + **Colour and style.** Any colour, plus bold, italic, underline, strikethrough and scrambled. **Chroma** flows the
      match through the rainbow, and it genuinely flows — chat is not redrawn from scratch the way an item name is, so
      Hex marks the run and recolours it every frame instead. Speed and width are shared with the rest of the mod.
    + **Paint** covers either the words that matched or the whole message, for a broadcast that is easier to spot as one
      coloured row.
    + **Marks before and after** put text like `»` and `«` either side of the match — visible in a screenshot and to a
      colour-blind player, which a colour is not.
    + **Channel** restricts a rule to public, party, guild, officer, co-op or private chat, so "my name" can highlight
      in party chat without firing on every guild message.
    + **Islands** restricts a rule to one or several islands, comma-separated — `hub, dwarven mines` — or anywhere when
      left blank.
    + **Hide the message** drops a matching line from chat entirely. It still counts as a match, so one rule can silence
      spam and keep its sound; and a hidden line still reaches reminders and command suggestions.
    + **Announce matches** fires a title and a sound, with the cooldown, subtitle, colour and pitch controls Entity
      Highlight already has.
    + Clicking and hovering still work over highlighted text: Hex repaints the words inside Hypixel's own message rather
      than rebuilding it, so a party invite stays clickable.
+ The editor previews the rule on a sample line as you write it, chroma and all — chat has no crosshair to point at
  something with, so the preview and `/hexa chat test <line>` are how a rule is checked without waiting for a message.
+ Added `/hexa chat` — `add`, `list`, `edit`, and `test <line>` to run a line of your own past your rules.
+ Added the **Open Chat Highlights** keybind, unbound by default.

### Technical Details

#### Chat Highlight

+ Added `Feature.onChatModify`, wired once to `ClientReceiveMessageEvents.MODIFY_GAME` in `Features.bootstrap`.
  `ALLOW_GAME` can only swallow a message and `MODIFY_GAME` can only replace it, so restyling chat needed the second
  hook; the result is folded through the features in registration order.
+ `ChatHighlightFeature` is registered last of the chat readers. Chat fans out with `all { … }`, which stops at the
  first feature that refuses a message, so hiding a line any earlier would have hidden it from reminders too.
+ `ChatHighlighter` matches on the raw flattened text rather than `TextClean.strip`, because stripping moves the offsets
  the repaint depends on; it rebuilds through `Component.visit` and `Style.applyTo` so click and hover events survive.
  Matching is `String.indexOf` only — no regex, and so none of `ChatMatcher`'s backtracking hazards — with the output
  bounded instead at 512 searched characters and 64 highlighted runs per message.
+ Animated chroma is a `ChatComponentMixin` on the two drawing `ChatGraphicsAccess` implementations, wrapping each
  line's
  `FormattedCharSequence`. Marked runs carry `hex:chroma`, a font asset copying vanilla's `minecraft:default` provider
  list so glyph widths — and therefore wrapping and click hit-testing — are unchanged. The click-only implementation is
  deliberately not touched, and the wrapper is skipped entirely when no enabled rule uses chroma.

## Version 1.10.2

### Improvements

#### Entity Highlight

+ A rule now marks a **distant mob's name tag**, rather than doing nothing until you are close enough to see the mob.
  Hypixel sends a far-away mob as its floating name and nothing else, so there is no body to draw an outline around; Hex
  wraps that name in arrows in the rule's colour instead — `▶ ✦ Lapis Zombie 100/100❤ ◀` — leaving Hypixel's own colours
  and health bar readable. Walk closer, the mob arrives, and it glows the ordinary way.
    + Nothing to switch on: any existing name rule starts doing this. A **type** rule cannot, since a mob that has not
      been sent has no type to match on.
+ Added **Marked name size** to the Entity Highlight tab: how much bigger a marked name tag is drawn, from `1.00×` to
  `4.00×`, half again as big to start with. At the range a mob is name-only, a tag at its ordinary size is a few pixels
  tall.
    + It grows the name about the point it hangs from, so the tag stays over the spot the mob will appear at however
      large it is drawn, and it follows the slider as you drag it rather than waiting for the next scan.

### Technical Details

#### Entity Highlight

+ `HighlightTracker.Match` now carries the marked-up name tag and whether the glow can draw at all, both decided at scan
  time; `HighlightLookup` still does nothing per frame but read the table.
+ The glow colour is no longer written for a marker armor stand. `ArmorStandRenderer` returns no render type for one, so
  the write drew nothing while still switching the whole entity outline pass on for that frame.
+ Added `EntityRendererMixin`, which scales a marked name tag in `submitNameDisplay`. The scale is applied between a
  move to the tag's anchor and back, so vanilla's own anchoring translation is not multiplied by it; the tracker
  publishes the name tags it wrote as an identity set, which is how the render path recognises one without a field added
  to every `EntityRenderState` in the game.

## Version 1.10.1

### New Features

#### Entity Highlight

+ Added **entity highlight**: a list of rules saying which entities to light up, in what colour, and whether finding a
  new one should announce itself. Open it from the **Entity Highlight** tab of `/hexa config`, from
  `/hexa highlight edit`, or with the **Open Entity Highlights** keybind.
+ A rule matches either on the **name** — any fragment of it, ignoring colours and capitals — or on the **entity type**,
  written as an id such as `minecraft:zombie`.
    + On Hypixel a mob's name floats on a separate invisible marker above it, so a name rule follows that link and
      lights up the **mob**, not the marker. A hologram that labels nothing still matches on its own name.
    + An unknown entity id is reported in the editor, rather than leaving a rule that quietly catches nothing.
+ Each rule carries its own **glow colour**, a **range** past which it stops applying, and an optional **island** so the
  same name can mean different things in different places.
+ **Announce new ones** fires a title and a sound the first time each matching entity is seen, with the same colour,
  subtitle, duration, pitch and volume controls reminders and regions already have. A **cooldown** keeps a pack that
  spawns together down to one announcement.
    + "New" means an entity that has not been seen before, not one that has come back into range — a mob that wanders
      out of sight and returns stays quiet. Leaving the world forgets everything, so arriving somewhere is announced.
+ **Show label** floats the rule's name over everything it matches, in the rule's colour, optionally with the distance.
  It never covers up a name the game was already showing.
+ Added **Add this** and the **Highlight What You Look At** keybind, which read the entity under your crosshair and
  build a rule from it — Hypixel's mob names are not something anyone can spell from memory.
+ Added `/hexa highlight nearby`, which prints the type id and the resolved name of everything within 24 blocks. Those
  are the exact strings a rule matches against, so it is somewhere to copy a name from rather than guess at one.
+ Added `/hexa highlight add`, `list` and `edit`, and the **Open Entity Highlights** and **Highlight What You Look At**
  keybinds, both unbound by default.
+ The entity id field **completes as you type**, the way the chat box completes a command: a list drops down, **Tab**
  takes the highlighted entry and pressing it again walks on, the arrow keys move through it, and a click takes the one
  you clicked.
    + Matches on the part after the colon come first, since nobody types the namespace — but `spider` still finds
      `minecraft:cave_spider`, because a match anywhere in the id counts too.
    + An empty field offers every entity the game knows, so the whole set is browsable without knowing a name to start
      from. The list comes from the game's own registry, so it covers anything another mod registers.

#### Config Menu

+ Settings text fields can now offer completions. Only the entity id field uses this today; every other text field is
  unchanged.

### Technical Details

#### Entity Highlight

+ The glow is vanilla's own entity outline, coloured per entity by writing `EntityRenderState.outlineColor` from a mixin
  at the return of `EntityRenderDispatcher.extractEntity`. That is the only point where both halves work: the colour has
  to be in place before `LevelRenderer` checks `appearsGlowing()` to decide whether the outline pass runs at all, and
  vanilla's own extraction overwrites the field partway through. No render pass, no shader and no per-frame geometry
  belongs to this feature.
+ The floating label reuses vanilla's name-tag renderer by writing `nameTag` and `nameTagAttachment` on the same render
  state. Both are written together because vanilla only fills the attachment inside the branch where it decided to show
  a name, leaves it stale otherwise, and dereferences it without a null check.
+ Matching, name resolution and distance work all happen on a tick in `HighlightTracker` and publish an immutable table
  keyed by entity id. The render hook does one map lookup per entity and early-returns on a single volatile read when
  nothing is highlighted.
+ Name-tag resolution queries for a mob beneath a marker only for markers whose text some rule already wants, which on a
  crowded island turns a query per name tag into a query per match.
+ Highlights reuse `ReminderAction` and `ReminderActions.run` rather than growing a parallel alert pipeline, so
  reminders, regions and highlights all deliver a title and a sound through one implementation.

#### Config Menu

+ `TextEntry` gained an optional `suggestions` provider returning the field's whole vocabulary; filtering and ranking
  live in one place (`Suggestions`) rather than at each call site, and the entry model stays free of GUI types.
+ The completion popup is drawn by `ConfigEntryList` after its rows rather than by the row that owns it. A row draws
  inside the list's scissor, so anything it put below itself would be clipped and then painted over by the next row. No
  host screen changed.
+ The popup deliberately does not claim Escape: `Screen.keyPressed` answers it before any child sees it, so a
  dismiss-on-Escape would have been code that never runs.

## Version 1.10.0

### New Features

#### Notebook

+ Added a **notebook**: somewhere to write things down without leaving the game. Notes are written in **Markdown**, kept
  between sessions, and reachable from the new **Notebook** tab of `/hexa config`, from `/hexa note`, or from the new
  **Open Notebook** keybind (unbound by default, under **Hex** in Minecraft's controls).
+ The browser lists every note with its colour, icon, title and opening line, and has a sidebar that filters by **All
  notes**, **Pinned**, or any folder or tag you have used. Folders and tags are never created or deleted — they exist
  exactly as long as a note uses them.
+ Added **search** across everything at once: titles, folders, tags and the text of the notes themselves, showing the
  line each note matched underneath it.
+ Each note has a title, a folder, any number of tags, a colour, an item icon, and a pin that keeps it at the top of the
  list. The list can be sorted by last edited, newest, title, or by hand.
+ Added **export** and **import** through the clipboard. An exported note carries its folder, tags, colour and icon
  along with its text, so a note you send someone arrives exactly as you filed it. Plain Markdown from anywhere else
  imports too — it simply arrives unfiled, titled after its first heading. Importing never overwrites an existing note.
+ Notes are stored as ordinary `.md` files, one per note, under `config/hex/notebook/notes/`. You can open one in a text
  editor, and **dropping a Markdown file into that directory imports it**, whatever wrote it.
+ Notes are kept per installation rather than per config profile, and are left out of the clipboard settings blob:
  they are things you wrote, not a settings loadout, so switching profiles never swaps them. Only the notebook's display
  settings, in `config/hex/notebook.json`, travel with a profile.
+ `/hexa note` gained `list`, `new`, `open`, `search`, `export` and `import`. A note is looked up by title — exactly
  first, then ignoring case, then by prefix — so `/hexa note open mining` finds "Mining routes".
+ Added a **formatting toolbar** to the note editor, working the way a word processor's does: select text and press
  **B**, *I*, strikethrough or code; press **H1**, **H2**, bullet, numbered, check box or quote to change the whole
  line; insert a divider or a link. Every button is a toggle, the selection survives the press so two styles can be
  applied in a row, and **Ctrl+B**, **Ctrl+I** and **Ctrl+E** do the three commonest from the keyboard.
+ Added a **colour palette** to the editor — Minecraft's sixteen colours, **chroma**, and a swatch back to plain. It
  writes `&c` codes into the note, so colours survive an export and read the same as a customized item name does.
+ Added a **live preview** beside the source, updated as you type: headings at their own size, real bullets and check
  boxes, a bar down quotes, code on a slab, dividers as lines, and every colour and chroma run in colour. The toolbar's
  right-hand button switches between **Source**, **Split** and **Preview**, and the choice is remembered as the new
  **Editor layout** setting.
+ Added a **View** button to every note in the browser, opening the note full width with nothing to edit — and **check
  boxes you can still tick**. Clicking a task line writes the `x` into the note itself, so a checklist is usable while
  you play instead of being a picture of a checklist.
+ **Tables are now drawn** in the preview and the reading screen: aligned columns, a bold header on its own row, and the
  `:---:` markers respected. A cell too wide for its column **wraps onto as many lines as it needs** — a table never
  hides part of what you wrote — and cell text sits in the middle of its cell, so a short cell beside a wrapped one
  still lines up with it. The toolbar's **⊞** button drops in an empty one.
+ The colour palette now takes **any colour, not just Minecraft's sixteen**: type `#RRGGBB` in the palette's field and
  press the swatch beside it. It writes a `&#RRGGBB` code — the spelling other Skyblock mods and server plugins already
  use — which works anywhere a colour code does, [chroma text](https://github.com/Trilleo/Hex/wiki/Chroma-Text)
  included, so item names can use it too.
+ Added a **Line spacing** setting to the **Notebook** tab: extra space between the lines of a rendered note, in both
  the editor's preview and the reading screen. The stock setting is roomier than before, and it goes from lines touching
  to double-spaced. The editing pane keeps Minecraft's own line height, which is fixed.
+ Added a **Background opacity** setting to the **Notebook** tab: how solid the browser and the editor are, from
  see-through to a flat backdrop. The writing area is no longer a slab of black — it uses the same setting, and keeps
  its outline at every value so you can still tell where it ends.

### Technical Details

#### Notebook

+ The note's **markdown source is canonical**, not a parsed tree. The block model the visual editor will work on is a
  projection of that string, which is what makes the round trip total: anything the parser cannot yet model still
  survives, because the text it came from is what is on disk.
+ Each note file carries its metadata in a `---hex` front-matter header, serialized as a `NoteMeta` through the shared
  GSON instance — no second schema. That is what makes a `.md` file a *complete* note, makes `index.json` a disposable
  cache that is rebuilt from the files when it is missing or damaged, and makes export nothing more than the file's own
  text. The header is fenced with `---hex` rather than `---` so a horizontal rule in the body cannot truncate a note.
+ `NotebookStore` follows the `ModelStore` discipline: debounced (two seconds, longer than a settings write and far
  shorter than the suggestion model's), dispatched on one daemon thread, written atomically, and version-guarded — an
  `index.json` from a newer Hex is read around rather than overwritten, and a note file from a newer Hex is shown
  read-only.
+ Extracted `AtomicWrite` from `ModelStore` — temp sibling plus `ATOMIC_MOVE` with a plain-replace fallback — so the two
  things in the mod that must never lose a file share one implementation.
+ Added a **JUnit 5 test source set** under `src/test/kotlin`, the first tests in this repository, covering the pure
  logic that touches no Minecraft runtime: the front-matter round trip and `NoteMeta`'s repair of GSON's reflection
  gaps. Run with `./gradlew test`.
+ Fixed a crash when the notebook was opened from the title screen. Item components are bound when a world's data packs
  load, so building the row icon's `ItemStack` before that threw `Components not bound yet` out of a screen's extract
  pass. `NoteIcon` now caches the item's `Holder` rather than a stack, checks `areComponentsBound()`, and reports no
  icon instead — which also fixes a stack cached under one world's components being drawn under another's.
+ Added `NoteBlock` and `NoteInline`, the notebook's own markdown model: a *line* parser rather than a conforming one,
  because the preview sits beside the source and must never disagree with the line the caret is on. `NoteInline` carries
  the legacy colour state across emphasis runs itself, so `&c**red bold**` comes out red *and* bold even though the
  markers split the line into runs `Chroma` never sees as one string.
+ Added `NotePreview`, a scrolling `AbstractScrollArea` that lays out wrapped rows once per edit and only redraws
  between times — except for chroma, which rebuilds on a 50 ms timer rather than per frame so a long note stays cheap.
+ Added `MultiLineEditBoxAccessor` and `MultilineTextFieldAccessor`. The toolbar needs the *selection*, and
  `MultiLineEditBox` re-exports only `getValue`/`setValue`, a whole-document swap that would move the caret to the end
  of the note on every button press. `getSelected()` is public but returns a protected nested record no caller can name,
  so the two cursor fields are read directly instead. Edits go through select-then-`insertText`, the same path a paste
  takes, which is why the value listener still saves the note with nothing extra.
+ Added `NoteBlocksTest` — eleven cases over the block parser's genuinely ambiguous edges, where a rule and a bullet
  start with the same character and a task and a bullet with the same two.
+ Added `NoteTasks`, the one part of the reading screen that changes a note: a pure string function that flips the box
  on a given line and touches nothing else on it — not the indent, the bullet character or the spacing. Eight tests
  cover it, because it rewrites text the player wrote.
+ Table cells are wrapped to their column and the row takes the height of its tallest cell, so the grid's rules and
  column separators are drawn per laid-out *line* rather than per row — which is also what lets a wrapped table scroll
  and clip like everything else in the pane. Each cell is rendered once and both its column's width and its wrapping
  come from that same component: measuring the plain string instead is wrong by exactly the styling, and a bold header
  cell measured plain overflows its column by a character, so `Floor` wraps to `Floo` / `r`.
+ `NoteBlock` gained tables, which are the one construct that cannot be one block per line, and a source line number on
  list items, which is how a click on a rendered check box finds the character to change. A line with no pipe ends a
  table rather than joining it as a one-cell row — the one place the parser knowingly differs from GFM, and it differs
  the way a note behaves.
+ `Chroma` learned `&#RRGGBB`, so every consumer of it — note text, note titles, item names, the HUD — gained full RGB
  at once rather than the notebook growing a private colour syntax.
+ The editor's panes stop short of the footer by the height of `MultiLineEditBox`'s character counter, which the widget
  draws just below itself with no say in the matter — it was landing under the Done button.
+ The notebook's surfaces moved into a `NotebookTheme`, read per frame from `NotebookConfig.backgroundOpacity`, and the
  editor draws the text area's background itself — `MultiLineEditBox`'s own sprite is flat black with no say in how
  solid it is.

## Version 1.9.3

### Technical Details

#### Documentation

+ Added the source of the GitHub wiki under `wiki/`: a landing page, a page per feature, installation, updating,
  commands, keybinds, config files, an FAQ and troubleshooting, plus developer pages on building, architecture, adding a
  feature, translating, releasing and contributing.
+ Added [docs/WIKI.md](docs/WIKI.md), documenting the wiki's page conventions, how the pages are published to the wiki
  repository, and what has to move with a feature change.
+ Added keeping the wiki in sync to the after-every-change checklist in `CLAUDE.md`, so a new feature ships with its
  page, its sidebar entry and its row on the wiki's landing page.

## Version 1.9.2

### New Features

#### Item customization

+ Added **item customization**: change how one specific Skyblock item looks on your own client. Hover it in any menu and
  press the new **Customize Hovered Item** keybind (unbound by default, under **Hex** in Minecraft's controls) to give
  it a new name, a new name colour, a forced enchant glint, a different item model, a player-head skin, or a dye colour.
  Everything is client-side — nothing is sent to Hypixel, your real item is untouched, and other players see it exactly
  as it was.
+ Customizations are keyed on the item's **UUID**, so they follow one particular item rather than every copy of it.
  Stackable items have no UUID and cannot be customized; pressing the keybind on one says so instead of quietly doing
  nothing.
+ Added a **Customized items** screen, reachable from the new **Item Customization** tab of `/hexa config` and from
  `/hexa item list`, listing everything you have customized so you can edit or remove an entry with the item nowhere in
  reach. It can also customize whatever is in your main hand.
+ Slots holding a customized item are marked with a small **✎** in any menu, so a customization is never invisible. This
  can be switched off on the settings tab.
+ Customizations are stored per installation rather than per config profile: switching or pasting a profile leaves them
  alone, since they describe items you own rather than a settings loadout. They live in `config/hex/item_custom.json`.

#### Chroma text

+ Added **chroma** — text that flows through the rainbow, as other Skyblock mods have it — and made item names able to
  use it. Turn on **Chroma name** in an item's editor for the whole name, or write **`&z`** in the **Name** field to
  start it part-way through, so `&7Old &zHyperion` leaves the first word grey. `&z` is the code NotEnoughUpdates and
  SkyHanni use, so a name copied from either works unchanged; any colour code or `&r` ends it.
+ Added **Chroma speed** and **Chroma width** to the **Item Customization** tab, controlling how long one trip through
  the rainbow takes and how many characters it spans. Both apply to every chroma name at once — one item flowing at a
  different rate from the one beside it reads as a glitch rather than a choice.
+ Chroma names animate everywhere a name appears: tooltips, container slots, and the item-name popup above the hotbar.

### Technical Details

#### Item customization

+ Added three mixins: `ItemStackMixin` (a customized name at the return of `getHoverName`, the one choke point every
  tooltip, slot label and hotbar popup reads), `ItemModelResolverMixin` (a substituted stack at the head of
  `appendItemLayers`, the single funnel every drawn item passes through — swapping the argument redirects the model
  lookup and everything the model reads off the stack, so model, head skin, dye and glint all follow from one hook), and
  `AbstractContainerScreenAccessor` (the protected `hoveredSlot`, `leftPos` and `topPos` fields).
+ The hovered-slot keybind and the slot marker are wired through Fabric's `fabric-screen-api-v1` rather than a fourth
  mixin, which leaves vanilla's own input handling untouched.
+ Resolution is cached on the `ItemStack` itself through a duck interface. A stack's Skyblock UUID is read from NBT at
  most once per instance for the life of that instance — `CustomData.copyTag()` deep-copies the whole tag, and these
  hooks run for every drawn item every frame — while the resolved name and render stack are stamped with a config
  generation counter that any edit bumps, so the editor's preview updates live without tracking which items an edit
  touched.
+ `Notify.chat` and `Commands.feedback` gained `Component` overloads, so new player-facing text can come out of the
  language files rather than being written in English at the call site.

#### Chroma text

+ Added `net.trilleo.util.Chroma`, a feature-independent helper: the hue-over-time maths, a frame token for caches, and
  a parser turning `&`/`§`-coded text into a real component tree. Building a tree rather than leaving `§` codes in a
  literal is what lets chroma give every character its own colour, and it also fixes inline codes and a base colour
  being uncombinable — a `§` code inside a literal takes over the rest of the line regardless of the component's style.
+ The per-stack name cache gained a second stamp. The config generation cannot expire a chroma name, whose colours
  change while the config sits still, so a cached name now also records the `Chroma` frame it was built for — or
  `Chroma.STATIC` for a name that does not animate and must not be rebuilt every frame. A single hover asks for a name
  several times over, so even an animating name is resolved once per frame rather than once per ask.

## Version 1.9.1

### New Features

#### Config menu

+ Added a small **□** button beside **Done** on Minecraft's own Options screen that opens Hex's config menu. Until now
  the menu could only be reached by typing `/hexa config` or by binding the keybind that ships unbound, so a fresh
  install had no obvious way in. The button is on the Options screen wherever it is opened from, including the title
  screen — where neither the command nor the keybind works.
+ Added **Mod Menu** support: if you have Mod Menu installed, the settings button on Hex's entry in its mod list now
  opens the config menu, and closing it returns to the list. Mod Menu stays entirely optional — it is not required, not
  bundled, and Hex behaves the same without it.

### Fixes

#### Command suggestions

+ Fixed Hex only noticing a Skyblock event when the **scoreboard** happened to name one — which is almost never. The
  scoreboard shows what the island you are standing on cares about, so a mining event in the Dwarven Mines, Hoppity's
  Hunt anywhere at all, or a farming contest away from the Garden were all invisible, and the event was Hex's strongest
  hint about what you are going to type next. It now reads every place Hypixel states an event, the way SkyHanni and
  Skyblocker do:
    + the **player list**, whose `Event:` widget names the Skyblock-wide event on every island and says how long is
      left — enable the tab-list widgets in Hypixel's own settings and this is the best source there is;
    + the **boss bar**, which is the only place a mining event (`2X POWDER`, `GOBLIN RAID`, `RAFFLE`) appears at all;
    + the **scoreboard**, still, for the island events that do show up there, now with the countdown it sometimes puts
      beside them;
    + **chat**, which shouts an event's start and end before anything else knows about it.
+ An event Hex has never heard of is now detected too, under the name Hypixel gave it, instead of being ignored for not
  being on a list. When several events are running at once, the one ending soonest is the one a suggestion is credited
  to — a mining event with four minutes left says more about what you are about to do than a month-long festival does.
  An event that has not started yet only counts once it is within ten minutes, so a countdown to something a day away no
  longer colours anything.

#### Regions

+ Fixed a region's island being taken from the smaller **area** the scoreboard names — `village`,
  `community center`, `royal mines` — instead of the island it sits on. A region set to `hub` never matched (the
  scoreboard says `village`, never `hub`), and one that spanned two areas stopped firing at the seam. Hex now asks
  Hypixel which island you are on, the way SkyHanni and Skyblocker do, and gets the whole island (`hub`,
  `private island`, `dwarven mines`) — the same wherever you walk on it.
    + Regions made before this fix may have recorded an area name; correct the **Island** field in the region editor if
      one has stopped firing.

#### Config profiles

+ Fixed a profile set to switch on a Skyblock island never activating, for the same reason — an **On a Skyblock island**
  rule for `hub` was compared against the area the scoreboard showed (`village`) and could not match. Island rules, and
  reminders' **Arriving at** / **Leaving island** triggers and **On island** condition, now match the actual island.

### Technical Details

#### Config menu

+ The Options screen button is `net.trilleo.mixin.OptionsScreenMixin` plus `config/gui/OptionsMenuShortcut.kt`, which
  owns the button and all of its geometry. It is added to the screen's `HeaderAndFooterLayout` footer as a padded child
  rather than placed at fixed coordinates, so it tracks Done across a resize — vanilla's `resize` re-arranges the layout
  without re-running `init`.
+ Mod Menu is a `compileOnly` dependency (`modmenu_version` in `gradle.properties`, Terraformers maven), so nothing is
  bundled and `fabric.mod.json`'s `depends` is untouched. `config/ModMenuIntegration.kt` is the only code that names the
  API, and it is reachable only through the `modmenu` entrypoint, which Fabric resolves lazily — with Mod Menu absent
  the class is never loaded and its types are never resolved. It hands back the same
  `HexConfigScreens.create(parent)` screen as every other way in, so Mod Menu is a shortcut, not a second config
  backend.

#### Command suggestions

+ Event detection moved out of `SkyblockCalendar` into a new `net.trilleo.skyblock.SkyblockEvents`, which merges four
  sources instead of parsing one. Each source holds *claims* (name, source, optional start and end) that it replaces
  wholesale on every poll, so a source that stops naming an event withdraws it, while a source that has gone silent — an
  empty player list mid-transfer, a boss bar that glitched away — withdraws nothing. Every claim ages out through a
  per-source TTL (15s for the polled sources, 5min for chat) and at its own countdown, so nothing can stick on an event
  that has ended. `current` is computed on read: running events ranked by time left, then imminent ones within ten
  minutes. The event vocabulary is no longer a gate on detection, only the canonical spelling of the names it knows, so
  what the ranker has already learned against (`dark auction`)
  keeps its key.
+ Added `net.trilleo.skyblock.TabList`, a shared reader of the player list alongside `Sidebar`: it polls
  `getListedOnlinePlayers` once a second (packet data, so it works whether or not Tab is held), sorts with a copy of
  vanilla's `PlayerTabOverlay` ordering built from public getters, cleans each display name through
  `TextClean`, and keeps blank entries because Hypixel separates one widget from the next with one. It reads nothing off
  Skyblock.
+ Added a `BossHealthOverlayAccessor` mixin exposing `BossHealthOverlay.events`, the only way to read boss-bar text
  without drawing it. Both new readers are driven centrally from `Features` (tick, disconnect, chat), outside any
  feature's enabled check, like the sidebar and the island resolver.
+ `SkyblockCalendar` keeps the date and the clock and no longer has an `event`; the sidebar remains one of the event
  resolver's sources through `SkyblockEvents.acceptSidebar`.

#### Regions

+ Island detection now comes from Hypixel's own location data via `/locraw`, in a new
  `net.trilleo.skyblock.IslandResolver`, rather than from the scoreboard sidebar. `SkyblockLocation` separates the
  resolved `island` from the scoreboard `area`; `current` prefers the island and falls back to the area, so nothing
  regresses on a server that never answers `/locraw`. The resolver asks once per world join (islands are separate
  servers), re-asks on an area change without a rejoin at most once every 15s, only sends once the scoreboard confirms
  Skyblock, gives up after a few unanswered tries, and swallows the JSON reply to its own request so it never reaches
  chat or a reminder pattern. Driven centrally from `Features` (tick, join, disconnect, chat).

## Version 1.9.0

### New Features

#### Language

+ Added a **Simplified Chinese (简体中文)** translation, covering every menu, tooltip, confirmation, keybind name and
  reminder preset the mod ships. Hex follows Minecraft's own language setting, so there is nothing to configure — pick a
  language in Options → Language and the mod follows.
    + Text that is matched against Hypixel rather than read stays in English by design: island names typed into a
      reminder, condition or profile rule are compared to the English scoreboard, item IDs are item IDs, and a chat
      pattern has to match the message as the server sent it. Your own region and reminder names are stored as you type
      them, in any language.
    + Not yet covered: the keybind editor screens and the lines Hex prints into chat, which never went through
      translation keys and so stay English for now.

#### Regions

+ Added **Regions** — areas you draw on an island that announce themselves with a title and a sound when you walk into
  them. An island is a big place, and "you are in the Hub" is rarely the thing worth saying.
    + Three ways to draw one, none of which involve typing coordinates. **Region Here** makes a region around where you
      stand in a single keypress. **Mark Region Corner** sets two opposite corners — and while the freecam is flying it
      marks the *camera*, so the top corner of a room can be pinned from the air instead of built up to. **Walk Region**
      records the outline you walk and takes the box around it.
    + **Box, cylinder or sphere**, switchable at any time without drawing the region again. A region stores one box and
      the shape decides how it is read.
    + A customisable title with its own colour, an optional subtitle and a hold time, a sound with the usual id, pitch
      and volume, and a separate message for leaving.
    + **Preview** draws every region on the island as a real shape in the world, labelled, optionally through walls, and
      stays on after the menu closes so you can walk around and look. The region open in the editor is always drawn, so
      a box changes shape behind the menu as you type sizes into it.
    + A **cooldown** per region, so a region across a doorway does not announce itself every time you step through, and
      an **exit margin** so standing on a boundary cannot make one stutter.
    + Regions record the island they were made on and only fire there, since coordinates repeat across islands. One made
      off Skyblock matches anywhere, so they work in singleplayer too.
    + `/hexa region here [radius] [name]`, `mark`, `walk`, `cancel`, `list`, `preview` and `edit`, and five rebindable
      keys under Options → Controls → **Hex**.

#### Reminders

+ Added **Show as a title** to reminders — any reminder can now put its message across the middle of the screen, with
  its own colour, an optional subtitle and a hold time, instead of or alongside the panel row and the sound. Capture
  groups from a chat trigger fill in the subtitle as well as the message.
+ Added **Entering a region** and **Leaving a region** triggers, and **In region** / **Not in region**
  conditions, so the whole countdown, repeat, condition and snooze machinery can hang off an area you drew. **Add
  reminder** in the region editor builds one in a click. Renaming a region updates every reminder that named it.

### Fixes

#### Command Suggestions

+ Fixed the suggestion list drawing on top of Minecraft's own, which is what made it look like entries were spilling out
  of the box: the two lists have different widths and different lengths, so the one underneath showed through wherever
  Hex's was narrower or shorter. Only one list is on screen now, whatever you type.
+ Fixed a suggestion longer than the chat box running off the edge of the screen. Lines that do not fit are now
  shortened with an ellipsis, and the list itself is kept on screen — accepting one still types the whole command,
  ellipsis or not.
+ Fixed the greyed-out inline completion staying on the first suggestion while the highlight moved down the list, so
  **→** took a different command from the one highlighted. It now follows the highlight.
+ The right arrow takes the highlighted suggestion out of the list, not just the inline completion. **Accept with** is
  documented as choosing the key for both, and set to *Right arrow* there had been no way to take a row from the list at
  all short of clicking it.
+ Fixed the **Forget everything** button on the learned-commands screen showing a raw
  `hex.suggest.forget_all.tooltip` line instead of its tooltip.

### Technical Details

+ Vanilla's suggestion popup is now switched off on every refresh rather than once on the transition.
  `ChatScreen.onEdited` calls `setAllowSuggestions(true)` and re-asks on every keystroke *before* Hex is given the edit,
  and a completion that needs no server round trip — a command name, which is most of what gets typed — resolves inside
  that call, so vanilla had rebuilt its list by the time Hex was asked to refresh.
  `showSuggestions` does not consult the flag either, so a Tab reaching vanilla rebuilt the list regardless; Hex's popup
  now consumes Tab whether or not Tab is the accept key. Restoring vanilla's popup still happens once on the transition,
  since that one costs a suggestion request.
+ Overlay rows are measured the way they are drawn — as two segments when part of the line is highlighted as already
  typed — because `Font.width` rounds up to a whole pixel and the sum of two rounded halves can exceed the rounded
  whole, leaving a pixel of text outside the popup's background.
+ Region previews are drawn with `net.minecraft.gizmos`, the game's own world-space shape system, collected through the
  public `Minecraft.collectPerTickGizmos()`. The mod gains a world preview without a renderer, a mixin, or a render
  pipeline of its own.
+ Regions and reminders share one action model and one runner: a region holds the same `ReminderAction` list a reminder
  does and fires through the same `ReminderActions.run`, so there is a single implementation of
  "turn an action into a title or a sound" rather than one per feature.
+ Regions are stored separately in `config/hex/regions.json`, registered with the config registry, so they join config
  profiles and clipboard sharing while the Regions tab's reset button leaves a hand-drawn set alone.
+ Language files are now a set rather than a single file, and [docs/TRANSLATIONS.md](docs/TRANSLATIONS.md)
  states the invariant that holds them together: every locale carries the same key set, in the same order, with matching
  `%s` placeholders. It ships the parity check that proves it, since a key missing from one file renders as its raw id
  and is invisible to anyone testing in English.

## Version 1.8.0

### New Features

#### Command Suggestions

+ Added **Command Suggestions** — Hex learns which commands you run, where you run them and what you run them after, and
  offers them back in the chat box. Everything is learned and stored on your own machine; nothing is ever sent anywhere,
  and nothing is ever run for you.
    + A ranked list above the chat box, ordered by what you actually use rather than alphabetically. Arrow keys move,
      Tab accepts, Escape dismisses, and each row carries a one-word note on why it is there.
    + Inline completion greys out the rest of the line as you type — including arguments Hypixel's own tab-completion
      can never offer, like the warp you always mean by `/warp d`. It only appears when the guess is confident, and how
      confident is a slider.
    + Typing just `/` offers what you are most likely to want *right now*, from where you are standing, what you are
      holding, what you just ran, and what chat said in the last few seconds.
    + It reads Skyblock's own calendar as well — the season, whether it is night on Skyblock rather than where you live,
      and whichever event the scoreboard is counting down. A Dark Auction timer on screen is very nearly you announcing
      `/warp da`, and after a couple of them Hex has worked that out.
    + Suggestions the server offers are folded in and re-ranked rather than replaced, so a command added to Hypixel
      yesterday still appears — just in the right place.
    + Ships knowing the common Skyblock commands so the first session is not blank. Your own use overtakes that within a
      few dozen commands, and it can be switched off entirely.
+ Added a screen showing everything that has been learned, reached from the **Command Suggestions** tab or
  `/hexa suggest dashboard`. Every line shows how often you use it and what Hex has associated it with, and can be
  pinned to the top, blocked, or forgotten. **?** on any row shows the full arithmetic behind that suggestion — every
  signal, its value, and how much it counted for.
+ Added `/hexa suggest` — `stats`, `why <text>`, `forget <command>`, `clear confirm`, `pause`, `resume`, and
  `dashboard`.

#### Privacy

+ Command suggestions never record message text. `/msg`, `/w`, `/r`, `/pc` and the rest are learned as the command and
  the recipient, and the message itself is discarded before anything is written; a command Hex does not recognise learns
  at most its first word. Player names can be left out too, with one toggle.
+ What has been learned lives outside the config-profile system on purpose, so switching profiles cannot swap it and
  **Copy to clipboard** cannot share it.

### Fixes

#### Config Profiles

+ Fixed the Skyblock island freezing for the rest of the session once you switched profile by hand. The sidebar was
  polled from inside the auto-switch check, which returns early on a manual switch — so nothing that reads the sidebar
  was updated again, and a reminder conditional on an island stopped firing after arriving there. The sidebar is now
  read centrally, independently of whether auto-switching is still looking.

#### Auto Update

+ Fixed Hex never checking for updates on startup, however the **Updates** tab was set. Its settings were captured in
  config profiles, so switching profiles restored — and wrote back to disk — whatever the snapshot happened to hold,
  silently turning the startup check off for good. `/hexa update` was unaffected, which is why the manual check kept
  working. The **Updates** tab is now a property of your installation: profiles no longer capture, restore or share it.
+ Fixed the result of the startup check being lost when it arrived after you had already joined a world — a slow
  connection or a large download could outlast the join, and the message was then dropped for the rest of the session
  even though the update had been downloaded. It is now delivered whenever you next have a world open.

### Technical Details

#### Command Suggestions

+ The ranker is a hybrid: recency-decayed counts, naive Bayes over seventeen categorical context features, and an
  order-2 Markov chain each produce one signal, and a nine-parameter online logistic model learns how much to trust each
  of them for this player. It trains by softmax cross-entropy over the list that was actually on screen whenever
  something is taken from it — accepted from the popup, taken as an inline completion, or typed out in full while it was
  showing. Weights are pulled towards the shipped defaults each step, so the stock behaviour is an attractor rather than
  only a starting point, and one strange week cannot run away with it.
+ Every learned count decays lazily rather than on a sweep: a counter stores when its weight was last correct and every
  read discounts from there, so the model forgets at a configurable half-life with no periodic pass over it at any size.
  Naive-Bayes terms are in pointwise-mutual-information form and shrunk by how much evidence stands behind them, which
  is what keeps a command typed once from becoming that island's most confident suggestion.
+ Candidate selection is retrieve-then-rank: a cheap pass over every key on match quality and raw frequency, then the
  full seventeen-feature scoring over the surviving forty. Context is snapshotted once when chat opens rather than per
  keystroke — nothing it reads can change while the chat screen is up, and the hotbar and armour signatures cost a tag
  copy per stack.
+ `ChatScreenMixin` holds no logic; every injection is a one-line delegation to `SuggestSession`, which catches
  everything and disables the feature for the rest of the session on the first exception, so a failure in suggestions
  can never break chat. `CommandSuggestionsAccessor` reads vanilla's in-flight completion request so the server's own
  suggestions can be re-ranked instead of discarded while Hex's popup is up; vanilla's popup is suppressed with
  `setAllowSuggestions(false)` and handed back on the transition, once, rather than per keystroke.
+ The model is written to `config/hex/suggest/model.json` outside `ConfigRegistry` — debounced, on a daemon thread, and
  moved into place from a temporary file so a crash mid-write cannot truncate it. Pruning happens at save time, when the
  structure is being walked anyway.

#### Skyblock

+ The scoreboard sidebar is now read once, centrally, by a new `Sidebar` object, with `SkyblockLocation` and the new
  `SkyblockCalendar` as views over the lines it extracts. There are two interpretations of the same lines now, and
  rebuilding every entry's string twice a second to answer two questions instead of one would be waste; the extraction
  is the expensive part and the interpretation is a regular expression.
+ `SkyblockCalendar` reads the Skyblock date, the Skyblock clock and the named event. The date and time lines get strict
  anchored patterns, because those formats are stable and a strict pattern that fails to match is the right way to read
  a stable format; events get a substring vocabulary instead, extensible from the bundled catalogue, because event lines
  carry timers and suffixes that vary per event and per Hypixel update. The sun/moon glyph is preferred over the hour
  for the day/night split — it is Hypixel stating the answer rather than Hex inferring it.

#### Config

+ `ConfigHandle` takes a `global` flag, and `ConfigRegistry.profiled()` returns everything without it. Snapshot,
  restore, clipboard export/import and the unsaved-changes comparison all run over the profiled set; flush, tick and
  reset still run over every config. Snapshots written before a config became global keep their now-ignored file, so
  nothing has to migrate on disk and an older Hex reads the same directory unchanged.

#### Auto Update

+ The startup check logs every outcome — the version it compared, whether one was found, whether it staged, and why it
  fell back to a link when it did not. Previously only a failed check logged anything, so a check that ran and a check
  that never started were indistinguishable.

## Version 1.7.2

### Fixes

#### Hand Display

+ Fixed **Toggle Swing For Held Item** replying **"That is not a Skyblock item"** for every item, including real
  Skyblock ones. Per-item swing rules could not be added by keybind or by the editor's add button, and existing rules
  never matched, so listed items still swung.

### Technical Details

#### Skyblock Items

+ Hypixel serves the component item format natively, and its `id` / `uuid` now sit at the root of
  `minecraft:custom_data` rather than nested inside an `ExtraAttributes` compound. `SkyblockItem` read only the nested
  compound, so every item looked vanilla. It now reads either layout, matching Skyblocker's `ItemUtils`.
  `SkyblockItem.extraAttributes` is renamed to `attributes` to stop implying the old key.

## Version 1.7.1

### Fixes

#### Auto Update

+ Fixed a console window flashing up with **"The batch file cannot be found"** on Windows after quitting the game with
  an update downloaded. The update itself was applied correctly; only the message was wrong. The updater now runs
  without a window at all.

## Version 1.7.0

### New Features

#### Hand Display

+ Added **per-item swing**. List Skyblock items — by item ID, which covers every copy, or by a single item's UUID — and
  holding one in your main hand hides the swing animation, whatever the Hand tab's own swing switch says. Open the list
  with **Per-item swing…** in the **Hand** tab of `/hexa config` or with `/hexa hand swing`.
+ Added a **Toggle Swing For Held Item** keybind under Options → Controls → **Hex**, which adds the item you are holding
  to the per-item swing list or removes it if it is already there, without opening a menu. Unbound by default;
  `/hexa hand toggle` does the same.

#### Reminders

+ Added **Reminders**, a new feature that tells you when something is about to run out. Every reminder counts down; what
  starts the countdown is up to you — a timer, a chat message, arriving at or leaving an island, joining a world, or
  holding a particular Skyblock item. Edit them with **Reminders…** in the new **Reminders** tab of
  `/hexa config`, or with `/hexa remind edit`.
+ Added **chat triggers**, which match a line of chat as a regular expression (or as plain text) and can start a
  countdown from it. Anything captured with `(…)` can be inserted into the reminder's message with `$1` to `$9`, so a
  pattern reading a cooldown out of a chat line can put the actual number on screen.
+ Added **conditions**, checked at the moment a reminder would fire rather than when it started, so a reminder can be
  limited to one island and stays quiet elsewhere without losing its countdown.
+ Added a movable **reminder panel** showing everything that is counting down, with a live countdown per row and a flash
  when one fires. Drag it into place with **Panel position…**, or nudge it with the arrow keys. It is anchored as a
  fraction of the screen, so it survives a resolution, fullscreen or GUI-scale change, and it hides with the rest of the
  HUD on F1.
+ Added per-reminder **sounds**, with a chosen sound event, pitch and volume, and a **Test** button to hear one before
  committing to it.
+ Added a **preset catalogue**. Adding a preset copies it, so it can be edited freely; an unedited copy is updated in
  place when a later version ships a correction, keeping its on/off state and running countdown, while an edited one is
  left alone and offered **Reset to preset**.
+ Added `/hexa remind in <duration> <text>` for a one-off reminder that deletes itself once it has fired, plus
  `list`, `edit`, `hud`, `presets`, `dismiss` and `snooze`.
+ Added **Dismiss Reminder**, **Snooze Reminder** and **Open Reminders** keybinds under Options → Controls → **Hex**,
  unbound by default. Dismiss and snooze work even with the feature switched off, so a reminder already on screen can
  always be silenced.

### Improvements

#### Hand Display

+ Reworded the **Enabled** tooltip in the **Hand** tab to name what the switch actually governs, now that per-item swing
  rules keep working while it is off.

#### Config Menu

+ The settings list can now keep its scroll position when its rows are rebuilt, so the reminder editor no longer jumps
  to the top when a choice changes which fields apply.

### Technical Details

#### Skyblock

+ Added a reusable Skyblock item system under `net.trilleo.skyblock.item`: a reader that pulls an item's
  `ExtraAttributes` ID and UUID out of its custom-data component, a match-rule model that new match kinds can be added
  to without migrating existing config files, and a main-hand cache invalidated on stack identity so the per-frame swing
  hook never deep-copies NBT.

#### Config

+ Added `swing_items.json`, registered with `ConfigRegistry` so the per-item list takes part in config profiles and
  clipboard export. Kept separate from `hand.json` so resetting the **Hand** tab does not clear the item list.

#### Feature Framework

+ Added a `Feature.onHudRender` hook, dispatched from a single HUD element registered in `Features.bootstrap`. It is
  attached before the vanilla chat element rather than added first or last, so it inherits vanilla's own render
  condition and mod overlays hide with F1 without any feature checking for it.
+ Moved the main-hand item cache's tick and reset out of `HandFeature` and into `Features`, next to
  `ProfileAutoSwitch.tick` and outside the per-feature enabled check. It has more than one consumer now, so a shared
  cache no longer depends on one feature's master switch being on.
+ Extracted Hypixel text cleaning into `util.TextClean` and added `util.Duration` for parsing and formatting human
  durations such as `2h30m`.
+ Generalised `Notify.uiSound` to play any registered sound with a pitch and volume, resolving it by id and falling back
  to the standard UI click. The existing pitch-only call sites are unchanged.
+ Extracted hex colour parsing into `util.HexColor`, shared by the config menu's colour rows and the reminder panel.

#### Reminders

+ Reminder definitions live in `reminders.json`, registered with `ConfigRegistry` so they join config profiles and
  clipboard export. Live countdowns are kept apart in `reminder_state.json`, deliberately unregistered: a running timer
  is machine state, and capturing it in a profile would reset every countdown on a profile switch and hand a friend your
  timers when sharing settings.
+ Countdowns are stored as absolute wall-clock instants rather than tick counts, so they survive a relog, keep running
  while the game is closed, and do not drift with server lag. A deadline missed while away fires once, marked overdue,
  rather than replaying every interval in between.
+ User-written chat patterns are guarded three ways, since they run inside the shared chat event where a throw would
  break chat for the whole mod and a hang would lock the client: the subject is capped at 256 characters, matching is
  bounded by a read budget enforced through a counting `CharSequence` (which caps backtracking without a watchdog
  thread), and the whole evaluation is wrapped so nothing escapes. A pattern that exhausts its budget disables its
  reminder and says which one. Compiled patterns are cached, and a bad one is diagnosed once and never retried.
+ The trigger, condition and action models follow the existing `ItemRule` shape — an enum kind over one generic string
  payload — so a new kind is an appended constant and one branch, with no config migration and no failure when an older
  build reads a newer file.

## Version 1.6.0

### New Features

#### Attack Mode Switch

+ Added a **Cycle Attack Mode** keybind under Options → Controls → **Hex**, which flips Minecraft's **Attack/Destroy**
  control between **Hold** and **Toggle** without leaving the game. Each switch is announced in chat and plays a short
  sound — higher for **Toggle**, lower for **Hold** — and is saved to your Minecraft options. Unbound by default.

#### Config Profiles

+ Added a dedicated **Profiles** screen, reached from the button in the config menu's footer. Every profile is listed
  with its description and when it was last saved, and each row can be switched to, copied, renamed or deleted.
+ Added profile descriptions, so setups with similar names can be told apart.
+ Added automatic profile switching. A profile can be set to activate on a server (`hypixel.net` also matches
  `mc.hypixel.net`), in singleplayer, or on a named Skyblock island, and it is applied when you get there.
+ Added optional capture of Minecraft's own key bindings, so a profile can carry your whole control setup. Turn it on
  with **MC keys** on the Profiles screen — it is off by default.
+ Added **Import as a new profile**, so someone else's settings can be tried without overwriting your own.

#### Config Menu

+ Added a **Reset tab** button that restores the settings on the current tab to their defaults, and a **Reset all**
  button on the Profiles screen for every setting at once. Both confirm first, and neither touches your saved profiles —
  **Discard** brings the settings back.

### Improvements

#### Config Profiles

+ **Changed how profiles are saved.** Profiles used to be written silently whenever you switched away from one. Now the
  active profile is only written when you press **Save**, and a `*` next to its name means your settings have moved away
  from what it holds. Switching with unsaved changes asks whether to save or discard them first, and **Discard** reloads
  the profile as it was last saved.
+ Deleting a profile now asks for confirmation.
+ Pasting settings that came from a newer Hex now says so, instead of silently applying part of them, and a paste from a
  different Hex version notes the mismatch.

### Fixes

#### Config Profiles

+ Fixed typing a new profile name creating a profile per keystroke — naming it `abc` also left behind `a` and
  `ab`. Naming now happens on its own screen and commits once.
+ Fixed saving a profile silently making it the active one.

#### Config Menu

+ Fixed switching profile dropping you back on the first tab and clearing your search.

### Technical Details

#### Config

+ Reworked `ProfileSettings` around a `ProfileEntry` list carrying name, description, timestamps and the auto-switch
  rule. The old name-only `known` list is migrated by the normalizer on first load and then cleared, the same way
  `KeybindConfig` retires its legacy command fields. The new shape is a *added* field rather than a changed one on
  purpose: `JsonConfig.loadFrom` falls back to a fresh default on any parse error, so redeclaring `known`'s element type
  would have silently emptied every existing profile list.
+ Added `ProfileDirtyTracker`, which compares the live configs against the active profile's snapshot by value rather
  than tracking an edited flag — restores mark every config dirty as part of their work, and a flag cannot tell
  "changed" from "changed back". `ConfigRegistry.flushCount` gates how often the comparison runs.
+ Added `ConfigHandle.resetToDefault` and `ConfigRegistry.resetAll` on top of the previously unused
  `JsonConfig.defaultValue`, and a `ConfigCategory.reset` hook so a tab declares its reset in one line.
+ Added `VanillaKeysConfig`, which reads the live options in `current` so snapshots and the dirty check see the true
  bindings, and defers applying them to the first client tick because options do not exist while configs load.
+ Added `SkyblockLocation`, a best-effort scoreboard-sidebar reader isolated so a Hypixel layout change cannot affect
  anything but auto-switching.
+ `ConfigProfiles.switchTo` no longer captures the profile being left; `importFromString` returns a typed
  `ImportResult` instead of a nullable count.
+ `HexConfigScreens.rebuild` now reuses the open screen via `rebuildWidgets` rather than constructing a new one, which
  is what preserves the selected tab and search text.

## Version 1.5.1

### Fixes

#### Config

+ Fixed most of `/hexa config` being empty. Every tab except **Keybinds** showed no settings at all, and switching tabs
  did nothing — the **Hand**, **Freecam**, **Updates** and **Profiles** tabs are all usable again.

### Technical Details

#### Config

+ Fixed the crash behind the empty tabs: `ResettableRow` attached its tooltip from an `init` block that called down into
  the subclass, which runs before the subclass's widgets exist, so every row carrying a value threw an NPE while being
  built. Rows now attach their own tooltip where the widget is constructed. Only action-button rows were unaffected,
  which is why the Keybinds tab alone kept working.
+ Removed stale references to the Cloth Config classes deleted in 1.5.0 from the config KDoc, including descriptions of
  a Save/Cancel step the menu no longer has.

#### Documentation

+ Moved the full feature descriptions out of the README into a dedicated [docs/FEATURES.md](docs/FEATURES.md). The
  README now carries a one-line summary per feature and links to the new doc, which is where each feature's usage and
  configuration is documented from now on.

## Version 1.5.0

### New Features

#### Hand

+ Added main hand display settings: the new **Hand** tab of `/hexa config` moves your held item around in first person
  with **Position X/Y/Z** sliders, resizes it with **Scale**, and turns it with **Rotation X/Y/Z**. A **Reset to
  defaults** button puts everything back.
+ Added a **Swing speed** slider to make the swing animation play faster or slower, and a **Disable swing animation**
  switch to hide it completely. Both are purely visual — your attack cooldown and mining speed are unchanged, and other
  players still see you swing normally. Note that swing speed also applies to your own model in third person, while
  disabling the animation affects first person only.

#### Config

+ Added config profiles: the new **Profiles** tab of `/hexa config` keeps whole named setups side by side. Switch
  between them from the **Active profile** picker — the settings you are leaving are saved into their own profile first,
  so nothing is lost. Create one from your current settings by typing a name into **New profile name**, and remove one
  with **Delete this profile**.
+ Added settings sharing: **Copy settings to clipboard** puts every Hex setting into a block of text you can paste to
  someone else or keep as a backup, and **Paste settings from clipboard** loads one back. Settings the pasted text does
  not mention are left alone, and text that is not a Hex export is reported in chat rather than doing anything.

### Improvements

#### Config

+ Rebuilt the `/hexa config` menu. It gains a search box that filters settings across every tab at once, a properly
  scrolling list in place of the old page arrows, and a reset button on each row that lights up only when that setting
  differs from its default.
+ Settings still apply the moment you change them, so you can drag a slider and watch the result rather than hunting for
  a save button.
+ Every setting label and tooltip is now translatable rather than hardcoded English, so the menu can be translated.
  Tooltips are picked up automatically from the language file.
+ Hex still needs nothing but Fabric API and Fabric Language Kotlin — the new menu is built in, so there is no extra
  config library to install.

### Fixes

#### Config

+ Dragging a slider no longer rewrites the config file on every frame of the drag. Changes are now batched and written
  about a second after you stop, and still flushed immediately when you close the menu, switch profile or quit the game.

### Technical Details

#### Config

+ Added a slider control to the config menu (`SliderEntry`), so settings can now take a number over a range instead of
  only a toggle or a fixed list of choices.
+ Split the config system into a backend-agnostic settings model (`ConfigCategory` / `ConfigEntry`) and a renderer.
  Features describe their settings in the mod's own vocabulary and never touch GUI code, so the entire menu can be
  rewritten without a single feature changing.
+ Rewrote the menu as `HexConfigScreen` on vanilla's `ContainerObjectSelectionList`, which supplies scrolling, the
  scrollbar and keyboard navigation. Rows draw through `extractContent` and the screen chrome through
  `extractBackground`, matching this Minecraft build's extractor render pipeline.
+ Grew the entry model to eight row types — boolean, slider, cycle, enum, action, text, colour and keybind — so features
  stop hand-rolling a sub-screen every time they need something other than a toggle.
+ Slider values are projected onto an integer notch grid and rounded to the precision the step implies, which keeps
  `0.01`-step sliders from drifting into values like `0.30000000000000004`.
+ Added `ConfigRegistry` and `ConfigHandle`, which own every user-facing config generically — debounced writes, a
  central flush at shutdown, profile snapshot/restore, and clipboard export/import. `UpdateStaging`
  deliberately stays out of the registry: a half-downloaded jar is machine state, not a setting.
+ Config entries now carry their default value, which drives the per-row reset button and removes the need for each
  feature to hand-roll a reset action.

## Version 1.4.0

### New Features

#### Keybinds

+ Added control switch shortcuts: bind a key combo to cycle one of Minecraft's own controls between two or more keys.
  For example, bind `Alt + /` to switch **Attack/Destroy** between **Left Button** and **J**, so you can stop your
  clicks from swinging without leaving the game to rebind anything. Add one with the **Add Switch** button on the Hex
  Keybinds screen, then pick the control and the keys to cycle through — mouse buttons work as well as keyboard keys.
  Each switch shows the new binding in chat, plays a short confirmation sound, and is saved to your Minecraft options
  just like a manual rebind, so it survives a restart.

### Technical Details

#### Keybinds

+ Control switches reuse the existing keybind entry list and its per-tick combo detection; entries carry a
  `type` discriminator, and configs written before this release load as command shortcuts unchanged.
+ Added a shared `Notify` helper for prefixed chat lines and UI sounds, replacing the update checker's private copies —
  the mod previously had no sound playback at all.

## Version 1.3.0

### New Features

#### Freecam

+ Added a freecam: press its keybind to detach the camera from your player and fly it around freely to look at your
  surroundings — WASD to move, Space/Shift for up/down, the mouse to look, and the scroll wheel to change speed. Press
  it again to return to normal; your character stays put the whole time. The keybind lives under a new **Hex** category
  in Options → Controls (unbound by default), and the **Freecam** tab of `/hexa config`
  lets you enable/disable the feature and pick a base fly speed.

### Improvements

#### Keybinds

+ Hex's keybinds now live under their own **Hex** category in Options → Controls instead of being mixed into Misc — the
  config, keybinds and freecam binds are grouped together.
+ Added a rebindable keybind to open the Hex config menu (Options → Controls → Hex), alongside `/hexa config`.

### Technical Details

#### Freecam

+ Added the project's first mixins (`CameraMixin`, `ClientInputMixin`, `KeyboardInputMixin`,
  `MouseHandlerMixin`). The camera is repositioned right after `Camera#alignWithEntity` — before the cull frustum is
  built — so chunk culling follows the freecam wherever it flies; mouse look and scroll are redirected, the move vector
  is forced to zero, and the key-press record is blanked so the real player never moves or sends input to the server.
+ Added a reusable `CycleEntry` multiple-choice control to the config-menu framework (a new `ConfigEntry`
  subtype plus a `cycle(...)` builder), and a dedicated "Hex" `KeyMapping.Category`.

## Version 1.2.0

### New Features

#### Config Menu

+ Added a config menu that gathers Hex's settings in one place, split into categories down the side. Open it with
  `/hexa config`. A button on the menu jumps straight to the Keybinds screen.

#### Auto-Update

+ Hex now keeps itself up to date from its GitHub releases. On startup it checks for a newer version in the background
  and, if one is found, downloads it and tells you to restart — the update is applied automatically the next time you
  close the game.
    + Run `/hexa update` to check on demand at any time.
    + The **Updates** tab of `/hexa config` lets you turn the startup check off, opt in to prerelease builds, and check
      for an update on the spot — no more editing `config/hex/update.json` by hand.

### Technical Details

#### Config Menu

+ Added a reusable config-menu framework: a `Feature` contributes a settings tab by overriding
  `settingsCategory()` and returning a `ConfigCategory.build("id", "Title") { toggle(...); action(...) }`, and the
  `ConfigScreen` collects every enabled feature's category into the sidebar automatically. Entries are a small sealed
  `ConfigEntry` hierarchy (`BooleanEntry`, `ActionEntry`), rendered with vanilla widgets like the keybinds screens.

#### Auto-Update

+ Added an update feature that queries the `Trilleo/Hex` GitHub releases API (built-in `java.net.http`, no new
  dependency), compares tags with Fabric's `SemanticVersion`, and stages a verified jar under
  `config/hex/update/`. Because the running jar is file-locked by the JVM, the swap is performed on shutdown by a
  detached OS helper script that copies the new jar into `mods/` and removes the old one once the lock is released.
    + The on-demand check is exposed as `UpdateFeature.checkNow()`, shared by the `/hexa update` command and the config
      menu's "Check for updates now" button. Toggling an update setting in the menu persists it immediately.

## Version 1.1.0

### New Features

#### Keybinds

+ Added keybind shortcuts: bind a key (optionally with Ctrl/Shift/Alt) to run a sequence of commands/chat messages. Each
  action has its own input and its own delay, so you can pace a sequence step by step, and command inputs offer the same
  tab-completion as the chat box. Manage bindings in-game through the Hex Keybinds screen, opened via a rebindable
  keybind in the vanilla Controls menu; press Edit on a binding to arrange its actions.

#### Commands

+ Added a `/hexa` command. Run `/hexa keybinds` to open the Keybinds screen.

### Technical Details

#### Core

+ Added a Feature/Module lifecycle with a central registry that wires all client events (tick, chat, world join/leave,
  shutdown) and the `/hexa` command hub once and dispatches to registered features, a generic
  `JsonConfig` config helper, and migrated the keybind feature onto them.

## Version 1.0.0

### New Features

#### Misc

+ Initial release for Minecraft 26.1.2.
