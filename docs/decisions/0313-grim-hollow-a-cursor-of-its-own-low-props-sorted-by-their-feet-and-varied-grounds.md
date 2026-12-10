# ADR-0313 — Grim Hollow: a cursor of its own, low props sorted by their feet and varied grounds

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (the review of 2026-12-10, third round: a game cursor in place of the system pointer, the small props sorted with the walkers by their feet, more tiles for the grounds); agent for the values the request left open, listed under "Assumptions", a showcase change with no engine signature (`AGENTS.md` section 3), reversible by a superseding ADR
- Related requirements: `REQ-PLATFORM-004` (shown in the showcase), `REQ-MAP-011` (shown in the showcase), `REQ-DOC-001`; keeps `REQ-DET-001`
- Open questions resolved: none; opened: none (no engine capability was missing)
- Supersedes / superseded by: supersedes in part [ADR-0183](0183-grim-hollow-the-hack-and-slash-showcase.md) decision 11 (the things layer drawn whole under the walkers); uses the system cursor capability of [ADR-0277](0277-platform-and-rendering-batch-9-the-system-cursor-capability.md) as it is; adds to [ADR-0305](0305-showcase-tuning-from-the-owner-review-of-2026-12-09.md) decisions 14 and 15 (the footprints of the props and the rounded ground corners, kept); their bodies are not modified

## Context

Grim Hollow showed the system pointer over its frame. Since the collision of the simple props was cut down to their visible base (ADR-0305 decision 14), the soldier can stand behind a stump, a rock or a grave, but those props are tiles of the `things` layer, drawn under every sprite, so the soldier was drawn over the stump he stands behind. And the grounds had few tiles (four grass tiles, one inner tile of dirt and of ash, one paving, one floor), so a large lawn or road looked tiled. The owner asked for a cursor drawn by the game in its style, for the small props to sort with the walkers "by the feet", and for more floor tiles used in the random hollow and in the drawn level.

## Decision

1. **The cursor.** `Cursor` follows the cursor of Bog and Bone (ADR-0272, ADR-0277): where the platform has a `SystemCursor` (the desktop platforms), the game hides it once created and draws its own at the pointer on layer 20, over everything, in the menu, in the hunt and over the inventory screen, while the pointer is inside the frame. It follows the focus of the window (`Platform.addFocusListener`): when the window loses the focus, the system cursor is shown and the game draws none; when it gains it back, the system cursor is hidden again. Without the capability (Android, libretro, the headless platform) or played by touch, nothing is drawn. Two shapes, cells of 16 by 16 of `images/cursor.png` (`sheets/cursor.json`), drawn by `generate-hollow-assets.py`: the steel arrow of a gauntlet, hot spot (1, 1); and a red sight, hot spot (7, 7), shown in the hunt when the pointer is over a living monster (0.45 m to each side of its position, from 0.3 m under it to 1.1 m above it), and neither while paused nor with the inventory screen open.
2. **Low props sorted by their feet.** The rock, the small stones, the bush, the stump, the grave, the cross and the old bones of the `things` layer (`Tiles.getUpright`) are listed by the level (`Level.getLows`) from the farthest to the nearest by the middle of their base, the box that stops the walkers (`Tiles.getFootprintHeight`, half of it above the foot of the cell; a whole cell for the bones, which stop nothing). Their tile stays in the `things` layer, which keeps the collision, the paths, the arrows and the Tiled level as they were, and is drawn under everyone; the view draws again, on the layer of the walkers and merged with the living fighters and the standing props by their vertical position, the *upright part* of each low prop in the frame: the same pixels as the tile without the shadow it drops on the ground. A walker whose position is above that middle (behind the prop) is drawn before it, so the prop hides his feet; a walker below it (before the prop) is drawn after it and covers it. The upright parts are tiles 168 to 174 of the tileset, never placed in a map; the opaque pixels drawn twice are the same, and the shadow, half transparent, is drawn once. The trees, the dead trees, the barrels and the fires keep their objects and their order (ADR-0188); the walls, the cliffs and the tops layer are unchanged. Nothing is allocated per frame.
3. **Varied grounds.** The tileset grows from 18 to 22 rows of 8 (176 tiles); the tiles already placed keep their numbers. After the frames of the water: eight grass tiles with a detail (tall tufts, pebbles, flowers, fallen leaves, dark moss, clover, mushrooms, a twig; 144 to 151), four grass tiles of the bleak lands, dry in patches (152 to 155), four inner dirt tiles (pebbles, a crack, grass growing through, leaves; 156 to 159), four inner ash tiles (a charred bone, embers, a burnt plank, pale ash; 160 to 163), two worn pavings (grass in the joints, a missing stone; 164, 165), a floor without its broken board (166); tile 167 stays empty. Every detail stays inside its tile, so any tile joins any other of its ground. The random hollow (`Plan`) draws an inner tile from a table with the random source of its seed, after everything else is placed, so the same seed gives the same ground and the rest of the level is unchanged: the grass among 18 plain entries and the 8 details (the bleak grasses, twice each, with 8 plain entries, where the noise of the scattering makes bleak lands out of the forests), an inner dirt or ash among 4 plain entries and its 4 variants, a paving among 2 plain entries and its 2 variants, a floor among 2 plain entries and its variant. A dirt or ash tile joined to the grass by a side keeps its joined tile, and one with the grass on a diagonal only keeps its rounded corner (ADR-0305 decision 15). The level drawn in Tiled is written by the script with the same tables (its bleak lands as its scattering marks them); its other layers and its objects are unchanged.

## Assumptions

- The hot spots, the layer 20, the box of a monster under the pointer and the two shapes; the sight is not shown with the inventory screen open nor while paused.
- The window is taken as focused when the game starts, until the platform tells otherwise.
- Which props sort by their feet: those whose collision ADR-0305 cut to their base (the grave and the cross included, the task naming "the simple props") and the bones; the dead tree was already sorted as an object. The rubble, the broken fence and the remains of a campfire, flat, stay under everyone.
- The upright part drawn again over the tile instead of taking the tile out of the `things` layer: the layer keeps its role of shape query of the collision and of the arrows, and the Tiled level keeps showing its props in the editor.
- The weights of the tables of decision 3 and the details drawn.

## Options considered

### Option A: draw the upright part again among the walkers (chosen)

Small, cheap (one sprite per low prop in the frame) and exact: the same opaque pixels, the shadow once.

### Option B: take the low props out of the `things` layer into a list of their own

Rejected: the collision, the paths, the arrows and their tests read the layer; each would have to read the list as well.

### Option C: a copy of the `things` layer without the low props, drawn in its place

Rejected: a second map per level to keep in step, its animated water included, and one more map to close for each random hollow.

## Consequences

- Positive consequences: the soldier and the monsters stand behind a stump or a rock as they look; the grounds no longer repeat over a large area; the cursor matches the game.
- Costs / constraints: the opaque pixels of a low prop in the frame are drawn twice; the tileset has four more rows.
- Impact on modules and APIs: `lionengine-showcase` only (`hollow`: `Cursor`, `Game`, `MenuScene`, `PlayScene`, `View`, `Brush`, `Level`, `Plan`, `Tiles`, `Assets`); no engine change.
- Impact on tests and documentation (including Android/DEX compatibility): `CursorTest`, `ViewTest`, `TilesTest`, `WildsTest`, `PackedImagesTest`; `docs/engine-features.md` (the Grim Hollow sentence); no new dependency; the Android build has no system cursor and draws none.

## Validation

Owner request of 2026-12-10 (third round); accepted on 2026-12-10 as the record of that request. The values under "Assumptions" are the batch's own and stand until the owner states others.
