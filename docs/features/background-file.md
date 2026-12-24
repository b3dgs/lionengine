# Background file, water file and their live editing

Two definition files of the scenery: a background of parallax layers and planes in perspective, and a water over the bottom of a level. Both can be given a new definition while the game runs.

- State: Available
- Modules: `scenery`, `edit-live`, `editor`
- Requirements: `REQ-DEF-001`, `REQ-DEF-002`, `REQ-DEF-004`, `REQ-DEF-005`, `REQ-EDIT-002` to `REQ-EDIT-005`, `REQ-EDIT-007`
- Decision records (the reasons, opened by number): ADR-0032, ADR-0136, ADR-0256, ADR-0297, ADR-0301, ADR-0330, ADR-0331, ADR-0349, ADR-0354, ADR-0355, ADR-0356, ADR-0357, ADR-0439, ADR-0461, ADR-0483, ADR-0505

## What it does

- Reads a background or a water from a strict JSON file, every value of its layers included.
- Draws them from the scroll and the time, and moves them by themselves.
- Applies a changed file at once: a developer moves a slider and sees the depth change.
- Fox Hop reads its background and its water this way.

The layers themselves are in [`sprite.md`](sprite.md) and [`perspective-floor.md`](perspective-floor.md), the line effects in [`raster-effects.md`](raster-effects.md), a theme that names both files in [`themes.md`](themes.md).

## Rules

### Background

- `new BackgroundLoader(resources[, reader]).load(key)` gives an immutable `BackgroundDefinition`; `new Background(definition, cache)` loads each image through the cache and builds one layer per entry. A failure releases the images already loaded.
- The parallax layers are drawn first, then the planes, each list in its order; the render layers order them with the rest of the frame.
- `horizon` is the screen row from which every entry whose `anchor` is `HORIZON` counts its `y`: changing it moves them together.
- A plane goes from the scale of its far edge to that of its near edge. The near edge moves at `factor.near` times the scroll, the far one at `factor.near * scale.far / scale.near`. A parallax layer that has a `follow` moves at the speed of the far edge of this plane, and keeps it when the plane changes.
- `render` draws a plane on the width of the frame, and puts its vanishing point at the center of its width, unless the file states them.
- `update(seconds)` advances the drift of the layers, `seconds` zero or positive.
- `getParallax(name)` and `getPerspective(name)` give a layer; an unknown name is an `IllegalArgumentException`. Through it, the game sets what the file does not hold: the tint of a layer ([`themes.md`](themes.md)) and, for a parallax layer, its palette per line ([`raster-effects.md`](raster-effects.md)). A new definition keeps both.

### Water

- `new WaterLoader(resources[, reader]).load(key)` gives an immutable `WaterDefinition`; `new Water(definition, lines, shapes)` draws a frame of `lines` lines through the `Shapes` of the game.
- Until the first `resolve`, the surface is `line` and the water is under the frame: nothing is drawn.
- `resolve(cameraLine, time)` computes the surface, `line + round(tide.lines * sin(360° * time / tide.seconds))` in lines of the level, and the water line in the frame, clamped to `[0, lines]`. The phase of the wave is `floor(time * ripple.speed)`. A time that gives no finite value is refused.
- `apply(program, deepRow, firstRow, count)` writes the water in the `LineProgram` of the game: the split at the surface to the row `deepRow`, then `count` bands of `band` lines from the row `firstRow`. The rows and their colors belong to the game.
- `render(commands, width)` adds, while the surface is in the frame, the shift of the lines under it after `layer`, then the tint over what is under it, then the line that marks it.
- `getWaterLine()` and `getShift(line)` serve the sheets that follow the water.
- A file that states only `line` is a still and clear water.

### A new definition while it runs

- `Background.setDefinition` is refused with an `IllegalArgumentException`, and changes nothing, when the number of layers or of planes, or the name or the image of one of them, differs. `checkDefinition` tells it without a change.
- Every other value is applied. A plane keeps its place at the scroll of the last render (ADR-0297); a parallax layer goes at once to the place of its new factor. The drift already done is kept.
- `Water.setDefinition` takes any definition; it counts from the next `resolve`.
- Once closed, every call but `isClosed()` and `close()` is an `IllegalStateException`.

### Live editing

- `BackgroundReloader` and `WaterReloader` of `edit-live` know which object was built from which file: `add`, `remove`, `getCount`, `reload(document)`. A definition refused by the reader or by one background changes none. A closed object still added is skipped, the others are changed, and the reload is reported as refused, `Closed background skipped for <key>` or `Closed water skipped for <key>`.
- The objects stay those of the game: a reloader closes none.
- The in-game editor shows a list of groups as one button per element, labeled by its `name`, else `<list>.<index>`; the button opens a page of its members, each change posted at its own pointer, such as `/perspective/1/scale/near` (ADR-0356). On touch, the `basic` lists and members only. It neither adds, removes nor moves an element.

### Fox Hop

- `meadow/background.json` and `meadow/water.json` hold its sky, mountains, hills, far trees, clouds, plain and water. The depth comes from speeds that keep their order: mountains `0.06`, hills `0.12`, far trees and far edge of the plain `0.2`, near edge `0.8`, level `1`.
- The splash and the dust take the height of the water from `line`, before each step of the world. No rule of the game reads the water (ADR-0301).
- The colors of the tiles line by line, the palette images and the sheets of the actors stay in its code.
- In a development build, the editor lists the background first, as a box over the whole view, then the water, as a box under its surface, empty when the surface is under the view: a press on the sky or on the water opens its file, and any object wins over both.

## API

Signatures: [`lionengine-scenery.txt`](../agent-pack/api/lionengine-scenery.txt), [`lionengine-edit-live.txt`](../agent-pack/api/lionengine-edit-live.txt).

| Type | Module | Example |
|---|---|---|
| `Background`, `BackgroundDefinition`, `BackgroundLoader` | `scenery` | `BackgroundExample` |
| `Water`, `WaterDefinition`, `WaterLoader` | `scenery` | `WaterExample` |
| `BackgroundReloader`, `WaterReloader` | `edit-live` | `BackgroundReloadExample` |

## Files and formats

One background or one water per file, version `1`. Every member is optional unless it is marked required. A value out of its range, a wrong type, an unknown member (but `comment`), a missing name or image is a `DefinitionException` with the file, the line and the field. Pixels are those of the logical frame, Y down.

`"format": "lionengine.background"`:

| Member | Value |
|---|---|
| `horizon` | integer, at least `0`; default `0` |
| `parallax`, `perspective` | lists of the groups below; default empty |

A group of `parallax`:

| Member | Value |
|---|---|
| `name` | required, 1 to 32 characters, unique among both lists (`Name given twice: <name>`) |
| `image` | required, resource key |
| `factor.x`, `factor.y` | part of the scroll, `[0, 2]`; default `1` |
| `follow` | name of a plane; refused with `factor.x` (`A layer that follows a plane has no factor.x`) or when there is none (`No plane to follow named <name>`) |
| `x`, `y` | place at a scroll of `0`, pixels; default `0` |
| `anchor` | `TOP` (default) or `HORIZON`: what `y` counts from |
| `align` | `TOP` (default) or `BOTTOM`: the edge of the image `y` places |
| `drift.x`, `drift.y` | pixels per second, positive to the right and up; default `0` |
| `repeat.x`, `repeat.y` | default `true` and `false` |
| `bands` | list of `{lines, factor}`, both required, `lines` at least `1`, `factor` in `[0, 2]`: bands of the image from its top, each with its own horizontal factor; the rows under the last one follow the layer, and what passes the bottom of the image is cut. The vertical factor stays that of the layer |
| `layer` | render layer; default `0` |

A group of `perspective`: `name`, `image`, `x`, `y`, `anchor` and `layer` as above, and:

| Member | Value |
|---|---|
| `orientation` | `FLOOR` (default) or `CEILING` |
| `factor.near`, `factor.y` | `[0, 2]`; default `1` |
| `scale.far`, `scale.near` | frame pixels per texel, above `0`; default `1` |
| `drift` | pixels per second of the near edge, positive to the right; default `0` |
| `vanishing` | pixels from the left edge of the plane; default its center |
| `width` | pixels, at least `1`; default the frame |

`"format": "lionengine.water"`:

| Member | Value |
|---|---|
| `line` | required, at least `0`: the surface at rest, lines from the top of the level |
| `band` | lines of a band, at least `1`; default `1` |
| `tide.lines`, `tide.seconds` | at least `0`, default `0`; above `0`, default `6` |
| `ripple.amplitude` | pixels, at least `0`; default `0` |
| `ripple.length`, `ripple.speed`, `ripple.strip` | lines of a wave, above `0`, default `14`; lines per second, negative down, default `20`; lines that share a shift, at least `1`, default `2` |
| `tint.color`, `tint.opacity` | opaque color, default `#FFFFFF`; `[0, 1]`, default `0` |
| `surface.color`, `surface.opacity` | opaque color, default `#FFFFFF`; `[0, 1]`, default `0` |
| `layer` | render layer; default `0` |

## Lifecycle and threads

- A `Background` is created and closed on the thread of its image cache, and closed before it: `close()` releases its images. A `Water` holds no texture; its `Shapes` are closed by the game, after it.
- Update, render and new definitions on the runtime thread. A live change comes between two steps, never during a step or a render.
- Nothing allocates per frame, once the command buffer fits. A reload allocates.

## Editor impact

- Both formats declare their schema (`getSchema()`), with ranges, steps, units and the `basic` flag, and are registered in `EngineExtension`: `schema`, `validate` and `apply` of the command line handle them, and their files round trip.
- Steps: `0.01` for a factor and an opacity, `0.05` for a scale, `0.5` for `tide.seconds` and `ripple.amplitude`, `1` for the rest. The drifts are in `Unit.PIXELS_PER_SECOND`; `ripple.speed` has no unit, its description says lines per second.
- `basic` members: `horizon`, the two lists, `factor`, `scale`, `y`, the drift of a plane; for the water, `line`, `tide`, `ripple`, `tint` and `surface`.

## Tests

- `BackgroundLoaderTest`, `BackgroundTest`, `BackgroundBandsTest`: every member, default and refusal, the same commands as layers built in code, a new definition, a plane that keeps its place.
- `WaterLoaderTest`, `WaterTest`: the same for the water, against a reference written line by line (`WaterReference`).
- `BackgroundSchemaTest`, `WaterSchemaTest` and the two `...SchemaContractTest`: the flags, and every declared parameter read.
- `BackgroundReloaderTest`, `WaterReloaderTest`, `GroupListTest` of `edit-live`.
- Fox Hop: `BackdropFingerprintTest` and `RasterFingerprintTest` compare a checksum of every command and line; `LiveEditTest` selects and changes both files; `RoundTripTest` and `ShowcaseRoundTripTest` cover the files.

## Not done

- A live change of the image, of the number, of the kind or of the name of a layer.
- A layer placed by its depth (`ParallaxLayer.render` with a `Projection`) and the floor of a projection (`DepthFloor`) have no member in the file.
- A palette per line named by the file: a line palette belongs to a theme or to the game, which says once in code which layers take it.
- In Fox Hop, a background or a water changed live keeps its last definition when the play scene is entered again, until the file changes again.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 445
-->
