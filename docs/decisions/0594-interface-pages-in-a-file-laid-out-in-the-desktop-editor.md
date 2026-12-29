# ADR-0594 — Interface pages in a file, laid out in the desktop editor

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29 to build the interface pages laid out in an editor the gap analysis reports as missing); owner (choice of a page file laid out in the desktop editor and in the running game) and agent (the file, the tab and their limits)
- Related requirements: new: `REQ-UI-010`, `REQ-EDIT-017`; kept: `REQ-UI-001`, `REQ-EDIT-001`, `REQ-EDIT-006`, `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: [ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md) (in part): the module `editor` uses `ui`

## Context

The pages of a menu are written in code: each move of a button is a change of a number, a build and a look. The engine describes its other data in files the desktop editor shows and changes, and nothing in a page needs code but what the game does with it.

## Decision

1. **A file of pages**, `lionengine.pages` version 1, read by the package `ui.file`: the pages, their widgets, their places, the page a button opens. The pages it creates are those of `ui`: a game mixes them with pages written in code, and hears their widgets by their id.
2. **What belongs to the game stays in the game**: the strings of the language, the rows of a list, the values of a choice that change, the widgets it draws, the theme and the values shown. It gives them by `PagesContent`, and creating the pages without one of them is refused.
3. **A page keeps the placement of `ui`**: a column, a row, a grid, or a rectangle per widget. No placement of its own is added to the file, so the same page can be written either way.
4. **A tab of the desktop editor** shows a page as the engine draws it and changes it with the mouse and the keys, each gesture one undo. In a column, a row or a grid, moving a widget moves the page and resizing it resizes every widget, since the file holds one place for all.
5. **The editor draws with a font and a look of its own** until the launcher of the game gives its theme and strings (`EditorRegistry.getPages()`). What the game alone knows is replaced by a sample.

## Options considered

- **A file for the pages and another for the theme.** Not taken here: a theme is a few lines of code shared by every page of a game, and a file may be added later without a change of this one.
- **The desktop editor alone.** Not taken by the owner: the pages are edited in the running game too, by the in-game editor. The changes of a page are in `edit.page` for both; the in-game part has its own record.
- **The editor writes Java code.** Rejected: it would own a source file a person edits too, and an editor of the engine writes only files the engine loads (`REQ-EDIT-001`).
- **Anchors and sizes that follow the text.** Rejected for this version: `ui` has none, and the frame of a game has a fixed size.

## Consequences

- Positive consequences: a menu is moved, sized and extended without a build.
- Costs / constraints: a page file names strings the editor shows by their key without the launcher of the game.
- Impact on modules and APIs: `ui` (package `ui.file`), `edit` (the package `edit.page`), `editor` (`PagesPreview`, `PagesData`, `PagesTheme`, `InspectorModel.ofElement`), `editor-swing` (the tab).
- Impact on tests and documentation (including Android/DEX compatibility): the format joins the round trip and the schemas of the editor; the reader uses only what `core` already uses on Android.

## Validation

The reader, the changes and the tab are tested without a window; the tab was also tried on a virtual display. It was not tried by hand on Windows or macOS.
