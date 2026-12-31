# Hex - Commit Structure

To maintain a clean and organized codebase, all developers must follow the standardized commit message format. This
ensures that changes to features are easy to track.

## Basic Structure

Every commit message must follow this syntax:
`<tag>: <message>`

## Approved Tags

| Tag             | Usage                                               | Example                                          |
|:----------------|:----------------------------------------------------|:-------------------------------------------------|
| **Feature**     | Adding brand-new functionality.                     | `Feature: Add Sea Creature Kill Timer`           |
| **Fix**         | Repairing bugs, crashes, or logic errors.           | `Fix: Resolve timer reset on island switch`      |
| **Improvement** | Refining existing code, UX, or performance.         | `Improvement: Add sound feedback to overlay`     |
| **Internal**    | Documentation, comments, or repository maintenance. | `Internal: Update COMMIT_STRUCTURE instructions` |
| **Backend**     | Build system, dependency, or configuration updates. | `Backend: Update Gradle to 9.6.1`                |
| **Update**      | Mod version changes.                                | `Update: Mod version 1.9.2 release`              |

## Best Practices

* **Use Present Tense:** Write "Add feature" instead of "Added feature."
* **Be Specific:** Instead of `Fix: bug`, use `Fix: Handle missing bobber entity in timer`.
* **No Period at End:** Do not end the commit message with a period.
* **One Commit per Logical Change:** A feature, its translations, its docs and its changelog entry belong together. Two
  unrelated fixes do not.
* **Add a Body Only When It Helps:** Most changes need just the one line. When a large change needs explaining, leave a
  blank line after it and describe what changed and why, wrapped at 72 characters.

## Changes Made by an Agent

An AI agent working on Hex **writes the commit message but never commits**. It ends each change with a message in the
format above and leaves the files uncommitted, so that the maintainer can review them and commit. If the work holds
several logical changes, it gives one message for each, with the files that belong to it. The rule itself is in
[CLAUDE.md](../CLAUDE.md).

## Mapping to Changelog Categories

Tags roughly correspond to [CHANGELOG.md](../CHANGELOG.md) categories (see [RELEASING.md](RELEASING.md) for the
changelog format):

| Tag                        | Changelog category      |
|:---------------------------|:------------------------|
| **Feature**                | `### New Features`      |
| **Improvement**            | `### Improvements`      |
| **Fix**                    | `### Fixes`             |
| **Backend** / **Internal** | `### Technical Details` |
| **Update**                 | Usually no entry        |

---
