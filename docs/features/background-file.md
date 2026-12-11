# Feature: background file and its live editing (Fox Hop's parallax background tuned in the in-game editor)

**Status: PROPOSED** (written on 2026-12-11 from the owner request of that day: customize the advanced parallax background of Fox Hop in the in-game editor, to tune easily the visual effect of each parameter, especially the depth effect between the water and the mountains). Every choice of this page is a proposal for the owner to validate: it adds a public API and a file format of `graphics`, an engine change of `edit-live` and a format of a game, none of which a `VALIDATED` contract describes ([`../../AGENTS.md`](../../AGENTS.md) section 3, point 6). No code is written before the owner answers the questions of "Questions for the owner".

- Owner: project owner
- Roadmap phase: after phase E2 of the editor (its first use beyond particles, object definitions and sprite sheets; [`../roadmap.md`](../roadmap.md), "Editor phases E0 to E7"); the in-game editor it extends is [`in-game-editor.md`](in-game-editor.md)
- Affected modules: `graphics` (batch 1: the format, its loader, the background built from it), `core` (batch 1, if question 8 is answered A: one unit), `editor` (batch 1: the format registered in `EngineExtension`), `examples` (batches 1 and 3), `edit-live` (batch 2: lists of groups in the inspector; batch 3: the reloader), `showcase` (batches 4 and 5: Fox Hop), `showcase-editor` (batch 5: the format of the water registered by `FoxHopEditor`)
- Requirements: `REQ-EDIT-002` (the schema of the new format), `REQ-EDIT-003` (its files round trip), `REQ-EDIT-004` (a live reloader of backgrounds), `REQ-EDIT-007` (each change a group of operations), `REQ-DEF-001` and `REQ-DEF-002` (a strict definition file); kept unchanged: `REQ-SPRITE-012` (parallax layers), `REQ-FLOOR-001` (perspective planes), `REQ-RASTER-001` to `REQ-RASTER-004` (the water of Fox Hop), `REQ-EDIT-005`. A requirement of the format itself is added by batch 1, PROPOSED until the owner validates it (proposed text in "Expected behavior", "The format"); its identifier is assigned by the orchestrator.
- Applicable ADRs: [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) (decision 9: the editor never works around the engine, every factory declares its schema, every data file of `showcase` round trips), [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) (schemas, units, ranges, steps, the `basic` flag), [ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md) (decision 2: changes between two steps, live reloaders), [ADR-0349](../decisions/0349-edit-live-module-and-changes-between-steps.md) (the module `edit-live`, `LiveReloader`), [ADR-0354](../decisions/0354-in-game-editor-selection-inspector-and-controls.md) (selection, inspector, controls bar), [ADR-0301](../decisions/0301-fox-hop-a-background-in-perspective-tiles-colored-line-by-line-and-a-water.md) (Fox Hop's background in perspective and its water, the values this page moves into files), [ADR-0136](../decisions/0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) (parallax layers), [ADR-0256](../decisions/0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md) and [ADR-0258](../decisions/0258-perspective-floor-batch-1-the-line-table-its-entry-and-stage-the-model-and-the-layer.md) (the perspective layer), [ADR-0297](../decisions/0297-perspective-floor-a-depth-and-a-speed-changed-at-a-scroll-keep-the-plane-in-place.md) (a depth or a speed changed at a scroll keeps the plane in place), [ADR-0250](../decisions/0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) (parallax by depth: out of scope here), [ADR-0032](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (errors of definition files), [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) (the editor launchers of the showcase games). Batch 1 writes an ADR of its own (the format, the loader, the background, the answers of the owner); batch 2 writes an ADR that amends decision 9 of ADR-0354 for lists of groups. Their numbers are assigned by the orchestrator when the batches are dispatched; this page reserves none.
- Open questions involved: none recorded in `docs/open-questions.md`; the points left to the owner are listed in "Questions for the owner", each with a recommended option
- Editor impact: a new engine format `lionengine.background` with its schema (batch 1), registered in the editor command line so that `validate` and `apply` handle it and its files round trip; a new format of Fox Hop, `foxhop.water` (batch 5, question 5), with its schema, registered by `FoxHopEditor`; an engine change of the inspector of `edit-live` (a list of groups shown as one page per element, batch 2); a live reloader `BackgroundReloader` (batch 3)

## Objective

The background of Fox Hop is the most tuned picture of the showcase: a sky, mountains, hills and a line of far trees in parallax, a ceiling of clouds and a plain that ends in a river in perspective, and a water over the bottom of the level ([ADR-0301](../decisions/0301-fox-hop-a-background-in-perspective-tiles-colored-line-by-line-and-a-water.md)). Its depth comes from a few numbers that must agree with each other: the speeds of the mountains (0.06 of the scroll) and of the hills (0.12) must stay below the speed of the far edge of the plain (0.2), the far trees must move as that edge does, and the river at the near edge (0.8) must stay slower than the level in front of it. Today each of these numbers is a Java constant of `meadow.Backdrop` or `meadow.Raster`, so the in-game editor cannot reach them: every try is a build and a restart.

This page makes them data: an engine file format of backgrounds built from `ParallaxLayer`s and `PerspectiveLayer`s, a background object of `graphics` built from such a file and given a new definition while it runs, a live reloader in `edit-live`, Fox Hop reading its background (and its water) from files, and the in-game editor reaching them, so that the owner moves a slider and sees the depth change at once.

## Out of scope

- Parallax by depth (`ParallaxLayer.setDepth` and `render(CommandBuffer, Projection)`, [ADR-0250](../decisions/0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md)): a 2.5D world gives its layers a distance, a different model; a later version of the format may add it.
- Changing an image, the number of layers, their kind or their names while the game runs: refused by the live reload (below); a new image needs a restart, as a new grid needs a new sheet ([`in-game-editor.md`](in-game-editor.md), "sprite sheets").
- Drawing or changing the images themselves (the perspective of the plain and of the clouds is drawn by `generate-meadow-assets.py`, ADR-0301 decision 8): the river is a part of the plain image, rows 66 and below; the file moves and scales the image, it does not move the river inside it.
- The colors of the tiles line by line (the bands of the air and of the earth of `meadow.Raster`): they are tied to the rows of `images/tiles-palette.png` written by the script of the assets; they stay code. Only the water is made data (question 5).
- The parade of the menu (`Backdrop.renderParade`): game code, unchanged.
- The desktop editor (phase E3) and the session of phase E6: they will edit the same files through the same schema, nothing here is specific to them.
- Other showcase games: they may adopt the format later; this page converts Fox Hop only.

## Expected behavior

### The format (PROPOSED, batch 1, question 1)

A background file is a strict JSON definition file ([`REQ-DEF-001`, `REQ-DEF-002`](../requirements.md)) of `"format": "lionengine.background"`, version `1`, one background per file. Proposed text of its requirement (added by batch 1, PROPOSED): *"A background is read from a definition file (`"format": "lionengine.background"`) that lists parallax layers and perspective planes with every value of their setters, each optional with the default of the setter but the name and the image; every mistake is reported with the file, the line and the field; a background built from it can be given a new definition of the same layers while it runs."*

Members, every one optional with its default unless marked required; pixels are pixels of the logical frame, Y down on screen, as the setters of the layers take them:

- `horizon`: integer, pixels, at least `0`, default `0`, a stepper of step `1`; `basic`. The screen row the members anchored to the horizon are placed from. Changing it moves together every layer whose `anchor` is `HORIZON`: in Fox Hop, the mountains, the hills, the far trees and the plain.
- `parallax`: list of groups, default empty, drawn in their order; each group is one `ParallaxLayer`:
  - `name`: text, required, unique in the file (among both lists), `1` to `32` characters; the label of its page in the inspector and the name a game finds it by.
  - `image`: resource key, required.
  - `factor`: group `x` and `y`, reals in `[0, 2]`, step `0.01`, defaults `1` and `1` (the defaults of `ParallaxLayer`); `basic`. The part of the scroll of the view it follows on each axis. Not allowed with `follow`.
  - `follow`: text, optional: the name of a plane of `perspective` whose far edge this layer follows horizontally; its horizontal factor is then `factor.near * scale.far / scale.near` of that plane, kept in step when the plane changes (question 3). Refused when it names no plane, or with `factor.x`.
  - `x`, `y`: reals, pixels, defaults `0`; `y` is `basic`. The offset of the layer at a scroll of `0`.
  - `anchor`: choice `TOP` (`y` from the top of the frame) or `HORIZON` (`y` from `horizon`), default `TOP`.
  - `align`: choice `TOP` (`y` places the top edge of the image) or `BOTTOM` (its bottom edge: the offset is `y` minus the height of the image, known when the background is built), default `TOP`.
  - `drift`: group `x` and `y`, reals, pixels per second (question 8), step `1`, defaults `0`.
  - `repeat`: group `x` and `y`, booleans, defaults `true` and `false` (the defaults of `ParallaxLayer`).
  - `layer`: integer, step `1`, default `0`: the render layer.
- `perspective`: list of groups, default empty, drawn after the parallax layers, in their order; each group is one `PerspectiveLayer`:
  - `name`, `image`: as above.
  - `orientation`: choice `FLOOR` or `CEILING`, default `FLOOR`.
  - `factor`: group `near` (the speed of the near edge relative to the horizontal scroll) and `y` (the part of the vertical scroll), reals in `[0, 2]`, step `0.01`, defaults `1` and `1` (the defaults of `PerspectiveLayer`); `basic`.
  - `scale`: group `far` and `near`, reals above `0`, step `0.05`, defaults `1` and `1`, frame pixels per texel of the far and of the near edge; `basic`. Their ratio is the depth of the view; the far edge moves at `factor.near * scale.far / scale.near` times the scroll ([`REQ-FLOOR-001`](../requirements.md), question 2).
  - `x`, `y`, `anchor`: as above (`y` `basic`); no `align`: a plane is placed by its top row.
  - `drift`: real, pixels per second of the near edge, step `1`, default `0`; `basic` (the clouds).
  - `vanishing`: real, pixels from the left edge of the plane, optional, default the center of its width.
  - `width`: integer, pixels, at least `1`, optional, default the width of the frame of each render.
  - `layer`: as above.

The order of drawing is the order of the lists: the parallax layers, then the planes; the render layers order them across ([ADR-0026](../decisions/0026-graphics-pixels-cache-transforms-animation-and-commands.md)). A value out of its range, an unknown member (`"comment"` excepted), a duplicate name, a `follow` without its plane or with `factor.x`, a missing name or image: a `DefinitionException` with the file, the line and the field ([ADR-0032](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md)). The ranges of the factors and the steps are those of the file, narrower than what the setters accept (any finite value), so that a slider is usable; the owner may widen them (question 9).

Fox Hop's background as a file (the values of `Backdrop` today; batch 4 writes it and proves it identical):

```json
{
  "format": "lionengine.background",
  "version": 1,
  "horizon": 216,
  "parallax": [
    { "name": "sky", "image": "images/sky.png", "factor": { "x": 0.0, "y": 0.0 },
      "repeat": { "x": false, "y": false }, "layer": 0 },
    { "name": "mountains", "image": "images/mountains.png", "factor": { "x": 0.06, "y": 0.0 },
      "anchor": "HORIZON", "y": -150.0, "layer": 1 },
    { "name": "hills", "image": "images/hills.png", "factor": { "x": 0.12, "y": 0.0 },
      "anchor": "HORIZON", "y": -100.0, "layer": 1 },
    { "name": "grove", "image": "images/grove.png", "follow": "plain", "factor": { "y": 0.0 },
      "anchor": "HORIZON", "align": "BOTTOM", "layer": 1 }
  ],
  "perspective": [
    { "name": "clouds", "image": "images/clouds.png", "orientation": "CEILING",
      "factor": { "near": 0.3, "y": 0.0 }, "scale": { "far": 0.5, "near": 2.0 }, "drift": -7.0, "layer": 1 },
    { "name": "plain", "image": "images/plain.png",
      "factor": { "near": 0.8, "y": 0.0 }, "scale": { "far": 0.5, "near": 2.0 }, "anchor": "HORIZON", "layer": 2 }
  ]
}
```

The far trees follow the far edge of the plain, `0.8 * 0.5 / 2.0 = 0.2`, the `PLAIN_FAR` of `Backdrop`, and its `SCALE_NEAR` of `0.5 * 0.8 / 0.2 = 2.0` is written as it is.

### The background built from a file (PROPOSED, batch 1)

A `Background` of `graphics` is built from a definition and the image cache of the game, on the thread that owns the cache ([ADR-0018](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md)): it loads each image through the cache (shared with the other users of the same key), builds one `ParallaxLayer` or `PerspectiveLayer` per group with the setters of the values above, and owns them. Then, on the runtime thread:

- `advance(seconds)` advances the drift of every layer (the frame time keeps the clouds moving during a pause, as `Backdrop.advance` does today);
- `render(commands, scrollX, scrollY, width, height)` renders the layers in their order, adds commands only and allocates nothing once the buffer fits the frame (`REQ-SPRITE-012`, `REQ-FLOOR-001` unchanged), and remembers the scroll it was given;
- the layers can be read by name (for the game and its tests: Fox Hop's tests read the plain and the clouds);
- `close()` releases the images it loaded.

### A new definition while it runs (PROPOSED, batch 1, question 10)

`Background` takes a new definition of the same layers and applies it to its living layers:

- refused, with `IllegalArgumentException` and nothing changed, when the number of parallax layers or of planes differs, or when the name or the image of a layer at an index differs; `IllegalStateException` once closed;
- otherwise every other value is applied with the existing setters: factors, scales, offsets (from `horizon`, `anchor` and `align`), `follow`, drift speeds, repeats, orientation, vanishing point, width and render layer;
- a plane keeps its place: its scales and its factors are set with `setScale(far, near, scrollX)` and `setFactor(near, y, scrollX)` at the scroll of the last render ([ADR-0297](../decisions/0297-perspective-floor-a-depth-and-a-speed-changed-at-a-scroll-keep-the-plane-in-place.md)), so a deeper plain does not jump; a parallax layer has no such method and goes at once to the place of its new factor at that scroll (what a tuner expects to see);
- the drift already accumulated is kept; the new drift speed applies from the next `advance`.

### The water (PROPOSED, batch 5, question 5)

What `meadow.Raster` does with the water, line by line: from the rest line 440 and a tide (2 lines every 6 seconds, a sine), it computes the surface; the tiles take the rows of the water of the palette exactly at that line (`LineProgram.split` and `bands`, 6 bands of 7 lines); the fox and the monsters take theirs (`SheetRaster`); a white quad tinted `#3896E6` at `0.15` covers what is under the surface and a pale line `#ECFAFF` at `0.75` marks it; a `LineScroll.wave` of 2 pixels, 14 lines long, 2 lines per shift, 20 lines per second, shifts the lines. Every piece it uses is an engine API that already takes these values as arguments (`LineProgram`, `LinePalette`, `LineScroll`, the tint and alpha of `CommandBuffer`); the composition (which rows, the tide, the quad, the surface line, the sheets that follow it) is Fox Hop's code. So **no engine change is needed to make the water's values data**: they move from constants into a file read by the game.

Recommended (option A): a second, small file of Fox Hop, `water.json`, of a format of the game, `"format": "foxhop.water"`, version `1`, declared by a schema of the game (`Schema` of `core`, as `SchemaExample` declares `example.armory`), read by the game with `Configuration`, registered by `FoxHopEditor` for the command line and by `LiveFiles` for the in-game editor, and applied live by a reloader of the game (`LiveFiles` already implements `LiveReloader` for the bodies). Its members:

- `line`: integer, world lines from the top of the level, default `440`, a stepper of step `1`: the surface at rest (question 6);
- `band`: integer, lines, at least `1`, default `7`: the height of a band of the water (the count, 6, is the rows of the palette image and stays code);
- `tide`: group `lines` (integer, at least `0`, default `2`) and `seconds` (real above `0`, seconds, default `6`); `basic`;
- `ripple`: group `amplitude` (real, pixels, at least `0`, step `0.5`, default `2`), `length` (real, lines, above `0`, default `14`), `speed` (real, lines per second, default `20`), `strip` (integer, lines, at least `1`, default `2`); `basic`;
- `tint`: group `color` (opaque color, default `#3896E6`) and `opacity` (real in `[0, 1]`, step `0.01`, default `0.15`); `basic` (the color is shown, not changed, in the in-game editor of phase E2);
- `surface`: group `color` (default `#ECFAFF`) and `opacity` (default `0.75`).

Alternatives, with their cost:

- **B, the water in the engine format** (a `water` group of `lionengine.background`): needs an engine water effect in `graphics` that composes the tide, the tint, the surface line, the wave and the split of a line program, generalized from one game; a new public API, an ADR and an Opus `xhigh` batch, and a design that the engine rule against inventing a responsibility from one use makes risky ([`../../AGENTS.md`](../../AGENTS.md) section 2). Reusable by other games later. Not recommended now.
- **C, a game extension of the engine format**: a strict format refuses an unknown member and has no extension point; it needs an engine change of the format rules first. Not recommended.
- **D, the water stays code**: no cost; the depth effect of the plain, the river and the mountains is fully tunable without it (the river is in the plain), but the tide, the wave and the tint stay out of reach of the editor.

### The live reloader (PROPOSED, batch 3)

`BackgroundReloader` of `edit-live`, like `ParticleReloader`: the game tells it which background was built from which file (`add(key, background)`, `remove(key, background)`, `getCount(key)`); when the document of such a file changed, `reload(document)` reads the new definition with the engine loader through resources that serve the bytes of the document under its key, and gives it to each background; a refusal of one background (other layers, other images) is checked for all before any is changed, so none is changed then, and the refusal is reported by the editor as any other ([ADR-0349](../decisions/0349-edit-live-module-and-changes-between-steps.md)). The backgrounds stay the game's: never closed here. Runtime thread only; a reload allocates, at the rate of the changes.

### Lists of groups in the inspector (PROPOSED, batch 2, question 4)

The inspector of phase E2 shows a list of variable count, or a list of anything but numbers, booleans and choices, as one read-only row ([`in-game-editor.md`](in-game-editor.md), "Inspector"; [ADR-0354](../decisions/0354-in-game-editor-selection-inspector-and-controls.md) decision 9): the `parallax` and `perspective` lists would be out of reach. Proposed engine change of `edit-live`: a list whose element is a group with a schema is shown as one button per element, labeled by the element's `name` member when its schema has a text member of that name, otherwise by `name.index` (`parallax.0`); the button opens the page of the element, a `BACK` button first, then the rows of its members as for a group (`factor.x`, `scale.near`), each posting at its own pointer (`/perspective/1/scale/near`); the page follows the row budget and `MORE` of the inspector; on touch the button is shown when the list is `basic` and the page lists the `basic` members of the element. Adding, removing or moving an element stays out (the desktop editor of phase E3 does it). This is the rule the page of an object definition already follows for its traits, extended to any list of groups, so every later format with a list of groups is reached too.

### Selecting the background (PROPOSED, batches 4 and 5, question 7)

The background has no box. Recommended (option A, no engine change, inside the interface of [ADR-0354](../decisions/0354-in-game-editor-selection-inspector-and-controls.md)): the game lists the background file in `LiveObjects` as an object whose box is the view of the camera in meters, listed first, so every other entry wins over it (the pointer selects the last listed entry that holds it); a press on the sky or on any place without an object opens the page of the background; the water, if made data, is listed second with the box of the view under its surface, so a press in the water opens the page of the water. The outline is then the edge of the frame (or of the water). The cost: a press on nothing no longer clears the selection while the game lists the background.

Alternatives: **B**, a tenth button `FILES` on the controls bar opening a page of the files the game lists without a place (an engine change of `edit-live`: `LiveObjects` gains entries without a box, and the bar of nine buttons of 64 pixels, 592 pixels, is laid out again to hold a tenth in 640 pixels; an ADR amending ADR-0354 decisions 1, 7 and 12); **C**, a key of the game (and a gesture on touch) that calls a new public `LiveEditor` method opening the page of a file (an engine change of `edit-live` and one more gesture to learn on Android).

### Fox Hop (PROPOSED, batches 4 and 5)

- `meadow/background.json` (with its provenance, `background.json.provenance.json`, or a folder `provenance.json`, [`../../scripts/check-provenance.py`](../../scripts/check-provenance.py) treating `.json` files as assets) holds the values of "The format"; `Backdrop` builds a `Background` from it (read with the loader when the assets are loaded) in place of its six layers and constants, keeps `renderParade` and its own animation time, and keeps `getPlain()` and `getClouds()` through the names. The menu and the play scene draw the same background.
- The look stays identical: before the switch, a characterization test records the render commands of `Backdrop` (every entry: source rectangle, position, layer, line table of the planes) for scrolls `0`, `123.5` and `4000` and times `0` and `7.3`, and keeps their fingerprint; after the switch, the same fingerprint; `BackdropTest` and `RasterTest` pass unchanged. Then a look with `scripts/screenshot-game.sh meadow` (the menu and the play scene after a run to the right), the images read and described in the report ([`../testing.md`](../testing.md), "Looking at a game").
- In a development build, `LiveFiles` adds the edit format of `lionengine.background` (and of `foxhop.water`), registers a `BackgroundReloader` with the background of the game (and the reloader of the water), and lists the background (and the water) for the selection as in "Selecting the background". In a release build nothing changes: the files are read, the editor is not created ([`in-game-editor.md`](in-game-editor.md), "Development and release builds").
- With the water as data (batch 5): `Raster` reads its values from the water of the game in place of its constants; the height of the water in meters that the splash of `Stage` and the dust of `Dust` read (`Tuning.WATER_HEIGHT`, 1.25 m, the line 440 of 480) is derived from `line` (question 6), so the splash follows a moved surface; the look and the tests of the water unchanged with the shipped file.

### The editor command line (PROPOSED, batches 1 and 5)

`EngineExtension` registers `lionengine.background` with its schema and its reader (batch 1), so that `schema` exports it, `validate` checks every background file of a folder with the engine reader and `apply` replays a journal on it with the same checks; the round trip of `examples` (`RoundTripTest`) covers the file of the example, and the round trip of `showcase` (`ShowcaseRoundTripTest`) covers `meadow/background.json` with no change of the test. `FoxHopEditor` registers `foxhop.water` (batch 5) with the schema and the reader of the game, so `water.json` is validated, applied and round tripped the same way.

## Envisaged APIs / contracts

Names proposed, each batch recording its final names in its ADR; Java signatures proposed by the batch and reviewed in its pull request ([`../conventions.md`](../conventions.md)).

- `graphics` (batch 1): `BackgroundLoader` (`FORMAT = "lionengine.background"`, `VERSION = 1`, `getSchema()`, `load(Resources, ResourceKey)` and `load(Resources, ResourceKey, JsonReader)`, as `ParticleLoader`), returning an immutable `BackgroundDefinition`; a package-private `BackgroundSchema` (as `ParticleSchema`); `Background` (built from a definition and an `ImageCache`; `advance`, `render`, `setDefinition`, a layer by name, `close`). The model to copy: `ParticleLoader`, `ParticleSchema`, `ParticleDefinitionFile`.
- `core` (batch 1, question 8 answered A): `Unit.PIXELS_PER_SECOND`, with its row in section 10 of [`../how-the-engine-works.md`](../how-the-engine-works.md).
- `editor` (batch 1): the registration in `EngineExtension`.
- `edit-live` (batch 2): the inspector rule of "Lists of groups in the inspector", package-private (`FilePage`, `ParameterWidget`), with no public signature. (Batch 3): `BackgroundReloader` (public, final, `implements LiveReloader`).
- `showcase` (batches 4 and 5): `Backdrop`, `LiveFiles`, `Raster`, `Stage`, `Dust`, and a class of the water of the game (its schema, its reader, its values), package-private.

## Batches (order)

1. **The background file and the background of `graphics`** (`REQ-EDIT-002`, `REQ-DEF-001`, `REQ-DEF-002`, the new requirement of the format). The format, its schema (units, ranges, steps, `basic` flags of "The format"), the loader, the definition, `Background` with its new definition while it runs; `Unit.PIXELS_PER_SECOND` if chosen; the format registered in `EngineExtension`; the headless example `BackgroundExample` (`examples.graphics`, a background read from a file, drawn through a recording backend, then given a deeper plane at a scroll, which keeps its place) with its file; the ADR of the batch (the answers of the owner, the names); API-index and traceability rows; a capability sentence in [`../engine-features.md`](../engine-features.md) (Images, sprites and animations, and Perspective floor). Depends on: the owner's answers. Read: this page ("The format", "The background built from a file", "A new definition while it runs", "The editor command line"); ADR-0331; ADR-0330 decision 9; ADR-0297; ADR-0032; `ParallaxLayer`, `PerspectiveLayer`, `ParticleLoader`, `ParticleSchema`, `ParticleDefinitionFile`, `SheetLoader`, `EngineExtension`, `Unit`, and `ParticleLoaderTest`, `PerspectiveLayerTest`; example to copy: `ParticleLoaderExample`. Acceptance: a file with every member gives the layers built in code with the same setters (the same render commands); every member absent gives the default of its setter; each mistake of "The format" reported with its line and field; a new definition of the same layers changes the commands of the next render, a plane keeping its place at the scroll of the last render; a refused definition changes nothing; no allocation per render; the completeness suite of the `core` test JAR ([`parameter-schemas.md`](parameter-schemas.md), "Contract suite") bound for the reader of the format and passing; `validate` on the example folder clean; `python3 -I scripts/check-api-index.py` OK. Model Opus, effort `xhigh`.
2. **Lists of groups in the inspector** (`REQ-EDIT-004`, ADR-0354 decision 9 amended by the ADR of the batch). The rule of "Lists of groups in the inspector", mouse and touch, the row budget and `MORE`, the operations at the pointer of each member; `LiveEditExample` or a test file with a list of groups. Depends on: none (can run beside batch 1: the declared files are disjoint). Read: this page ("Lists of groups in the inspector"); [`in-game-editor.md`](in-game-editor.md) ("Inspector"); ADR-0354 decisions 8 to 11; `FilePage`, `ParameterWidget`, `Inspector`, `MemberPath`, `PageBuilder` and their tests. Acceptance: a list of two groups shows two buttons labeled by their names; a click opens the page of an element; a slider of a member posts a `replace` at `/list/1/member` (an `add` when absent), undone as one step; on touch only a `basic` list and its `basic` members; no allocation per update and frame while nothing changes. Model Opus, effort `high`.
3. **The live reloader of backgrounds** (`REQ-EDIT-004`). `BackgroundReloader` of "The live reloader", its tests, and a headless example (`BackgroundReloadExample` or an extension of `LiveEditExample`): a background file changed between two steps of a loop, the background following at the next render. Depends on: 1. Read: this page ("The live reloader", "A new definition while it runs"); ADR-0349; `ParticleReloader`, `SheetReloader` and their tests; `LiveEditor.register`. Acceptance: a change of `scale.near` of a plane posted during a step is seen by the next render and never during a step; a change of an image is refused for all the backgrounds of the file and reported; undo restores the commands of before. Model Sonnet, effort `high`.
4. **Fox Hop reads its background from a file and exposes it** (`REQ-EDIT-003`, `REQ-EDIT-004`, `REQ-EDIT-005`). The characterization test first (its own commit), then `meadow/background.json` and its provenance, `Backdrop` over `Background`, `LiveFiles` (the format, the reloader, the background listed first for the selection), the screenshot check. Depends on: 1, 2 and 3. Read: this page ("Fox Hop", "Selecting the background"); ADR-0301 decisions 1 and 6; [`in-game-editor.md`](in-game-editor.md) ("The showcase game"); `Backdrop`, `Assets`, `PlayScene`, `MenuScene` (of `meadow`), `LiveFiles`, `LiveEditing`, `BackdropTest`, `RasterTest`, `LiveEditTest` and `TouchEditTest`. Acceptance: the fingerprint of the commands unchanged; the game tests pass unchanged; `ShowcaseRoundTripTest` covers the new file; a headless test of Fox Hop: a press on the sky with the editor open selects the background, the page of the plain changes `factor.near` and the next frame draws the plain at the new speed, the plane in place; undo restores it; the screenshots of the menu and of the play scene described in the report. Model Sonnet, effort `high`.
5. **The water of Fox Hop as data** (question 5, option A; `REQ-EDIT-003`, `REQ-EDIT-004`). The format `foxhop.water`, its schema and reader in the game, `meadow/water.json` and its provenance, `Raster`, `Stage` and `Dust` reading it, its reloader, `FoxHopEditor` registering the format, the water listed for the selection; a test that the shipped file gives the commands and line shifts of today; the screenshot check of the water. Depends on: 4. Read: this page ("The water", "Selecting the background", "The editor command line"); ADR-0301 decisions 4 and 5; ADR-0342; `Raster`, `SheetRaster`, `Tuning`, `Stage`, `Dust`, `FoxHopEditor`, `RasterTest`, `ShowcaseRoundTripTest`; example to copy: `SchemaExample`. Acceptance: `RasterTest` passes unchanged; `FoxHopEditor validate` clean on the resources of the game and `water.json` round trips; a change of `tide.lines` in the editor is seen at the next frame; the splash happens at a moved surface. Model Sonnet, effort `high`.

## Lifecycle and concurrency

The game creates the `Background` on the thread that owns its image cache (the runtime thread of the showcase games), when its assets are loaded, and closes it before the cache, which releases the images it loaded. It is advanced and rendered once per frame on the runtime thread; it is given a new definition on the runtime thread only, by the reloader at the start of a turn ([ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md) decision 2), never during a step or a render. The loader holds no stream once it returns. The reloader keeps references to the backgrounds the game adds and never closes them. Nothing is allocated per frame; a reload allocates (the file read again, a definition), at the rate of the developer's gestures. The water of Fox Hop follows the same rules (its values replaced at the start of a turn, read by `Raster.resolve` in the render).

## Units and Android/DEX compatibility

Pixels of the logical frame, Y down on screen, as the setters of `ParallaxLayer` and `PerspectiveLayer` take them; drift speeds in pixels per second; factors and scales without unit (a part of the scroll, frame pixels per texel); world lines and seconds for the water. No unit is converted ([ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md)). Only `java.util` lists and maps, the JSON reader of `core` and the existing layers: nothing new to verify on Android; `graphics` and `edit-live` are already built and run by the Android verification job, and Fox Hop on Android reads the same files (the touch inspector shows the `basic` values).

## Dependencies

None new: `graphics` already depends on `core` and `resources`; `edit-live` already depends on `graphics` and `edit`; `editor` on `graphics`; the showcase on all of them. Forbidden, as always: no engine module depends on `edit-live` or `editor`, and no frontend type appears in the format or in `Background` (`scripts/check-modules.py`).

## Tests

- Unit tests: `BackgroundLoaderTest` (every member, defaults, each refusal with its line and field, `follow`, `anchor` and `align`), `BackgroundTest` (the commands equal to layers built in code, a new definition applied, a plane in place, refusals, close, no allocation per render), `BackgroundSchemaTest` (the `basic` list asserted, as `ParticleSchemaTest.testBasic`), `BackgroundReloaderTest`, the inspector tests of batch 2; Fox Hop's characterization test, the tests of its water.
- Contract tests: the schema completeness kit of [`parameter-schemas.md`](parameter-schemas.md) for the reader of the format (every declared parameter read, none undeclared).
- Integration tests: `BackgroundExampleTest`, the reload example's test, `RoundTripTest` and `ShowcaseRoundTripTest` (the new files), the `validate` run of the build on `examples` and `showcase`, the headless tests of Fox Hop with the editor open.
- Platform/performance tests: none new (the layers' render paths are those already covered by the renderer contract and the perspective-floor benchmarks); the screenshot check of batches 4 and 5 is a check, not a test.

## Questions for the owner

Each with its recommended option; the orchestrator records the answers in the ADR of batch 1 (questions 1 to 3, 8 to 10), of batch 2 (question 4) and in the state of batches 4 and 5 (questions 5 to 7).

1. **The format and its home.** A: an engine format `lionengine.background` in `graphics`, a loader, a definition and a `Background` that owns the layers and takes a new definition (recommended: one reloader feeds one object, as particles and sheets; other games reuse it). B: a loader and a definition only, the game applying a definition to its own layers through a helper (no `Background`; each game writes the apply and the reloader registers layers one by one).
2. **How a plane's speeds are written.** A: the values of the setters, `factor.near`, `scale.far`, `scale.near`; the far edge moves at `factor.near * scale.far / scale.near` (recommended: nothing derived, the file maps one to one to the layer and to its tests). B: `factor.near`, `factor.far` and `scale.far`, the near scale derived (what `Backdrop` does today: speeds are what the owner thinks in, but a far factor of `0` or of the other sign than the near one has no scale and must be refused).
3. **A shared horizon and links between layers.** A: `horizon` with `anchor` and `align`, and `follow` for a layer that moves with the far edge of a plane (recommended: moving the horizon or deepening the plain keeps the mountains, the hills and the trees in place relative to it, which is the depth effect to tune). B: absolute values only (simpler; each related value changed by hand, the trees sliding on the plain until they agree).
4. **Reaching the layers in the in-game editor.** A: the inspector shows a list of groups as one page per element (an engine change of `edit-live`, batch 2; recommended: every later format with a list of groups is reached too). B: fixed named members in the format (`sky`, `far1`, `plain`...): no `edit-live` change, but an engine format shaped by one game. C: one file per layer: no change either, but the shared horizon and the links of question 3 are lost and tuning the depth means switching between files.
5. **The water.** A: a small file of the game, `foxhop.water`, no engine change (recommended). B: an engine water effect in the background format (new public API, ADR, Opus `xhigh`). C: a game extension of the engine format (needs a format extension mechanism first). D: the water stays code. Details and costs in "The water".
6. **The rest line of the water in its file.** A: yes, and the height of the water that the splash and the dust read is derived from it (recommended: both are drawn only, ADR-0301 decision 5 says no rule reads the water; `StageTest` keeps checking the shipped file). B: the line stays a constant, the file holding the tide, the wave and the colors only.
7. **Selecting the background.** A: the game lists it as an object whose box is the whole view, listed first (recommended: no engine change, works with a mouse and a finger). B: a `FILES` button and a page of files without a place (engine change of `edit-live`, the bar laid out again). C: a key and a gesture of the game and a new `LiveEditor` method.
8. **The unit of a drift.** A: add `Unit.PIXELS_PER_SECOND` to `core` and its row to section 10 of `how-the-engine-works.md` (recommended: the schema then says what the number is, in the editor and in the exported JSON Schema). B: `Unit.NONE` with "pixels per second" in the description.
9. **Ranges, steps and `basic` flags.** A: those of "The format" (recommended: factors `[0, 2]` by `0.01`, scales above `0` by `0.05`, the horizon and offsets by `1`; `basic`: `horizon`, the lists, `factor`, `scale`, `y`, the drift of a plane; for the water `tide`, `ripple`, `tint`). B: the owner gives other bounds or flags (for example negative factors for a foreground layer that moves faster than the view, which `[0, 2]` refuses).
10. **What a live change may not change.** A: the image, the number, the kind and the names of the layers are refused, everything else applied (recommended: the image would be loaded at the start of a turn, a hitch on a phone, and a layer added has no place in the order of the game's other draws). B: a changed image is loaded and the layer rebuilt (more code in `Background`, a pause while it decodes).

## State

Proposed on 2026-12-11; no batch done. Each batch records here what it delivered, with its date, ADR and the gaps it found.

## Acceptance criteria

- [ ] The owner's answers to "Questions for the owner" recorded, this page and its new requirement `VALIDATED`.
- [ ] Requirements covered: the new requirement of the format (batch 1), `REQ-EDIT-002` and `REQ-EDIT-003` for both formats, `REQ-EDIT-004` for backgrounds (batches 3 and 4) and the water (batch 5).
- [ ] API reviewed in the pull request of each batch, its names recorded in the ADR of the batch.
- [ ] Automated tests added and passing, the characterization of Fox Hop's frames unchanged.
- [ ] Complete Javadoc.
- [ ] Headless examples (`BackgroundExample`, the reload example), their rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the areas of `docs/engine-features.md` (capability sentences, `area-state` lines) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [ ] No forbidden coupling (`scripts/check-modules.py`).
- [ ] Android/DEX compatibility verified: the Android verification job green (no new API used).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 445
phase: E2
modules: batch 1 `graphics`, `core`, `editor`, `examples`; batch 2 `edit-live`; batch 3 `edit-live`, `examples`; batch 4 `showcase`; batch 5 `showcase`, `showcase-editor`
requirements: REQ-EDIT-002, REQ-EDIT-003, REQ-EDIT-004, REQ-DEF-002
batches: 5
done: none
remaining: 1 to 5 (PROPOSED: waits for the owner's answers); next: batch 1 (the background file and the background of graphics)
-->
