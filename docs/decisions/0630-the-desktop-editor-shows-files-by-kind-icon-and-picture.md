# ADR-0630 — The desktop editor shows files by kind, icon and picture

- Status: ACCEPTED
- Date: 2026-12-31
- Decision makers: project owner (asked for an editor that is friendly, with icons, correct sizes and a filter of the project files, on 2026-12-31), agent for the details below
- Related requirements: `REQ-EDIT-012`, `REQ-EDIT-006`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0363](0363-editor-swing-module-and-the-shell-of-the-desktop-editor.md) (the window), [ADR-0374](0374-sheet-tab-of-the-desktop-editor.md) (the tabs) and [ADR-0389](0389-level-tab-of-the-desktop-editor.md) (the level tab), whose places of the panels it changes

## Context

The window listed every data file by its name and its format identifier, technical records included: more than a thousand lines for a game. Nothing had an icon. The buttons were words that took the place of the content, the fields of an inspector took the width of their longest neighbor, and a level was drawn in a frame of the size of the game in the middle of an empty panel.

## Decision

1. A format has a kind, a readable name and, when there is one, a picture, held by `FormatData` of `editor`, without a toolkit. The engine describes its formats, a game its own; a format nobody described is game data. The project panel searches, filters and groups by them, and hides the technical files at first.
2. The icons are drawn by code from shapes in a grid of 16 units, in the colors of the theme and at any scale: `EditorIcon`, public for the inspectors of a game. No image and no icon library is added.
3. The pictures are cells of the sprite sheets of the project, read on one background thread: an object file, a sheet, a kind of object of a level and any file of a game that names one.
4. The window has a tool bar, a status bar, a page for when no file is open and a file finder. Each action stays in a menu.
5. In every tab the view is in the middle, its lists and tools beside it, and the properties at the right. The tools of a level are a column of icons with a letter each.
6. The view of a level takes the size of its panel, through `resize` of `ViewPlatform`, `EngineView` and `LevelPreview`. The other views keep the frame of the game, enlarged.
7. The inspector has a column for the names and one for the fields, groups that fold, a search and a reset for each value written. The names of the parameters are shown in words, the name in the file in the tool tip.
8. The size of the texts is chosen, the icons follow; each icon button has a name for a screen reader.
9. The workflow of the packages starts both launchers of each image on its system, `scripts/check-editor-package.sh`, and keeps a picture of the window.

## Options considered

- **The icon extension of FlatLaf** (`flatlaf-extras`, SVG files). Two more dependencies and a file per icon and theme for some eighty shapes.
- **Hide the technical files without a filter.** A person who looks for one would believe it missing.
- **Enlarge the logical frame of every view.** The preview of an object or of particles is centered on a point: a larger frame shows more empty space, not more content.
- **Guess the kind of the format of a game from its name.** It would be wrong without a sign; a line in the launcher says it.

## Consequences

- Positive: a file is found by its name, its kind or its picture; a level is edited in the whole middle of the window.
- Costs / constraints: a game adds a line per format of its own to leave "Game data". The view of a level draws as many pixels as its panel has.
- Impact on modules and APIs: `FormatData`, `FormatKind`, `FileIcon`, `FileIconFinder`, `EditorRegistry.getFormatData`, `Workspace.getKey` and the three `resize` (`editor`); `EditorIcon` (`editor-swing`). No method removed, no dependency, no data format changed; the state file of the editor has new members, each with a default.
- Impact on tests and documentation: [`features/desktop-editor.md`](../features/desktop-editor.md), "Tests". Android/DEX: desktop only, nothing to check.

## Validation

Asked for by the project owner on 2026-12-31. The editors of the showcase games and that of Lionheart Remake were opened on a virtual display, in the light and the dark theme. The parity tests of the views (`REQ-EDIT-006`) pass unchanged.
