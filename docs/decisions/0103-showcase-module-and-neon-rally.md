# ADR-0103 — Showcase module and its first game, Neon Rally

- Status: ACCEPTED
- Date: 2026-11-30
- Decision makers: project owner (the request of a first small game in a dedicated module aimed at more complex content than the examples, its game rules and options, and the answers of 2026-11-30: module `lionengine-showcase`, scenes and plain classes rather than an ECS world, a key bound by pressing it, the window size as an engine change first, [ADR-0102](0102-window-size-of-the-windowed-screen-mode.md)); agent, under the owner's delegation for what the request left open ("I let choose": colors, font sizes, layout, assets), reversible by a superseding ADR
- Related requirements: `REQ-DOC-001`, `REQ-DOC-006`, `REQ-CORE-005`, `REQ-DISPLAY-011`, `REQ-IN-001` to `REQ-IN-004`, `REQ-AUDIO-002`
- Open questions resolved: none; raised: `OQ-179` (window title and icon), `OQ-180` (text drawing), `OQ-181` (class-path resources)
- Supersedes / superseded by: none; adds a row to the module table of [`../architecture/modules.md`](../architecture/modules.md) and a root package to the table of [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) (unchanged otherwise)

## Context

The engine is complete except for the network and multiplayer areas. The `examples` module shows each feature on its own, as small as possible (REQ-DOC-001). The owner asked for a first small game that shows how the modules work together, kept in a dedicated module, simple to read and using the engine as it is meant to be used. The request:
- a two-paddle ball game where a player keeps the ball from passing behind its paddle;
- a horizontal and a vertical view, switched at any time, the controls following the side;
- mouse (movement axis) and keyboard (keys);
- one player against a wall, one player against the computer (easy, normal, hard), two players on one screen (mouse and keyboard);
- a color per player, a standard and a fast game speed;
- the ball starts held by a player, moves with its paddle, and leaves when the player fires (mouse click or a key);
- speed gained depending on the bounce angle;
- the time of play and the scores on screen;
- a menu for the resolution, windowed or full screen, the keys, the difficulty and the speed;
- free assets with a consistent identity; ask when something is unclear.

## Decision

1. **Module.** `lionengine-showcase`, root package `com.b3dgs.lionengine.showcase`, one sub-package per game (`rally` for the first). Like `examples`, it may use public APIs only, is never depended upon, compiles at Java 25 (desktop modules, ADR-0044) and is outside the Android build. Its row in `modules.md` lists the modules it uses. Unlike an example, a showcase game is a whole program: its classes are package-private but for the wiring (`Game`) and the desktop launcher (`NeonRally`).
2. **Name and identity.** The game is named Neon Rally (an original name, not the name of an existing game). Its look is a synthwave night: a purple background with a perspective grid, a dark translucent court with a lavender border, white glowing paddles tinted cyan (`0xFF2DE2E6`, player 1) and magenta (`0xFFFF3F9E`, player 2), a warm white ball, a 5 by 7 pixel font.
3. **Structure.** Two scenes, `MenuScene` and `MatchScene`, share one `Context` (settings, controls, display options, images, sounds, text, court). The rules are in `Match`, `Ball`, `Paddle`, `Opponent` and `PaddleInput`, without input devices or drawing, so that they run the same in a test. Every number is in `Tuning`. No ECS world: two paddles and a ball read more simply as three objects (owner answer).
4. **Frame and display.** Logical frame 640 by 360 pixels, scaled by whole factors (`INTEGER`). First start in a window twice the frame (1280 by 720, ADR-0102). The resolution option offers the windows that are whole multiples of the frame and fit the largest display mode in a window, and the display-mode sizes, largest first, in full screen; none in a full window. A change is requested at once.
5. **Court and views.** The court is 320 by 240 frame pixels, in its own coordinates (`x` along, `y` across), centered in the frame. The horizontal view puts player 1 on the left; the vertical view turns the court a quarter turn counter-clockwise, player 1 at the bottom. Images are drawn as in the horizontal view and turned by the render command rotation. A paddle moves along the screen axis its controls follow: the mouse `y` and the up and down keys in the horizontal view, the mouse `x` and the left and right keys in the vertical one; the bindings are rebuilt when the view changes. `TAB` switches the view at any time.
6. **Input.** One input state receives the keyboard and the mouse; the game reads actions only. Player 1 plays with the mouse, and with the keyboard too when there is no second human player: the paddle follows the pointer once it moves, the keys take over when pressed. Player 2 is the computer, the keyboard player, or the wall. Five keys can be bound (up, down, left, right, serve; default arrows and `SPACE`); a key bound to another slot swaps with it. Binding a key swaps in bindings with one action per key code; the capture starts once every key is released, so the key that started it is not captured. The menu keys are fixed: arrows, `ENTER`, `ESCAPE` (back, or quit from the menu), `TAB`; the mouse chooses and clicks too.
7. **Rules.** The ball waits in front of the serving paddle and follows it; the serve leaves at up to 25 degrees given by the paddle motion. A return leaves at up to 60 degrees from the paddle center to its edge, and gains 2 % of its speed plus up to 15 % more at the edge, up to a maximum speed. A point lets the loser serve; 7 points win. In solo the far side is a wall; the first score is the current run of returns, the second the best run. The computer waits its reaction time, then heads to where the ball will cross, wall bounces included, missed by an error drawn once per approach from a seeded `RandomSource`: easy 150 units per second, 26 units, 0.35 s; normal 220, 14, 0.18 s; hard 330, 5, 0.06 s; it serves after 0.8 s. The fast speed multiplies the ball, keyboard paddle and computer speeds by 1.4, never the clock (the loop time scale would make the clock run faster too).
8. **Display of a match.** Time `M:SS` at scale 3 above the court (horizontal) or on its left (vertical); scores at scale 6 next to the side of each player, with their labels (`YOU`/`CPU`, `P1`/`P2`, `RUN`/`BEST`); the serve hint and the key reminder at scale 1; the winner at scale 4. Labels are computed when a match starts, so drawing allocates nothing.
9. **Assets.** The free asset sites (CC0 packs) were not reachable from the build environment, so every image and sound is generated by `lionengine-showcase/src/assets/generate-assets.py` (Python and Pillow, deterministic, no AI model), with the license of the repository and a provenance entry per folder (REQ-DOC-006). Sounds are 16-bit mono WAV at 44.1 kHz: hit, wall, goal, menu.
10. **Platforms.** `Game` is wired on any platform: `NeonRally` gives it the desktop modules, the tests the headless platform, the recording renderer and the fake audio backend. Without a sound device the game logs a warning and plays silently.

## Options considered

- Module: a package of `examples` (rejected by the owner: the examples stay minimal); one module per game (rejected: a module per game multiplies the build for small games).
- Structure: an ECS world with the standard traits (rejected by the owner: more code than the game needs); one scene with states (rejected: the scene manager is the engine's way to switch screens).
- Key binding: cycling preset layouts (rejected by the owner: no free choice of key); saving the settings to a file (not asked; settings persistence stays the game's, REQ-DISPLAY-009, and can come later).
- Game speed: the loop time scale (rejected: the clock of the match would run faster too).
- Resolution: the window size by an engine change (chosen by the owner, ADR-0102) rather than the display mode in full screen only.

## Consequences

- Positive consequences: a complete program checks that the engine areas work together (scenes, sprites, tint, rotation, input actions and rebinding, pointer conversion, display requests, audio, resources); the headless tests run the real game code.
- Costs / constraints: the game carries its own bitmap font and its list of packaged files until the engine offers them (`OQ-180`, `OQ-181`); the window has no title (`OQ-179`); the settings last for the session only.
- Impact on modules and APIs: new module `lionengine-showcase` (aggregator `pom.xml`, `modules.md`, `interfaces.md`); no engine API changes in this ADR.
- Impact on tests and documentation (including Android/DEX compatibility): unit tests of the rules, the computer, the court, the settings and the controls, and a headless test of the whole game; `README.md`, `engine-features.md`, `game-development-guide.md`, `android-compatibility.md` (desktop module, outside the Android build), `open-questions.md`, `decisions/README.md`.

## Validation

Owner request and answers of 2026-11-30; the rest under the owner's delegation. Tests listed above; the desktop game was also played under Xvfb with real AWT input events (menu, serve, returns, view switch, key binding, window resize, quit).
