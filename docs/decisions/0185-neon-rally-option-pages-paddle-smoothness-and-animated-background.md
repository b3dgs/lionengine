# ADR-0185 — Neon Rally: option pages, paddle smoothness and the animated background again

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: project owner (the request of 2026-12-05: an options menu, as in the other showcase games, then `MODE` and `DIFFICULTY` kept on the main page as in Pearl Puff; a larger menu font once the room is there; a paddle smoothness option, the current smooth paddle being too smooth; the background animated again); agent, under that request, for the pages, the values and the default below, reversible by a superseding ADR
- Related requirements: `REQ-DOC-001`, `REQ-DOC-006`, `REQ-SPRITE-005`, `REQ-CAM-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes [ADR-0107](0107-neon-rally-motion-lengths-effects-and-music.md) decision 1 (the `PADDLE` motion option) and [ADR-0138](0138-showcase-on-the-lwjgl-platform-with-gamepads-and-crt.md) decision 6 in part (the five CRT rows of Neon Rally, their row height and text scale); follows [ADR-0112](0112-pearl-puff-and-the-shared-showcase-package.md) for the pages

## Context

The Neon Rally menu listed every setting on one page: with the CRT offered (on both desktop platforms since [ADR-0143](0143-showcase-crt-on-the-awt-platform-and-in-fox-hop.md)) its 19 rows were 13 pixels high and drawn at text scale 1. Pearl Puff and Fox Hop gather their settings on an options page. The smooth paddle of ADR-0107 (a mouse target followed at 14 times the distance per second, 2,600 court units per second squared at most) felt too soft to the owner, and could only be switched off. The scrolling grid, the breathing neon and the camera shake of a point no longer moved: `Court.update` was called by no scene, so the animators and the shake camera stayed at their first frame.

## Decision

1. **Pages** (`Page`, as in Pearl Puff). Main page (`A LIONENGINE SHOWCASE`): `MODE`, `DIFFICULTY` (dimmed unless against the computer), `PLAY`, `OPTIONS`, `QUIT`, the choice on `PLAY`, as Pearl Puff keeps who plays on its main page. Options page: `SPEED`, `SMOOTHNESS`, `LENGTH`, `VIEW`, `DISPLAY`, `RESOLUTION`, `CRT` where offered, `KEYS`, `BACK`. The `CRT` row switches the CRT with the arrows and opens the CRT page when activated: `ENABLED`, `SCANLINES`, `MASK`, `CURVATURE`, `VIGNETTE` (the four dimmed while the CRT is off), `BACK`. The keys page: `UP`, `DOWN`, `LEFT`, `RIGHT`, `SERVE`, `BACK`. `ESCAPE` and `BACK` go back to the parent page, the choice on the row that opened the page; `ESCAPE` quits from the main page. The page shown is kept between two visits of the menu, and its rows are listed again when the menu is entered, so that the CRT appears once the launcher called `enableCrt`.
2. **Text size.** Every page is drawn at text scale 2 with rows of 23 pixels from 80 pixels down (the longest page, 9 rows with the CRT, ends above the help line); the CRT no longer brings the menu to scale 1.
3. **Paddle smoothness** (replaces the motion option). `SMOOTHNESS`: `OFF` (the direct motion of ADR-0104), `LOW` (follow rate 36 per second, at most 14,000 court units per second squared), `MEDIUM` (24, 6,000) and `HIGH` (14, 2,600: the rates of the former smooth paddle); default `LOW`. It applies to the human paddles only; the computer always moves directly. A smooth paddle following the mouse now also brakes in time: its speed toward the target is at most the speed `v` from which one step then braking at its acceleration (`v^2 / 2a`) covers the distance left, so it stops on the pointer instead of swinging past it (the former smooth paddle went up to 89 court units past a target 200 away; now less than one, checked by `PaddleTest`). Measured at 60 steps per second, a paddle reaches 90 % of a jump of 200 court units in 11 (`LOW`), 17 (`MEDIUM`) or 26 (`HIGH`) steps; the direct one in 9, at the mouse speed limit.
4. **Animated background.** The menu and the match scene advance the court (`Court.update`: grid, glow and shake camera) at each of their update steps, as ADR-0107 decision 3 and 4 state.

## Options considered

- Keep `PADDLE` (`SMOOTH` or `DIRECT`) and add a `SMOOTHNESS` row dimmed in the direct motion (rejected: two rows for one setting; `OFF` says the same).
- Every setting on the options page, `MODE` and `DIFFICULTY` included (first version of this change; the owner then asked to keep them on the main page, as in Pearl Puff).
- Text scale 3 (rejected: 24-pixel letters make a label such as `RESOLUTION` (240 pixels) and its value `1920X1080` (216 pixels) wider together than the 368 pixels between the label and value edges, and the other showcase menus are at scale 2).

## Consequences

- Positive consequences: a readable menu with the CRT; the paddle feel chosen among four, without swinging past the pointer; the grid, the neon and the point shake move again.
- Costs / constraints: one more menu step to reach a setting; `MenuOption` gains the actions of the pages.
- Impact on modules and APIs: none outside `lionengine-showcase` (package-private classes of `rally`).
- Impact on tests and documentation (including Android/DEX compatibility): `rally` tests updated (pages, smoothness values and order, the background animated in the menu and the match); `decisions/README.md`. The game code keeps to the shared level.

## Validation

Owner request of 2026-12-05; the values under its delegation, reviewed in the pull request. Headless tests of the package `rally`.
