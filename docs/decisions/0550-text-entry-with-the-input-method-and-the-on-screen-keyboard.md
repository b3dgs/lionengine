# ADR-0550 — Text entry with the input method and the on-screen keyboard

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (request of 2026-12-28 to type with the input method of the system and the on-screen keyboard of a phone, which the gap analysis reports as missing) and agent (the shape of the capability)
- Related requirements: new: `REQ-IN-018`, `REQ-PLATFORM-010`; kept: `REQ-IN-008`, `REQ-PLATFORM-005`
- Open questions resolved: none
- Supersedes / superseded by: [ADR-0205](0205-typed-text-stream.md) decision 7 (in part): the on-screen keyboard and the composition of an input method are read; completes [ADR-0293](0293-platform-and-rendering-batch-10-the-hardware-keyboard-capability.md)

## Context

The typed text of a step came from a hardware keyboard only. A phone without one could not type a name, and a player who writes Japanese, Chinese or Korean composes a word with an input method before it is a text: the game saw nothing of it, or the letters under it. Each system has its own way to ask for a text, and all share the same shape: a program says that it wants one and where its caret is, then receives texts accepted, texts composed, and characters to erase.

## Decision

1. **One optional capability, `TextEntry`**, of `platform-api`: `start()`, `stop()`, `isStarted()`, `setCaret(x, y, height)` in logical pixels, and `getCoveredHeight()` in device pixels, what the on-screen keyboard hides at the bottom of the surface. Starting again shows the keyboard again. The five platforms give it over one base, `AbstractTextEntry`.
2. **The game keeps its text.** The engine holds no field and tells the input method of no text around the caret: it composes a word, and corrects none already typed.
3. **The input state gives what the step typed, erased and composes.** `TypedText.getErasedCount()` is the number of characters to erase from the end before the ones typed, and `applyTo(builder)` does both. `InputState.getComposition()` is a level: the text composed and its caret, constant during a step, empty with the focus lost.
4. **Erasing is an event of its own**, since a keyboard on a screen has no key and erases words. The backspace key of a hardware keyboard erases too, its repeats included, and stays a key; the on-screen keyboard also clicks it, and the enter key. A game reads one of the two.
5. **The composition is followed only while the entry is started**: otherwise the keys play the game and the system keeps its own way.
6. **The keyboard slides over the surface**, which keeps its size: the game moves its field by the height covered.

## Options considered

- **A text field of the system over the game.** Rejected: it has the look of the system, and exists on some of the platforms only.
- **The text of the game given to the input method**, so that it corrects words already typed. Not now: a synchronization between two threads at each step for lines as short as a name.
- **A keyboard drawn by the engine.** Rejected: one layout per language, without composition.
- **SDL3 for the desktop text.** Not needed: GLFW 3.5 gives the composition, and the window is its own.

## Consequences

- Positive consequences: one field of a game works on the five platforms, with every language of the system.
- Costs / constraints: the listeners of the platforms (`LwjglInputListener`, `AndroidInputListener`, `WebInputListener`, `IosInputListener`) have two or three more methods. On X11, an input method that draws its composition itself gives only the text accepted.
- Impact on modules and APIs: `platform-api` (`TextEntry`, `AbstractTextEntry`), `input-api` (`Composition`, `ComposeEvent`, `TypedText`, `InputState`, `DeviceEvents`), each platform and its input adapter.
- Impact on tests and documentation (including Android/DEX compatibility): `TextEntryContract` and `FakeTextEntry`; [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md), [`../features/input.md`](../features/input.md) and the page of each platform. On Android, the APIs used exist from API 26 on.

## Validation

The contract suite runs on every platform but iOS, whose entry needs the system. The keyboard and the composition are checked in the Android emulator, in Chromium and in the iOS simulator. No input method of a desktop system was used by hand.
