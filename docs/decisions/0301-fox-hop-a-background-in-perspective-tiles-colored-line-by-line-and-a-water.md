# ADR-0301 — Fox Hop: a background in perspective, tiles colored line by line and a water under the level

- Status: ACCEPTED
- Date: 2026-12-09
- Decision makers: owner (request of 2026-12-09: a background in perspective that scrolls with the movement, a color shift of the tile map by raster bars, and a water distortion at the bottom); agent for the details below, a showcase change over engine APIs already merged, no engine signature (`AGENTS.md` section 3), reviewed in the pull request of the change and reversible by a superseding ADR
- Related requirements: `REQ-RASTER-001` to `REQ-RASTER-004` and `REQ-FLOOR-001` (shown in a game), `REQ-DOC-001`; keeps `REQ-DET-001` (the rules of the game are unchanged) and `REQ-PERF-002`
- Open questions resolved: none; opened: none (no engine capability was missing)
- Supersedes / superseded by: replaces, for the background of Fox Hop, the five parallax layers of decision 5 of [ADR-0136](0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md); uses the raster of [ADR-0245](0245-raster-effects-a-palette-per-line-line-programs-and-a-line-scroll.md) and [ADR-0249](0249-raster-effects-batch-4-the-opt-in-of-sprites-and-tile-maps-and-the-example.md) and the planes of [ADR-0256](0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md) as they are

## Context

The raster effects and the perspective floor were shown by two examples only. Fox Hop, the platform game of the showcase, drew its background as five parallax layers (sky, mountains, clouds, hills, trees) and its tiles with their own colors everywhere; its pits opened on the trees of the background. The owner asked for the three effects in the game: a background in perspective that scrolls with the movement, the colors of the tile map shifted by raster bars, and a water distortion at the bottom.

The level is 212 by 15 tiles of 32 pixels (480 lines) for a frame of 640 by 360: the camera shows its bottom most of the time, the ground taking the last 64 lines, and rises by 120 lines at most.

## Decision

1. **The background.** The sky, the mountains and the hills stay `ParallaxLayer`s, with a fourth one, a line of far trees. The clouds and a new plain are `PerspectiveLayer`s over images drawn in perspective, 512 texels wide, one image row per screen row:
   - the plain is a floor from the horizon, screen row 216, to the bottom of the frame (144 rows): a meadow mown in squares of equal depth, paler far away, strewn with flowers, then a sandy bank on its rows 63 to 65 and, from its row 66, a river down to the near edge. Its rows scroll from 0.2 times the scroll of the view at the horizon to 0.8 times at the bottom (`nearFactor` 0.8, scales 0.5 and 2.0), slower than the level in front of it;
   - the clouds are a ceiling over the first 104 rows of the frame, the same scales, their near edge at the top following 0.3 times the scroll and drifting 7 pixels per second to the left by themselves;
   - the mountains follow 0.06 times the scroll and the hills 0.12, both slower than the far edge of the plain, which cuts them at the horizon;
   - a line of far trees, a new strip 30 rows high (`grove.png`), stands on the horizon in front of the hills and follows 0.2 times the scroll, as the far edge of the plain does: it gives the plain an edge and the view a scale. The former layer of the trees and its image are removed: it followed half the scroll from the bottom of the frame and hid the whole plain.
   The background does not move vertically, as before.
2. **Why a river.** The ground of the level covers the plain from screen row 296 when the camera is at the bottom: 80 rows of the plain show above it, the last 14 the far side of the river, and the pits open on the river. When the camera rises, the river shows down to the bottom of the frame. The water of decision 4 so has a surface that goes away behind the level.
3. **The colors of the tiles, line by line.** The map takes a raster (`TileMap.setRaster`): an index map of the tileset image and a line palette of 360 lines, resolved each frame from a `LineProgram` given in world lines (`setCameraY`), so the colors stay on the level when the camera moves. The palette image `images/tiles-palette.png` holds the 176 colors of the tileset and 28 rows:
   - the air: 18 bands of 8 lines from the world line 272 down to the grass of the ground (line 416), the higher the more golden (more red, less blue); the lines above 272 keep the first band. The rows from 272 are where the level has its tiles: the terraces and their walls show the bands;
   - the grass of the ground, lines 416 to 425, keeps the colors of the art;
   - the earth: 4 bands of 4 lines from the line 426 to the line 442, the lowest one the tide leaves out of the water, the deeper the darker and bluer; the earth under it takes the rows of the water;
   - the water: 6 bands of 7 lines from its surface, the last one kept below: the color as seen through the water, which takes more of its red than of its green, veiled by the blue of the water and darker with the depth; a dark color turns blue and a pale one stays pale, so the grain of the art is kept.
   The cells of the tileset the view draws outside the map (a bumping block, the planks, the lifts, the crates and the beams of the rigid bodies) take the same raster on their entries (`CommandBuffer.raster`), so that a block does not change color while it bumps.
4. **The water.** Its surface is the world line 440, 24 lines under the grass of the ground, moved by a tide of 2 lines up and down every 6 seconds. From the surface down: the tiles take the rows of the water exactly at the line; a white quad tinted `0x3896E6` at 25 % covers everything drawn so far, the plain, the tiles and the actors, and a pale line at 75 % marks the surface, both the last entries of the layer of the effects; and a `LineScroll` run after that layer shifts the lines as a sine wave of 2 pixels, 14 lines long, two lines sharing each shift, travelling 20 lines per second. The display and the touch buttons, drawn at the layers above, are neither tinted nor shifted. When the camera is high enough for the surface to be under the frame, nothing of the water is added.
5. **Presentation only.** The tide and the wave follow the time of the background, counted in frames: the water keeps moving while a game is paused, as the clouds do, and no rule of the game reads it. A fox that falls in a pit loses a life where it did, at the bottom of the level; it is seen through the water on its way.
6. **One class for the effects.** `Raster` (package `meadow`) owns the index map, the line palette, the line program and the line scroll; it is created with the assets, on the thread that owns the image cache (ADR-0018), and closed before them, taking the raster off the map first. `Backdrop` owns the six layers. Nothing is allocated per frame.
7. **The menu.** The parade of the menu ran along the grass of the trees layer. It now runs on a strip of the ground of the level, grass over earth, drawn along the bottom of the frame from the tileset with its own colors and scrolled with the background, the river behind it. The heading and the options of a page are drawn over a dark panel, the color of the band of the display at 60 %: from 24 pixels left of the labels to 24 pixels right of the values, where the marks of a choice are drawn, and from 8 pixels above the heading to 8 pixels under the last option, but never lower than the row above the help line, which the options page reaches once the CRT is offered. Their pale text had the dark hills and trees behind it, and now the clouds, the snow and the far meadow.
8. **Assets from their script.** `generate-meadow-assets.py` draws the plain, the far trees, the clouds in perspective and the palette image, whose rows are computed from the colors of the tileset it has just drawn. The clouds are drawn as the frame shows them, their near edge at the top, lit from the upper left and shaded underneath as the rest of the art, then turned upside down for the ceiling; they are flatter the farther, every texel is transparent or opaque, and no cloud crosses the side of the image, where a part lit across it would show an edge. For the same reason no crown of the far trees crosses the side of their strip, and their hedge goes on through it, its waves repeating with the image. On the far rows of the plain, which show one texel out of two, a flower, its stem and the grass between two flowers are at least as wide as the texels a pixel skips: no flower is lost between two positions of the scroll (it may still be one or two pixels wide from one to the next, as nearest sampling gives), and the script refuses to write a plain where one would be. `trees.png` is removed.
9. **No text, no setting.** No player text is added, the strings files are unchanged; the effects have no option.

## Options considered

### A plain of grass down to the bottom, or a lake from the horizon

A plain alone leaves the water of decision 4 without a surface behind the level: the pits would show grass under water. A lake from the horizon gives up the meadow the game is named after. Not chosen: the meadow then the river keeps both.

### Keeping the trees in front of the plain

The trees followed half the scroll and stood on the bottom of the frame; they covered every row of the plain above the ground. Not chosen: a line of small trees at the horizon, drawn anew, takes their place behind the plain.

### The hills cut by the plain with nothing in front of them

Tried first: the straight edge of the plain against the slopes of the hills read as a cut. Not chosen: the far trees cover it.

### A stronger or a narrower gradient on the tiles

Bands of 2 to 4 lines stripe the flat faces of the blocks, and a blend toward a pale color washes them out (tried first: the bonus blocks lost their yellow). Not chosen: bands of 8 lines whose rows turn the colors toward gold without lowering their contrast.

### Bands of the earth down to the bottom of the level

Written first: 9 bands of 6 lines, to the line 480. Not chosen: the water starts at the line 440, so six of them could never be seen (found by the review). Four bands of 4 lines cover what the tide leaves above the surface.

### Underwater colors with a strong blue

Tried first: half of the red taken and a constant added to the blue. Dark earth read well, but pale stone turned a cobalt more vivid than the river beside it (found by the review). Not chosen: the color seen through the water, then veiled by it.

### The menu text over the new background as it was

Not chosen: the options over the pale meadow and the heading over a cloud were hard to read (found by the review). A shadow under each text would touch the text helpers every game of the showcase shares; a panel is one entry of this game.

### The colors of the water by the tint alone, or by the palette alone

The tint alone leaves the tiles their bands of the earth under water; the palette alone leaves the plain and the actors unchanged under the surface, each needing a palette of its own (one image and one index map per sheet). Not chosen: the palette for the tiles, exact at the line, and one translucent quad for the rest.

### A reflection instead of a view through the water

`LineScroll.mirror` would show the level upside down under the surface. Not chosen: the bottom of the level is the earth and the pits a fox falls in, which the player must keep seeing.

### A splash, a sound or a rule of the water

Not chosen: the request is about the picture; the rules, the sounds and the feasibility of the level (`LevelTest.testFeasible`) stay as they are.

## Consequences

- Positive consequences: a game of the showcase shows the palette per line, the line scroll and the planes in perspective together, on the desktop renderers and on Android, from a level drawn in Tiled; the pits read as water.
- Costs / constraints: the hit shake of the camera shows up to 8 lines under the map at the bottom of the level: they were the trees and are now the river of the plain, lighter than the tiles under water beside it, for the third of a second of the shake. The tileset must keep at most 255 colors, and a color added to it enters the palette at the next run of the script (a pixel whose color is missing would keep its color: `RasterTest.testPalette` refuses it); the planes are drawn for the scales 0.5 and 2.0 and for a horizon at row 216, which `Backdrop` and the script share by their constants; the mirrored tiles of the hill are lit as before. A frame has two more quads and one line-scroll stage; on `render-awt` a frame of the game costs the same with and without the raster of the map, about 1.3 ms in the cloud container, of which the tint and the line scroll take about a quarter of a millisecond (measured with a probe by the author and again by the review, not a test). The background, the line palette and the water allocate nothing per frame (`RasterTest.testAllocation`), and a frame of the play scene as a whole allocates what it did before this change, 40 bytes, the view transform of its camera (`RasterTest.testFrameAllocation`). The first version of the change allocated 88: the view rectangle the coins in view were read from, which the JIT compiler removed before and no longer did once the scene drew more (found by the second review, which measured the three trees). The view now reads the columns in view from the pixel position of the camera, without that object. The frame benchmark of the reference Android device (ADR-0117) was not run again.
- Impact on modules and APIs: no engine change. Fox Hop: `Raster` (new), `Backdrop` (four parallax layers and two planes; `renderParade(scroll)`), `Assets` (`GROVE`, `PLAIN`, no `TREES`), `Game.getRaster()`, `PlayScene`, `View` (the raster of its cells; the coins in view read from the pixel position of the camera), `MenuScene` (the panel), `Hud` (the color of its band shared with the panel); `images/plain.png`, `images/grove.png`, `images/tiles-palette.png`, `images/clouds.png` redrawn, `images/trees.png` removed, `images/provenance.json`; `generate-meadow-assets.py` (`plain`, `grove`, `clouds`, `tiles_palette`).
- Impact on tests and documentation (including Android/DEX compatibility): `RasterTest`, `BackdropTest`, `CrtMenuTest.testPanel` and the platform test `LaunchTest` of the game, which had none; the capture of the game in the `README.md`; the areas "Raster effects" and "Perspective floor" of `engine-features.md` name the game. No new JDK API; the engine APIs used are those the device tests of the raster effects and of the perspective floor verify on API 26, and the smoke test of the Android showcase plays the game scene on the emulator.

## Validation

Owner's request of 2026-12-09. The tests state the figures of this record as numbers, not through the constants of the game: `RasterTest` (the row of every line for camera lines from above the level to under it, and the colors of the line palette in the texture store; every opaque pixel of the tileset in the index map, and the rows of the palette image as their bands say; the tide at its quarters; a played frame: the raster on every entry of the tileset and on no other, the tint and the line of the surface last in their layer, after an effect, and the shift of every line; the camera line the scene gives at five heights; no water when the surface is under the frame; the raster on a bumping block and on each prop and body, seen in turn, and none on a heart; the water still moving while the game is paused; the background scrolled by the camera; the coins of the columns in view along the whole level; the menu, its panel on two pages and its parade, without raster or line scroll; no allocation by the effects, and no more by a frame than before; the release), `BackdropTest` (the entries and their line tables; the mountains, the hills and the far trees at a scroll; the part of the scroll each row of the plain and of the clouds follows; the ceiling upside down; the drift, 7 pixels per second to the left; the strip of the parade, at negative scrolls too) and `CrtMenuTest.testPanel` (the panel of a page that reaches the help line) pass with the other tests of the game, and the platform test `LaunchTest` draws the game with its water in an AWT window and in an OpenGL window, on Mesa llvmpipe.

Two independent reviews by the same reviewer before the pull request. The first ran the script, read the code against the engine contracts, looked at frames of twelve places of the level and of the menu on `render-awt`, compared window frames of both renderers (identical tiles and water; the clouds differ by their drift between two captures), compared the pixels of 2,985 world lines of tiles between 20 frames taken at different camera heights (identical in each: the bands stay on the level), measured the cost of a frame, and ran 32 mutants of the code. It found no functional defect, and five things changed after it: the clouds were shaded on their top (a ceiling shows its image upside down); petals cut by the stem of another flower left runs of one texel that blinked on the far rows; six of nine bands of the earth were hidden by the water; submerged stone was too blue; the text of the menu was hard to read. Sixteen of its mutants survived the first tests; all sixteen are killed by the tests above.

The second review read the fixes and what was added after the first (the far trees, the panel): it found the 88 bytes of a frame, where the first had inferred 40 from one measure, a seam in the strip of the far trees, the clouds bunched in three columns by the fix of their seam, the marks of a choice outside the panel and the panel under the help line of a long page, a self-check of the plain that could refuse a valid plain, and seven more surviving mutants. All were fixed and those mutants are killed. The fixes of the second review were checked by the tests and by the author's own mutants, not by a third review: thirty killed, one of them a palette image whose rows of the water are those of the air, and the view of the first version, put back, fails `testFrameAllocation` with 88 bytes. Reviewed in the pull request of the change.
