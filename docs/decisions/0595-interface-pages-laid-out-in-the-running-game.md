# ADR-0595 — Interface pages laid out in the running game

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (choice of a page file laid out in the desktop editor and in the running game) and agent (how a menu follows its file, the gestures and their limits)
- Related requirements: new: `REQ-EDIT-018`; kept: `REQ-UI-010`, `REQ-EDIT-004`, `REQ-EDIT-017`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

[ADR-0594](0594-interface-pages-in-a-file-laid-out-in-the-desktop-editor.md) puts the pages of a menu in a file that the desktop editor lays out. A menu is judged in its game: over its background, with its theme, on its screen. The in-game editor changes the files of a running game between two steps, and its changes reach the project by a journal.

## Decision

1. **A menu follows its file in place.** `Pages.follow(definition)` gives the same pages and the same widgets their new places and texts, so that the page opened, the focus, the values and the listeners of the game stay. Only what differs from the content before is set: a text the game changed stays.
2. **What cannot follow is refused whole.** A page or a widget added, removed, put in another order or of another kind, and a page that begins or ceases to place its widgets, need the menu created again: the pages are left as they are and the refusal says it. The change stays in the document, as for every reloader.
3. **`PagesReloader`** follows the documents of a `LiveEditor`, so that a change of the desktop editor attached to the game is seen in it too.
4. **The interface of the in-game editor lays out the page the game shows**, once the game gives it its pages with `LiveObjects.setPages`. A widget is selected, moved and resized where it is drawn; the widgets of a page come before the objects of the world under them. A drag is one change, posted at its release.
5. **No panel for a widget.** The panel of the inspector would hide the menu it lays out: the line of the bar shows the id and the rectangle of the widget. The bar goes to the bottom of the frame when it hides more of the page at the top.
6. **For the development profile only.** A player lays out no page.

## Options considered

- **Create the menu again at each change.** Rejected: the game would find its widgets, their values and its listeners again after each drag, and the page opened would close.
- **Add, remove and order the widgets in the game.** Not taken: the code of the game finds a widget by its id when it creates its menu, so that a widget added there does nothing before the next start. The desktop editor does it.
- **Move the widget during the drag, and post at the release.** Not taken: the widget would leave the file until the release, and a refusal would have to put it back. The outline shows the place instead, as for an object of a level.

## Consequences

- Positive consequences: a menu is laid out over its game, with a mouse, a finger, the keys or a gamepad, and undone there.
- Costs / constraints: the game must not update the screen of its menu while the interface is open.
- Impact on modules and APIs: `ui` (`Pages.follow`), `edit-live` (`PagesReloader`, `LiveObjects.setPages`, `getPages` and `getPagesKey`).
- Impact on tests and documentation (including Android/DEX compatibility): headless tests; only shared code that `edit-live` and `ui` already use on Android.

## Validation

The menu that follows, the gestures and the bar are tested without a window, and the mode was tried on a virtual display. It was not tried by hand on a phone.
