# Feature: Bog and Bone, the real-time strategy showcase game

**Status: VALIDATED** (written on 2026-12-08 from the owner request of 2026-12-08, a real-time strategy game for the showcase; decided the same day by the owner's answers to `OQ-243`, points 1 to 13, and the asset instruction given during the round, recorded by [ADR-0272](../decisions/0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md), ACCEPTED, with `REQ-PATH-003` to `REQ-PATH-005`, `REQ-STD-021`, `REQ-MAP-016`, `REQ-MAP-017`, `REQ-UI-007`, `REQ-UI-008` and `REQ-PLATFORM-004` VALIDATED). The point numbers below are those of `OQ-243`. Every value the request leaves open is proposed here under the owner's delegation and recorded in ADR-0272; the pull request of each batch may tune a value with a test that shows why, and records it in its own ADR.

- Owner: project owner
- Roadmap phase: 6 (a game built on the public engine API, whatever it lacks added to the engine first; [`../roadmap.md`](../roadmap.md))
- Affected modules: `showcase` (package `bog`), `android/showcase`; batch 6 adds `network` and `multiplayer` to both. The engine changes are on the pages of what they extend (point 13 B): `pathfinding` and `traits` ([`game-ai.md`](game-ai.md) batches 7 to 9), `tilemap` ([`tile-map-extensions.md`](tile-map-extensions.md) batches 8 and 9), `ui` ([`ui-widgets.md`](ui-widgets.md) batches 7 and 8), `platform-api`, `platform-awt`, `platform-lwjgl` and `test-support` ([`platform-and-rendering.md`](platform-and-rendering.md) batch 9)
- Requirements: added for the engine: `REQ-PATH-003`, `REQ-PATH-004`, `REQ-PATH-005`, `REQ-STD-021`, `REQ-MAP-016`, `REQ-MAP-017`, `REQ-UI-007`, `REQ-UI-008`, `REQ-PLATFORM-004`; shown by the game: `REQ-DOC-001`, `REQ-DOC-006`, `REQ-MAP-004` to `REQ-MAP-008`, `REQ-MAP-013`, `REQ-PATH-002`, `REQ-STD-019`, `REQ-STD-020`, `REQ-FSM-001`, `REQ-ANIM-004`, `REQ-UI-001` to `REQ-UI-006`, `REQ-PART-001` to `REQ-PART-004`, `REQ-L10N-001` to `REQ-L10N-003`, `REQ-SAVE-001`, `REQ-AUDIO-006`, `REQ-AUDIO-012`, `REQ-ATLAS-001`, `REQ-MP-004`, `REQ-MP-009`, `REQ-MP-013`, `REQ-MP-014`, `REQ-NET-011`, `REQ-DET-001`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0272`](../decisions/0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md) (this feature); the shape of a showcase game: [`ADR-0183`](../decisions/0183-grim-hollow-the-hack-and-slash-showcase.md), [`ADR-0188`](../decisions/0188-grim-hollow-options-ranged-weapons-random-hollow-and-living-scenery.md) (its random map and its threads, decision 5), [`ADR-0184`](../decisions/0184-grim-hollow-on-android-touch-play.md) (touch play), [`ADR-0193`](../decisions/0193-save-data-batch-4-showcase-games-keep-their-settings.md) (settings), [`ADR-0204`](../decisions/0204-showcase-games-in-six-languages.md) decisions 1 to 6 (six languages), [`ADR-0225`](../decisions/0225-ui-widgets-batch-6-showcase-games-on-ui.md) decisions 3 to 7 (menus on `ui`); the engine used: [`ADR-0230`](../decisions/0230-game-ai-a-star-steering-and-state-machines.md) (A*, steering, state machines), [`ADR-0089`](../decisions/0089-tile-map-auto-tiling-destroy-and-tile-changed-listener.md) and [`ADR-0182`](../decisions/0182-several-tile-layers-of-a-tiled-map.md) (auto-tiling, several layers), [`ADR-0229`](../decisions/0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md) (animated tiles), [`ADR-0211`](../decisions/0211-particle-emitters-in-graphics.md) and [`ADR-0214`](../decisions/0214-particle-definition-files.md) (particles), [`ADR-0213`](../decisions/0213-audio-pan-pitch-positional-sounds-and-low-pass.md) (positional sounds), [`ADR-0228`](../decisions/0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md) (packed images), [`ADR-0038`](../decisions/0038-network-model-server-authority-snapshots-prediction.md) sections 3, 5 and 6, [`ADR-0039`](../decisions/0039-network-protocol-transport-sessions-and-defaults.md), [`ADR-0118`](../decisions/0118-multiplayer-input-frames-server-buffer-and-commands.md) and [`ADR-0130`](../decisions/0130-multiplayer-standard-codecs-host-and-world-epochs.md) (server authority, snapshots, commands, the host), [`ADR-0018`](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md) and [`ADR-0055`](../decisions/0055-cache-thread-check-opt-in-limit-and-development-reload.md) (threads)
- Open questions involved: `OQ-243` (resolved by ADR-0272)

## Objective

The showcase has five games, none of them a strategy game, none played over a network. The owner asked for a sixth: a real-time strategy game in the vein of the classic fantasy strategy games of the mid-1990s, taking nothing from any existing game. Two factions, Goblins and Skeletons, fight over a marsh: workers cut wood, mine gold and build, barracks train soldiers, and the side that loses every building and every worker loses. The player plays against the computer, watches the computer play against itself, or plays against another player over the network, with the mouse and the keyboard on the desktop or by touch on Android.

The game is built on the public engine API only (`AGENTS.md` section 8). What the engine lacks is added to the engine first, on the page of the module it extends, before the first game batch that uses it: goal areas, partial paths, a search budget, cost fields and group destinations in `pathfinding`, a neighbour grid for the steering in `traits`, the auto-tiling of an area and a map overview in `tilemap`, image buttons, tooltips, shortcut keys, gauges and a grid placement in `ui`, and a hidden system cursor in the desktop platforms.

## Out of scope

Saving a match in progress; more than two players (no teams, no third side); a campaign, scripted missions or briefings; a map editor (the maps are written by the asset script, or made from a seed); replays; upgrades and research, spells, heroes, naval and flying units, walls and towers, a market (beyond the request); a gamepad in play (the menus take one, point 6); the mouse wheel and the mouse drag of the camera by the middle button (the input reads no wheel, [`input.md`](input.md)); hiding the units out of sight from a network client (each client receives every unit and hides by its own fog: no protection against a modified client); host migration, reconnection and a match against the computer over the network (ADR-0038); joining by address on Android without a hardware keyboard (the on-screen keyboard is out of scope of [`input.md`](input.md)); typing a chat line on Android without a hardware keyboard; a dedicated server.

## The request and what serves it

Each item of the request of 2026-12-08, with the engine types that serve it as they are and the batch that adds what is missing. The game batches are those of this page (G1 to G7, "Batches" below); the engine batches are on their own pages.

| Item of the request | Served by the engine as it is | Added by |
|---|---|---|
| A real-time strategy game for `lionengine-showcase`, nothing taken from an existing game | `ShowcaseGame`, `DesktopLauncher`, `GameIcon`, the shared menu helpers | G1: package `bog`, launcher `BogAndBone`, the asset script, every asset drawn and synthesized by it |
| Dark fantasy, two factions, Goblins and Skeletons | sheets by pose and side (`SheetGroup`), team colors baked once from templates (`ColorMapping`, `TeamColorExample`) | G1 (the units and the town halls of both factions), G2 (the other buildings) |
| A worker per faction: cuts wood, mines gold, carries both home, builds | A* (`GridPathFinder`, `CostGrid`), steering (`Steering`), state machines (`StateMachine`), tile changes (`TileMap.destroy`, `AutoTileRules`, `TileChangedListener`) | game-ai batch 7 (a tree, the mine and a site reached from a free side), game-ai batch 8 (the way home from every town hall in one field); G2 (gathering, carrying, building) |
| A soldier for close combat and one for distant combat | the steering, the state machines, `AnimationStates` | G4 (combat, projectiles) |
| No limit on the number of units selected | | G1 (selection) |
| A town hall (receives the resources, trains workers), a farm (food), barracks (soldiers for gold and wood) | | G2 |
| Gold, wood and food; a neutral gold mine | | G2 |
| A tile map with forests (each tree is wood), water and mountains | several Tiled layers (`TiledMapLoader.loadLayers`), the collision of the tiles, cached chunks (`TileMapChunks`) | tile-map-extensions batch 8 (a layer auto-tiled at load and after a map built in code); G1 (maps, random map), G2 (the wood of each tree, felling) |
| Animated tiles (the water) | `Tileset.setAnimation`, `TileMap.update`, the chunks drawing animated cells | G1 |
| Correct borders between trees, ground and water | `AutoTileRules`, `TileMap.destroy` (the 8 neighbours of a felled tree) | tile-map-extensions batch 8 (a whole layer or an area auto-tiled, a cell placed with its neighbours); G1 |
| A* paths with group movement | `GridPathFinder`, `Steering.follow`, `Steering.separate` | game-ai batches 7 (goal areas, closest reachable cell, budget per step), 8 (cost fields from several sources, group destinations, an example of a group moved with the steering), 9 (a neighbour grid for the separation of many units); G1 |
| A good-looking heads-up display with a minimap and the resources | `ui` (`UiScreen`, `Page`, `Button`, `Label`, `NineSlice`), `BitmapFont`, `Shapes` | ui-widgets batches 7 (image buttons, tooltips, shortcut keys) and 8 (gauges, grid placement), tile-map-extensions batch 9 (the map overview); G2 (the resources bar), G3 (the panel and the minimap) |
| Ambient music, slightly dark battle style | streamed OGG (`LongSound`), fades of a sound and of the mixer groups | G1 (menu theme, march), G4 (the battle layer, victory and defeat themes) |
| Sound effects: interactions, orders, resources collected, construction, attacks, buildings | short sounds and their variants, positional sounds (ADR-0213) | G1, G2, G4, G6 (the sounds of each) |
| Particles where they fit | particle emitters and their definition files (ADR-0211, ADR-0214) | G2 (wood chips, gold glints, dust, falling leaves), G4 (blood, bone shards, fire, smoke, debris) |
| A menu with the standard options of the other showcase games, in their six languages | `ui` menus, `MenuUi`, `MenuSteps`, `GameStrings`, `Language`, settings (ADR-0193, ADR-0204, ADR-0225) | G1 (the menu, its options and their texts); each later batch its own texts in the six files |
| A player against the computer | | G5 (three levels, point 12) |
| The computer against itself (a demo) | the camera follow (`CameraFollow`) | G5 |
| A player against a player over the network | `Host`, `NetworkClient`, `ServerWorld`, `ClientWorld`, `Discovery`, RELIABLE game messages (`OrdersExample`), `TraitCodec`, player properties with a validator, chat | G6 |
| Whatever the engine lacks is added to the engine first | | the engine batches above, each merged before the first game batch that uses it |
| Fog (answer to point 4) | | G4 (tile layers of a fog tileset, auto-tiled by tile-map-extensions batch 8) |
| Touch play on Android (answer to point 6) | touch pointers, `UiScreen` by a finger, the Android activity of the showcase | G7 |
| The cursor of the game (answer to point 8) | | platform-and-rendering batch 9 (the system cursor hidden on request); G1 (the cursor drawn) |

## Expected behavior

### Engine changes (points 7 to 10 and 13)

Their rules, defaults, examples and acceptance are on their own pages, so that the engine batches of different pages may run at the same time (point 13 B); the game uses them as follows.

- [`game-ai.md`](game-ai.md), "Paths for many units": batch 7 (`REQ-PATH-003`): a search toward a goal area (the cells of a rectangle, or the free cells beside it: a building, the mine, a tree), the closest reachable cell when the goal cannot be reached, and a budget of expanded cells per call, the search continued at the next call; batch 8 (`REQ-PATH-004`, `REQ-PATH-005`): a cost field from several goal areas (every cell's cost and next cell toward the nearest source: the way home of every worker from every town hall) and the destinations of a group around a target; batch 9 (`REQ-STD-021`): a neighbour grid, so that the separation of the steering reads the nearby units only, with the same result as over the whole query.
- [`tile-map-extensions.md`](tile-map-extensions.md), "Auto-tiling of an area" and "Map overview": batch 8 (`REQ-MAP-016`): a whole layer or an area auto-tiled by the rules of its tileset (a map loaded or built in code, the fog), and a cell placed with its neighbours re-evaluated (the reverse of `destroy`); batch 9 (`REQ-MAP-017`): an overview of the layers of a map, one pixel per cell, kept up to date through the tile changes by replacing its texture, drawn at a whole scale, a point of it turned into a cell (the minimap).
- [`ui-widgets.md`](ui-widgets.md), "Command panels": batch 7 (`REQ-UI-007`): an image button (an icon, a key hint, the disabled look), the tooltip of a widget, a widget activated by a shortcut code the game gives; batch 8 (`REQ-UI-008`): a gauge and the placement of a page in a grid.
- [`platform-and-rendering.md`](platform-and-rendering.md), "System cursor": batch 9 (`REQ-PLATFORM-004`): the desktop platforms hide the system cursor over the window on request (point 8 A, superseding in part ADR-0129 decision 4); the game draws its own.

### Rules of the game batches

- **Engine API only.** A game batch uses only merged engine API (`AGENTS.md` section 8). A gap found during a game batch stops that part: it becomes an engine batch first, on the page of its module, and the game batch resumes after its merge.
- **One path for every change.** Every change to the world is an order (below) applied at a step, the same path for the player, the computer and a distant player. The rules run where the world is the reference (the local match, or the server in network play); the view (selection, panel, minimap, cursor, sounds, particles, fog drawing) only reads the world: the traits that batch 6 replicates and the events of the step. So batch 6 adds a transport, not a rewrite. The view never reads the private state of the rules (paths, minds, the timers of a stroke).
- **Headless and tested.** The rules run without a platform and are tested as Grim Hollow's are; the whole game runs headless in its tests with its menus.
- **Shared level.** The sources stay at the shared level (Java 21, API 26 with desugaring: records, `switch` expressions, `List.of`), compiled by the Android build.
- **Texts.** Every text a player sees is in the six strings files in the same change (`AGENTS.md` section 8, ADR-0204).
- **Assets.** Every asset comes from one script, `lionengine-showcase/src/assets/generate-bog-assets.py`, created by batch 1 and extended by each later batch with what it needs ("Assets" below).

### Identity (points 1 and 2)

- **Name.** Bog and Bone (point 1 B), sub-package `bog`, desktop launcher `BogAndBone` (public, beside `GrimHollow`), the Android activity `BogAndBoneAndroid` (batch 7), the settings folder `bog`, the game id of the network `showcase:bog`. The name stays in English in every language (ADR-0204 decision 2): `BOG AND BONE`.
- **Theme.** A drowned marsh at dusk between a goblin bog town and a skeleton barrow: peat browns, olive and moss greens, black water, grey stone, bone white; the team colors are the only bright colors. Nothing is taken from any existing game: names, characters, art, music, maps and look are made for the showcase.
- **Factions.** Goblins (the usual spelling, answer to point 1) and Skeletons, their names translated in each language by the batch that writes them. Light asymmetries (point 2 B): goblins are cheaper, faster and frailer; skeletons slower and tougher; the values are in "Units and buildings". Each faction has its own look, its own voices and its own names.
- **Sides.** A match has two sides, `1` and `2`, by slot: side 1 crimson (`0xB02424`), side 2 azure (`0x3070C8`), the team color of every unit, building and minimap mark of the side. Both sides may take the same faction: the colors tell them apart.

### Names (point 2 B)

The English names; each batch writes them in the six strings files with their translations, under `faction.*`, `unit.*` and `building.*` (ADR-0204 decision 4).

| Role | Goblins | Skeletons |
|---|---|---|
| Worker | Goblin digger | Bone thrall |
| Close combat | Goblin raider (a cleaver) | Skeleton guard (a sword and a shield) |
| Distant combat | Goblin slinger (a sling) | Skeleton archer (a bow) |
| Town hall | Great hut | Crypt |
| Farm | Mushroom farm | Graveyard |
| Barracks | War camp | Bone keep |

### World, steps and orders

- **World.** A match is an ECS `World` created for each match (`Match`, the rules): units, buildings, mines and projectiles are objects with `Transformable`, and units also `Movable`, `Collidable` and `Steerer`; the game traits `Unit` (kind, side, health, pose, facing, carried resource and amount, the current action and its progress), `Building` (kind, side, health, construction progress, training queue and progress, rally point), `Mine` (gold left, workers inside) and `Shot` (projectile: kind, side, target, damage). The sides (`Side`: faction, gold, wood, food used and provided, the counts of the statistics, defeated) are game state, an object of their own in network play. One cell is one meter, Y up (ADR-0013), 16 pixels per meter.
- **Step.** The fixed step of the showcase, 60 steps a second. Order of the systems in a step: the orders received are applied (slot 500); the computer players think (slot 600: their orders join the queue, applied at the next step, as a distant player's); the minds of the units (slot 1100, one `StateMachine` shared by every unit, a `StateTrack` per unit: idle, move, gather, carry, build, attack, dead); the paths of the queue with their budget (slot 1200); the steering (slot 1500); the movement (slot 3000); the collision of the units with the blocked cells (slot 4000, `CollisionSystem`); the combat (slot 4500: blows that land, shots that fly and hit); the economy (slot 4600: strokes, construction, training); the sight of each side every 6 steps (slot 4700); the end of the match (slot 4800), the slots of ADR-0034. The events of the step (what the view hears and shows) are collected in a reusable list.
- **Orders.** An order names its side and is checked when applied: the units or the building it names must be alive and the side's, the kind must be one the faction has, the cell inside the map; a refused order changes nothing and adds a refusal event for its side (a sound, a message). Orders: `MOVE` (units, point), `ATTACK` (units, target object), `ATTACK_MOVE` (units, point; optional convenience), `GATHER` (workers, a tree cell or a mine), `RETURN` (workers carrying), `BUILD` (workers, kind, bottom-left cell of the footprint), `CANCEL_BUILD` (site), `TRAIN` (building, kind), `CANCEL_TRAIN` (building, slot of the queue), `STOP` (units), `RALLY` (building, point; optional convenience), `SURRENDER` (side). Orders of one step are applied in the order they were received.
- **Determinism.** The rules depend on the seed of the match (the world's `RandomSource`), the orders and the steps they are applied at, never on the wall clock: the same seed and orders give the same match (tested by two runs of a demo, batch 5). The view has its own random source (particles, sound variants), so that the rules are the same with or without a view.

### Map and layers (points 3 and 5)

- **Size.** Every map is 64 by 64 cells of 16 pixels (1,024 by 1,024 pixels). Three maps (point 3 B): `MIRE CROSSING` and `TWIN BARROWS`, written by the asset script as Tiled maps (`levels/crossing.tmj`, `levels/barrows.tmj`), and a random map made from a seed (`RANDOM`, below). Every map is fair by symmetry: the cell `(x, y)` mirrors the cell `(63 - x, 63 - y)` (a half turn), each side's start being the mirror of the other's.
- **Layers.** Four tile layers loaded by `TiledMapLoader.loadLayers`, each with its own tileset (a `.tsj` file and its image): `ground` (grass, mud, peat and moss, in variants; stumps and rubble since batches 2 and 4: always full, never auto-tiled), `water` (animated, solid), `mountains` (rocks and crags, solid) and `forest` (one tree per cell, solid). A cell holds at most one of water, mountains and forest. The fog adds two layers built in code, `shroud` and `veil` (batch 4). The tilesets of `water`, `mountains`, `forest`, `shroud` and `veil` are auto-tiled: a set of 47 shapes (the shape of a filled cell from its 8 neighbours, the corners counted only beside two filled sides), with a rules file per tileset (`levels/<name>.autotile`, the format `lionengine.autotile`, ADR-0032) written by the script for the 256 masks. The border of a filled cell is drawn inside it, over the ground, so a forest edge, a shore or the foot of a crag joins the ground; a forest beside water shows a thin strip of ground between them.
- **Water.** Each of the 47 shapes of water has 4 frames of 0.25 s (`Tileset.setAnimation`, from the Tiled tileset), so the shores move with the water; 188 tiles.
- **Auto-tiling at load.** The script writes the maps with their auto-tiled tiles (they look right in Tiled), from the same rules files; the game auto-tiles each layer once more at load (tile-map-extensions batch 8), which changes nothing on a drawn map: a test checks it. A map built in code (the random map) is auto-tiled the same way.
- **Objects.** An object layer `objects`: two `start` objects (property `side`: 1 or 2; the bottom-left cell of the town hall of that side), and the `mine` objects (property `gold`; the bottom-left cell of its 3 by 3 footprint). Each start has a mine 7 to 10 cells from its town hall and a forest of at least 60 trees within 12 cells; each map has a pair of richer mines in its middle.
- **Mire Crossing.** The starts in the bottom-left and the top-right corners; a black river from the top-left to the bottom-right with three fords of ground (the middle one 4 cells wide, the two others 2), forests along both banks, crags in the two other corners, the two middle mines on either side of the middle ford.
- **Twin Barrows.** The starts at the left and the right edges, in the middle of their height; two ridges of crags from the top and the bottom edges toward the middle, leaving a pass 5 cells wide in the middle and a pass 3 cells wide near each edge; lakes and forests in the four quarters; the middle mines in the pass, one north and one south of it.
- **Passability.** The rules keep a grid (`Ground`, the game's `CostGrid` and `ShapeQuery`): a cell is blocked by water, mountains, a tree, a building or a site footprint, or a mine footprint; every free cell costs `1` (the same cost everywhere: the A* path is the shortest one). The units are pushed out of the blocked cells by the collision (their circle against the solid boxes of `Ground`), and never block each other (a soft separation, below).

### Random map (point 3 B)

- **Seed.** The option `MAP` `RANDOM` makes a map from a seed: the clock at the start of a match against the computer or of a demo, the host's choice in network play (sent to the other player, who makes the same map). The same seed gives the same map on every platform.
- **Generation** (`Marsh`, over a grid plan as Grim Hollow's `Plan`). The bottom half (rows 0 to 31) is made, then mirrored by the half turn. The start of side 1 is placed in the bottom-left quarter at 6 to 10 cells from each edge; a clearing of 11 by 11 cells around it stays ground. Then, in order, each with the random source of the seed: 2 to 4 lakes (blobs of 12 to 40 cells grown from a seed cell), 2 or 3 ridges of crags (random walks of 8 to 20 steps, 2 cells wide), 4 to 7 forests (blobs of 20 to 80 cells), at least one of 60 trees or more within 12 cells of the start, then the mine of the start 7 to 10 cells from its town hall, and one middle mine in the bottom half within 6 cells of the middle row, so that its mirror is the other. A clearing of 7 by 7 cells is kept around each mine.
- **Checks.** On the mirrored map: the two starts reach each other; every mine has a free cell beside it reached from both starts; every forest of 60 trees or more within 12 cells of a start has a tree with a free side reached from that start; no free cell is out of reach of both starts (a pocket is filled with crags). A map that fails is made again from the next seed (`seed + 1`), at most 20 times; after that (never seen in the tests) the match takes Mire Crossing and the log says why.
- **Layers.** The random map is written into a set of layers created once with the assets (threads, below), then auto-tiled (tile-map-extensions batch 8).

### Units and buildings (point 2 B)

Values proposed under the owner's delegation, recorded in ADR-0272; the raider's health (90) and the slinger's range (4.5) tuned by the balance test of batch 4 ([ADR-0286](../decisions/0286-bog-and-bone-batch-4-combat-fog-and-the-end-of-a-match.md) decision 1). Speeds in m/s (cells a second), times in seconds, ranges in meters between centers (to the nearest point of a footprint for a building). Each unit costs one food. Batch 4 checks the balance (below) and may tune the values within 15 % with that test; any other change is a new decision.

| Unit | Gold | Wood | Train (s) | Health | Armor | Damage | Attack time (s) | Range (m) | Speed (m/s) | Sight (cells) |
|---|---|---|---|---|---|---|---|---|---|---|
| Goblin digger | 40 | 0 | 8 | 30 | 0 | 3 | 1.0 | 0.9 | 1.85 | 4 |
| Bone thrall | 50 | 0 | 10 | 40 | 0 | 3 | 1.0 | 0.9 | 1.6 | 4 |
| Goblin raider | 65 | 15 | 13 | 85 | 1 | 9 | 1.0 | 0.9 | 1.6 | 5 |
| Skeleton guard | 80 | 20 | 16 | 120 | 2 | 10 | 1.2 | 0.9 | 1.3 | 5 |
| Goblin slinger | 55 | 30 | 15 | 50 | 0 | 7 | 1.3 | 4.85 | 1.6 | 6 |
| Skeleton archer | 70 | 40 | 18 | 70 | 1 | 8 | 1.5 | 5.0 | 1.3 | 6 |

| Building | Footprint (cells) | Gold | Wood | Build (s) | Health | Armor | Food | Sight (cells) | Trains |
|---|---|---|---|---|---|---|---|---|---|
| Great hut (goblin town hall) | 3 by 3 | 340 | 170 | 50 | 1,000 | 2 | +5 | 6 | digger |
| Crypt (skeleton town hall) | 3 by 3 | 400 | 200 | 60 | 1,200 | 3 | +5 | 6 | thrall |
| Mushroom farm | 2 by 2 | 85 | 35 | 20 | 320 | 1 | +4 | 3 | |
| Graveyard | 2 by 2 | 100 | 40 | 25 | 400 | 2 | +4 | 3 | |
| War camp (goblin barracks) | 3 by 3 | 170 | 125 | 38 | 720 | 2 | | 4 | raider, slinger |
| Bone keep (skeleton barracks) | 3 by 3 | 200 | 150 | 45 | 900 | 3 | | 4 | guard, archer |
| Gold mine (neutral) | 3 by 3 | | | | | | | | |

- **Bodies.** A unit is a circle of radius 0.3 m for the collision with the blocked cells, selected by a click within 0.45 m of its center (10 pixels on a finger, batch 7), and drawn from a 24 by 24 pixel frame whose feet are at its position.
- **Start.** Each side starts with its town hall complete at its start, 4 workers on the free cells below it, 500 gold and 300 wood: food 4 of 5.
- **Food.** Provided: 5 per complete town hall and 4 per complete farm, at most 80 (`FOOD_CAP`). Used: the units alive plus the unit at the head of each training queue once its training has started. A training does not start while the food used plus one exceeds the food provided.
- **Mines.** 4,000 gold in the mine of each start, 6,000 in each middle mine.
- **Trees.** 40 wood in each tree.
- **Damage.** A blow or a shot takes `max(1, damage - armor)` health, the same rule for the buildings.

### Economy (batch 2)

- **Wood.** A worker ordered to a tree walks to a free cell beside it (a goal area of one cell reached from beside, game-ai batch 7), faces it and strikes once every 0.6 s, each stroke moving one wood from the tree to the worker; with 10 wood it carries them home. A felled tree (wood `0`) is destroyed in the `forest` layer (`TileMap.destroy`: its 8 neighbours take their new shapes), leaves a stump in the `ground` layer and opens its cell; a worker still striking it carries what it has, or looks for another tree. The wood of each tree is kept by the game, an array of the cells (`Woods`).
- **Gold.** A worker ordered to a mine walks to a free cell beside its footprint, goes in (hidden, out of the selection, no limit on the workers inside), comes out 2.0 s later with 10 gold (what is left when less), on the free cell of the ring of the mine nearest to its way home, and carries them home. A mine with no gold left caves in: drawn caved, the workers inside come out with nothing, the side's message `THE MINE IS EXHAUSTED` when it had workers there; the caved mine keeps its footprint.
- **Home.** A carrying worker goes home along the field of its side (game-ai batch 8): the cost to the nearest complete town hall of the side from every cell, its sources the town halls reached from beside, computed again when a town hall is completed or destroyed or when the passability changed (at most once a step, when a worker needs it). Beside a town hall it drops its load at once (the side gains it, a sound at the hall) and goes back: to the same tree while it has wood, else to the nearest tree with wood (a second field per side, its sources the trees with wood reached from beside, computed again when a tree is felled), or to the same mine while it has gold. A worker given `RETURN` goes home with what it carries, then waits.
- **Construction.** The order `BUILD` is accepted when the side can pay and the footprint is buildable: every cell inside the map, free ground (no water, mountains or tree), no building, site or mine footprint, no cell within 1 cell of a mine footprint, every cell explored by the side when the fog is on. The cost is taken at the order. The worker walks to a free cell beside the footprint; there, the side's own units standing on it are sent out to the nearest free cells around it, and the site starts as soon as no unit stands on it (an enemy unit there makes it wait; after 10 s of waiting the order is cancelled, the cost given back, the message `SOMETHING IS IN THE WAY`). A site blocks its footprint, has 10 % of the building's health at its start and gains health with its progress; every worker ordered to it adds its work (two workers build twice as fast), standing beside it and striking every 0.8 s. A complete building provides its food and sight; the workers wait beside it. `CANCEL_BUILD` removes a site and gives back 75 % of its cost; a site destroyed gives nothing back.
- **Training.** `TRAIN` puts a unit at the end of the queue of a complete building of the side that trains it (at most 5), the cost taken at the order (`NOT ENOUGH GOLD`, `NOT ENOUGH WOOD` otherwise). The head of the queue progresses while the food allows it (`NOT ENOUGH FOOD` told once when it waits); the unit comes out on the free cell beside the footprint nearest to the rally point (the cell below the building's middle by default) and walks to the rally point when one is set. `CANCEL_TRAIN` removes a unit of the queue and gives its whole cost back.

### Selection (batch 1)

The selection is the view's: it changes nothing in the world and gives no order by itself.

- **Mouse.** A left click selects the unit under the pointer (its own or another side's, a mine), or a building; a drag of more than 4 pixels draws a box and selects the side's own units in it, or, when none, the first own building in it. `SHIFT` with a click or a box adds to the selection, or removes a unit already in it. A double click on an own unit (two clicks within 0.35 s and 4 pixels) selects every own unit of its kind in view. No limit on the number of units selected (the request). A building is selected alone. An enemy unit or building, or a mine, is selected alone and shown, never commanded.
- **Groups (optional convenience).** `CTRL` and a digit `1` to `9` keeps the selection as a group of that digit; the digit selects it again, and twice within 0.4 s centers the view on it.
- **Shown.** An ellipse under each selected unit and around each selected building (green for the player's own, red for another side's, yellow for a mine), and a health bar over each selected or hovered one (16 by 2 pixels, green above 50 %, yellow above 25 %, red below). A unit that dies or a worker that enters a mine leaves the selection.

### Orders by the player (batch 1, completed by each batch)

- **Right click.** With own units selected, the right button gives the order of what is under the pointer: the ground, `MOVE`; another side's unit or building, `ATTACK` (workers attack too when ordered); a tree with wood, `GATHER` (workers; others `MOVE`); a mine, `GATHER` (workers); an own town hall, `RETURN` (carrying workers); an own site, help it (workers). With an own building selected that trains, the right button sets its rally point (optional convenience).
- **Targeting.** A command of the panel (`MOVE`, `ATTACK`, `ATTACK_MOVE`, `GATHER`, the buildings to build) enters a targeting mode with its cursor: the next left click gives the order (a building to build shows its footprint under the pointer, green where it can be built, red where not); a right click or `ESC` leaves the mode.
- **Keys.** The arrow keys scroll the view (rebindable); the command keys of the panel ("Panel", batch 3; before it, batches 1 and 2 give the same orders through the same keys, without buttons); `ESC` leaves a targeting mode, else empties the selection, else opens the pause page; `P` pauses (rebindable; not in network play).

### Movement and group moves (batch 1)

- **Destinations.** An order to move `n` units to a point takes `n` destinations around the cell of the point (game-ai batch 8, the free cells nearest the target by their cost from it): each unit, from the nearest to the target to the farthest, takes the free destination nearest to itself; ties by the object id. When the cell cannot be reached, the destinations are taken around the closest reachable cell (game-ai batch 7). A single unit goes to the point itself.
- **Paths.** Each unit asks for an A* path to its destination (eight moves, no corner cut). The requests wait in one queue; each step the searches share a budget of 3,000 expanded cells, the first request continued at the next step when the budget runs out (game-ai batch 7). A unit waits in place for its path (at most a few steps).
- **Following.** A path becomes world points (the middle of each cell, the destination point last); the unit follows them (`Steering.follow`, reach radius 0.5 m, slowing radius 1.0 m, weight 1) and keeps apart from the units of its side and of the other within 0.8 m (`Steering.separate` over the neighbour grid of game-ai batch 9, weight 1.2); the maximum acceleration of its `Steerer` is 12 m/s². A unit has arrived within 0.25 m of its destination, or when it stayed under 0.1 m/s for 1 s within 2 m of it (a crowd at its target).
- **Changes on the way.** When the next cell of a path has become blocked (a site, a building), the unit asks for a new path from where it is.

### Combat (batch 4)

- **Blows and shots.** A unit attacks a target within its range: the blow lands at 40 % of its attack time, if the target is still within its range plus 0.3 m; a shot leaves at 40 % of it and flies to the target (it follows a moving target and always hits it if it lives: an arrow at 8 m/s, a sling stone at 9 m/s; at a target that died, it falls where the target was). The next attack starts when the attack time is over.
- **Targets.** A soldier that is idle, or that arrived, attacks the nearest enemy it sees within its sight: units before buildings, ties by the object id; a unit attacked while idle answers its attacker (a worker too, unless it is working). A unit ordered to `MOVE` ignores the enemies until it arrives; `ATTACK_MOVE` fights what it meets on the way and goes on. A unit chases its target up to twice its sight from where the chase started, then goes back.
- **Death.** A unit at `0` health dies: its death animation, a body for 8 s, then nothing; a building at `0` health falls: a rubble of its footprint in the `ground` layer, its cells free again, its training queue lost. A site destroyed falls the same way.
- **Balance.** A test of batch 4 pits equal amounts of gold and wood of soldiers of the two factions (melee against melee, distant against distant, a mix of 60 % melee against the same mix) in 100 seeded skirmishes each, in an open field: each faction wins between 40 % and 60 % of each set. The values of "Units and buildings" are tuned until it does.

### Fog (point 4 C, option)

- **Option.** `FOG`: `OFF` (the whole map is seen), `EXPLORED` (unexplored cells are black until a unit of the side has seen them; then everything there is shown) and `FULL` (the same, plus a veil over the explored cells no unit sees now, and no unit of another side shown there), `FULL` by default (point 4 C). The demo plays with the fog `OFF`.
- **Sight.** Every 6 steps, each side's visible cells are those within the sight radius (a disc of cells whose center is within the radius) of one of its units or complete buildings (a site sees 2 cells); a cell seen is explored for the rest of the match. A worker inside a mine sees nothing.
- **Drawn.** Two tile layers of 64 by 64 cells over the world: `shroud` (black, its tiles opaque) is filled at the start and each newly explored cell is destroyed in it (`TileMap.destroy`, its neighbours taking their soft edges); `veil` (black at half opacity) is written every sight update with the visible cells cleared and the others filled, the changed area then auto-tiled (tile-map-extensions batch 8). With `EXPLORED`, the veil stays empty; with `OFF`, neither is drawn.
- **Rules.** A side's orders may target only what it sees (an enemy unit) or has explored (a building, a mine, a tree, a cell to build); buildings of another side once seen stay drawn under the veil as they are now; units of another side are not drawn under the veil. The computer player reads only what its side sees and has explored, as the player; both sides know the other's start (marked on the minimap from the start).

### End of a match (batch 4)

- A side that has no building or site left and no worker left is defeated: its remaining units die. The other side wins: `VICTORY` or `DEFEAT` for the player, the name of the winning faction in a demo; both in the same step: `DRAW`. `SURRENDER` (the pause page) defeats the side at once.
- The banner and the statistics of the match: its time, units trained, units lost, enemies slain, buildings built, buildings lost, gold and wood gathered, for both sides; any key, click or touch after 3 s goes back to the menu (the next match after 10 s in a demo).

### Computer player (point 12 A, batch 5)

- **Same rules.** The computer gives orders through the same queue as the player, reads only what its side sees and has explored, never gets a resource the rules do not give (point 12 A). Its decisions use the random source of the match, so the same seed gives the same game.
- **Levels.** `EASY`, `NORMAL` (default) and `HARD`, the option `COMPUTER` of the menu:

| Value | Easy | Normal | Hard |
|---|---|---|---|
| Time between two decisions | 2.0 s | 1.0 s | 0.5 s |
| Workers kept | 8 | 12 | 16 |
| Barracks at most | 1 | 2 | 3 |
| First attack: army size, not before | 4 soldiers, 8:00 | 6 soldiers, 5:30 | 8 soldiers, 4:00 |
| Next attacks: every, army grown by | 3:00, +2 | 2:30, +3 | 2:00, +4 |
| A second town hall near a middle mine | no | when its mine has less than 1,000 gold | when its mine has less than 1,500 gold |

- **Play.** Its phases are a `StateMachine` (opening, growing, massing, attacking, defending). It trains workers until it keeps its count, sends 60 % of its idle workers to gold and 40 % to wood (by count, rounded down for wood), builds a farm when its free food is 2 or less and none is under construction, its first barracks once it has 6 workers, its other barracks when it can pay them and keep 100 gold, and trains soldiers, 60 % melee and 40 % distant, at most 2 waiting in each queue. It places a building on the first buildable footprint met on squares of cells around its first town hall from 4 to 12 cells away, each square walked from its bottom-left cell counter-clockwise, keeping one free cell around the footprint so that its workers are never walled in. An attack sends all its idle soldiers with `ATTACK_MOVE` to the nearest building of the other side it has seen, else to the other start. When one of its buildings or workers is attacked by an enemy it sees, every soldier within 20 cells that is not in an attack goes there, for 15 s after the last blow. Without a town hall, it builds one when it has a worker and the cost.

### Demo (batch 5)

- `DEMO` in the menu: both sides computer players of the level of the option `COMPUTER`, each faction drawn at random, the map drawn at random among the three, the fog `OFF`. The top bar shows the resources of both sides; there is no panel command.
- **Camera.** Once a second the camera chooses its point: the mean position of the blows and shots of the last 2 s, if any; else the middle of the larger army. It moves there (`CameraFollow` on that point, time constant 0.5 s), changing its point only when the new one is more than 8 m away and 6 s have passed since its last change.
- Any key, click or touch goes back to the menu; a match over starts the next after 10 s.

### Network play (batch 6)

- **Menu.** `NETWORK` opens a page with `HOST`, `JOIN`, `JOIN BY ADDRESS` (with a keyboard), `NAME` (typed with the typed text stream, at most 12 characters of the font, `PLAYER` by default, kept in the settings) and `BACK`.
- **Host.** `HOST` creates a `Host` (the server and the host player's own client in one process, ADR-0130; `ServerConfig` with the game id `showcase:bog`, the game's version, at most 2 players, on `UdpTransport.DEFAULT_PORT`) that answers `Discovery` on the local network, and shows its addresses and port. `JOIN` lists the games found on the local network (refreshed every 2 s); `JOIN BY ADDRESS` takes `host` or `host:port`. A content hash that differs refuses the join with its message.
- **Lobby.** A page with the two players (name, faction, ready), the map and the fog: each player chooses its own faction and its ready flag (player properties `faction` and `ready`, checked by a `PropertyValidator` on the server); the host chooses the map (and draws the seed of a random map) and the fog, sent to the other as a RELIABLE `bog:setup` message at each change; `START` is the host's, enabled when both are ready; the slot gives the side (the host side 1). A chat line (below).
- **Start.** The server sends `bog:start` (map, seed, fog, the faction of each side, the tick of the start: the current tick plus 30) and both enter the match at that tick.
- **Match.** The server runs the rules (the `Match` of the host, ADR-0038 section 2). The units, buildings, mines, shots and the two sides are replicated objects (`bog:unit`, `bog:building`, `bog:mine`, `bog:shot`, `bog:side`), each with the standard codec of the position (interpolated) and a game `TraitCodec` (the fields the view reads: kind, side, health, pose, facing, carried amount, progress, queue, gold left, the resources and food of a side, defeated). Every unit is a proxy shown 0.1 s behind the server; no prediction (ADR-0038 section 5). Messages: `bog:order` (RELIABLE, client to server: every order of a player, the host's own included, applied by the server in the step it is received, ADR-0038 section 6), `bog:tile` (RELIABLE, server to clients: a tree felled, a stump, a rubble, sent from the `TileChangedListener` of the server's layers; the client applies the same change, `destroy` keeping its borders), `bog:events` (UNRELIABLE, server to clients: the events of a step with their places, for the sounds and the particles; a lost one is not heard). The view of each player, the host's included, reads its client world, the same view as against the computer; the fog and the selection are each player's own.
- **Chat.** `ENTER` opens a line typed with the typed text stream (at most 60 characters), `ENTER` sends it (`ClientChat`), `ESC` drops it; the last 4 lines are shown 8 s at the bottom of the view, in the lobby and in play.
- **No pause.** `P` does nothing; the pause page does not stop the match (`SURRENDER`, `LEAVE`, `RESUME`). A player who leaves or is disconnected loses: the other sees `YOUR OPPONENT LEFT` and wins. Desktop and Android play together.
- **Modules.** The showcase POM, [`../architecture/modules.md`](../architecture/modules.md) and `gameModules` of `android/showcase/build.gradle.kts` gain `network` and `multiplayer`.

### Touch play on Android (point 6 B, batch 7)

- **Activity.** `BogAndBoneAndroid` in `android/showcase`, as `GrimHollowAndroid`; the folder `bog` in `showcaseAssets`; the menus by a finger, the back key as `back`, a gamepad in the menus.
- **Gestures** (decided at the release, as Grim Hollow's `TouchGesture`). A tap on an own unit selects it (the nearest own unit within 10 pixels of the finger); a tap elsewhere with own units selected gives the order of a right click there; a double tap on an own unit selects its kind in view; a finger held 0.4 s without moving more than 6 pixels, then moved, draws a selection box; a finger moved more than 6 pixels before 0.4 s drags the view; a tap or a drag on the minimap moves the view; the panel by taps, a press held 0.5 s on a button shows its tooltip and its release activates nothing (ui-widgets batch 7). `ATTACK_MOVE` and the buildings by the panel, then a tap.
- **Display.** The frame of 640 by 360 scaled by whole multiples; no cursor drawn (the platform has none). Network play by the list of the local network; `JOIN BY ADDRESS`, `NAME` and the chat only with a hardware keyboard.

### Presentation and camera (point 5 A)

- **Frame.** Logical frame of 640 by 360 pixels, scaled by whole multiples (`INTEGER`), tiles of 16 pixels. The top bar is the band `y` 0 to 11; the side panel is the band `x` 0 to 127 below it; the world is drawn in the rectangle `(128, 12)` to `(639, 359)`, 512 by 348 pixels (32 by 21.75 cells), through a viewport of the command buffer.
- **Camera.** A `Camera` of 512 by 348 pixels and a view of 32 m, bounded by the map. It scrolls at 20 m/s by the arrow keys and while the pointer is inside the frame within 3 pixels of one of its edges; a click or a drag on the minimap centers it there; `SPACE` centers it on the last alert (optional convenience).
- **Layers.** In order: `ground` (cached chunks), `water` (animated), `mountains` and `forest` (cached chunks, a chunk baked again when a tree falls), selection marks and the footprint of a building to place, buildings and units sorted from the farthest (top) to the nearest by the `y` of their base, shots, particles, the fog layers, health bars and the selection box, the top bar and the panel, their texts, the tooltip, the chat and the banners, the cursor. The command buffer holds 6,144 commands (checked on the busiest frame of batch 4).
- **Look.** Sheets drawn by the script with team colors baked once at load from templates (`ColorMapping`); buildings at their footprint with their roof above it (a 3 by 3 building is 48 pixels wide and up to 64 high); a damaged building shows its fire and smoke (particles).

### Panel (point 10 A, batch 3)

- **Screen.** A `UiScreen` of its own for play (beside the menu's), its theme with the font of the game, a nine-slice frame of dark stone and bone and four button looks (normal, focused, pressed, disabled). The pointer over the panel or the top bar never reaches the world (the returned flag of the update).
- **Resources bar** (batch 2, then on the panel's screen): the gold, wood and food icons with `gold`, `wood` and `used / provided`, and the time of the match on the right; in a demo, both sides.
- **Selection area** (`y` 140 to 243). One unit or building: its icon (28 by 28), name, health gauge with `health / max`, and what applies: the load it carries, the construction gauge of a site, the training gauge of the head of a queue with the icons of the queue (a click on one cancels it), the gold left in a mine. Several units: up to 12 icons in a grid of 6 by 2, each with a small health gauge, `+n` beyond; a click on an icon selects that unit alone.
- **Commands** (`y` 244 to 355). A grid of 3 by 3 image buttons of 32 by 32 pixels with 6 pixels between them (ui-widgets batch 8), each with its icon, its key hint, its tooltip (name, cost, time, food, one line of what it does) and its disabled look (not affordable, not possible); a command not shown leaves its cell empty. The keys are fixed letters shown on the buttons:

| Selection | Commands (key) |
|---|---|
| Workers (only own units, at least one worker) | move (`M`), stop (`S`), attack (`A`), gather (`G`), return (`R`), build (`B`) |
| Build page of the workers | town hall (`H`), farm (`F`), barracks (`K`), back (`ESC`) |
| Soldiers, or a mix | move (`M`), stop (`S`), attack (`A`), attack-move (`D`, optional convenience) |
| Own town hall | worker (`W`) |
| Own barracks | melee soldier (`F`), distant soldier (`R`) |
| Own site | cancel (`ESC`) |
| Another side's unit or building, a mine | none |

- **Messages.** The refusals and notices of the side (`NOT ENOUGH GOLD`, `NOT ENOUGH WOOD`, `NOT ENOUGH FOOD`, `CANNOT BUILD THERE`, `SOMETHING IS IN THE WAY`, `THE MINE IS EXHAUSTED`, `YOUR BASE IS UNDER ATTACK`, `TRAINING COMPLETE`, `CONSTRUCTION COMPLETE`) appear for 3 s at the top of the world view, one at a time, the newest replacing it.

### Minimap (point 9 A, batch 3)

- The map overview of tile-map-extensions batch 9 over the layers `ground`, `water`, `mountains` and `forest` (the fog layers added by batch 4), one pixel per cell, drawn at scale 2 at `(0, 12)` (128 by 128 pixels, the width of the panel); the color of each tile given by the game (the mean color of the tile by default). Its texture is updated four times a second (every 15 steps).
- Over it, the game draws with `Shapes`: each unit as 2 by 2 pixels in its side's color, each building and site as its footprint, the mines in gold, the view as a white frame, an alert as a ring growing for 1 s where the side is attacked (at most one every 10 s). With the fog, another side's units only where the side sees.
- A left click or drag centers the view there; a right click there gives the selection a `MOVE` to that cell.

### Cursor (point 8 A, batch 1)

- Where the platform offers the hidden system cursor (platform-and-rendering batch 9: AWT and LWJGL), the game hides it while the game runs and draws its own on the top layer, at the last position of the pointer inside the frame, not drawn outside it; without the capability (Android), no cursor is drawn. The drawn cursor is the pointer position of the step, about a frame behind the system cursor, the same pixels on every platform.
- Shapes, 16 by 16 pixels each, with their hot spot (`x`, `y` from the top-left): arrow `(1, 1)`; select, a bracket over a unit or a building `(8, 8)`; target, a red cross-hair in an attack mode or over an enemy with own units selected `(8, 8)`; axe over a tree with workers selected `(3, 3)` and pick over a mine `(3, 3)` (batch 2); hammer over an own site with workers selected or while placing a building `(3, 3)` (batch 2); forbidden over a target refused in a targeting mode `(8, 8)`; eight scroll arrows at the edges while scrolling, their hot spot at their tip. The menus draw the arrow.

### Sounds (batches 1, 2, 4 and 6)

- **Player.** A sound board of the game (on `ShortSoundCache`, `Audio` and `LongSoundLoader`, as `GameSounds`; the shared `GameSounds` is not changed, it plays one effect a step and one music): at most 4 effects of the world a step, the most important first, each effect at most once a step and not started again within 0.1 s; the sound of the interface beside them. A sound of the world is positional (ADR-0213): its pan from its `x` against the view (`-1` at the left edge, `1` at the right edge), full inside the view, fading to silence half a view outside it. The voices of each faction (selected, order given) have 2 variants each.
- **Effects** (WAV, 22,050 Hz, mono), by batch: batch 1: menu move, menu choice, back; a unit selected (goblin, skeleton: 2 variants each); an order given (the same); refused. Batch 2: stroke on a tree, tree felled, gold dropped at the hall, wood dropped, worker into the mine, hammer stroke, construction complete, training complete, the mine caved in, building placed. Batch 4: cleaver, sword, sling whirl, bow, hit on flesh, hit on bone, hit on a building, goblin death, skeleton collapse, building falling, the alarm of an attack on the side (a horn, at most every 10 s), victory and defeat stingers. Batch 6: a chat line, a player joined or left.

### Music (point 11 A, batches 1 and 4)

OGG Vorbis loops made by the asset script, in the music group of the mixer, slightly dark, in a battle style:

| File | Content | Length | Batch |
|---|---|---|---|
| `sounds/music_menu.ogg` | menu theme: low drone, bell, a slow theme on a reed, D minor, 60 beats a minute | 48 s (12 bars of 4 beats), looped | 1 |
| `sounds/music_march.ogg` | the march of a match: frame drum, low strings, a horn call every 8 bars, D minor, 75 beats a minute | 64 s (20 bars of 4 beats), looped | 1 |
| `sounds/music_battle.ogg` | the battle layer: war drums and brass over the march, the same length and tempo | 64 s, looped | 4 |
| `sounds/victory.ogg`, `sounds/defeat.ogg` | short themes, once | 8 s each | 4 |

- The march and the battle layer start together at the start of a match, the layer at gain `0`; while a fight is seen (a blow or a shot whose place is in the view), the layer fades to `1` in 1.5 s; 6 s after the last one it fades to `0` in 4 s. At the end of a match both fade out in 1 s and the victory or defeat theme plays once.
- Batch 4 checks that two long sounds started in the same step start together, within 10 ms, on Java Sound and on Android; if they do not, that part stops and becomes an engine batch (`audio`), the march playing alone meanwhile.

### Particles (batches 2 and 4)

Particle definition files in `particles/`, drawn by the emitters of `graphics` (ADR-0211, ADR-0214), view only (the view's random source):

| File | Where | Batch |
|---|---|---|
| `chips.json` | 3 to 5 wood chips at each stroke on a tree | 2 |
| `leaves.json` | 10 leaves when a tree falls | 2 |
| `glint.json` | 4 gold glints when a worker comes out of a mine with gold | 2 |
| `dust.json` | a puff at each hammer stroke; a ring of 16 when a site starts or a building is complete | 2 |
| `ichor.json` | dark green drops at a blow on a goblin | 4 |
| `bones.json` | bone shards at a blow on a skeleton and when it falls | 4 |
| `fire.json`, `smoke.json` | on a building under 50 % of its health (fire), under 25 % (fire and smoke) | 4 |
| `debris.json` | debris and dust when a building falls | 4 |
| `pebble.json` | a puff where a sling stone hits | 4 |

### Menus, options and settings (batch 1, completed by each batch)

- **Pages** (`ui`, `MenuUi`, `MenuSteps`, ADR-0225): main (`PLAY`, `DEMO` since batch 5, `NETWORK` since batch 6, `OPTIONS`, `QUIT`); options (`FACTION`: `GOBLINS`, `SKELETONS`; `COMPUTER`: `EASY`, `NORMAL`, `HARD` (batch 5); `MAP`: `MIRE CROSSING`, `TWIN BARROWS`, `RANDOM`; `FOG`: `OFF`, `EXPLORED`, `FULL` (batch 4); then the standard options of the other games: `DISPLAY`, `RESOLUTION`, `MUSIC`, `EFFECTS`, `LANGUAGE`, `CRT` when the platform offers it, `KEYS` unless played by touch, `BACK`); the CRT page of the other games; keys (`SCROLL UP`, `SCROLL DOWN`, `SCROLL LEFT`, `SCROLL RIGHT`, `PAUSE`, `BACK`); in a match, the pause page (`RESUME`, `SURRENDER`, `QUIT`; in network play `RESUME`, `SURRENDER`, `LEAVE`).
- **Gamepad.** The first gamepad plays the menus (D-pad, `A`, `B`), as in the other games; not the match (point 6).
- **Settings** (ADR-0193, the folder `bog`): `faction`, `computer`, `map`, `fog`, `name` (batch 6), the keys, then the shared members (display, volumes, language, CRT). Defaults: `GOBLINS`, `NORMAL`, `MIRE CROSSING`, `FULL`, `PLAYER`.
- **Against the computer.** `PLAY` starts a match: the player side 1 with its faction, the computer side 2 with the other faction.

### Texts (every batch)

Every text the player sees is in `strings/<tag>.json` of the folder `bog` for the six languages, in capitals and the characters of `GameText.CHARACTERS`, the shared texts read from the common files (ADR-0204 decisions 1 to 6); a value inside a text is a placeholder (`{0}`), never concatenated. Keys: `option.<name>` and `<type>.<value>` for the options (`faction.goblins`, `level.hard`, `fog.explored`, `map.crossing`), `unit.<id>`, `building.<id>`, `tip.<id>` (the tooltips), `command.<id>`, `message.<id>`, `hud.<id>`, `lobby.<id>`, `end.<id>` (the statistics). `ShowcaseStringsTest` covers the new folder; the game's own `StringsTest` checks that every label of the game has its text.

### Assets (the owner's instruction during the round)

One script, `lionengine-showcase/src/assets/generate-bog-assets.py`, written like `generate-hollow-assets.py`: Python and Pillow, ffmpeg with libvorbis for the music, deterministic, every image drawn part by part and lit from the top left (`shading.py` of the same folder), every sound synthesized, without third-party material and without a generative image or audio model; CC0-1.0, provenance records beside the files (a `provenance.json` per folder), `python3 -I scripts/check-provenance.py` passing. Batch 1 creates it; each later batch extends it with the assets it needs and runs it again, committing what it writes. Files under `lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/bog/`; every image is packed into the shared pages at load (ADR-0228), the baked team colors keeping a texture of their own.

Frames of a unit sheet: 24 by 24 pixels, five sides drawn (down, down-side, side, up-side, up; the three others mirrored), one row per pose and side, the frames from the left; a sheet definition file per sheet with its animations and its two team-color templates (`side1`, `side2`) that map the exact team-color levels drawn by the script.

| Asset | Content | Size and frames | Batch |
|---|---|---|---|
| `levels/ground.png`, `ground.tsj` | grass (4 variants), mud (4), peat (2), moss (2) | 16 tiles of 16 by 16 (128 by 32) | 1 |
| | stumps (2) | 2 more tiles | 2 |
| | rubble of a 2 by 2 and of a 3 by 3 footprint | 13 more tiles | 4 |
| `levels/water.png`, `water.tsj`, `water.autotile` | the 47 shapes of water, 4 frames of 0.25 s each | 188 tiles, 16 columns (256 by 192) | 1 |
| `levels/mountains.png`, `mountains.tsj`, `mountains.autotile` | the 47 shapes of crags | 47 tiles (256 by 48) | 1 |
| `levels/forest.png`, `forest.tsj`, `forest.autotile` | the 47 shapes of a forest, one tree a cell | 47 tiles (256 by 48) | 1 |
| `levels/shroud.png`, `veil.png`, `shroud.tsj`, `veil.tsj`, `fog.autotile` | the 47 shapes of the black shroud (opaque, soft edges) and of the veil (half opacity) | 47 tiles each (256 by 48 each) | 4 |
| `levels/crossing.tmj`, `levels/barrows.tmj` | the two maps, 4 tile layers and the `objects` layer | 64 by 64 cells | 1 |
| `sheets/goblin_digger.*`, `sheets/bone_thrall.*` | idle (2 frames of 0.5 s), walk (4 of 0.12 s) | 5 sides | 1 |
| | carry wood, carry gold (4 each), strike (3 over 0.6 s), build (3 over 0.8 s) | 5 sides | 2 |
| | attack (3 over the attack time), die (4 of 0.12 s), body (1) | 5 sides; die and body one side | 4 |
| `sheets/goblin_raider.*`, `goblin_slinger.*`, `skeleton_guard.*`, `skeleton_archer.*` | idle (2), walk (4) | 5 sides | 1 |
| | attack (4 over the attack time), die (4), body (1) | 5 sides; die and body one side | 4 |
| `sheets/goblin_buildings.*`, `sheets/skeleton_buildings.*` | the town hall: complete | 48 by 64 | 1 |
| | farm (32 by 40) and barracks (48 by 56): complete; sites of 2 by 2 and 3 by 3 in 3 stages; the town hall in 3 stages | one frame each | 2 |
| | damaged look of each building (cracks, a dimmer roof) | one frame each | 4 |
| `sheets/mine.*` | gold mine: still, lit (a worker inside), caved | 48 by 56, 3 frames | 1 (still), 2 (lit, caved) |
| `sheets/shots.*` | arrow (8 by 8, turned by the render), sling stone (4 by 4), their shadow | 3 frames | 4 |
| `sheets/cursor.*` | arrow, select, target, forbidden, 8 scroll arrows | 12 frames of 16 by 16 | 1 |
| | axe, pick, hammer | 3 more frames | 2 |
| `images/marks.png` | selection ellipses (green, red, yellow) for a unit (20 by 10) and a 3 by 3 building (52 by 26) and a 2 by 2 (36 by 18) | 9 images in one sheet | 1 |
| `sheets/icons.*` | resource icons (gold, wood, food, 10 by 10) | 3 frames | 2 |
| | command icons (28 by 28): move, stop, attack, attack-move, gather, return, build, back, cancel; the 6 units and 6 buildings | 21 frames | 3 |
| `images/panel.png` | nine-slice frame of the panel and of the top bar (24 by 24), the four button looks (32 by 32) | 5 images | 3 |
| `images/title.png`, `images/backdrop.png` | the title `BOG AND BONE` (320 by 64); the menu backdrop, the marsh at dusk with a hut and a crypt (640 by 360) | 2 images | 1 |
| `fonts/proportional.*` | the proportional font with `GameText.CHARACTERS`, outlined | as the other games | 1 |
| `particles/*.json`, `images/speck.png` | the particle files of "Particles" and their white pixel | | 2, 4 |
| `sounds/*.wav` | the effects of "Sounds" | 22,050 Hz mono | 1, 2, 4, 6 |
| `sounds/*.ogg` | the music of "Music" | | 1, 4 |
| `strings/*.json` | the six languages | | every batch |

The game icon of the launcher is drawn as the other games' (`GameIcon`, batch 1).

### Threads and resources

As the other games (ADR-0183 decision 14, ADR-0188 decision 5): the images, the sheets and their baked team colors, the maps and every set of layers (the two drawn maps as loaded, the random map's set and the two fog layers, 64 by 64 cells each, created empty) are created before the start, on the thread that owns the cache, and released after the loop; each match writes into its set of layers. The cached chunks, the map overview and the shapes create and release their textures on the runtime thread (`TextureStore`, ADR-0018). The network session and the discovery are created on the runtime thread when the player hosts or joins, and closed when the match or the lobby ends.

### Performance

- A match of two sides of 80 units and 20 buildings each: the rules take at most 2 ms a step (median) on the cloud container, measured by a test of batch 5 over a 10-minute hard demo and recorded in its report (not a gate).
- The rules and the view allocate nothing per step and per frame but the orders (one small record per order given) and the network messages; checked by an allocation test of batch 5 over a demo after its first minute, as Grim Hollow's.

## Envisaged APIs / contracts

No engine API is defined here: the engine types are proposed by the engine batches on their pages. The game's classes are package-private in `com.b3dgs.lionengine.showcase.bog` except `Game` (public, a `ShowcaseGame` with `create` factories as Grim Hollow's) and the launcher `BogAndBone` (public); starting points for their names: `Match` (the rules), `Side`, `Faction`, `Kind` (the values of the units and buildings), `Order` and `Orders`, `Ground` (the passability, a `CostGrid` and a `ShapeQuery`), `Woods`, `Paths` (the queue and its budget), `Minds` (the state machine of the units), `Economy`, `Combat`, `Sight`, `Marsh` (the random map), `Rival` (the computer player), `Assets`, `MenuScene`, `PlayScene`, `View`, `Selection`, `Panel`, `Minimap`, `Pointer` (the cursor), `Soundboard`, `Particles`, `Settings`, `Controls`, `Lobby`, `Link` (the network play). In `android/showcase`: `BogAndBoneAndroid`.

## Batches (order)

The engine batches come first, on their own pages; a game batch starts only once the engine batches it uses are merged. Engine batches of different pages may run at the same time ([`../agent-workflow.md`](../agent-workflow.md), "Running batches in parallel"); the batches of one page run one after the other, since they share it.

| Engine batch (the prompt's name) | Page | Requirement | Needed by |
|---|---|---|---|
| E1, goal areas, closest reachable cell, budget | [`game-ai.md`](game-ai.md) batch 7 | `REQ-PATH-003` | G1 |
| E2, cost fields, group destinations, a group moved with the steering | [`game-ai.md`](game-ai.md) batch 8 | `REQ-PATH-004`, `REQ-PATH-005` | G1, G2 |
| Neighbour grid (point 7 B) | [`game-ai.md`](game-ai.md) batch 9 | `REQ-STD-021` | G1 |
| E3, auto-tiling of a layer or an area | [`tile-map-extensions.md`](tile-map-extensions.md) batch 8 | `REQ-MAP-016` | G1 |
| E3, the map overview | [`tile-map-extensions.md`](tile-map-extensions.md) batch 9 | `REQ-MAP-017` | G3 |
| E4, image button, tooltip, shortcut keys | [`ui-widgets.md`](ui-widgets.md) batch 7 | `REQ-UI-007` | G3 |
| E4, gauge, grid placement | [`ui-widgets.md`](ui-widgets.md) batch 8 | `REQ-UI-008` | G3 |
| E5, the hidden system cursor | [`platform-and-rendering.md`](platform-and-rendering.md) batch 9 | `REQ-PLATFORM-004` | G1 |

First wave, at the same time: game-ai batch 7, tile-map-extensions batch 8, ui-widgets batch 7 and platform-and-rendering batch 9; then game-ai batch 8, tile-map-extensions batch 9 and ui-widgets batch 8; then game-ai batch 9. Then the game batches below, in order, each one pull request.

Common to every game batch. Read: this page (the sections named), ADR-0272; ADR-0183, ADR-0188 decisions 1, 4 and 5, ADR-0204 decisions 1 to 6, ADR-0225 decisions 3 to 7 for the shape of a showcase game; `lionengine-showcase/src/main/java/com/b3dgs/lionengine/showcase/hollow/` (the class list, then the classes named), its tests, and the head of `generate-hollow-assets.py`; the pages of the engine batches it uses ("Expected behavior" of each). Acceptance of each: its headless tests, `ShowcaseStringsTest` and the game's `StringsTest` on the six languages, `LaunchTest` opening the game on both desktop platforms (from batch 1), the asset script run again and its output committed, `check-provenance.py`, the full `mvn -B verify`, the Android build compiling the sources (`:showcase:assembleDebug`, the DEX verifications); a run of the desktop game under Xvfb whose frames were looked at, named in the report.

1. **G1, the world, the selection and the moves.** The package `bog`, the launcher `BogAndBone` in the `desktop` list and the folder `bog` in `showcaseAssets` of `android/showcase/build.gradle.kts`, `GameIcon`, the asset script with the assets of batch 1; "Identity", "Names", "World, steps and orders" (the orders `MOVE` and `STOP`), "Map and layers", "Random map", "Units and buildings" (the units, the town halls and the mines as they stand), "Selection", "Orders by the player" (right click to move), "Movement and group moves", "Presentation and camera", "Cursor", "Sounds" and "Music" of batch 1, "Menus, options and settings" (`PLAY`, `FACTION`, `MAP` and the standard options), "Texts", "Threads and resources". Depends on: game-ai batches 7, 8 and 9, tile-map-extensions batch 8, platform-and-rendering batch 9. Read also: `Wilds`, `Plan`, `WildsTest`, `Assets`, `Game`, `PlayScene`, `MenuScene`, `Settings`, `Controls`, `View` of `hollow`; `TeamColorExample`; `GroupMoveExample` (game-ai batch 8). Tests: `MapTest` (both maps: the starts, the mines, the mirror, the layers unchanged by the auto-tiling at load), `MarshTest` (200 seeds: mirrored, every check of "Random map", the same seed the same map), `GroundTest`, `SelectionTest` (click, box, `SHIFT`, double click, groups), `MoveTest` (40 units across each map arrive at their destinations, none ever inside a blocked cell, the same positions in two runs), `CameraTest` (keys, edges, bounds, minimap later), `PointerTest` (the shape by context, the hidden system cursor asked of the fake platform), `GameTest` (the menu, its options and languages headless), `LaunchTest`. Model Opus, effort `xhigh` (a new game, determinism of the moves, threads).
2. **G2, the economy and the buildings.** "Economy" (wood, gold, home, construction, training, food), the orders `GATHER`, `RETURN`, `BUILD`, `CANCEL_BUILD`, `TRAIN`, `CANCEL_TRAIN` (`RALLY` optional), the command keys without the panel, the resources bar on the frame, the messages, the cursor shapes of batch 2, the sounds and particles of batch 2, the farm and the barracks, the stumps. Depends on: G1, game-ai batch 8 (the fields). Read also: `Woods`-like code of `hollow` (`Field`), `Particles` of `hollow`; game-ai.md, "Paths for many units". Tests: `EconomyTest` (a worker's trips to a tree and to the mine and their timings, a tree felled and its borders, the stump and the open cell, a mine exhausted, the field home after a town hall is built), `BuildTest` (placement rules, units sent off the footprint, two builders, cancel and refunds, a site destroyed), `TrainTest` (queue, costs, food blocking, rally), `OrdersTest` (each refusal). Model Opus, effort `high`.
3. **G3, the panel and the minimap.** "Panel" (resources bar moved onto the panel's screen, selection area, commands, tooltips, key hints), "Minimap". Depends on: G2, ui-widgets batches 7 and 8, tile-map-extensions batch 9. Read also: ui-widgets.md, "Command panels"; tile-map-extensions.md, "Map overview"; `CommandPanelExample`, `MapOverviewExample`; `BagScreen` and `Hud` of `hollow`. Tests: `PanelTest` (the commands of each selection, the disabled looks, a key and a click giving the same order, a tooltip, the queue icons cancelling), `MinimapTest` (a felled tree in the overview after the next update, the marks, a click moving the view, a right click ordering a move), the pointer over the panel never reaching the world. Model Opus, effort `high` (first use of two new engine APIs together).
4. **G4, combat, fog and the end of a match.** "Combat" (blows, shots, targets, deaths, rubble, balance), "Fog" (the option `FOG`, sight, shroud and veil, the minimap under the fog), "End of a match", the orders `ATTACK`, `ATTACK_MOVE` (optional), `SURRENDER`, the pause page, the sounds, particles and music of batch 4, the alarm and the minimap alert. Depends on: G3. Read also: `Battle`, `Shots`, `ShotsTest` of `hollow`; ADR-0213. Tests: `CombatTest` (each formula, a shot following its target, the targets chosen, the chase limit, a building falling and its cells), `BalanceTest` (the three sets of 100 skirmishes within 40 % to 60 %), `SightTest` (the visible discs, explored cells, the shroud and the veil and their borders, orders refused on what is not seen), `EndTest` (defeat, victory, draw, surrender), `MusicTest` (the battle layer faded in and out), and the check of two long sounds started together. Model Opus, effort `xhigh` (balance, fog rules, determinism).
5. **G5, the computer player and the demo.** "Computer player", "Demo", the option `COMPUTER`, the menu entry `DEMO`, "Performance". Depends on: G4. Read also: `MindMachine` and `MindMachineTest` of `hollow` (a `StateMachine` in a game). Tests: `RivalTest` (its build order at each level, its placement, a wave and its timing, the defense, a town hall rebuilt, no resource but the rules' ones), a hard computer beating an easy one in at least 8 of 10 seeded matches, `DemoTest` (two runs of 5 minutes with one seed give the same state, the camera following a fight), the allocation test and the measured time of a step. Model Opus, effort `high`.
6. **G6, network play.** "Network play", the menu entry `NETWORK`, the option `NAME`, the sounds of batch 6; the showcase POM, `modules.md` and `gameModules` gain `network` and `multiplayer`. Depends on: G5 (the page order; it needs G4's rules). Read also: [`network.md`](network.md) and [`multiplayer.md`](multiplayer.md) ("Expected behavior"), ADR-0038 sections 3, 5 and 6, ADR-0130; `OrdersExample`, `Barracks`, `MoveOrder`, `Hilltop`, `LobbyExample`, `ChatExample`, `DiscoveryExample`. Tests: a host and a client over a `LoopbackNetwork` with `ConditionedTransport` (a LAN, then 100 ms and 5 % loss) play a scripted match: every order applied once, the units of both views converge to the server's, a tree felled on both, a random map the same on both, the lobby (properties refused by the validator, start only when both ready), the chat, a player leaving; the content hash refusal. Model Opus, effort `xhigh` (replication, threads, a new module in the showcase).
7. **G7, touch play on Android.** "Touch play on Android", the activity and its assets. Depends on: G6. Read also: ADR-0184; `TouchGesture`, `TouchPad`, `TouchGameTest` of `hollow`; `GrimHollowAndroid`, `ShowcaseActivity`; [`android-frontend.md`](android-frontend.md) ("Expected behavior"); the engine-batch skill's `pitfalls-android.md`. Tests: `TouchGameTest` (each gesture, the panel by a finger, a long press showing a tooltip and activating nothing, a match played by taps headless), the Android build with the activity, the device test of the showcase on the API 26 emulator. Model Opus, effort `high`.

## Lifecycle and concurrency

The game, its scenes and its assets live as the other showcase games' ("Threads and resources"): created on the thread that owns the cache before the start, the loop on the runtime thread, released after the loop. A match (`Match`, its world, its layers' contents) is created when a match starts and dropped when it ends; the layers are reused. In network play the session is owned by the play scene and closed with it; nothing of the rules runs on another thread.

## Units and Android/DEX compatibility

One cell is one meter, 16 pixels per meter; speeds in m/s, times in seconds of the step (60 a second), Y up, angles in degrees counter-clockwise from `+X` (ADR-0013, ADR-0016). Shared code at the level of the showcase (Java 21, API 26 with desugaring), no new dependency: the Android build compiles the sources from batch 1 (the activity in batch 7), and gains `network` and `multiplayer` with batch 6.

## Dependencies

The showcase's own: every engine module it uses through its public API, `network` and `multiplayer` from batch 6. Forbidden: any engine change made inside the game (a gap becomes an engine batch), a desktop package in the shared sources (the check of `android/showcase`).

## Tests

- Unit tests: the rules headless, batch by batch ("Batches"): maps and random maps, moves, economy, construction, training, combat, balance, sight, the end of a match, the computer player.
- Contract tests: none of the game; the engine batches bind their own.
- Integration tests: the whole game headless with its menus (`GameTest`), the demo twice with one seed, a match over a loopback network with conditions; `LaunchTest` on both desktop platforms; the Android device test (batch 7).
- Platform/performance tests: the allocation test and the time of a step of a hard demo (batch 5); the busiest frame within the command buffer (batch 4).

## State

Specified and decided on 2026-12-08 (owner answers to `OQ-243`, ADR-0272). Each batch records here what it delivered, with its date, ADR and the gaps it found.

- **Batch 1 (G1), 2026-12-08, [ADR-0283](../decisions/0283-bog-and-bone-batch-1-the-world-the-selection-and-the-moves.md).** The package `bog` with its launcher `BogAndBone` (desktop list, `showcaseAssets`, game icon) and `generate-bog-assets.py` with every asset of batch 1; Mire Crossing, Twin Barrows and the random map (`Marsh`), their four layers auto-tiled at load; the world, its steps and the orders `MOVE` and `STOP`; the units of both factions, the town halls and the mines; the selection, the right click and the group moves (destinations, the queue of paths with its budget, the steering over the neighbour grid); the camera, the hidden system cursor and the drawn cursor; the sounds and the music of batch 1; the menus, the pause page with `RESUME` and `QUIT`, the options and the settings, in six languages. The computer side stays idle (its town hall and 4 workers) until batch 5; no match ends until batch 4. Gap found: the Tiled loader takes one tileset per map, so the four layers share one tileset (ADR-0283 decision 4, `OQ-249`); the random map and the middle mines of Twin Barrows were tuned (decisions 6 and 7).
- **Batch 2 (G2), 2026-12-09, [ADR-0284](../decisions/0284-bog-and-bone-batch-2-the-economy-and-the-buildings.md).** "Economy" whole: wood (strokes, a felled tree destroyed in the `forest` layer with its borders, the stump, the open cell), gold (into the mine, out with 10, the mine lit and caved), the way home along the field of each side, the nearest tree along the field of the trees, construction (the building planned, the units sent off its footprint, the site and its stages, several builders, cancel and refunds, a site destroyed), training (the queue of 5, the costs, the food, the rally point) and food; the orders `GATHER`, `RETURN`, `BUILD`, `CANCEL_BUILD`, `TRAIN`, `CANCEL_TRAIN` and `RALLY`; the farm and the barracks of both factions; the right-click orders, the command keys and the targeting modes without the panel (owner instruction: decision 2), the resources bar on the top bar (decision 1), the messages, the axe, pick and hammer cursors, the sounds (positional) and particles of batch 2, their assets from the script, the texts in six languages. No engine gap. Tuned with a test (decision 3): a worker is beside a footprint within 1.0 m (decision 6); units at rest step aside when pushed, so that a unit walking through a row of them is not slowed (decision 16); the pan of a sound is `±0.5` at the edges of the view, the engine's law (decision 15). Until the fog of batch 4, one field of the trees serves both sides (decision 7). A match plays on a copy of a drawn map (decision 4). `CANCEL_TRAIN` has no input until the queue icons of batch 3.
- **Batch 3 (G3), 2026-12-09, [ADR-0285](../decisions/0285-bog-and-bone-batch-3-the-panel-and-the-minimap.md).** "Panel" and "Minimap" whole: the play screen in three `UiScreen`s (the frame of dark stone and bone over the top bar and the panel, the resources bar and the selection area, the commands in the four looks of the buttons), the pointer over them never reaching the world; the resources bar moved onto the panel's screen, both sides in a demo (`Panel.setDemo`, ready for batch 5); the selection area (name, icon, health gauge, load, construction and training gauges, the queue icons cancelling, the gold of a mine; up to 12 small icons with their gauges and `+n`, a click selecting that unit alone); the 3 by 3 commands of each selection placed by `Page.grid`, with icons, key hints, tooltips of name, cost, time, food and one line, and disabled looks; the command keys as the shortcut codes of their buttons (owner instruction: decision 1); the minimap over the four layers at `(0, 12)`, scale 2, updated every 15 steps, its marks with `Shapes`, the alert ring (ready for batch 4), a click or a drag centering the view and a right click ordering a move; the assets of the panel from the script, the texts in six languages. No engine gap. Tuned with a test (decision 3): the name on a line of its own and small icons of 16 by 16 for the grid and the queue, the 28-pixel icons not fitting 6 or 5 in the panel (decision 6), the drag of the minimap beside it on its nearest cell (decision 8), the frame plain since it stretches (decision 13); the panel's images packed by a cache of their own, the cache of the game belonging to the thread that created it during the loop of a desktop platform (decision 9). The attacks stay disabled until batch 4.
- **Batch 4 (G4), 2026-12-09, [ADR-0286](../decisions/0286-bog-and-bone-batch-4-combat-fog-and-the-end-of-a-match.md).** "Combat", "Fog" and "End of a match" whole: blows at 40 % of the attack time, arrows and sling stones flying as objects that follow their target, the targets chosen (units before buildings), the answers, the chase limit, deaths with their bodies, buildings and sites falling to rubble with their queue lost; the orders `ATTACK`, `ATTACK_MOVE` (the command `D` of the soldiers) and `SURRENDER`, the attack commands and the target cursor, health bars over what is hurt; the option `FOG` (`FULL` by default, kept in the settings), the sight of each side every 6 steps, the shroud and the veil from their own sheets and rules, the orders on what is seen and explored, the buildings remembered under the veil, the fields of the trees by side, the minimap under the fog with the other start known; defeat, victory, draw and surrender with the banner and the statistics of both sides; the sounds, particles and music of batch 4 (the battle layer started with the march, faded in while a fight is seen), the alarm and the minimap alert; the assets from the script, the texts in six languages. No engine gap. Tuned with a test: the slinger's range (4.85 m) and the raider's health (85) for the balance, 51 %, 53 % and 51 % for the goblins over the three sets (decision 1); a target given by an order chased without limit (decision 7); a unit that dies leaves the world for a body of its own, no `DEAD` mind (decision 10); a building sees from its footprint (decision 13); the fog layers built in code without `.tsj` files (decision 14). The device check of two long sounds on Java Sound is tagged `audio-device` and was not run in the cloud; on Android it waits for batch 7 (decision 2).
- **Batch 5 (G5), 2026-12-09, [ADR-0287](../decisions/0287-bog-and-bone-batch-5-the-computer-player-and-the-demo.md).** "Computer player", "Demo" and "Performance" whole: the computer players of a match at slot 600, their orders through the queue of the player applied at the next step, reading only their own objects, their side's sight and the map, deciding every 2.0, 1.0 or 0.5 s from the random source of the match; the option `COMPUTER` (`NORMAL` by default, kept in the settings) and the three levels of the page's table, unchanged; the phases on a `StateMachine` (opening, growing, massing, attacking, defending); the workers kept, the gatherers, the farms, the barracks, the soldiers 60 % of close combat, the placement on squares around the town hall, the attacks in waves and their timing, the defense on an assault it sees, a second town hall near a middle mine, a town hall rebuilt; the menu entry `DEMO` (two computers, the factions and the map drawn, the fog off, the resources of both sides, the camera following the fights through `CameraFollow`, back to the menu on any key, click or touch, the next match after 10 s); the texts in six languages. No engine gap. Tuned with a test (decisions 3, 7 and 9): the share of wood taken over all the gatherers, not the idle workers alone; a worker sent to see a mine its side has not explored; the placement reached along the field home and kept out of the lane between the town hall and its mine; the computer saving for its second town hall; an attack that knows no building sweeping the map. A hard computer beats an easy one in 10 of 10 seeded matches; a steady step and frame of a demo allocate nothing (`DemoAllocationTest`); the median step of a hard demo of ten minutes is 0.027 ms on the cloud container (`StepBenchmarkTest`, tag `benchmark`, decision 1).

- **Batch 6 (G6), 2026-12-09, [ADR-0288](../decisions/0288-bog-and-bone-batch-6-network-play.md).** "Network play" whole: the menu entry `NETWORK` and its page (`HOST`, `JOIN`, `JOIN BY ADDRESS` and `NAME` typed with the typed text stream, `BACK`), the name kept in the settings; the host (`Host` on `UdpTransport.DEFAULT_PORT`, `showcase:bog`, 2 players, its addresses shown, found by `Discovery`), the games of the local network listed every 2 s, the join by `host` or `host:port`, the content hash refused with its message; the lobby (faction and ready checked by a `PropertyValidator`, the host's map, seed and fog sent by `bog:setup`, `START` once both are ready); `bog:start` at the current tick plus 30; the rules on the host over its server world, each player's view, the host's included, reading a match over its client world with its own fog and selection (ADR-0288 decision 4); the replicated units, buildings, mines, shots, sides and bodies with their codecs, bound to the contract suite of `multiplayer`; `bog:order` by network ids with the side of its sender, `bog:tile`, `bog:events`; the chat, no pause, the pause page `RESUME`, `SURRENDER`, `LEAVE`, a player leaving losing (`YOUR OPPONENT LEFT`); the sounds of batch 6 and the texts in six languages; `network` and `multiplayer` in the showcase POM, `gameModules` and `modules.md`. No engine gap. Tuned with a test: the bodies and the time of the match replicated too (decision 6), the sides free to play one faction (decision 9), a name taken joined again with ` 2` (decision 11), the name kept as code points (decision 12, `OQ-254`), the chat of the lobby opened by `CHAT` or a character typed (decision 13), "converge" checked at the snapshot ticks since units at rest keep nudging each other (decision 16). Measured (decision 2): on a LAN both views exact at every snapshot, 0.13 s behind at most; at 100 ms and 5 % lost the view of the player that joined exact at 94.7 % of the snapshots, within 0.040 m otherwise, 0.25 s behind at most, 94.3 % of the events heard. Desktop against desktop only; Android against desktop with the activity of batch 7 (decision 1).
- **Batch 7 (G7), 2026-12-09, [ADR-0290](../decisions/0290-bog-and-bone-batch-7-touch-play-on-android.md).** "Touch play on Android" whole, which completes the game: the activity `BogAndBoneAndroid` with its launcher entry and the folder `bog` of its assets, the `INTERNET` permission of the showcase for network play by the list of the local network; the menus by a finger, the back key as `back`, the first gamepad in the menus; the gestures on the world decided at the release (`Gesture`): a tap selecting the nearest own unit within 10 pixels, else giving the order of a right click with own units selected, a double tap selecting the kind, a finger held 0.4 s then moved drawing a box, a finger moved more than 6 pixels before dragging the view; the minimap by a tap or a drag; the panel by taps, a press held 0.5 s showing the tooltip and its release activating nothing; `ATTACK_MOVE` and the buildings by the panel, then a tap; no edge scroll and no cursor on a touch screen; the frame scaled by whole multiples. Android against a desktop checked headless, a game played by touch joining a desktop host from the list of the local network and playing by taps over a loopback network (decision 2); the device tests start Bog and Bone, play a match and a tap on `PLAY` (passed on the API 26 emulator of the CI), and its row joins the frame measurement; a real match between a device and a desktop is left to the owner. Tuned with a test: a double tap within 10 pixels, the reach of a tap (decision 5); a finger held then lifted without moving is a tap (decision 6). Fixed: a tap of a finger on the panel activated nothing, the release of a finger being flagged outside the frame (decision 9); the music was streamed on the thread that wires the game, which the GL thread of Android could not play (decision 13). `JOIN BY ADDRESS`, `NAME` and the chat stay typed with a hardware keyboard, the engine not telling whether one is attached (`OQ-255`). The scratch file `PlayScene.java.types` removed. No engine gap.

## Acceptance criteria

- [x] Every item of the request served (the table "The request and what serves it").
- [x] The engine batches merged before the game batches that use them, each with its example, API index rows and traceability rows.
- [x] Automated tests of each game batch added and passing; the demo deterministic (batch 5: `DemoTest.testSameState`).
- [x] Every text in the six languages; every asset from the script, with its provenance.
- [x] The `batch-status` block of this page and the area "Real-time strategy" of `docs/engine-features.md` updated by each batch, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No engine change inside the game; no desktop package in the shared sources.
- [x] The sources compiled by the Android build; the touch play run on the emulator (batch 7).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 395
phase: 6
modules: `showcase`, `android/showcase`; from batch 6 `network`, `multiplayer`
requirements: REQ-PATH-003 to REQ-PATH-005, REQ-STD-021, REQ-MAP-016, REQ-MAP-017, REQ-UI-007, REQ-UI-008, REQ-PLATFORM-004 (by the engine batches of their pages)
batches: 7
done: 1 (2026-12-08, ADR-0283), 2 (2026-12-09, ADR-0284), 3 (2026-12-09, ADR-0285), 4 (2026-12-09, ADR-0286), 5 (2026-12-09, ADR-0287), 6 (2026-12-09, ADR-0288), 7 (2026-12-09, ADR-0290)
remaining: none
-->
