# ADR-0376 — Launchers give the scale of their game and, where they have both, the sprite of an object file

- Status: ACCEPTED
- Date: 2026-12-12
- Decision makers: project owner (2026-12-12: every recommended option of [`object-editors.md`](../features/object-editors.md), decisions 1 to 14, and every choice proposed by the batches of this run validated); agent for the names and the details below, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-012`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none; applies decisions 8 and 10 of [`object-editors.md`](../features/object-editors.md) to the launchers of [ADR-0367](0367-game-launchers-open-the-desktop-editor-window.md), over the game data of [ADR-0370](0370-game-data-of-the-object-editors-resources-of-a-file-and-trait-ids.md)

## Context

Batch 3 gave the editor registry the scale of a game (`EditorRegistry.setPixelsPerMeter`, 16 by default) and the sprite of an object file (`addObjectSprite`); batches 5 and 7 draw the shapes and the sprite of an object with them. Without game data, every game would be shown at the scale of the particle preview. Batch 8 gives that data in the launchers of the six showcase games and in the example launcher `BombEditor`, and writes it in the recipe "Extending the editor for a game" of [`game-development-guide.md`](../game-development-guide.md). The page asks the scale of each game from its camera setup (its view width in meters against its logical width in pixels), a sprite where a game has both an object file and its sheet file, and says that a game with no meters keeps the default and says so in its launcher.

## Decision

1. **The scale of a showcase game (decision 10, option A).** Each launcher of `showcase-editor` gives its game's scale through `GameRegistration.register(registry, game, actions, pixelsPerMeter)`, which now takes it (a package-private helper, nothing public). The scale is the one of the camera of the game at zoom 1, the logical width `Game.WIDTH` divided by the view width in meters, and the launcher names that view width as a package-private constant (`VIEW_WIDTH`) next to `PIXELS_PER_METER`, with the scene of the game that builds the camera named in its Javadoc (the view widths are package-private constants of the games, which a launcher outside the package cannot read, and the games are not changed by this batch):
   - Fox Hop: 20 meters, 32 pixels a meter (`PlayScene`);
   - Star Moth: 20 meters (`Tuning.WIDTH`), 32 (`PlayScene`);
   - Grim Hollow: 20 meters (`Tuning.VIEW_WIDTH`), 32 (`PlayScene`);
   - Pearl Puff: 40 meters, 16 (`MatchScene`);
   - Bog and Bone: 16, given as a constant, since its world is drawn in a viewport of 512 by 348 pixels of the 640 by 360 frame at 16 pixels a meter (`Lens.SCALE`), so the logical width over a view width would give another number;
   - Neon Rally: 1, the court unit being one pixel of the frame and its camera showing as many units as the frame has pixels (`Court`): decided here, owner decision of 2026-12-12, in preference to the default of 16, which would draw a shape of a court unit sixteen times too large; its Javadoc says the game has no meters.
2. **The sprites of the showcase games: none (decision 8, option A, a gap).** No showcase game has both an object file and a sprite sheet file: Fox Hop has the object files `levels/post.json` and `levels/light-crate.json` and no sheet file; Star Moth, Grim Hollow and Bog and Bone have sheets and no object file; Pearl Puff and Neon Rally have neither. The launchers give no `addObjectSprite`, and say so; the object tab lets the user choose a sprite for Fox Hop, kept in the editor's state. A launcher gives the pair when its game gains both files; no game code is changed here.
3. **The example launcher.** `BombEditor` gives the scale 16 (`PIXELS_PER_METER`) and the sprite of the hero of the editor examples: the object file `objects/hero.json` drawn with the animation `walk` of the sheet `hero.json` (`SPRITE_OBJECT`, `SPRITE_SHEET`, `SPRITE_ANIMATION`), the same pair `ObjectPreviewExample` registers. The bomb object file has no sheet, so it has no sprite. The three strings are repeated as constants in `BombEditor` and not taken from the `editor` examples: the package rule of the module forbids the package `ecs` to use its sibling package `editor`; `BombEditorTest.testGameData` checks that they equal those of the examples.
4. **The recipe.** The step 1 of the recipe of the guide gains the scale (`registry.setPixelsPerMeter`, computed from the camera) and the sprite of an object file (`registry.addObjectSprite`), with the default of 16 and the choice in the tab for a file the game gives none.
5. **Tests.** `ShowcaseGameDataTest` (`showcase-editor`): the scale each launcher gives, from the camera of its game, and no sprite given for the object files of Fox Hop; `BombEditorTest.testGameData` (`examples`). The existing tests (`ShowcaseDataTest`: `validate` over every data file of the showcase with its launcher) pass unchanged.

## Options considered

- Reading the view width from the game (rejected): the constants are package-private in each game, and an accessor would change game code, which this batch leaves alone.
- The default scale for Neon Rally (rejected): its units are pixels, not 16 pixels a meter.
- A sprite for Fox Hop from a sheet of another game, or a new sheet in its data (rejected): it would be invented data; the page says the Fox Hop meadow folder gets the scale only.
- A scale in each game's own class (rejected): the games stay unaware of the editor (no engine or game module depends on it).

## Consequences

- Positive consequences: the object tab draws the shapes of Fox Hop, Star Moth and Grim Hollow at 32 pixels a meter, those of Pearl Puff and Bog and Bone at 16, as their cameras do; a game or an example finds the three calls in one recipe.
- Costs / constraints: a launcher repeats the view width of its game, so a change of the camera of a game needs the same change in its launcher (no test reads the package-private constants of the games); no sprite is given by the showcase until a game has an object file and its sheet.
- Impact on modules and APIs: `showcase-editor` (package-private constants and the `GameRegistration` helper), `examples` (`BombEditor`: three public constants, `PIXELS_PER_METER` and the sprite names). No public API of the engine, no engine module and no shared module changed; desktop only.
- Impact on tests and documentation (including Android/DEX compatibility): `ShowcaseGameDataTest`, `BombEditorTest`; [`../features/object-editors.md`](../features/object-editors.md) (State, batch 8, the page done), [`../game-development-guide.md`](../game-development-guide.md), [`../engine-features.md`](../engine-features.md) (the "Editor" area), [`../api-index.md`](../api-index.md) and [`../traceability.md`](../traceability.md) through their sources. `examples` is shared with the Android examples application: `BombEditor` is a desktop class that the application does not use, as before.

## Validation

Decisions 8 and 10 taken by the owner on 2026-12-12 (the recommended options of the page); the scales read from the cameras of the games, the scale of Neon Rally, the absence of sprites and the constants of `BombEditor` decided by the agent under that delegation (owner decision of 2026-12-12), reviewed in the pull request; reversible by a superseding ADR. Checked in a window on 2026-12-12 under `xvfb-run`: the window over the registry of `FoxHopEditor` and its data folder `meadow` opened `levels/post.json`, its preview at the scale 32 (`getScale()`), the outline of its rigid box of 0.4 by 4.5 meters 13 by 144 pixels tall; the window over `GrimHollowEditor` and its folder `hollow` opened `sheets/goblin.json`, its cells outlined and numbered over the image of the goblin, the first animation marked (screenshots looked at, not committed).
