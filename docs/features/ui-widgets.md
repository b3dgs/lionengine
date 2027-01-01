# Interface widgets

Menus, option pages, lists, dialogs and command panels, played with the keys, a gamepad, a mouse or a finger, the same game code on the desktop and on Android.

- State: Available
- Modules: `ui`; the package `ui.file` in [`interface-pages.md`](interface-pages.md)
- Requirements: `REQ-UI-001` to `REQ-UI-009`, `REQ-UI-011`
- Decision records (the reasons, opened by number): ADR-0171, ADR-0197, ADR-0198, ADR-0201, ADR-0203, ADR-0207, ADR-0216, ADR-0222, ADR-0225, ADR-0272, ADR-0276, ADR-0281, ADR-0347, ADR-0454, ADR-0467, ADR-0477, ADR-0551, ADR-0593, ADR-0622, ADR-0626

## What it does

- Widgets: label, button, button with an icon, on/off, choice, slider, stepper, list, gauge, text field, and those a game writes.
- Pages in a stack, with a focus that moves by the directions, a held one repeating, and a way back.
- The pointer: press and release, hover, drag of a slider or a list, wheel, tooltip.
- A look given by a theme: font, colors by state, images cut in nine parts.
- Turns a whole screen the other way round for a language read from right to left.
- Tells the game what the player did.
- Draws the buttons and the sticks of a touch screen over the game.

## Rules

Units: whole pixels of the logical frame, Y down; the pointer in `double`; simulated seconds; colors `0xAARRGGBB`.

### The input of a step

- The game fills one `UiInput` per step and gives it to `UiScreen.update(input, seconds)`: the pointer, whether it is inside the frame and whether it hovers (a mouse, not a finger); the primary button pressed, held, released; the four directions held; `confirm` and `back` pressed; the rows of the wheel; at most `UiInput.MAX_SHORTCUTS` (8) shortcut codes, the next ones ignored.
- `UiActions.fill(state, input, hover)` fills it from the actions of a game, and clears the codes, the wheel and the secondary button first: the game adds these after. The pointer is the pointer `0`; an action may be `null`, never pressed then. The code `0` is refused as a shortcut.
- A finger lifted is outside the frame at the step of its release: the screen ends the press it holds under the last position.
- `update` returns true when the pointer is over a visible widget or the frame of the top page, or a press is held: the game then ignores that press for its world.
- Order: the pointer, the shortcuts, the directions, `confirm`, `back`; while a text field is edited, its text, then the pointer.
- `setText(edits, composition)` gives the text of the step, `InputState.getTextEdits()` and `getComposition()`, and `setGamepadPressed` tells that `confirm` or `back` comes from a gamepad: `UiActions` sets them, the second from the first button pressed in the step.

### Widgets

- Every widget has an id, not empty and unique in its screen, a rectangle of at least 1 by 1 pixel, a label and a value text drawn at the right edge, a tooltip, a shortcut code; it is enabled and visible by default. The texts are read at each frame, never copied.
- A disabled widget is drawn so and takes neither focus nor press; a hidden one is not drawn either.

| Widget | `confirm`, or a press and release | `LEFT`, `RIGHT` |
|---|---|---|
| `Label`, `Gauge` | never focused | |
| `Button`, `ImageButton` | opens its page if it has one, runs its `ButtonAction`, tells `onActivated` | |
| `Toggle` | flips | flips, once per press |
| `Choice` | next value | previous or next value, wrapping |
| `Slider` | nothing by `confirm`; the pointer sets it, below | one step, clamped |
| `Stepper` | nothing by `confirm`; the pointer presses its parts, below | one step, clamped |
| `ListBox` | activates the selected row | |
| `TextField` | starts its editing, at the press for the pointer | |

- `Choice` has a list of values, or a `ChoiceValues` of the game read at each use. A source whose `size()` is `ChoiceValues.UNCOUNTED` is a value the game steps itself, in `onStepped(widget, direction)`.
- `Slider`: an `int` in `[min, max]`, `min < max`, `min` at first, a step of at least `1` (default). Its track goes from the middle of the widget to the width of the text of `max` and the padding before the right edge. A press on the track, or right of it, sets `min + round((px - trackX) / trackWidth * (max - min) / step) * step`, halves up, clamped, and the value follows the pointer while the button is held. A press more than half a knob left of the track only gives the focus. A track narrower than 1 pixel is refused when the slider is placed.
- `Stepper`: a `double`, `0` clamped to the bounds at first, a step above `0`, a lowest and a highest value, or `Stepper.NO_MIN` and `Stepper.NO_MAX`. `setValue` clamps and refuses `NaN`. The sum is not rounded, and the value text is the game's: the stepper never writes it. Its right half holds a `-` and a `+` part, squares of the height of the widget when it is wide enough: a press on one steps at once, and again at the repeat times while it is held over that part. The parts are rectangles in the track color with their sign in the knob color, inverted while pressed: the font needs no glyph for them. A control narrower than 3 pixels is refused when placed.
- `ListBox`: rows of a fixed height from a `ListRows` of the game, read live, `floor(height / rowHeight)` of them visible, one selected, the first at the start (`-1` in an empty list). A source that shrinks brings the selection and the first visible row back inside it. `UP` and `DOWN` move the selection without wrapping, the visible rows following; at an end, a held direction stops and a new press leaves the list. A press and release on one row selects and activates it. A vertical move of more than `ListBox.DRAG_DISTANCE` (4) pixels scrolls by whole rows and activates nothing; the wheel scrolls the enabled list under the pointer. A scroll bar is shown on demand (`setScrollBar`), while rows are hidden. The label is not drawn.
- `CustomWidget` is the base of a widget of the game: its drawing on a `WidgetCanvas`, its focus, its activation, a direction across the axis, a drag. The other widgets are final.
- A value set by the game tells no listener.

### Text field

- `TextField(id, label, maxLength)` holds one line of at most `maxLength` characters, from `1` to `TextField.MAX_LENGTH` (1024), a character outside the Basic Multilingual Plane counting for one. `setText` refuses a longer text, a control character, a line break and half a surrogate pair, and puts the caret at the end. An index is the one of a `char` of `getText()`, at the edge of a character.
- What the player types and pastes passes the `TextFilter` of the field, never asked about a character a line cannot hold, which is left out. A character without room is dropped; a paste is cut to the room left. When no character is taken, the selection stays.
- The editing starts by `confirm`, the shortcut code, a press, or `UiScreen.edit(field)`, the caret at the end but for a press on the text. The text of the step that starts it is not read.
- One field is edited at a time, `UiScreen.getEditedField()`. Meanwhile the directions, `confirm`, `back` and the shortcuts are not read, nor in the step that ends it, and a mouse does not move the focus.
- The edits are those of `TextEdit` ([`input.md`](input.md), "Text edits"). Without shift, `LEFT` and `RIGHT` leave a selection by its side; a word is a run of letters, with their marks, and digits. The caret never stops between a letter and its marks; the delete key erases both, backspace the last mark alone. Erasing erases the selection, which counts for one character.
- The first letter gives the direction of the text ([`text.md`](text.md)). A text read from right to left starts at the right edge of the area, `LEFT` then goes to its next character and `RIGHT` to the previous one, `START` and `END` staying those of the text. A selection over both directions is drawn in several pieces. A cut without a clipboard erases nothing.
- Accepting ends the editing, then tells `onActivated`; cancelling gives back the text of its start. The `confirm` of a gamepad accepts, its `back` cancels. A press elsewhere, `endEdit()`, the field disabled, hidden or without the focus, another page or the close end it too, the text kept and nothing told.
- `onChanged` is told once per step in which the player changed the text, a cancel included, before `onActivated`.
- A press puts the caret at the nearest edge of a character and a drag selects; past the edges, it scrolls one character per step. A press on the label puts the caret at the end.
- `UiScreen.setPlatform(platform)` gives the `TextEntry`, started while a field is edited, asked again at a press on it, and told where the caret is, and the `Clipboard`. Without them a field takes what a keyboard types.
- On Android, a drag or a long press on a field shows the menu of the system when the finger is lifted: Cut, Copy, Paste, Select all. Cut and Copy do nothing without a selection (ADR-0622).
- The text goes from the middle of the widget, or from its left edge when the label is empty, to the right edge, less the padding, over a line in the track color. Edited, it is drawn focused: the selection in the color of a selected row, the caret one pixel wide at the scale of the theme in the knob color, shown for 0.5 s and hidden for 0.5 s, shown at each edit. It scrolls by whole characters, and goes back to its start once the editing ends.
- The text an input method composes is drawn at the caret, in place of the selection, over a line in the knob color, and is in `getText()` once accepted.

### Pages and focus

- A `Page` belongs to one screen and holds widgets in order, an axis (`VERTICAL`, or `HORIZONTAL`) and a wrap flag (on). `column(...)` places the visible widgets one under the other, `row(...)` side by side, `grid(...)` in cells, or the game sets each rectangle. `setGapBefore` adds a space in a column or a row. `layout()` places them again after a change. `clear()` empties a page that is not in the stack and frees its ids.
- Opening a page gives the focus to its first focusable widget; `setFocus(widget)`, called after the opening, chooses another. A focused widget disabled or hidden passes it to the next focusable one, or none.
- A direction along the axis goes to the previous or next focusable widget, wrapping or stopping at the ends; one across the axis goes to the focused widget. `link(widget, direction, target)` replaces both; toward a target that cannot take the focus, the direction does nothing.
- A held direction repeats: one move at the press, one after `UiScreen.DEFAULT_REPEAT_DELAY` (0.4 s), then one every `DEFAULT_REPEAT_INTERVAL` (0.1 s), `setRepeat` changing them. A long step gives every move due. The last direction pressed wins; once it is released, another one still held does nothing until it is pressed again. The repeat stops at the first move that changes nothing.
- `back` closes the top page and gives the focus back to the widget that opened it; on the only page it tells `onBack(page)`. `closePage()` closes the only page too, the screen then showing nothing; `closePages()` goes back to the first.
- Only the top page is updated, and drawn alone, unless it is an overlay (`setOverlay`): the page under it is then drawn below. A page may have a frame (`setFrame`). A dialog over the game, or in another theme, is a second screen.

### Pointer and touch

- A press on a focusable widget captures it and gives it the focus; the release over it activates it, a release elsewhere nothing. A press and its release in one step are a tap. A captured widget disabled, hidden or off the top page is not activated.
- A hovering mouse gives the focus to the focusable widget it enters; a finger only by its presses.
- The focus is drawn after a direction, `confirm` or a hover, and hidden after a press of a finger.
- When widgets overlap, the last of the page is under the pointer.

### Look

- A `UiTheme` never changes: each `with` method gives another one. It has the font and its scale (`1`), the padding (`2` pixels), a text and a fill color per `WidgetState` (`NORMAL`, `FOCUSED`, `PRESSED`, `DISABLED`), and:

| Color | Default |
|---|---|
| text by state | `#FFFFFFFF`, `#FFFFFF00`, `#FFFFC000`, `#FF808080` |
| fill by state | none, `#40FFFFFF`, `#60FFFFFF`, none |
| slider track, knob | `#FF808080`, `#FFFFFFFF`; a knob of 3 pixels times the scale |
| selected row | `#40FFFFFF` |
| key hint, tint of a disabled icon | `#FFFFC000`, `#FF808080` |
| tooltip, frame of a page | `#E0181818` |
| gauge, back and front | `#FF202020`, `#FF40C040` |

- `withMarkers(true, color)` draws `<` and `>` 5 pixels times the scale from the value text of the focused value widget; off by default. A stepper has none.
- `withImage(state, nineSlice)` draws an image in place of the fill: the corners at their size times the scale, the edges and the center stretched; in a widget smaller than two borders, they share it in proportion. A state without image takes the one of `NORMAL`, under its fill. The tooltip and the frame may have one too. Borders that leave no center pixel are refused. The images of a theme are loaded when the screen is created: a missing file fails there.
- `render(commands, layer)` draws the fills on `layer` and the texts on `layer + 1`; an overlay two layers above the page under it; the tooltip on `layer + 2` and `layer + 3` of the top page.

### Mirror

For a language read from right to left ([`text.md`](text.md), "Right to left, and joined letters").

- `UiScreen.setMirror(frameWidth)` turns the screen about the middle of the frame, at any time; `removeMirror()` puts it back. Off by default. The game calls it for the languages it knows to be read from right to left, and again when the width of its frame changes: the engine deduces nothing from a text nor from the system.
- A page is written once, from the left. A rectangle at `x` is drawn at `frameWidth - x - width`; a text aligned to the left is aligned to the right, and back; a centered one stays so. A row then has its label at the right and its value at the left, a slider and a gauge grow from the right, the `+` of a stepper and the scroll bar of a list are at the left, the tooltip ends where its widget ends.
- The pointer is turned the same way, and `LEFT` and `RIGHT` change places: the direction pressed goes where the player sees it go. The links, `onStepped`, `onShift` and `onDrag` give the directions and the places of the page as it was written.
- The letters, the icons and the images of the theme are moved, never turned over: the game gives another icon when one shows a direction.
- What the game reads back is what it set. `UiScreen.mirrorX(x, width)` gives the place in the frame of a rectangle of a page, and the reverse. A `CustomWidget` that adds commands of its own to the buffer places them with `WidgetCanvas.mirrorX(x, width)`; the methods of the canvas do it.
- A text field changes sides; its text keeps the direction of its first letter, and starts at the right edge while it is empty.
- `TooltipBox.setMirrored(true)` aligns the lines of a box to the right; the game still gives its place.
- `TouchControls` are not mirrored: they stay under the thumbs.

### Command panels

- `ImageButton` draws its `Icon`, a rectangle of an image, in its middle at the scale of the theme, and a key hint in its bottom-right corner; its label and its value text are not drawn. The images of a page are acquired when it opens, where a missing file fails, and that of an icon set later when it is first drawn; an icon outside its image is then an `IllegalStateException` that names the key, and the page stays closed.
- A tooltip (`setTooltip`, `\n` breaks a line) is shown for the widget under a mouse, enabled or not, after `UiScreen.DEFAULT_TOOLTIP_DELAY` (0.5 s, `setTooltipDelay`), until the pointer leaves it, a press or a change of page. With a finger, a press held as long without moving more than 4 pixels shows it until the release, which then activates nothing. The box is above the widget, moved to stay inside `setTooltipBounds`, below the widget without room above. The game gives the bounds: the screen does not know its frame.
- `TooltipBox` draws colored lines, a `TooltipLines` of the game, in the look of a theme.
- A shortcut (`setShortcut`, `Widget.NO_SHORTCUT`, `0`, for none) is a code the game chooses. Each code of the input activates the enabled, visible widget of the top page that has it, as `confirm` would, without moving nor showing the focus. Two widgets of a page with one code are refused.
- `Gauge` shows a fraction, clamped to `[0, 1]`, as a bar inside the padding: the back color, the gauge color (its own, or `Gauge.THEME_COLOR`) over `round(fraction * width)` pixels, the label centered over it. It may have a tooltip.
- `Page.grid(x, y, columns, cellWidth, cellHeight, spacing)` gives each widget the cell of its rank, a hidden one keeping its own. Every direction then moves the focus, to the nearest focusable widget of the row or the column, wrapping in it when the flag is on: a toggle and a choice change by `confirm` or the pointer, a slider and a stepper by the pointer, and a list keeps `UP` and `DOWN`.

### Events

`UiListener`, one per screen, is called inside `update`: `onFocused` for a move of the focus by a direction or a mouse, not for a press, an opening or a `back`; `onActivated` for a button, or a list row (`getSelected()`); `onChanged` once per change of a value or a selection by the player; `onStepped` for a choice, which calls `onChanged` by default; `onBack`. It may change widgets, open and close pages, or close the screen.

### Refusals

An invalid argument is an `IllegalArgumentException`, nothing changed: a `null`, an empty or duplicate id, a size below `1`, `min` not below `max`, a step or a repeat time that is not positive, a choice without value, a fraction or a pointer that is not finite, a negative time, a link or a focus to a widget of another page, a page of another screen or already in the stack. A call after `close()`, `closePage()` without page and `clear()` of a page in the stack are an `IllegalStateException`.

## API

Module `ui`; signatures: [`lionengine-ui.txt`](../agent-pack/api/lionengine-ui.txt).

| Type | Example |
|---|---|
| `UiScreen`, `Page`, `UiInput`, `UiListener`, `UiTheme`, `Button`, `Label` | `MenuExample` |
| `Toggle`, `Choice`, `Slider` | `ValueWidgetsExample` |
| `ListBox`, `ListRows` | `ListExample` |
| `Stepper` | `StepperExample` |
| `ImageButton`, `Icon`, `Gauge`, tooltips, shortcuts, `Page.grid` | `CommandPanelExample` |
| overlay, frame, `ButtonAction` | `ConfirmDialogExample` |
| `CustomWidget`, `WidgetCanvas` | `CustomWidgetExample` |
| `TooltipBox`, `TooltipLines` | `TooltipBoxExample` |
| `TouchControls` | `TouchControlsExample` |
| `TouchZoneView` | `ThumbsExample` |
| `TextField`, `TextFilter`, `UiScreen.setPlatform` | `TextFieldExample`, in a window `TextFieldDesktop`, in a page `web/examples` with `?arg=text` |
| `UiScreen.setMirror`, `mirrorX` | `MirroredMenuExample` |
| `UiActions`, `NineSlice` | `MenuDesktop`, a demonstrator in a window ([a frame](../images/example-menu-desktop.png)) |

The recipe "menus" is in [`../game-development-guide.md`](../game-development-guide.md). The menus of the showcase games share one scene over this module, `ShowcaseMenu`, mirrored in Arabic and Hebrew, which Star Moth offers (ADR-0627); the inventory screens are built on it ([`inventory-ui.md`](inventory-ui.md)). The line of the chat of Bog and Bone is a `TextField`.

### Controls of a touch screen

- `TouchControls` draws the areas and the sticks of an input state that are on ([`input.md`](input.md), "Touch areas, sticks and gestures"): an area as a rectangle with its label in the font, the scale and the normal text color of the theme, or its image at that scale; a stick as a disc and its knob, a floating one only while held. It belongs to no page and plays nothing.
- `TouchZoneView` draws the sticks and the slides alone, without a theme nor a font: a slide as a disc with an arrow for each direction that acts, brighter while held. `TouchControls` draws them by it. A control with a place at rest (`TouchZone.setRest`) is drawn there while no finger holds it (ADR-0640).
- `setColors` replaces the two colors, `0x33FFFFFF` and, held, `0x73FFFFFF`. The shapes go to the layer given, the labels and the images to the one above.

## Lifecycle and threads

- `new UiScreen(theme, cache, textures)` loads the images of the theme; `close()`, called by the scene that created it, releases them, those of the icons and the shapes of the fills. Pages and widgets hold nothing.
- Runtime thread only; the first update binds it.
- No allocation per update or frame once each icon was drawn.
- `ui` depends on `graphics`, `render-api`, `resources`, `core`, on `input-api` for `UiActions` and the text of a step, and on `platform-api` for the text entry and the clipboard; on no input adapter, platform adapter nor `ecs`.

## Platforms

The same on the desktop and on Android, where a finger is the pointer `0` without hover and the game binds the back key to `back`. On a phone, the game keeps the field edited above the on-screen keyboard (`TextEntry.getCoveredHeight()`).

## Editor impact

The pages of a menu may be written in a file the desktop editor lays out ([`interface-pages.md`](interface-pages.md)). The in-game editor is itself drawn with these widgets ([`in-game-editor.md`](in-game-editor.md)).

## Tests

- `UiScreenTest`, `PageTest`, `GridTest`, `ShortcutTest`, `WidgetTooltipTest`: the focus, the repeat, the stack, each rule of the pointer with a mouse and a finger, and the hidden focus brought back by a direction, `confirm` and a hover.
- `ValueWidgetsTest`, `ListBoxTest`, `StepperTest`, `GaugeTest`, `ButtonActionTest`, `CustomWidgetTest`, `UiInputTest`, `UiActionsTest`, `WidgetTest`, `UiThemeTest`: each widget, its bounds and its refusals.
- `UiScreenRenderTest`, `ValueWidgetsRenderTest`, `ListBoxRenderTest`, `StepperRenderTest`, `ImageButtonRenderTest`, `NineSliceRenderTest`, `PageFrameTest`, `TooltipBoxTest`: the commands recorded in each state, and no allocation.
- `TextFieldTest`, `TextFieldRenderTest`: each edit, the start and the end of the editing by each means, the clipboard, the filter, the pointer; the caret, the selection, the scrolling and the composition drawn, and no allocation.
- `MirrorTest`: the commands of each widget against those of the same page without mirror, the pointer and the directions on each widget, the tooltip, a widget of a game, the way back, and no allocation.
- `TouchControlsTest`: the commands of each control, and no allocation.
- One test per example; `MenuDesktopTest` also opens its window (tag `platform`, with a display).

## Not done

- In a text field: several lines, undo, a word or the line selected by several clicks, a menu to copy and paste by touch on iOS and on the web, a hidden text for a password, the text around the caret given to the input method. A letter written with a separate accent counts for two characters. No clipboard was tried by hand on macOS or an iPhone.
- A layout that follows the size of the texts, scrolling by pixels, drag and drop between widgets, screen readers.
- One page of a mirrored screen left as it is written: the mirror is that of the screen. No player of a language read from right to left tried it.
- Animations and sounds: the game makes them, from what the listener tells.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 300
-->
