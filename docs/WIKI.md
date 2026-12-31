# The GitHub wiki

The wiki pages live in [`wiki/`](../wiki) in this repository and are **published automatically when a change to them
reaches `master`**. Keeping the source here means wiki edits go through the same review as code, and a feature PR can
update the wiki in the same commit.

## The pages

| File                                                                | Page                                             |
|---------------------------------------------------------------------|--------------------------------------------------|
| `Home.md`                                                           | Landing page — feature table and quick reference |
| `_Sidebar.md`                                                       | Navigation shown beside every page               |
| `_Footer.md`                                                        | Footer shown under every page                    |
| `Installation.md`, `Updating.md`                                    | Getting started                                  |
| `Configuration.md`, `Commands.md`, `Keybinds.md`, `Config-Files.md` | Cross-cutting reference                          |
| One page per feature, all listed in `_Sidebar.md`                   | Features                                         |
| `FAQ.md`, `Troubleshooting.md`                                      | Help                                             |
| `Building-from-Source.md`, `Architecture.md`, `Adding-a-Feature.md`, `Translating.md`, `Releasing.md`, `Contributing.md` | Development |

## Conventions

- **A file name is a page title.** `Config-Files.md` is the page *Config files*; hyphens render as spaces in the wiki's
  page list. Renaming a file breaks every link to it and any external bookmark, so treat names as stable.
- **Links between pages are plain relative Markdown**: `[Regions](Regions)`, without the `.md`. This form works both in
  the published wiki and when browsing `wiki/` on GitHub.
- **Links into the repository are absolute URLs** (`https://github.com/Trilleo/Hex/blob/master/CHANGELOG.md`), because
  the wiki is a different repository and relative paths would not resolve.
- `_Sidebar.md` and `_Footer.md` are special names GitHub renders around every page. A new page needs a line in
  `_Sidebar.md`, and a user-visible feature also needs a row in the `Home.md` table.

## Publishing

[.github/workflows/wiki.yml](../.github/workflows/wiki.yml) copies `wiki/` to the wiki's own Git repository
(`https://github.com/Trilleo/Hex.wiki.git`) whenever a push to `master` changes a page. It can also be started by hand
from the repo's *Actions* tab.

- **Never edit a page through the wiki's web UI.** The workflow replaces every page with the files in `wiki/`, so the edit
  is lost the next time it runs. A page removed from `wiki/` is removed from the wiki too.
- The wiki must be **enabled and initialised** in the repository settings before the workflow can reach it. In a fork,
  create the first page through the web UI once.

## Keeping it in sync

Keeping the wiki current is **step 4 of the after-every-change checklist in [CLAUDE.md](../CLAUDE.md)**, not an
afterthought: the wiki is what a player finds from a search engine, so a page that lags behind the mod is worse than no
page at all.

The wiki restates what [FEATURES.md](FEATURES.md) documents, aimed at a player arriving from a search engine rather than
a reader going through the repo. When a feature changes, both move together:

1. `docs/FEATURES.md` — the canonical description.
2. `wiki/<Feature>.md` — the same change, in the wiki's voice.
3. `wiki/Home.md` and `wiki/_Sidebar.md` — only when a page is added or renamed.

Version-specific facts appear in `Installation.md` and `Building-from-Source.md` (Minecraft, Java, Fabric, dependency
versions); check them whenever `gradle.properties` changes.
