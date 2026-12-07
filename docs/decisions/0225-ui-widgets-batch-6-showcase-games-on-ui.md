# ADR-0225 — Interface widgets batch 6: the showcase games on `ui`, the shared helpers, the options a game steps through itself and the life of a menu screen

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: project owner (answers of 2026-12-07 in the batch session to the two questions of decisions 1 and 2: the recommended option of each); the other points by the agent, under the delegation of ui-widgets batch 6 (no new engine API: `AGENTS.md` section 3), reviewed in the pull requests of the batch and reversible by a superseding ADR
- Related requirements: `REQ-UI-001` to `REQ-UI-006` (played by the five games); `REQ-DOC-001`; keeps `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It applies [ADR-0198](0198-interface-widgets-in-a-ui-module.md) decision 11 (the showcase games move onto `ui` in an optional last batch) and uses the widgets of [ADR-0201](0201-ui-widgets-batch-1-api-focus-repeat-and-drawing-details.md), [ADR-0207](0207-ui-widgets-batch-3-value-widgets.md), [ADR-0216](0216-ui-widgets-batch-4-list.md) and the theme of [ADR-0222](0222-ui-widgets-batch-5-nine-slice-images-and-menu-demonstrator.md) as they are

> Number: the batch prompt reserved `ADR-0223`, which the normal-maps batch 3 took when it merged (pull request #1204) while this batch was prepared; the next free number, `ADR-0225`, is used (`ADR-0224` is the rigid bodies batch 1).

## Context

The five showcase games (Neon Rally, Reef, Fox Hop, Grim Hollow and Star Moth) each write their menus over two helpers of `lionengine-showcase`: `MenuList` (one list of rows, a hit test, the markers around the chosen value) and `MenuInput` (one input state, the motion of the pointer and the capture of a key). Each game repeats its page stack, its focus, its navigation chain and its capture branch; none repeats a held direction, and Fox Hop and Grim Hollow have no gamepad binding in their menus. The feature page ("Batches", item 6) moves them onto `ui` without a new engine API, keeping the look of each game, and leaves open how the helpers are shared, how an option that a game steps through itself (the screen mode, the resolution, the language) becomes a widget, when a menu screen is created and closed, how the pointer is read on a touch screen, and how the work is split.

## Decision

1. **Split (owner answer).** One pull request per game, in the order Star Moth (`nebula`), Reef (`reef`), Fox Hop (`meadow`), Grim Hollow (`hollow`), Neon Rally (`rally`): the first adds the shared helpers and this ADR, the last removes `MenuList`, cuts `MenuInput` down to the key capture and moves the area `Interface widgets` of `engine-features.md` to *Available*. The games work with the old `MenuList` and the new widgets side by side until then.
2. **Volumes (owner answer).** The music and effects volumes stay a `Choice` of the values `0` to `10` that wraps (left at `0` goes to `10`, right at `10` to `0`), as today: the scripted inputs of the tests stay valid and a held arrow now repeats. Every other option of a game that has a few fixed values (the shields, the speed, the view, the skill) is a `Choice` too, an on/off option a `Toggle`, a command a `Button`.
3. **Shared helpers of `lionengine-showcase`.** `MenuUi` (the theme of the menus of a game, `theme(font, scale, normal, dim, marker)`, and the filling of the `UiInput` of a step from the actions of the game: the four directions held or pressed in the step, `confirm` and `back` pressed, the pointer with the edges of its button); `MenuActions` (a record naming the seven actions a menu reads: each game keeps its own `Action` constants and bindings); `MenuText` (a `CharSequence` that reads a supplier at each use, for a label in the language of the player or a value of the settings, so that a widget follows a change without being written again and nothing is allocated per frame); `MenuSteps` (decision 4). `ShowcaseGame.getTextures()` gives the texture store of the render backend to the screens.
4. **Options a game steps through itself.** The screen mode, the resolution, the language, the parameters of the CRT and the like change by `cycle(step)` of the game, which owns the list of values and its wrap, and the value shown follows the game. Such an option is a `Choice` of three copies of the live text of its value (`MenuSteps.create`), kept on the middle one: after a change the game reads the side the player pressed (`MenuSteps.take`: the first or the third value, so `-1` or `1`; `confirm` and a click go to the next one), applies the step with its own `cycle` and puts the choice back on the middle. It gets the markers around the value, the repeat of a held direction, and the click without a new widget. A `Button` with a value text would have shown neither the markers nor the side of the press.
5. **Look.** Each game builds its theme with `MenuUi.theme`: its scale, its normal, dimmed and marker colors, the chosen option in white (also when pressed), no fill and no padding, the markers on, as `MenuList` drew them. The rows keep their position: the first row is placed `MenuUi.textOffset(font, scale, row)` above the top of the text of the first option, because `ui` centers the text in the row of its widget, and the rows keep their height so that the pointer chooses the same option as before.
6. **Hidden and dimmed options.** An option that a platform does not offer (`available`: the CRT, the keys of a touch screen) is a hidden widget and the page is placed again when that changes; an option that does not apply to the current settings (`active`: the resolution in a full window, a key bound to a gamepad) is a disabled widget, dimmed and skipped by the focus. The widgets are shown from the settings at each update, so a setting changed elsewhere (the file read at the start, a test) is seen.
7. **Life of a menu screen.** A scene is exited and disposed each time the game leaves it and entered again, the same instance, when it comes back (`SceneManager.switchTo`). The `UiScreen` of a menu is therefore created in `enter()` and closed in `dispose()`, on the runtime thread, which owns it (`ThreadConfinement`, ADR-0018); it needs no cache load, the themes having no image. The focus starts on the first option at each entry.
8. **Sounds and events.** The sound of the menu is played by the listener: `onFocused` (a move, a hovering mouse), `onChanged` (a value) and `onActivated` (a button, then its action); `onBack` on the first page is what `back` did there (quit, or the previous scene).
9. **Pointer.** The pointer always hovers (`hover` `true`), the mouse and the finger alike: on a touch screen the finger is seen only while it touches, and the option it touched stays chosen after the release, as with `MenuList`, so a touch menu is not given the state of a finger that hides the highlight. The press and the release of the click act as `ui` does (a click on an option activates it at the release).
10. **Held direction.** Every menu gains the repeat of `ui` (0.4 s, then every 0.1 s); the options that apply a step with a cost (the screen mode and the resolution request the platform) repeat as the others while the key is held.
11. **Gamepads.** The menus of Fox Hop and Grim Hollow gain the bindings of the others: the D-pad moves, `A` confirms, `B` goes back (the games' own existing bindings of play are not changed).
12. **Android.** The showcase sources are compiled by the Android build: `ui` is added to the engine modules of `android/showcase/build.gradle.kts` (outside the files the batch prompt declares; named in the pull request).
13. **Tests.** The tests of each game pass with their scripted inputs; the only changes are where the game was run from two threads: a test that started the game and ran frames on the test thread, then continued on another, now creates the game and lets the other thread start it, as the desktop does (the screen belongs to the thread of its first update). New tests of the helpers: `MenuUiTest`, `MenuStepsTest`, `MenuTextTest`.

## Options considered

- **Taken**: decisions 1 and 2 as answered by the owner; the others as stated.
- Decision 2: clamped sliders for the volumes (the menu feel and the scripted tests change; the owner kept the choice).
- Decision 1: one pull request for the five games (a very large diff to review).
- Decision 4: a `Button` whose left and right the scene reads itself (no markers, no repeat, the pointer click unchanged but a second path of input in each scene); a new engine widget for such options (a new API, out of the scope of the batch).
- Decision 7: one screen created with the game (the scene is disposed at each switch, so the screen would be closed under it); a screen created at each entry kept by the game (a hand-off of the confinement for no gain).
- Decision 9: a mouse hover only (a touch screen would choose nothing by a tap before the press).

## Consequences

- Positive: five menus on the same widgets, the same repeat and the same gamepad bindings, less menu code in each game, a hidden or disabled option told by the widget; `MenuList` goes.
- Costs: a small helper layer in the showcase; a screen made and closed at each entry of a menu; the first option focused at each entry of a menu that kept its choice.
- Modules and APIs: `showcase` depends on `ui` (POM, Android Gradle list); no engine API. Android/DEX: no Java API beyond `java.util.function.Supplier` (API 24).
- Tests and documentation: the tests above and the games' own; the feature page, `traceability`, `engine-features.md` (the area at the end).

## Validation

ACCEPTED on 2026-12-07: decisions 1 and 2 from the owner's answers in the batch session; the others under the delegation stated above, reviewed in the pull requests of the batch. Tests: `MenuUiTest`, `MenuStepsTest`, `MenuTextTest`; each game's `GameTest` and the tests named by the feature page.
