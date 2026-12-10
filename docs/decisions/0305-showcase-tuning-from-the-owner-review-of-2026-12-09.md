# ADR-0305 — Showcase tuning from the owner review of 2026-12-09

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (the explicit request of 2026-12-09 listing the changes below, played and reviewed on the seven showcase games); the values the request left open were chosen by the batches and are listed under "Assumptions"
- Related requirements: `REQ-DOC-001`, `REQ-UI-001` to `REQ-UI-005`, `REQ-DYN-005`, `REQ-STD-016`
- Open questions resolved: none; raised: `OQ-256`
- Supersedes / superseded by: supersedes, in part, the points listed in "Decision" in [ADR-0112](0112-pearl-puff-and-the-shared-showcase-package.md), [ADR-0133](0133-fox-hop-the-platform-game-showcase.md), [ADR-0148](0148-star-moth-the-shooter-showcase.md), [ADR-0183](0183-grim-hollow-the-hack-and-slash-showcase.md), [ADR-0185](0185-neon-rally-option-pages-paddle-smoothness-and-animated-background.md), [ADR-0188](0188-grim-hollow-options-ranged-weapons-random-hollow-and-living-scenery.md), [ADR-0225](0225-ui-widgets-batch-6-showcase-games-on-ui.md), [ADR-0283](0283-bog-and-bone-batch-1-the-world-the-selection-and-the-moves.md), [ADR-0284](0284-bog-and-bone-batch-2-the-economy-and-the-buildings.md), [ADR-0286](0286-bog-and-bone-batch-4-combat-fog-and-the-end-of-a-match.md), [ADR-0304](0304-moonlit-colonnade-a-depth-demo-in-the-showcase.md) and, for the solids step, [ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) and [ADR-0257](0257-rigid-bodies-batch-5-coexistence-with-kinematic-collision.md); their bodies are not modified

## Context

On 2026-12-09 the owner reviewed the showcase games and asked for a series of changes, made the same night in eight batches (commits `3af6a54` to `e64140e` of the branch): the gameplay settings on the main menu, the feel of Fox Hop, Star Moth, Moonlit Colonnade, Grim Hollow and Bog and Bone, and one fix of the engine solids step. Each change contradicts a sentence of an accepted decision of a showcase game, whose body must not be rewritten. This decision records the new values and rules in one place, names the decision each one amends, and lists the values the owner did not state and the batches chose.

## Decision

Each point is an owner request unless it appears under "Assumptions". "Amends" names the decision of an accepted ADR that no longer holds for the point; the rest of that decision stands.

### Menus (all games except Moonlit Colonnade)

1. **Gameplay settings on the main menu.** The options page holds the technical settings only; the settings that change the play sit on the main page above `PLAY`, separated from `PLAY`, `OPTIONS` and `QUIT` by one empty row (a gap, not a selectable row: `MenuRow.isGapBefore`, `MenuWidgets.getHeight`). Moved: Fox Hop `LIVES` and `HEALTH`; Pearl Puff `DIFFICULTY` and `LIVES`; Neon Rally `SPEED`; Grim Hollow `MONSTERS` and `MAP`; Bog and Bone `FACTION`, `COMPUTER` and `MAP`. Star Moth keeps `SHIELDS` on its main page and gets an options page (`DISPLAY`, `RESOLUTION`, `CRT`, `MUSIC`, `EFFECTS`, `RUMBLE`, `LANGUAGE`). Left on the options page, the owner not having named them: Neon Rally `SMOOTHNESS`, `LENGTH` and `VIEW`, Grim Hollow `LOOT` and `WEATHER`, Bog and Bone `FOG`. The saved settings keep their names and values. Amends: ADR-0133 decision 6, ADR-0112 decision 3, ADR-0185 decision 1, ADR-0188 decision 1, ADR-0283 decision 16 (and the pages of `features/real-time-strategy.md`), ADR-0148 decision 5 (one page).
2. **The menu opens on `PLAY`**, the first selectable row being a setting. Amends: ADR-0225 decision 7 (the focus starts on the first option at each entry) and decision 5 (the rows keep their height: a gap row now sits between the settings and `PLAY`, and a page keeps a margin above its help line).

### Fox Hop

3. **Camera.** The look-ahead is 1 m (it was 2 m) and eases toward the facing direction with a time constant of 0.5 s instead of jumping with the turn. Amends: ADR-0133 decision 5.
4. **Walkers.** Every walker (the hedgehog and the beetle) turns back where no ground is under its feet one tile ahead, at a wall or at a ledge; none walks off a ledge or into the water. Amends: ADR-0133 decision 1 (the beetle turned at walls only and walked off ledges).
5. **Bonus blocks.** A block already used draws no acorn when hit again. The bonus block at column 17 could not be reached by the jump of decision 2 of ADR-0133: it is one row lower (row 5, replacing the brick under it), and `LevelTest` checks that every bonus block can be reached. Refines: ADR-0133 decisions 2 and 3.
6. **Jump key.** The up arrow jumps in addition to the key of the settings (and a gamepad button). Amends: ADR-0133 decision 6 (jump bound to the arrows and space by default: the arrows run only).

### Moonlit Colonnade

7. **Walk.** The sway is 0.48 m to each side (0.6) and the bob 4 cm (5), 20 % less. Amends: ADR-0304 decision 6.

### Star Moth

8. **Fire rate.** The reload between two shots is 0.2 s (0.17 s): 15 % fewer shots a second. Amends: ADR-0148 decision 2.
9. **Spark.** Every eighth foe shot down leaves a spark (every seventh). Amends: ADR-0148 decision 2.
10. **Mouse.** With a mouse the moth follows the pointer at all times while it is inside the frame (catching up at 2.5 times its speed at most), the button only fires, and the system cursor is hidden during a flight (`SystemCursor`, ADR-0277) and shown again in the menu. Amends: ADR-0148 decision 5 (the moth followed the pointer while its button was held).

### Neon Rally and Bog and Bone, images only

11. **Neon Rally backdrop.** The lines of the grid are drawn a few pixels beyond the visible edges so that the borders are fully drawn. No rule of ADR-0104, ADR-0107 or ADR-0185 changes.
12. **Bog and Bone heads-up display.** A masonry texture (`images/hud.png`, made by the asset script) is drawn over the frame of the top bar and of the side panel. Adds to: ADR-0285 decision 4.

### Grim Hollow

13. **Trees fade.** A tree whose leaves the soldier stands behind fades to half clear and back in 0.25 s instead of switching. Amends: ADR-0188 decision 10.
14. **Prop footprints.** A rock, small stones, a bush, a stump, a grave and a cross stop a walker and a shot by their visible base, not by the whole cell: 0.8 by 0.5 m, 0.7 by 0.35 m, 0.7 by 0.45 m, 0.6 by 0.4 m, and 0.6 by 0.35 m for a grave and a cross, standing on the foot of the cell. Other solid tiles keep the cell. Amends: ADR-0183 decision 2 (a solid tile of the things layer stops by its cell).
15. **Ground corners.** The dirt and the ash get rounded tiles (88 to 95) where only a diagonal neighbor is grass, and the edge of the ash is scorched in a dither. Amends: ADR-0183 decision 2 (the tiles of the ground).
16. **Shield.** With a shield worn, the right button raises it toward the pointer once a swing is over (when the inventory screen leaves the pointer to the hunt). Raised, the soldier walks at half speed, neither runs nor swings, and a blow from the front, within 90 degrees of the aim, takes half of its damage after the armor, at least 1. A blow that lands within 0.2 s of the raising is parried: no damage, no knock back, a spark and the hit sound. The raised shield is drawn lifted and shifted toward its side (the sheet has no guard pose). The menu shows the control on a help line (`menu.guard`, six languages). The gamepad and the touch play do not raise it (the hunt has no gamepad; the touch pad has no free button). Amends: ADR-0183 decision 5 (a blow takes `damage x 12 / (12 + armor)`) and decision 9 (controls: the mouse swings with the primary button; the secondary button is now the shield).
17. **Rain sound.** The rain is heard only while at least a quarter of its drops (24 of 96) are drawn, at the volume of the drops (`GameSounds.setGain`), and falls silent with them and when the hunt is left. The fire crackle (heard within 4.5 m) is unchanged. Amends: ADR-0188 decision 9 (rain heard for the whole of its weather).

### Bog and Bone

18. **Attack posts.** A close combat unit ordered to attack (`ATTACK`) holds its own post around its target (`Posts`): 5 posts at 0.8 m (within its range, outside its separation radius) and 12 waiting posts at 1.6 m around a unit; around a building, the cells beside its sides, then its corners and the next ring. The nearest open post goes first, and a nearer unit takes a post from a farther one on its way with a margin of 0.5 m; the order is deterministic (the order of the minds, no randomness, no hash iteration). The unit walks to its post, round a target unit and not through it, and strikes within range once at its post, or alone, or held at rest off it for 0.5 s. Targets a unit chose itself (a look, an answer, an attack-move) keep the previous behavior. Amends: ADR-0286 decisions 5, 6 and 8 for the units ordered to attack.
19. **A striker at its post does not step aside.** The turn of the push of a unit at rest by 45 degrees counter-clockwise applies to a unit at rest that does not strike from its post. Amends: ADR-0284 decision 16.

### Engine: the solids step of `traits`

20. **A solid box that changes size.** For a solid object whose bounding box changed size during the step (the box of a turning rigid body, ADR-0257 decision 6), a rider is carried vertically by the displacement of the top of the box, and a mover is pushed out by the side of the box that moved toward it (the direction of the centers decides for a mover inside a box that grew on both sides). A box of constant size behaves as before. Amends: the carrying of a rider by the displacement of the box center (ADR-0210 decision 4) and the box handed to the movers (ADR-0257 decision 6) for a box that changes size; a remainder is opened as `OQ-256`.

## Assumptions

Values the request did not give, taken by the batches and reviewed in this change; each is reversible in `Tuning` (or the named class):

- Shield: half of the damage after the armor (`Tuning.GUARD_KEEP` 0.5, at least 1), parry window 0.2 s (`Tuning.PARRY_WINDOW`), arc of 90 degrees (`Tuning.GUARD_ARC` 0, a cosine), half speed while raised (`Tuning.GUARD_SLOW` 0.5), the right button as the control.
- Star Moth: a spark every 8 foes (`Tuning.SPARK_EVERY`; a 15 % cut has no exact integer value of a deterministic count, 8 gives 12.5 % fewer), a reload of 0.2 s (`Tuning.RELOAD`, 15 % fewer shots).
- Rain heard from 24 drops (`Weather.HEARD_DROPS`, a quarter of the drops): the owner heard a water sound with no rain in sight, and the game has no water sound, so the batch took the cause to be the rain sound ringing on after its drops (an assumption).
- Bog and Bone attack posts: 5 at 0.8 m and 12 at 1.6 m (`Posts.INNER`, `INNER_POSTS`, `OUTER`, `OUTER_POSTS`), margin 0.5 m. Posts are not applied to the targets a unit chose itself: they moved the balance test of the close combat from 51 / 49 to about 30 / 70, and a change of that balance needs its own decision (ADR-0272 decision 15).
- Fox Hop camera: look-ahead 1 m, eased with a time constant of 0.5 s (`PlayScene.LOOK_AHEAD`, `LOOK_EASE`).
- Prop footprints of decision 14: the sizes of the visible bases as drawn in the tileset.
- Menus: which settings count as gameplay (the lists of decision 1); the rows not named stay on the options page.
- Neon Rally backdrop: the cause (the grid lines stopping short of the edges) was a guess, not verified on a screen.

## Options considered

### Option A: a new decision superseding the points (chosen)

The accepted decisions are not modified; their index entries and the supersession map point here.

### Option B: edit the accepted decisions

Rejected: an accepted ADR keeps its body (`AGENTS.md`, section 2).

### Option C: leave the contradictions in the documents

Rejected: a reader of ADR-0133 would learn that the beetle walks off ledges.

## Consequences

- Positive consequences: one place lists what the owner changed and what the batches assumed; the games and their tests, documents and decisions agree.
- Costs / constraints: a reader of an amended ADR must follow the supersession map; the assumptions stay assumptions until the owner states a value.
- Impact on modules and APIs: `lionengine-showcase` only, apart from `SolidPass` in `lionengine-traits` (no public signature changed); `MenuRow` gains `isGapBefore()` and `MenuWidgets` `getHeight()`, public helpers of the shared showcase package.
- Impact on tests and documentation (including Android/DEX compatibility): the tests of the eight batches (`CameraEaseTest`, `LevelTest`, `StageTest`, `SurroundTest`, `SoldierTest`, `WeatherTest`, `SceneryTest`, `FieldTest`, `SolidBodiesTest`, the layout tests of `MenuWidgetsTest` and the settings and strings tests of each game); `docs/engine-features.md` and `docs/features/real-time-strategy.md` updated; no new dependency; the changes use no API outside the Android levels already verified.

## Validation

Owner request of 2026-12-09; accepted on 2026-12-10 as the record of that request. The values under "Assumptions" are the batches' own and stand until the owner states others.
