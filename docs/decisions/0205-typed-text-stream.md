# ADR-0205 — Typed text stream

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (answers of 2026-12-06 to the question round of the batch: the per-step stream without an editing helper or a widget; AWT, GLFW and the Android hardware keyboard; key repeat repeats the character); agent, under the delegation of the batch, for the details listed as such. Rank 13 of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4
- Related requirements: `REQ-IN-008` (added, VALIDATED); keeps `REQ-IN-002`, `REQ-IN-003`, `REQ-IN-005` and `REQ-PERF-001`
- Open questions resolved: none (the points were asked in one round, see below)
- Supersedes / superseded by: none; adds to [ADR-0097](0097-input-device-contract-and-awt-keyboard-and-mouse.md), [ADR-0122](0122-android-input-keys-touches-gamepads-and-back-key.md) and [ADR-0129](0129-glfw-input-adapter-and-lwjgl-input-listener.md), whose bodies stay as they are (they left text input out and announced "a separate later stream": this is that stream)

## Context

A game reads key codes bound to actions: a key is a position on a keyboard, not a character. A name field, a chat line or a console needs the characters the player typed, with the layout and the modifiers applied (a capital, an accent, a symbol, a character outside the Basic Multilingual Plane). The adapters ignored them on purpose (`AwtListener.keyTyped`, no `glfwSetCharCallback`, ADR-0129 point 3). The feature page is [`../features/input.md`](../features/input.md), batch 10.

## Decision

1. **Shape (owner answer).** A per-step stream, and nothing more: no editing helper (cursor, insert, delete) and no text field widget, which a game or a later batch of `ui` builds on the stream. `TypedText` (`input-api`, final) holds the characters of a step as Unicode code points: `getCount()`, `get(index)`, `appendTo(StringBuilder)`, `getDroppedCount()`, `CAPACITY` (64) and the static `isTypable(codePoint)`. An `InputState` owns one, `getTypedText()`, and receives the characters with `type(codePoint)` from the delivery of an inbox event, as for `press`.
2. **Same rules as an edge.** The characters typed before a step belong to the first step that follows: `advance()` makes the pending ones those of the step, in the order typed; when an iteration runs no step they wait, when it runs several only the first sees them. The list is bounded at `TypedText.CAPACITY` characters per step: the following ones are dropped and counted. `advance(ActionFrame)` takes the characters as it takes the pointers, from the devices (an `ActionFrame` holds actions only); a game that records its inputs records `get(i)` itself. Nothing is allocated.
3. **Device side.** `DeviceEvents.type(codePoint)` posts one event of the ring (kind `TYPED`), on the platform thread, never merged and never filtered as a repeat: a held key repeats its character (owner answer), while `press` keeps ignoring the repeat of a key code. Nothing is posted while the device is disconnected; a detached device drops the character at delivery; a focus loss keeps what was typed (it is text, not a held state). A ring or inbox that is full drops the character and counts it, as for every event.
4. **What a character is** (agent). A valid code point that is not an ISO control character and not a surrogate half (`TypedText.isTypable`); `type` throws `IllegalArgumentException` for any other value, and the adapters filter before posting. Backspace, enter, tab, delete and escape are never characters: a game reads them with `Key` codes and actions, as before, so a name field is `typed text` plus an erase action. No normalization, no case folding, no input method state in the engine.
5. **AWT** (`input-awt`). `AwtListener.keyTyped` posts `KeyEvent.getKeyChar()`; a character outside the Basic Multilingual Plane arrives as two typed events, a high then a low surrogate, and is joined into one code point (a lone half is dropped). The key codes of `keyPressed` and `keyReleased` stay independent.
6. **GLFW** (`input-glfw`, `platform-lwjgl`). `Glfw.Receiver.onCharacter(codePoint)` from `glfwSetCharCallback`; `LwjglInputListener.onCharacter(codePoint)` is a new abstract method (no default: a listener decides what to do with text, as with a key), called on the loop thread during the poll, repeats included; `GlfwListener` posts it. The platform adds no other text API (no IME composition, no clipboard).
7. **Android** (`input-android`, hardware keyboard only, owner answer). `AndroidListener.onKey` gives `KeyEvent.getUnicodeChar()` of a key down whose source is not a gamepad, repeats included, to `AndroidRouter.type`, which filters with `isTypable` (a dead key sets the combining bit and is negative; backspace and enter are control characters) and posts it to the built-in device. The on-screen keyboard, the IME composition, showing and hiding the keyboard and `ACTION_MULTIPLE` strings are not read: a later batch, with an Android view that accepts input and an emulator test.
8. **Example.** `NameEntryExample` (`examples.input`): a name of at most 12 characters typed with the stream, erased with `BACKSPACE`, confirmed with `ENTER`, cleared with `ESCAPE`; headless test `NameEntryExampleTest`.

## Options considered

- Point 1: the stream plus a `TextBuffer` editor (cursor, insert, delete), or plus a text field widget in `ui` (`ui-widgets.md` lists it as out of scope); both left to the games and to a later batch, the stream being what no game can build without the engine.
- Point 1: the characters as a `String` or `CharSequence` per step (allocates per step); a callback to a listener (the loop would run game code outside its steps, against ADR-0040).
- Point 3: no repeat of the character (a held Backspace and a held letter would do nothing more than once).
- Point 4: letting `type` accept control characters (every game would filter them); a `char`-based API (loses the characters of the supplementary planes).
- Point 6: a default no-op `onCharacter` (a listener could forget the text silently).
- Point 7: the soft keyboard and IME in the same batch (needs an input-capable Android view, its lifecycle and an emulator run).

## Consequences

- Positive: a game types text on the three platforms with one call, with no frontend type, no allocation per step and the same ordering and replay model as the other inputs.
- Negative: no IME composition (a Chinese, Japanese or Korean input method on the desktop gives the committed characters only through AWT and GLFW as the system sends them); no on-screen keyboard on Android; `LwjglInputListener` gains a method every implementation must write; GLFW and AWT report a held key's repeat at the system rate.
- Neutral: `ActionFrame` is unchanged.

## Validation

`TypedTextTest` (`input-api`: typable values, per-step visibility, waiting and replay, order, capacity, arguments, device lifecycle, a drop, no allocation); `AwtInputTest.testTyped` (layout characters, repeats, surrogate pairs, control and lone halves dropped); `LwjglInputTest.testCharacters` (every listener, in order, repeats); `GlfwInputTest.testTyped`; `AndroidRouterTest.testTyped` (JVM); `NameEntryExampleTest`; the `api-index.md` entry. A real keyboard, an IME and the Android emulator are not checked by the CI.
