# ADR-0272 — Bog and Bone, the real-time strategy showcase, and its engine changes: goal areas, budgets, cost fields and group destinations in `pathfinding`, a neighbour grid in `traits`, the auto-tiling of an area and a map overview in `tilemap`, command panels in `ui`, a hidden system cursor on the desktop platforms

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: the owner (request of 2026-12-08 and answers of the same day to the 13 points of `OQ-243`, with an instruction on the assets given during the round); the agent, under the owner's delegation, for the values the request and the answers leave open (decision 15)
- Related requirements: `REQ-PATH-003`, `REQ-PATH-004`, `REQ-PATH-005`, `REQ-STD-021`, `REQ-MAP-016`, `REQ-MAP-017`, `REQ-UI-007`, `REQ-UI-008`, `REQ-PLATFORM-004` (created by this decision, Should, VALIDATED); shown by the game: `REQ-PATH-002`, `REQ-STD-019`, `REQ-STD-020`, `REQ-FSM-001`, `REQ-MAP-006`, `REQ-MAP-013`, `REQ-UI-001` to `REQ-UI-006`, `REQ-PART-001` to `REQ-PART-004`, `REQ-AUDIO-012`, `REQ-L10N-001`, `REQ-SAVE-001`, `REQ-MP-004`, `REQ-NET-011`, `REQ-DET-001`, `REQ-PERF-001`
- Open questions resolved: `OQ-243`
- Supersedes / superseded by: supersedes in part [ADR-0230](0230-game-ai-a-star-steering-and-state-machines.md) decision 2 (its last sentence, "No search budget and no partial path": both are added, decision 7) and [ADR-0129](0129-glfw-input-adapter-and-lwjgl-input-listener.md) decision 4 (its "no hidden cursor": the desktop platforms hide the system cursor on request, decision 8; the captured cursor and the relative motion stay out)

## Context

The owner asked on 2026-12-08 for a sixth showcase game: a real-time strategy game in the vein of the classic fantasy strategy games of the mid-1990s, taking nothing from any existing game (no name, character, art, music, map or look); dark fantasy; two factions, Goblins and Skeletons, each with a worker that cuts wood, mines gold, carries both home and builds, and soldiers for close and distant combat; no limit on the units selected; a town hall that receives the resources and trains workers, a farm that provides food, barracks that train soldiers for gold and wood; gold, wood and food, and a neutral gold mine; a tile map with forests (each tree is wood), water and mountains, animated water and correct borders; A* paths with group movement; a good-looking heads-up display with a minimap and the resources; ambient music in a slightly dark battle style; sound effects for the interactions, the menus, the orders, the resources collected, the construction, the attacks and the buildings; particles where they fit; a menu with the standard options of the other showcase games in their six languages; a player against the computer, the computer against itself as a demo, and two players over the network. Whatever the engine lacks is added to the engine first.

The engine has a single-goal A* without budget (ADR-0230 decision 2), a breadth-first distance map from one target (ADR-0141), steering whose flocking reads the whole query (6.7 ms a step for 1,000 objects, ADR-0262), auto-tiling only around a destroyed cell (ADR-0089), cached chunks but no overview of a map, menus of text widgets without icons, tooltips, shortcut keys or gauges (ADR-0198), and always the system cursor on the desktop (ADR-0129 decision 4). The network modules give server authority with snapshots and commands, and no lockstep (ADR-0038). A feature page was written ([`../features/real-time-strategy.md`](../features/real-time-strategy.md)) and its open points asked to the owner in one round (`OQ-243`); the recommended option was the first of each point.

## Decision

The rules, values, assets and batches are in [`../features/real-time-strategy.md`](../features/real-time-strategy.md) for the game, and in [`../features/game-ai.md`](../features/game-ai.md) (batches 7 to 9), [`../features/tile-map-extensions.md`](../features/tile-map-extensions.md) (batches 8 and 9), [`../features/ui-widgets.md`](../features/ui-widgets.md) (batches 7 and 8) and [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md) (batch 9) for the engine; each engine batch proposes its signatures and records the details it settles in its own ADR.

1. **Name (point 1, B, owner).** Bog and Bone, package `bog` of the showcase, desktop launcher `BogAndBone`, Android activity `BogAndBoneAndroid`; the name stays in English in every language. The first faction is spelled Goblins (the usual word, translated in each language), not "Globlins" as the request typed it.
2. **Factions (point 2, B, owner).** Light asymmetries: goblins cheaper, faster and frailer, skeletons slower and tougher, each faction with its own look, voices and names; each side has a team color, so a mirror match is allowed.
3. **Maps (point 3, B, owner).** Two maps of 64 by 64 cells drawn by the asset script, Mire Crossing and Twin Barrows, symmetric by a half turn, and a random map made from a seed, mirrored the same way and checked for reachability, made again from the next seed when it fails.
4. **Fog (point 4, owner: the third option, chosen in the menu).** A menu option `FOG` with `OFF` (the whole map seen), `EXPLORED` (unexplored cells black) and `FULL` (black plus a veil over what no unit sees now, the enemy units hidden under it), `FULL` by default; the demo plays with the fog off. In network play each client hides by its own fog (no protection against a modified client).
5. **Presentation (point 5, A, owner).** A logical frame of 640 by 360 pixels scaled by whole multiples, tiles of 16 pixels; a side panel with the minimap, the selection and the commands, the resources along the top.
6. **Platforms and controls (point 6, B, owner).** Mouse and keyboard on the desktop (AWT and LWJGL), the menus also with a gamepad as the other games, no gamepad in play; touch play on Android in this effort (a game batch of its own).
7. **Paths for many units (point 7, B, owner).** `pathfinding` gains goal areas (the cells of a rectangle, or the cells beside it: a building, the mine, a tree), the closest reachable cell when the area cannot be reached, a budget of cells per call with the search continued at the next call (`REQ-PATH-003`), a cost field from several goal areas (`REQ-PATH-004`) and the destinations of a group around a target (`REQ-PATH-005`); `traits` gains a neighbour grid read by separation, alignment and cohesion with the same results as over the whole query (`REQ-STD-021`). This supersedes the last sentence of ADR-0230 decision 2 (its option B of point 2 is taken now); the existing `find` and `GridDistances` do not change. `traits` still does not depend on `pathfinding`.
8. **Cursor (point 8, A, owner).** The desktop platforms hide the system cursor over the content of the window on request, through an optional capability of `platform-api` (`REQ-PLATFORM-004`); AWT with a blank cursor, LWJGL with `GLFW_CURSOR_HIDDEN`; absent on Android. The game draws its own cursor, the same pixels everywhere, about a frame behind the system one. This supersedes in part ADR-0129 decision 4: the hidden cursor is added; the captured cursor and the relative motion stay out.
9. **Minimap (point 9, A, owner).** `tilemap` gains a map overview over the layers of a map, one pixel per cell from a color per tile, kept up to date through the tile changes by replacing its texture, drawn at a whole scale, a point turned into a cell (`REQ-MAP-017`); the game draws its units, buildings and the view frame over it. With it, `tilemap` gains the auto-tiling of a layer or an area and the placement of a cell with its neighbours (`REQ-MAP-016`), which the random map and the fog need (decisions 3 and 4).
10. **Command panel (point 10, A, owner).** `ui` gains an image button (an icon, a key hint, the disabled look), a tooltip text on every widget (after a hover delay, or a long press of a finger that then activates nothing), a shortcut code on every widget activated from the input of the step (`REQ-UI-007`), a gauge and a grid placement of a page with the focus in two dimensions (`REQ-UI-008`). `ui` still does not depend on `input-api`.
11. **Music (point 11, A, owner).** OGG loops made by the asset script: a menu theme, a slow dark march in play, a battle layer of the same tempo started with it and faded in while a fight is seen, short victory and defeat themes. If two long sounds started in one step do not start together within 10 ms, that part becomes an engine batch first.
12. **Computer player (point 12, A, owner).** Three levels, `EASY`, `NORMAL` and `HARD`, set by its reaction time, the workers and barracks it keeps and the size and timing of its attacks, never extra resources: it gives its orders through the same path as the player and reads only what its side sees and has explored.
13. **Pages and order (point 13, B, owner; and the next ranks).** Each engine batch is on the page and in the area of what it extends; the game alone is on the new page and in a new area, "Real-time strategy", of [`../engine-features.md`](../engine-features.md). Engine batches of different pages may run at the same time; the batches of one page run one after the other. The `next-rank` of the `batch-status` blocks: `game-ai.md` 1, `tile-map-extensions.md` 2, `ui-widgets.md` 3, `platform-and-rendering.md` 4, `real-time-strategy.md` 5 (owner answer: "Engine 1-4, game 5").
14. **Assets (owner instruction during the round).** Every asset (tiles with their borders and water frames, unit and building sheets by pose and side with team-color templates, icons, cursor, panel, particles, sounds, music, maps) is generated by one script, `lionengine-showcase/src/assets/generate-bog-assets.py`, written like `generate-hollow-assets.py` (Pillow; ffmpeg with libvorbis; CC0, provenance records, `scripts/check-provenance.py` passing); the first game batch creates it and each later batch extends it with the assets it needs; the page lists each asset with its size, frames and the batch that adds it.
15. **Values (agent, under the owner's delegation).** Every value the request and the answers leave open is proposed on the pages and decided here: the units and buildings (costs, times, health, armor, damage, attack times, ranges, speeds, sight, footprints), the economy (4,000 and 6,000 gold in the mines, 40 wood a tree, loads of 10, a stroke every 0.6 s, a mine trip of 2.0 s, food 5 a town hall and 4 a farm up to 80, a queue of 5, refunds of 100 % and 75 %), the start (a town hall, 4 workers, 500 gold and 300 wood), the moves (a budget of 3,000 cells a step, separation within 0.8 m), the combat (`max(1, damage - armor)`, the blow at 40 % of the attack), the balance test (each faction between 40 % and 60 % of 100 seeded skirmishes, values tunable within 15 % by that test), the computer levels, the demo camera, the frame layout, the cursor shapes, the sounds, the music, the particles and the texts. A game batch may tune a value with a test that shows why and records it in its own ADR.
16. **Rules of the game batches (owner request).** Only merged engine API; a gap found in a game batch stops that part and becomes an engine batch first. Every change to the world is an order applied at a step, the same path for the player, the computer and a distant player; the rules run where the world is the reference (the local match, or the server in network play, ADR-0038), and the view only reads the world, so network play adds a transport, not a rewrite. The rules run headless and are tested as Grim Hollow's are; the sources stay at the shared level (Java 21, API 26 with desugaring); every text a player sees is in the six strings files in the same change.
17. **Out of scope (owner request).** Saving a match, more than two players, a campaign, a map editor, replays.

## Options considered

### Point 1 — name

- A: Ashen Moor (package `moor`), a burnt moorland.
- **B (chosen): Bog and Bone (package `bog`)**, the homes of the two factions.
- C: Dread Marches (package `marches`), border lands at war.
- Spelling: **Goblins (chosen)**, the usual word translated in each language; or "Globlins" as typed, an invented name kept in every language.

### Point 2 — factions

- A: the same rules and values, each faction with its own look: perfectly fair, one balance.
- **B (chosen): light asymmetries:** more character; two balances to tune and test (the balance test of batch 4).

### Point 3 — maps

- A: two drawn maps, mirrored.
- **B (chosen): A plus a random map from a seed,** mirrored and checked for reachability (a generator and its tests).
- C: one drawn map.

### Point 4 — fog

- A: none: the whole map seen by both sides.
- B: unexplored cells black until seen.
- C: B plus a veil over what no unit sees now, enemy units hidden under it.
- **Chosen: C by default, the three offered by a menu option.**

### Point 5 — presentation

- **A (chosen): 640 by 360, tiles of 16 pixels.**
- B: 480 by 270, tiles of 16 pixels: bigger pixels, less of the map seen.
- C: 640 by 360, tiles of 32 pixels: more detail, about 15 by 11 cells seen.

### Point 6 — platforms and controls

- A: mouse and keys on the desktop, the sources compiled by the Android build without an activity, touch play later.
- **B (chosen): touch play on Android now:** one more game batch.

### Point 7 — paths

- A: goal areas, the closest reachable cell, a budget, a cost field from several sources and group destinations in `pathfinding`; the flocking over the whole query.
- **B (chosen): A plus a neighbour grid in `traits`.**
- C: goal areas and the closest cell only; the rest written in the game.

### Point 8 — cursor

- **A (chosen): the system cursor hidden on request, the game drawing its own.**
- B: a cursor image given by the game shown by the platform with its hot spot: no lag, but pixels and scaling that differ by system.
- C: the system cursor, the game marking the target under it: no platform change.

### Point 9 — minimap

- **A (chosen): a map overview in `tilemap`.**
- B: the game builds its minimap from a pixel buffer and its own colors: no engine change.

### Point 10 — command panel

- **A (chosen): `ui` gains an image button, tooltips, a gauge, a grid placement and shortcut keys.**
- B: the game draws its own panel with sprites and its own hit tests.

### Point 11 — music

- **A (chosen): a menu theme, a march, a battle layer, victory and defeat themes.**
- B: one loop in play, as the other games.

### Point 12 — computer player

- **A (chosen): easy, normal and hard,** by reaction time and attacks, never extra resources.
- B: one level.

### Point 13 — pages

- A: one page and one area for everything, its batches in sequence.
- **B (chosen): the engine parts on the pages of what they extend,** so that batches of different pages may run at the same time.
- Next ranks: **engine pages 1 to 4, the game 5 (chosen)**; or no rank, the owner choosing later.

## Consequences

- Positive consequences: the showcase gains a strategy game played against the computer, as a demo and over the network, on the desktop and by touch; the engine gains paths to areas, searches spread over steps, cost fields, group destinations, a neighbour grid, the auto-tiling of an area, a minimap, command panels and a hidden system cursor, each usable by any game.
- Costs / constraints: eight engine batches on four pages and seven game batches; two balances to tune (decision 2); a random map generator and its checks; the fog drawn by two layers auto-tiled every sight update; the game's own sound board (the shared `GameSounds` plays one effect a step); network play trusts each client to hide by its own fog.
- Impact on modules and APIs: new public types in `pathfinding` (a goal area, the search toward it and its result, a cost field), `traits` (a neighbour grid and new forms of three steering behaviors), `tilemap` (two operations of `TileMap`, a map overview), `ui` (an image button, a gauge, tooltips, shortcuts, the grid of a page), `platform-api` (the cursor capability) with its implementations in `platform-awt` and `platform-lwjgl` and its fake in the test JAR; `showcase` gains the package `bog` and, with batch 6 of the game, the modules `network` and `multiplayer`; `android/showcase` gains the activity and the assets. No module gains a dependency on a frontend; `traits` does not depend on `pathfinding`, `ui` not on `input-api`.
- Impact on tests and documentation (including Android/DEX compatibility): nine requirement rows and their traceability rows; the areas "Game AI", "Tile maps" and "Interface widgets" back to *In progress* until their new batches are merged, "Platforms" kept *In progress*, a new area "Real-time strategy" (*Specified*); the out-of-scope lines of `game-ai.md`, `pathfinding.md`, `ui-widgets.md` and `platform-lwjgl.md` that these decisions reverse point to their batches; a line in phase 6 of the roadmap; the game's sources at the shared level, compiled by the Android build from its first batch, its touch play run on the emulator.

## Validation

Accepted by the owner on 2026-12-08 in the session that wrote the feature page: point 1, B, with the spelling Goblins; point 2, B; point 3, B; point 4, the third option by default, the three offered in a menu option; point 5, A; point 6, B; point 7, B; point 8, A; point 9, A; point 10, A; point 11, A; point 12, A; point 13, B; the next ranks, engine pages 1 to 4 and the game 5; and the instruction on the asset script.
