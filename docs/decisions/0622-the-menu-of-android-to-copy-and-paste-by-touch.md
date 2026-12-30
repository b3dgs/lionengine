# ADR-0622 — The menu of Android to copy and paste by touch

- Status: ACCEPTED
- Date: 2026-12-30
- Decision makers: agent coordinating the project, on the option recommended to the project owner (who found, on a phone, that a text selected by touch cannot be copied); agent for the details below
- Related requirements: kept: `REQ-PLATFORM-010`, `REQ-PLATFORM-011`, `REQ-UI-009`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0550](0550-text-entry-with-the-input-method-and-the-on-screen-keyboard.md) (the text entry) and [ADR-0593](0593-a-text-field-with-a-caret-a-selection-and-the-clipboard.md) (the text field and the clipboard)

## Context

A drag of the finger selects in a text field, but only the keys of a keyboard copy, cut and paste. A phone has none: its player selects a text and can do nothing with it.

## Decision

1. The Android platform shows the floating menu of the system: Cut, Copy, Paste, Select all, in the language of the player.
2. It shows while the text entry is started, when the first finger is lifted after a drag or a long press, beside the finger. It closes when a finger is put down, after an action but Select all, and when the text entry stops.
3. The buttons of an input method for the same actions (`performContextMenuAction`) do the same.
4. An action reaches the game as the keys of a keyboard, the control key with X, C, V or A. A text field and a game that reads the `TextEdits` of a step need no change, and no public API is added.
5. The menu always holds the four actions: the platform does not know the text nor the selection. Cut and Copy do nothing without a selection, as from a keyboard.

## Options considered

- **A menu drawn by `ui`.** The same on every system, but each game would give its words in each language, a font that holds them and a place for the menu.
- **A new capability that asks for the menu.** The menu would show only the actions that can be done, for a public API on every platform.
- **Nothing.** Copy and paste stay out of reach of a player who has a phone.

## Consequences

- Positive: each text field of a game gets the menu on Android without code.
- Costs / constraints: a game that starts the text entry with a line of its own, which reads only the characters, shows a menu whose actions it ignores, as it does with a keyboard.
- Impact on modules and APIs: `platform-android` only, no public signature. iOS and the web have no menu.
- Impact on tests and documentation: `AndroidEditMenuTest` (JVM), `AndroidInputTest.testInputMethodActions` (device). Android/DEX: `ActionMode.Callback2` and `ActionMode.TYPE_FLOATING` are of API 23.

## Validation

The menu is looked at on the emulator, API 26, with the hardware test.
