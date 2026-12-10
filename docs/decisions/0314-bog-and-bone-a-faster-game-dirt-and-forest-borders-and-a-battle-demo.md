# ADR-0314 — Bog and Bone: a faster game, dirt and forest borders and a battle demo

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (the review of 2026-12-10, third round: a faster game, more variation in the tilesets, a demo that is a large battle); the values the request left open were chosen by the batch and are listed under "Assumptions"
- Related requirements: `REQ-MAP-016`, `REQ-CAM-004`, `REQ-DET-001`, `REQ-DOC-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: supersedes, in part, the points listed in "Decision" in [ADR-0272](0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md), [ADR-0283](0283-bog-and-bone-batch-1-the-world-the-selection-and-the-moves.md), [ADR-0284](0284-bog-and-bone-batch-2-the-economy-and-the-buildings.md), [ADR-0287](0287-bog-and-bone-batch-5-the-computer-player-and-the-demo.md) and [ADR-0296](0296-bog-and-bone-batch-8-four-tilesets-the-name-as-text-and-the-typed-lines.md); their bodies are not modified

> Editorial note (2026-12-10): the shaping of the dirt by the game in decision 5 (`Dirt`, reading the rules over its own mask, the water counted as dirt) and its Option B are superseded in part by [ADR-0318](0318-terrain-transitions-in-the-auto-tiling-rules-and-the-bog-and-bone-ground.md): the engine now auto-tiles the ground by the terrains of its rules, `Dirt` is removed, and the random map writes mud under its water. The decision text itself is unchanged.

## Context

On 2026-12-10 the owner played Bog and Bone and asked for three changes: a livelier match (the units walking about 1.5 times faster, the workers gathering and building a bit faster, the training a bit faster, the balance kept); more variation in the tilesets (grass growing over the edges of the mud and along the water, and a tree drawn with a readable border: an interior piece and its 8 edges, placed by the auto-tiling of the forest layer); and a demo that shows a large battle instead of a match played from its start. Each change contradicts a sentence of an accepted decision of the game, whose body must not be rewritten. This decision records the new values and rules, names the decision each one amends, and lists the values the owner did not state.

## Decision

Each point is an owner request unless it appears under "Assumptions". "Amends" names the decision of an accepted ADR that no longer holds for the point; the rest of that decision stands.

### A faster game

1. **Walk.** Every unit walks 1.5 times the speed of the page: digger 2.775 m/s, raider, slinger and thrall 2.4, guard and archer 1.95 (`Kind`). The acceleration of a unit stays 12 m/s² (`Board`). The walk and carry animations of the sheets run at 0.08 s a frame (0.12) so that the feet keep pace with the ground. Amends: ADR-0283 decision 9 (the speeds) and decision 19 (`walk`, 4 frames of 0.12 s), ADR-0284 decision 13 (the carrying poses, 4 frames of 0.12 s).
2. **Gathering.** A stroke on a tree takes 0.48 s (0.6) and a trip in a mine 1.6 s (2.0), 1.25 times faster (`Labor.STROKE`, `Labor.MINE_TIME`); the stroke of the sheets runs at 3 frames of 0.16 s (0.2), its length. The loads (10), the wood of a tree (40) and the gold of the mines are unchanged. Amends: ADR-0272 decision 15 (a stroke every 0.6 s, a mine trip of 2.0 s), ADR-0284 decision 8 (2.0 s, 120 steps) and decision 13 (a stroke of 3 frames of 0.2 s).
3. **Training and building.** Every training time and every building work is 0.8 times the value of the page: digger 6.4 s, raider 10.4, slinger 12.0, thrall 8.0, guard 12.8, archer 14.4; great hut 40 s, crypt 48, mushroom farm 16, graveyard 20, war camp 30.4, bone keep 36 (`Kind`). The hammer of a site keeps its stroke of 0.8 s, the work of a building being its time. The panel shows a training time rounded to the second. Amends: ADR-0272 decision 15 (the times of the units and buildings).
4. **Balance.** The balance test keeps its bounds (each faction between 40 % and 60 % of 100 seeded skirmishes, ADR-0272 decision 15) and passes: goblins against skeletons 44 / 55 with one draw for the mixed armies, 41 / 59 for the close combat units, 52 / 48 for the distant ones (50 / 50, 53 / 47 and 49 / 51 before, ADR-0308). Every ratio between two kinds is kept (the same factor for each), so the goblins stay the faster faction.

### Dirt and forest borders

5. **The dirt of the ground takes a shape.** A cell of dirt (mud `4` to `7`, a puddle `14` and `15`, peat `8` and `9`) takes one of the 47 shapes of the blob auto-tiling from its 8 neighbours that are dirt, under the water or outside the map, the grass of the other neighbours growing over its edge with a wavy rim, a dark lip and blades. The rules are an auto-tiling rules file of the ground, `levels/ground.autotile` (ADR-0275, `REQ-MAP-016`), the 47 shapes of the mud from tile `32`; the peat takes the same shape 48 tiles further, from `80`. A cell of the full shape keeps its variant. The engine's auto-tiling counts every neighbour that is not empty and the ground is full, so the game reads the rules over the mask of the dirt (`Dirt`, with `AutoTileRules.match`) after the engine auto-tiles the other layers (`Level.autoTile`). The drawn maps are written already shaped by the asset script; shaping them again changes nothing (`MapTest.testAutoTileChangesNothing`). Amends: ADR-0283 decision 5 ("the ground is never auto-tiled"), ADR-0296 decisions 1 and 9 (the ground image of 31 tiles in 128 by 64 pixels, the ground without rules): `levels/ground.png` is 128 by 256 pixels, 127 tiles (the 31 tiles of ADR-0296, then the 47 mud shapes from `32` and the 47 peat shapes from `80`).
6. **The shores are mud.** On the drawn maps, every ground cell under the water or beside it (its 4 sides) is mud, so that the grass meets the water through a shaped edge of mud; the random map keeps its mud beside its water (ADR-0283 decision 7). Amends: ADR-0283 decision 5 (mud near the water, in patches).
7. **The tree has a border.** The forest tileset is drawn from 9 pieces: the interior of a forest (a closed canopy) and its 8 edges (north, east, south, west and the four corners), an open side showing the rim of the canopy and, to the south, the trunk and its shadow. Each of the 47 shapes of the forest is made of 4 quarters, each quarter taken from the piece of its two sides, so that a block of forest has a readable border and a lone tree is whole. The auto-tiling of the forest layer places them on the drawn and the random maps as before; a felled tree is removed and its neighbours take their new shape (`TileMap` destroy rules, ADR-0275). The images of the forest and of the ground change, the rules of the forest do not. Amends: ADR-0283 decision 19 (the images written by the script), in part.

### A battle demo

8. **The demo is a battle.** `DEMO` keeps its label and its row. A demo is now played on a random map made from the seed of the match (never a drawn map), with the faction of side 1 drawn as before. Each side keeps its town hall and its 4 workers and gets a barracks and 2 farms complete, each the nearest free place to its town hall with 2 free cells between them and a free cell around it (`Battle`). Each side gets an army of the same value in gold and wood, drawn among 3,100 to 3,280 by steps of 10, 60 % of it in close combat units and the rest in distant ones: 30 to 40 units a side. The armies stand in rows of 10 units 1 m apart, close combat in front, their fronts 7 m from the middle of the map toward their own town halls, each unit on the free cell nearest its place, one a cell, shaken up to 0.2 m; then each army is sent by an attack-move to the front of the other, and the battle starts at once. Every 3 s the soldiers at rest of each side are sent by an attack-move to the middle of the soldiers of the other side, so that the battle goes on until an army falls; the computer players of the demo keep playing their economy and defense. Amends: ADR-0287 decision 11 (the map drawn among the three, a match played from its start).
9. **The camera follows the battle.** The view opens centered between the two fronts, and the director of the demo (ADR-0287) leads the camera to the action as before.
10. **The next battle.** A new battle, from a new seed, starts 4 s after the last soldier of a side fell, or after 180 s; a match that ends before (a side losing its last building) shows its banner and starts the next one 10 s later, as before. Any key, pointer button or gamepad button goes back to the menu, as before. Amends: ADR-0287 decision 11 (the next match only after the end of a match).
11. **Determinism.** The battle draws its value, its buildings and its shake from a random source seeded by the seed of the match; one seed always gives the same battle, and two runs of the demo with one seed reach the same state (`BattleTest.testSeed`, `DemoTest.testSameState`). Refines: ADR-0287 decision 13.

### Tests

12. `SpeedTest` (the speeds 1.5 times and the times 0.8 times the page for every kind, the stroke and the mine trip, the goblins faster); `EconomyTest`, `TrainTest`, `BuildTest` and `PanelTest` measure the new durations with their tolerances unchanged; `BattleTest` (the armies of both factions within 30 to 40 units, the setup on five seeds: both sides, the counts, the buildings, every unit on a passable cell and nearer its own front; the same battle from one seed; both sides losing units within 30 s; a decided battle ending before 180 s; the end 4 s after a wipe-out and at 180 s); `DemoTest` (the armies in place, the camera on the battle and following the director, a new battle 4 s after a wipe-out, the way back and the next match); `DirtTest` (a lone cell of mud, a block, the peat, the water counted, the drawn maps shaped); `ForestTest` (the pieces drawn, the quarters of the 47 shapes, a block auto-tiled and a tree felled updating its neighbours); `MapTest` and `MarshTest` (the ground rules, the new pixel hashes of the ground and forest layers); `BalanceTest` and `ShowcaseStringsTest` unchanged and green.

## Assumptions

Values the request did not give, taken by the batch; each is reversible in the named class:

- The walk factor 1.5 for every unit (`Kind`); gathering 1.25 times faster (`Labor`); training and building 0.8 times their time (`Kind`): "a bit faster" read as 20 to 25 %. The acceleration stays 12 m/s²: 14, 16, 18 and 24 m/s² each moved the distant balance out of its band (61 / 39 to 72 / 28).
- The animations at 0.08 s a frame (walk, carry) and 0.16 s (stroke), the factors of their actions.
- The battle: an equal value of 3,100 to 3,280 (goblins about 38 to 40 units, skeletons about 30 to 32, the skeletons costing more), 60 % close combat, rows of 10, fronts 7 m from the middle, a barracks and 2 farms a side (`Battle`). An attack-move every 3 s for the soldiers at rest: without it the armies rest after their first attack-move and no battle was decided within 180 s; with it 11 seeds of 12 were decided in 58 to 93 s. The longest battle 180 s, the end 4 s after a wipe-out.
- The demo always uses a random map, the battle needing the middle of the map open; the label `DEMO` is kept, so no new text.
- The moss keeps its plain tiles (the request named mud, water and dirt); a stump or rubble placed during a match does not reshape the dirt beside it.
- The grass over water: the water layer keeps its own shapes over a shore of mud, the grass meeting the water through the mud.

## Options considered

### Option A: a new decision superseding the points (chosen)

The accepted decisions are not modified; their index entries and the supersession map point here.

### Option B: auto-tile the ground with the engine

Rejected: the engine counts every neighbour that is not empty, and every cell of the ground is filled, so every cell would take the full shape; a rule of the engine for a family of tiles would be an engine change outside the batch. The game reads the same rules file over the mask of its dirt instead.

### Option C: keep the demo a match and start it with armies

Rejected: the armies of a match start at its town halls, at the corners of the map, and meet after a minute or more; the owner asked for the battle at once.

## Consequences

- Positive consequences: a livelier match with the same balance; the dirt and the forest read as areas with borders; the demo shows a large battle within seconds.
- Costs / constraints: the tables of values of [`features/real-time-strategy.md`](../features/real-time-strategy.md) still give the values of the page, amended here; the ground tileset grows from 31 to 127 tiles.
- Impact on modules and APIs: `lionengine-showcase` only (`Battle` and `Dirt` added, `Kind`, `Labor`, `Demo`, `PlayScene`, `Level`, `Maps` changed); no engine API changed.
- Impact on tests and documentation (including Android/DEX compatibility): the tests of decision 12; `docs/engine-features.md` updated; no new dependency; the change uses no API outside the Android levels already verified.

## Validation

Owner request of 2026-12-10; accepted on 2026-12-10 as the record of that request. The values under "Assumptions" are the batch's own and stand until the owner states others.
