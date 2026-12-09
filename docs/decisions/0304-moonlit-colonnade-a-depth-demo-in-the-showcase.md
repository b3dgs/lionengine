# ADR-0304 — Moonlit Colonnade, a depth demo in the showcase

- Status: ACCEPTED
- Date: 2026-12-09
- Decision makers: owner (request of 2026-12-09: "a simple showcase of 2.5D usage", from the corridor example, "not really a game showcase, but a simple visual demo"); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-DEPTH-002`, `REQ-DEPTH-003`, `REQ-DEPTH-004`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

The depth feature ([`../features/two-and-a-half-d.md`](../features/two-and-a-half-d.md), [ADR-0250](0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md)) has three examples in `lionengine-examples`, small on purpose: a logical frame of 320 by 180 pixels, five images, a walk that restarts with a fade. The owner asked for a showcase of it, built from the corridor example, and said what it is: a picture to look at, not a game. The showcase module holds complete games, each with a menu, settings, texts in six languages, sounds and an Android activity ([ADR-0204](0204-showcase-games-in-six-languages.md), [ADR-0153](0153-showcase-on-the-game-wiring-and-the-loop-hook.md)). The request leaves open how much of that a demo takes.

## Decision

1. **What it is.** Moonlit Colonnade, in the package `com.b3dgs.lionengine.showcase.colonnade` of `lionengine-showcase`: one scene, an endless walk between two rows of columns at night. It uses the public API of the depth feature as a game would and nothing else: one `Projection`, a `DepthLayer` fed by a `DepthObjects` from the objects of a `World` (`Transformable`, `Depth`, `TransformCaptureSystem`, `DepthCaptureSystem`), two `ParallaxLayer` placed by their distance, and the depth cue of the layer. No engine class changes.
2. **What it leaves out, and why.** No menu, no settings file, no sound of its own (the desktop launcher opens the sound output as for every showcase, and the demo plays nothing), no gamepad, no touch play, and no text drawn: with nothing to read, the rule of the six languages (`AGENTS.md` section 8) has nothing to apply to. It is therefore a `Showcase` of its own over the `GameWiring` of `composition`, not a `ShowcaseGame`, which holds what the games share (strings, display options, settings). The desktop launcher is given no store. It has no Android activity: its shared sources are compiled by the Android build like those of every package of the module (its launcher joins the list of desktop sources left out), and nothing more.
3. **The scene.** A frame of 640 by 360 pixels showing 20 m at the reference depth: 32 pixels per meter. 122 objects fill 96 m of depth: 32 columns in pairs 3.5 m from the axis, a pair every 6 m; 32 joints of the paving, one every 3 m; 2 gates, one every 48 m; 24 cypresses of several sizes outside the columns and 32 fireflies between them, placed from a fixed seed. The sky with its stars and its moon and the ground are one image drawn once: they are infinitely far, and the horizon of a projection is the row of its vanishing point whatever the camera does. Two lines of mountains stand 600 m and 250 m away.
4. **An endless walk.** An object that passes behind the near limit of the projection goes forward by 96 m, its previous depth with it. The depth cue darkens the objects toward the blue of the night from 20 m and fades them out at 90 m, from where they are fully transparent (still given to the renderer, a few objects per frame), so an object comes back unseen: no fade to black and no restart, unlike the example.
5. **The floor.** The joints of the paving are upright sprites, as every object of a depth layer: each is a thin line across the walk, whose thickness follows `1 / d` where a line lying on a floor would follow `1 / d²`. At 0.25 m the difference is not seen, and the lines give the floor its motion. A floor drawn in perspective is another feature (`PerspectiveLayer`), which scrolls sideways and not forward; the demo does not mix the two.
6. **The walker.** The camera goes forward at 5 m/s, 1.7 m above the floor, sways 0.6 m to each side in 14 s and bobs 5 cm at each stride of 1.6 m, so that the picture shows its depth with no key held. The left and right arrows (or `A` and `D`) move it up to 2 m from the axis at 3 m/s (with the sway, 2.6 m: inside the opening of a gate, 2.75 m on each side), the up and down arrows (or `W` and `S`) change its speed from 0 to 16 m/s at 6 m/s², and the escape key ends the demo. The camera is drawn between its places at the start and at the end of the last step.
7. **The slow motions.** The sway, the bob and the drift of the fireflies use a wave of two arcs of parabola per turn (`Wave`), not a sine: additions and multiplications give the same bits on every platform and allocate nothing, where the sine of the JDK may allocate depending on what the process computed before ([ADR-0292](0292-a-sine-and-a-cosine-of-an-eighth-of-a-turn-that-never-allocate.md)). A step and its frame allocate nothing (`AllocationTest`).
8. **The art.** `lionengine-showcase/src/assets/generate-colonnade-assets.py` draws the nine images with Pillow from constants and a fixed sequence (no clock, no random module, no generative image model, no third-party material), the icon of the window included, with the `provenance.json` of their folder. Two runs give the same files.

## Options considered

### A seventh game on `ShowcaseGame`

A menu with the display options and the CRT, strings files in six languages, a settings file. Rejected: the owner asked for a simple visual demo, and every one of those parts would be there for its own sake.

### Showing the examples in a larger window

Rejected: the examples stay small to be read; a demo may have more objects, its own art and an endless walk without making them harder to read.

### A floor in perspective under the columns

`PerspectiveLayer` draws a plane whose rows scroll sideways. Rejected here: it has no forward scroll, so the floor would stand still under a walker going forward; a floor that scrolls forward is not specified.

### An Android activity

Rejected for this change: the demo is played with keys, and an activity would need a touch play and a launcher icon. Its sources compile on Android, so an activity can be added later without touching them.

## Consequences

- Positive consequences: the depth feature has a picture that shows what it is for, run by one command; the code is a short, complete model of a scene in depth for a game (about 1,100 lines with its Javadoc).
- Costs / constraints: one more package and nine images in the showcase; the demo offers no display option (the window opens at twice the frame, as every showcase launcher).
- Impact on modules and APIs: `showcase` gains the package `colonnade` (`Game`, `MoonlitColonnade` public, the rest package-private); no engine API changes and no new dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `WalkTest`, `WaveTest`, `KeysTest`, `ColonnadeTest`, `GameTest`, `AllocationTest`, the window test `LaunchTest` (tag `platform`, its OpenGL case also `lwjgl`) and the icon in `GameIconTest`; the shared sources use `double` arithmetic and the engine classes only, nothing above the Android minimum; `README.md`, the depth area of `engine-features.md`, the feature page, the module table and the game guide name the demo.

## Validation

The request is the owner's; the details are reviewed in the pull request.
