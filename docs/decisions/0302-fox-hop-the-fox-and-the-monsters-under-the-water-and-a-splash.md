# ADR-0302 — Fox Hop: the fox and the monsters take their own colors under the water, and a splash where they enter it

- Status: ACCEPTED
- Date: 2026-12-09
- Decision makers: owner (answers of 2026-12-09 in the session of the change: the fox and the monsters only, a splash drawn and heard, the tint kept lighter); agent for the details below, a showcase change over engine APIs already merged, no engine signature (`AGENTS.md` section 3), reviewed in the pull request of the change and reversible by a superseding ADR
- Related requirements: `REQ-RASTER-001` to `REQ-RASTER-004` (shown on sprites), `REQ-DOC-001`; keeps `REQ-DET-001` (the rules of the game are unchanged) and `REQ-PERF-002`
- Open questions resolved: none; opened: none (no engine capability was missing)
- Supersedes / superseded by: replaces, in [ADR-0301](0301-fox-hop-a-background-in-perspective-tiles-colored-line-by-line-and-a-water.md), what decision 4 says of the actors (the fox, the monsters, the items and the props take the tint only), the opacity of the tint (25 %), and the option "A splash, a sound or a rule of the water" for the splash and its sound; the rest of ADR-0301 stands

## Context

Under the surface of its water, Fox Hop colors the tiles exactly at the line with a palette per line, and tints everything else with one translucent quad (ADR-0301). The fox and the monsters under the surface so took the tint only: they looked veiled, not under water, and nothing showed the moment something fell in. The engine already draws a sprite with a palette of its own, split at a water line (`RasterHero`, ADR-0249).

## Decision

1. **A palette per sheet that goes under the surface.** The fox and the monsters each get a palette image written by `generate-meadow-assets.py` from the colors of their sheet (`images/fox-palette.png`, 30 colors; `images/monsters-palette.png`, 114 colors, at most 255): the first row holds every color of the sheet, whatever its alpha, and each of the next six rows the colors that replace them in a band of seven lines under the surface. The rows are the function of the colors the tiles take under water (`sunk`), so an actor and the tiles beside it change together. The items and the den are never under the surface and have no palette; a coin or a heart under it takes the tint only, as before.
2. **One class per palette.** `SheetRaster` (package `meadow`) owns the index map, the line palette and the line program of one sheet, created with the assets on the thread that owns the image cache (ADR-0018) and closed before them. Its program has one split at the surface, in world lines like that of the tiles, and the six bands from it: above the surface the lines keep the colors of the art. `Raster` owns one for the fox and one for the monsters, resolves them with the tiles once per frame, and `View` gives each cell it draws from these sheets the raster through `CommandBuffer.raster`, as it does for the cells of the tileset. A cell the surface crosses is drawn once: its pixels above the line keep their colors and those under it take the others, exactly at the line, whatever its position or its turn.
3. **The tint stays, lighter.** The quad over everything drawn so far stays, at 15 % instead of 25 %: the plain, the river and the items still read as under water, the tiles and the actors being colored by their palettes already. The line of the surface and the wave are unchanged.
4. **A splash.** When the feet of the fox or of a monster cross the surface of the water downward during a step, the stage starts a splash effect (`Effects.SPLASH`, 0.4 second, four frames of a new row of `images/items.png`) where it crossed, and the event `Stage.EVENT_SPLASH`, which plays `sounds/splash.wav` (new, written by the script). The surface the stage reads is its line at rest, 1.25 m from the bottom of the level (`Tuning.WATER_HEIGHT`, the line 440 of 480), whatever the tide, so that the stage does not depend on the time of the background; the view draws the splash with its base on the surface of the frame, tide included, in the layer of the effects and before the tint, so the water covers it. The splash has the priority of the lowest event: it never hides another sound.
5. **Still presentation only.** No rule of the game reads the water or the splash: the fox that falls in a pit loses a life at the bottom of the level (decision 5 of ADR-0301). The positions, the velocities, the health and the score do not change; `LevelTest.testFeasible` is unchanged. No player text, no setting.

## Options considered

### Every sheet takes a palette

Not chosen: the items and the den are never under the surface, and each sheet costs an image, an index map and a line palette resolved every frame.

### A splash with no sound, or none

A splash drawn only keeps the change to the picture; none leaves the moment unmarked. Not chosen (owner): the splash is drawn and heard.

### The tint over the background only

The tint would cover the plain, the river and the tiles under the actors in the draw order, which the single translucent quad cannot do: the layers of one frame are drawn before it. Not chosen: the tint stays over everything, lighter.

### The surface of the splash from the tide

Reading the tide in the stage would tie the rules to the time of the background, which counts frames and runs while a game is paused (ADR-0301 decision 5). Not chosen: the line at rest.

## Consequences

- Positive consequences: the actors look under water and change color exactly at the line, on both desktop renderers and on Android; a fall in the water is shown and heard.
- Costs / constraints: a sheet that goes under the surface must keep at most 255 colors, and the script refuses to write its palette beyond; a color added to a sheet enters its palette at the next run of the script. A frame has two more line palettes to resolve (the same cost as that of the tiles, resolved from a program of two segments); a frame of the play scene still allocates 40 bytes, the view transform of its camera (`RasterTest.testFrameAllocation`). The stage reads the positions of the fox and of the monsters once per step to find a crossing.
- Impact on modules and APIs: no engine change. Fox Hop: `SheetRaster` (new), `Raster` (the two sheets, `colorFox`, `colorMonster`, the tint opacity), `View` (the raster of the fox and the monsters, the splash), `Stage` (`EVENT_SPLASH`, the crossing), `Effects` (`SPLASH`), `Tuning` (`WATER_HEIGHT`, `SPLASH_TIME`), `Assets` (`SPLASH`), `Game` (the event and its sound); `images/fox-palette.png`, `images/monsters-palette.png`, `images/items.png` (a row), `sounds/splash.wav`, `generate-meadow-assets.py` (`actor_palette`, `splash`).
- Impact on tests and documentation (including Android/DEX compatibility): `RasterTest` (the raster of each sheet entry by entry and of no other, the rows of each palette above and under the surface with the tide and the camera, the colors shared with the tiles, the splash started, heard and drawn, the release); the area "Raster effects" of `engine-features.md` and its feature page. No new JDK API; the engine APIs used are those already verified on API 26.

## Validation

Owner's answers of 2026-12-09. `RasterTest` states the figures of this record as numbers. The frame of the fox crossing the surface of a pit, captured on `render-awt` and looked at: the fox above the line keeps its colors and the part under it takes its underwater colors exactly at the line, with the splash over it.
