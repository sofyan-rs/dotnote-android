<div align="center">
  <img src="docs/icon.png" width="120" alt="Dotnote logo">
  <h1>Dotnote for Android</h1>
  <p>
    <a href="https://github.com/sofyan-rs/dotnote-android/releases/latest"><img src="https://img.shields.io/github/v/release/sofyan-rs/dotnote-android?label=latest&color=e5211c&labelColor=000000&style=for-the-badge&logo=github" alt="Latest release"></a>&nbsp;&nbsp;
    <a href="LICENSE"><img src="https://img.shields.io/github/license/sofyan-rs/dotnote-android?color=ffffff&labelColor=000000&style=for-the-badge" alt="License: GPL-3.0"></a>
  </p>
  <p>
    <a href="https://ko-fi.com/kurodev"><img src="https://ko-fi.com/img/githubbutton_sm.svg" alt="Support me on Ko-fi"></a>
  </p>
</div>

The phone version of [Dotnote](https://github.com/sofyan-rs/kunotes-gpui): a minimal markdown vault app in the style of Obsidian. Pick a folder, browse it, and edit plain `.md` files. Files on disk are the only source of truth, so there's no database and no lock-in, and the same vault opens in desktop Dotnote.

Built with **Kotlin + Jetpack Compose**, styled with the **Dotline** design system: monochrome, dark first, one red signal colour, dot-matrix display type.

## Download

Free with every feature, no ads, no account. Android 8.0 or newer.

- [Google Play](https://play.google.com/store/apps/details?id=org.kurodev.dotnote): updates through the Play Store.
- [GitHub Releases](https://github.com/sofyan-rs/dotnote-android/releases/latest): APKs that update themselves from the releases. Most phones need `arm64-v8a`; if unsure, take `universal`.

The two are signed with different keys, so one can't update the other: to switch, uninstall the app first. That removes its settings, note history and vaults cloned from git, so sync those before. Vault folders you picked on your phone stay where they are.

## Screenshots

| Files (grid) | Files (list) | Live | Source |
|---|---|---|---|
| <img src="ss/files.png" width="200" alt="Files tab, grid: folders and note cards with a preview"> | <img src="ss/files-list.png" width="200" alt="Files tab, list: the vault as a tree"> | <img src="ss/editor-live.png" width="200" alt="Live mode: markers hidden away from the cursor, tabs for open notes"> | <img src="ss/editor-source.png" width="200" alt="Source mode with line numbers"> |

| Preview | Search | More | Light theme |
|---|---|---|---|
| <img src="ss/editor-preview.png" width="200" alt="Preview mode"> | <img src="ss/search.png" width="200" alt="Search by note name"> | <img src="ss/vaults.png" width="200" alt="More tab: vaults, appearance and language"> | <img src="ss/files-light.png" width="200" alt="Files tab in the light theme"> |

### Tablet

| Files | Split (Source + Preview) |
|---|---|
| <img src="ss/tablet-files.png" width="400" alt="Files tab on a tablet, with the rail on the left"> | <img src="ss/tablet-editor-split.png" width="400" alt="Split mode on a tablet: Source on the left, Preview on the right"> |

| Live | Preview |
|---|---|
| <img src="ss/tablet-editor-live.png" width="400" alt="Live mode on a tablet"> | <img src="ss/tablet-editor-preview.png" width="400" alt="Preview mode on a tablet"> |

## Features

- **Vault-based:** open any folder as a vault (Storage Access Framework). Keep several vaults and switch between them.
- **File tree:** folders first, natural sort, create, rename, move, and move to trash with undo.
- **Three view modes on one markdown buffer:** Live (formats as you type, hides markers away from the cursor), Source (highlighted raw markdown), and Preview (read only).
- **Formatter bar** above the keyboard: bold, italic, strikethrough, headings, link, image, lists, task list, code, quote, table, rule.
- **Math:** LaTeX like Obsidian and KaTeX, `$x^2$` inline and `$$ ... $$` blocks, drawn natively in Preview and the widget.
- **Images** from the Photo Picker, copied into `.img/` next to the note (same as desktop).
- **Autosave** with safe writes. No save button.
- **Open notes** row: the mobile form of desktop tabs, with pinning.
- **Search:** note names and the text inside notes (every word, any order), with a snippet; or create a note with that name.
- **Quick capture:** "New note" from a launcher shortcut, a Quick Settings tile or a widget; text, links and images shared from other apps become a note.
- **Daily notes:** today's note in one tap (`Daily/2026-11-26.md`), from a template with Obsidian's `{{date}}`, `{{time}}` and `{{title}}` placeholders.
- **Locked notes:** encrypted with [age](https://age-encryption.org), one password per vault, auto-lock after 5 minutes, optional fingerprint unlock. Compatible with desktop Dotnote.
- **Git sync (optional):** sync a vault with your own repository; a note changed on two devices keeps both versions.
- **Export as PDF:** a note as a page, formulas and images included, through the print dialog.
- **Version history:** earlier versions of a note, kept in the app's own storage (never in the vault), to look at and restore.
- **Reminders on tasks.**
- **Home-screen widgets:** "Selected Note" shows one note with its formatting (headings, bold, code, quotes, tables), resizable from 2×2 to 4×4; tick its tasks right there, tap the rest to open it. Locked notes only show their title. "New note" opens a new note in one tap.

Out of scope, same as desktop: wikilinks, backlinks, graph view, tags, plugins.

## Requirements

- Android 8.0+ (API 26)
- To build: Android Studio (current stable), JDK 17, Android SDK 37

## Build

```bash
./gradlew :app:installGithubDebug   # build and install on a device
./gradlew :core:test          # fast pure-logic tests
./gradlew test lint
```

## Docs

- [Architecture](docs/ARCHITECTURE.md): stack, modules, state model, storage, locked notes, git sync, open questions
- [Contributing](docs/CONTRIBUTION.md): setup, conventions, testing, PR checklist

## License

[GPL-3.0](LICENSE). Forks and changed versions must stay open source under the same license.
