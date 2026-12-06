# ADR-0198 — Interface widgets in a new module `ui`: focus navigation, pointer and touch, value widgets, lists

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (answers of 2026-12-06 to `OQ-211`, `1ok 2ok 3ok 4ok 5ok 6ok 7ok 8ok 9ok 10ok 11ok`: the recommended option A of each point); proposal written by the agent at the owner's request, rank 6 of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4
- Related requirements: `REQ-UI-001` to `REQ-UI-006` (VALIDATED on 2026-12-06); keeps `REQ-PERF-001`, `REQ-DET-003`, `REQ-SPRITE-011` and `REQ-TEXT-001`
- Open questions resolved: `OQ-211` (points 1 to 11)
- Supersedes / superseded by: none; answers the "general-purpose interface toolkit" left to a new question by [ADR-0171](0171-inventory-panel-interaction-and-tooltip.md) decision 10, without changing `inventory-ui`

## Context

The engine has no menu widgets. The five showcase games each write their menus over two helpers of `lionengine-showcase` (`MenuList`, `MenuInput`), repeating about 1,000 lines of option types, page stacks, navigation and key capture; none repeats a held direction, two have no gamepad binding in their menus, and `MenuList` loops forever on a page whose rows are all inactive. `inventory-ui` handles a pointer only. The proposal is [`../features/ui-widgets.md`](../features/ui-widgets.md), which holds every rule and value; the options are those of `OQ-211`.

## Decision

1. **Module.** A new optional module `ui` (artifact `lionengine-ui`, root package `com.b3dgs.lionengine.ui`) on `graphics`, `render-api`, `resources` and `core`, declared by batch 1 of the feature page. It depends on no input module, `ecs`, `inventory-ui` nor any platform module; `examples` and `showcase` depend on it.
2. **Input.** The game fills one reusable `UiInput` per update from its own actions (pointer position, inside, hover, primary pressed, held and released, the four directions held, `confirm` and `back` pressed) and hands it to `UiScreen.update(input, seconds)`, as `inventory-ui` receives the pointer (ADR-0171 decision 1).
3. **Focus navigation.** A page has an axis (`VERTICAL` by default) and a wrap flag (on by default): along the axis the focus moves to the previous or next focusable widget in the order of the page; across it the direction goes to the focused widget, which changes its value; links set by the game override both. No focusable widget means no focus, and a direction then does nothing.
4. **Pointer activation.** A press captures a widget, the release over it activates it, a release elsewhere activates nothing. The focus follows a hovering mouse, not a finger; the focus is hidden after a press without hover until the next direction. `update` returns whether the pointer is over a visible widget of the top page or a widget is captured.
5. **Repeat.** A held direction moves once when first held, then after 0.4 s and every 0.1 s, in the seconds given to `update`; both values are set per screen; the last direction pressed wins.
6. **Widget set.** `Label`, `Button`, `Toggle`, `Choice` (wrapping), `Slider` (`int`, step, clamped) and `ListBox` (whole-row scrolling, a drag beyond 4 pixels scrolls and activates nothing).
7. **Events.** One `UiListener` per screen, called during `update` on the runtime thread: `focused`, `activated`, `changed` (once per change) and `back` (on the last page).
8. **Pages.** A stack of pages per screen: a button given a page opens it, `back` closes the top page and gives the focus back to the widget that opened it, `back` on the last page goes to the listener. Only the top page is drawn and updated.
9. **Look.** A `UiTheme`: font and scale, text and fill colors per state (`NORMAL`, `FOCUSED`, `PRESSED`, `DISABLED`), padding, slider and list colors, optional value markers, and nine-slice images per state (batch 5) acquired from the `ImageCache` and released at `close()`. Plain fills are drawn with `Shapes` of `render-api` (the drawn primitives of platform-and-rendering batch 8, pull request #1145) when it is merged before the batch that draws them, else with the white pixel derived in the image cache ([ADR-0178](0178-inventory-ui-batch-2-pick-and-place-details.md)), replaced by `Shapes` in the first batch after its merge. Nothing is allocated per update or frame.
10. **Layout.** Rectangles in pixels of the logical frame set by the game, with `column` and `row` helpers on a page, built in code. A page file waits for a game's request and a new question.
11. **Showcase.** The last batch (optional) moves the menus of the five showcase games onto `ui` and removes `MenuList`; `MenuInput` keeps the key capture.
12. **Values.** The defaults the feature page states (padding 2 pixels, the colors of each state, the value markers 5 pixels times the scale from the value, off by default, the drag distance of 4 pixels, the slider formula and track) are decided with this ADR; a batch that needs a value the page leaves unstated asks it or records it in its batch ADR.

## Options considered

- **A (taken) for each point**, see `OQ-211`.
- Point 1: B in `graphics` (an interface toolkit in the image module, for every game whether it has menus or not); C `inventory-ui` widened (the inventory screen and its file format rewritten around a toolkit it does not need).
- Point 2: B reading an `InputState` (one dependency more and a fixed device, against ADR-0171).
- Point 3: B spatial nearest neighbor (rules for ties and wrap harder to state and to test); C links only (every menu wires each widget).
- Point 4: B activation on the press (no cancel by sliding off, the rule of `inventory-ui` and of the showcase today).
- Point 5: B one move per press (long lists and sliders tedious on a gamepad).
- Point 6: B labels, buttons and choices only (sliders and lists left to each game).
- Point 7: B polling; C one callback per widget (captured lambdas, one per widget).
- Point 8: B one page per screen (each game rewrites the stack and the opener focus).
- Point 9: B colors and text only; C logic only, each game drawing every widget.
- Point 10: B a page definition file from batch 1 (a format to keep before a game asks for it).
- Point 11: B the showcase keeps its menus (the repeated code stays).

## Consequences

- Positive: menus played the same with keys, gamepads, a mouse and touch, on the desktop and Android, from a few lines of game code; headless tests of every interaction; the showcase menus drop their repeated code.
- Costs: a new module and six batches; a touch tap now activates on the release, not on the press (a change for the showcase games in batch 6).
- Modules and APIs: new `ui`; nothing changes in the existing modules before batch 6.
- Tests and documentation: unit tests on the recording backend with scripted `UiInput` values, allocation tests, a desktop demonstrator; `requirements.md` and `traceability.md` (`REQ-UI-001` to `REQ-UI-006`) now; `modules.md`, `api-index.md` and the game development guide with the batches.

## Validation

ACCEPTED on 2026-12-06 from the owner's answers to `OQ-211`. `REQ-UI-001` to `REQ-UI-006` and [`../features/ui-widgets.md`](../features/ui-widgets.md) are VALIDATED; batch 1 may start.
