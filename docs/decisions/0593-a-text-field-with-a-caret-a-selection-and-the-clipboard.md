# ADR-0593 — A text field with a caret, a selection and the clipboard

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29 to build the text field widget the gap analysis reports as missing) and agent (the shape of the edits, of the capability and of the widget)
- Related requirements: new: `REQ-IN-021`, `REQ-PLATFORM-011`, `REQ-UI-009`; changed: `REQ-UI-001`; kept: `REQ-IN-008`, `REQ-IN-018`, `REQ-PLATFORM-010`
- Open questions resolved: none
- Supersedes / superseded by: [ADR-0550](0550-text-entry-with-the-input-method-and-the-on-screen-keyboard.md) decision 2 (in part): the engine has a field, the input method still knows no text around the caret; [ADR-0201](0201-ui-widgets-batch-1-api-focus-repeat-and-drawing-details.md) and [ADR-0467](0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md) for the dependencies of `ui` (in part)

## Context

A game reads the characters typed and erased, and draws its own line, edited from its end. A player expects more from a field: a caret moved by the arrows, a selection, copy and paste. The keys of these differ between systems (Control or Command, a word by Control or Alt), follow the layout of the player (the letter `V`, not a position), and repeat while held, which the actions of a game never do.

## Decision

1. **The edits of a step are a list in `input-api`**, `TextEdits`, read from the `InputState` beside the typed text: each entry is a `TextEdit` (type, paste, erase, delete, the moves of the caret, select all, copy, cut, accept, cancel) in the order of the player. They come from fixed keys whatever the bindings of the game, with the repeats of the system for the arrows and the delete key. The conventions of Windows, Linux and macOS are read at once, since each system keeps the combinations of the others to itself.
2. **The adapters say what `input-api` cannot know**: the character a key types and the text of the clipboard, by the `TextSource` of the `DeviceEvents`. The clipboard is read while the text entry is started only. A web page gives the pasted text itself.
3. **One optional capability, `Clipboard`**, of `platform-api`: `setText` and `getText`, which returns `null` when there is no text or the platform cannot tell.
4. **The widget is `TextField` of `ui`**: one line, a maximum in characters, an optional `TextFilter`. The `UiScreen` edits one field at a time: meanwhile the keys go to the text only. A gamepad opens, accepts and cancels, and types nothing.
5. **`ui` depends on `platform-api`** for the two capabilities it looks up on the platform given to `UiScreen.setPlatform`; on no adapter. Without a platform, a field still types.
6. **No color is added to the theme**: the caret and the line under the text take those of a slider, the selection that of a list.

## Options considered

- **The actions of the game move the caret.** Rejected: the arrows and enter are bound to the menu, letters may be bound to anything, and an action does not repeat.
- **`ui` without `platform-api`**, the game starting the text entry and copying by a listener. Rejected: each game would write the same code, and a field would do nothing by itself on a phone.
- **A text field in a module of its own.** Rejected: it needs the focus, the pointer and the theme of the screen.
- **The clipboard in `TextEntry`.** Rejected: a game may copy a room code without a field.

## Consequences

- Positive consequences: a field works on every platform by adding a widget.
- Costs / constraints: `LwjglInputListener` and `WebInputListener` have more methods, with a default. The input method corrects no word already typed.
- Impact on modules and APIs: `input-api` (`TextEdits`, `TextEdit`, `TextSource`, `InputState`, `DeviceEvents`), `platform-api` (`Clipboard`), each platform and its input adapter, `ui` (`TextField`, `TextFilter`, `UiScreen`, `UiInput`, `UiActions`).
- Impact on tests and documentation (including Android/DEX compatibility): `ClipboardContract` and `FakeClipboard`; the pages of the modules. On Android, `ClipboardManager` exists from API 1; an application reads it while it has the focus only from API 29.

## Validation

The model, the editing and the drawing are tested without a display. The example is played in an AWT window, in a GLFW window on X11 with the clipboard of the server, and in Chromium with its clipboard and its input method. No clipboard was tried by hand on Windows, macOS, a phone, Safari or Firefox.
