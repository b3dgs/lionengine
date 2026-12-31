# Interface pages in a file

The pages of a menu written in a file, which a game loads, and which the desktop editor and the in-game editor lay out with the mouse.

- State: Available
- Modules: `ui` (package `ui.file`), `edit` (changes, package `edit.page`), `edit-live` (in the running game), `editor` (view), `editor-swing` (tab)
- Requirements: `REQ-UI-010`, `REQ-EDIT-017`, `REQ-EDIT-018`, `REQ-EDIT-006`, `REQ-EDIT-012`
- Decision records (the reasons, opened by number): ADR-0594, ADR-0595, ADR-0198, ADR-0334, ADR-0619 (a showcase game), ADR-0626 (the mirror)

## What it does

- A file holds the pages, their widgets, their places and the page each button opens. The game loads it, gives its strings and its lists, and hears the widgets as for pages written in code.
- The desktop editor shows a page as the engine draws it: a widget is selected, moved, resized, added, removed and ordered there, beside the inspector of its values.
- In a development build, the in-game editor moves and resizes the widgets of the page the game shows, over the game, and the menu follows its file.

The widgets, the focus and the look are those of [`ui-widgets.md`](ui-widgets.md).

## Rules

### Loading

- `new PagesLoader(resources).load(key)` reads and checks the file and gives a `PagesDefinition`. `create(screen, content)` creates its pages and widgets on a `UiScreen` and gives a `Pages`; no page is opened.
- `Pages.getPage(id)` and `getWidget(id, type)` find them; an unknown id, or a widget of another type, is an `IllegalArgumentException`. A widget is changed as any other: its value, its action, its texts.
- `PagesContent` holds what the file does not: `setStrings(table)`, `setRows(id, rows)` for each `list`, `setValues(id, values)` for each `choice` without `values`, `setWidget(widget)` for each `custom`. One not given is refused by `create`, which names the widget.
- A text that starts with `@` is a key of the strings, `@@` writes one `@`.
- `PagesContent.createDraft()` creates pages without their game, for a tool: a missing string shows its key, a list has 20 rows, a choice one value, a custom widget only its label.

### What a file is refused for

Each error gives its line and its path: a page or a widget id given twice in the file; a page or a linked widget not in it; `bounds` missing in a page without `column`, `row` nor `grid`, or given in one with it; a shortcut that names no input code, or used twice in a page; a slider whose highest value is not above the lowest, a stepper whose highest value is below the lowest.

### The view of the editor

- `PagesPreview` draws the page selected, at the size of the frame of the game (`EditorRegistry.setLogicalFrame`), with the content of a draft. Render parity (`REQ-EDIT-006`): the commands are those of a game that opens the same page.
- A launcher gives the theme and the strings of its game: `registry.getPages().setTheme(theme)` and `setStrings(key)`. Without a theme the view uses a font and colors of the editor; the exception of a theme, of its font or of the strings goes out of the constructor.
- A document that cannot be drawn leaves the last page shown: `reload` returns `false` and `getRefusal()` says why.

### The changes

`PageEdits` gives each change as one group for the workspace; `PageArea` computes a drag.

- In a page without layout, a widget is moved and resized alone. In a column, a row or a grid, moving a widget moves them all, and resizing it resizes them all.
- A position goes to the nearest step of the grid chosen; a widget keeps at least 1 pixel a side.
- A widget added takes the default size of the page and the place under the last one, or the center of the frame when there is no room. Its id is its kind followed by the first number free.
- Removing a widget removes the links to it. Removing the only page, or a page a button opens, is refused.
- Changing the layout of a page keeps the places as near as it can: to a free page, each widget keeps its rectangle; from a free page, the layout starts at the top left of the widgets with the largest width and height; from a layout to another, the place, the size and the spacing are kept.

### The tab

- At the left of the view the pages and the widgets of the page; at the right the inspector of the widget selected, else of the page, else of the file.
- Mouse: a click selects, a drag moves, one of the eight handles resizes. Keys, once the view has the focus: the arrows move by one step of the grid, delete removes, escape cancels the drag.
- A drag, or a series of moves by the arrows, is undone in one step.
- The grid is 1, 2, 4, 8 or 16 pixels. The outlines may be hidden. The background is chosen for the view and is not written in the file.

### In the running game

The game registers a `PagesReloader` for `PagesDefinition.FORMAT`, adds its `Pages` to it by the key of their file, and gives them to `LiveObjects.setPages(key, pages)` before `openInterface` ([`in-game-editor.md`](in-game-editor.md)). While the interface is open it draws its menu below the editor and does not update its screen, so that a press selects a button and does not activate it.

- The mode is on while the page open on its screen is one of these pages, in the development profile only. A press on a widget selects it, on the last one of the page that is visible when several hold the point; the widgets come before the objects of the world. A press elsewhere drops the selection and goes on to the objects.
- A drag moves the widget; from an edge or a corner, held within 3 pixels with a mouse and 8 by touch, it resizes it. The outline moves; the change is posted at the release, by whole pixels, and the menu follows at the next turn.
- While the inspector shows nothing, confirm selects the next widget, back drops the selection, and a press of a direction moves the widget by one pixel; the moves of one widget in a row are undone at once.
- In a column, a row or a grid, one widget carries the others, as in the desktop editor.
- On a mirrored menu ([`ui-widgets.md`](ui-widgets.md), "Mirror"), the outline, the drag and the directions follow what is on the screen, and the file keeps the places written from the left.
- The line of the bar shows the id, the place and the size of the widget. Undo and redo act on the file of the pages. The bar goes to the bottom of the frame when it hides more widgets at the top, the selected one counting more than the others.

`Pages.follow(definition)` gives a menu a new content of its file, on the same pages and widgets:

- followed: the axis, the wrap, the overlay, the frame and the placing of a page; the bounds, the space before, the label and the tooltip of a widget. Only what differs from the content before is set, so that a label set by the game stays;
- not applied: `enabled` and `visible`, the first state of a widget;
- refused, with nothing changed: pages or widgets added, removed or in another order, another kind or member of a kind, other links, another shortcut, a page that begins or ceases to place its widgets, a text that is not in the strings, a widget too narrow. The menu is then to be created again.

## API

Signatures: [`lionengine-ui.txt`](../agent-pack/api/lionengine-ui.txt), [`lionengine-edit.txt`](../agent-pack/api/lionengine-edit.txt), [`lionengine-editor.txt`](../agent-pack/api/lionengine-editor.txt). The types of `editor-swing` are package-private.

| Type | Module | Role | Example |
|---|---|---|---|
| `PagesLoader`, `PagesDefinition`, `PagesContent`, `Pages` | `ui`, package `file` | load a file and create its pages | `PagesExample` |
| `PagesReloader`, `LiveObjects.setPages` | `edit-live` | a menu that follows its file, laid out in the running game | `PagesEditExample` |
| `PagesPreview` | `editor`, package `view` | view of a file | `PagesPreviewExample` |
| `PageEdits`, `PageArea`, `PageHandle`, `PageArrangement`, `PageWidgetKind` | `edit`, package `page` | the changes of a page | `PagesPreviewExample` |
| `PagesData`, `PagesTheme` | `editor` | theme and strings of the game | `PagesPreviewExample` |
| `InspectorModel.ofElement` | `editor`, package `inspector` | inspector of one object of a list | |

The pause page of the showcase game Bog and Bone is such a file, shown in the editor with the theme and the texts its launcher gives (`BogAndBoneEditor`).

## Files and formats

`lionengine.pages`, version `1`, strict. Lengths are whole pixels of the logical frame, Y down.

- `pages`, at least one, each: `id`; `axis`, `vertical` (default) or `horizontal`; `wrap`, true by default; `overlay`, false by default; `frame`, a rectangle; at most one of `column`, `row` (`x`, `y`, `width`, `height` of each widget, `spacing`, `0` by default) and `grid` (the same and `columns`); `widgets`.
- A rectangle is `x`, `y`, `width`, `height`, the last two at least 1.
- A widget: `id`, unique in the file; `label`; `bounds`, a rectangle; `tooltip`; `shortcut`, the name of an input code such as `KEY_F1`; `enabled` and `visible`, true by default; `gapBefore`, in a column or a row; `links`, the id of a widget by `up`, `down`, `left`, `right`; and at most one kind.

| Kind | Members |
|---|---|
| none | a label |
| `button` | `page`, the page it opens, optional |
| `imageButton` | `icon` (`image`, `x`, `y`, `width`, `height`), `hint`, `page`, all optional |
| `toggle` | `off`, `on`: the texts |
| `choice` | `values`: the texts, given by the game when absent |
| `slider` | `min`, `max`, `step` (`1` by default), whole numbers |
| `stepper` | `min`, `max`, both optional, `step` |
| `textField` | `maxLength`, in characters |
| `gauge` | `color`, that of the theme by default |
| `list` | `rowHeight`, `scrollBar` (true by default) |
| `custom` | none: the widget is given by the game |

## Lifecycle and threads

A definition is immutable and creates its pages on several screens. `create` runs on the runtime thread, as the screen does; it allocates, and a frame does not. The view of the editor runs on the Swing event thread and releases its textures at `close()`. In the running game the menu is changed at the start of a turn, never during a step; the mode allocates while a drag moves, and nothing per step and frame otherwise.

## Platforms

`ui.file`, `edit.page` and `edit-live` are shared code: desktop, Android, iOS and web. `editor` and `editor-swing` are desktop only.

## Editor impact

The format is registered by `EngineExtension`: `validate`, `schema`, `render` and the agent server read it, and the tab above lays it out. The in-game editor lays it out in the game.

## Tests

- `PagesDefinitionTest` (`ui`): each kind and member, the texts, the content missing, the draft, each refusal at its path.
- `PagesPreviewTest`, `PageAreaTest`, `PageEditsTest`, `InspectorElementTest` (`edit`, `editor`): the view with its render parity and refusals, the drags, each change undone and redone, the inspector of a widget.
- `PagesTabTest` (`editor-swing`), without a window: the mouse, the keys, the lists and the controls.
- `PagesFollowTest` (`ui`): what a menu follows and each content refused whole. `PageModeTest` (`edit-live`): the gestures with a mouse, by touch and with the keys, undo, the bar, a mirrored menu, nothing allocated.
- `PagesExampleTest`, `PagesPreviewExampleTest` and `PagesEditExampleTest` (`examples`).

## Not done

- The theme is written in code: no file describes it.
- The mirror of a screen is not in the file, and the view of the desktop editor shows the pages as they are written: the running game shows them mirrored.
- In the running game, no widget is added, removed nor ordered, and its texts are not changed; a file saved by another tool is not reloaded in it.
- Several widgets are not selected together, copied nor aligned to each other.
- No place follows the size of the texts or of the frame.
- Renaming a page or a widget does not rename the links and the buttons that name it: the change is refused until they are removed.
- The text fields of a file take their filter in code.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 305
-->
