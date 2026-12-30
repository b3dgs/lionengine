# Tutorials

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Make a complete small game with a board, keyboard and mouse input and sounds (the Tic Tac Toe of the tutorial website)

- Module: `examples` over `runtime`, `graphics`, `input-api`, `audio-api`, `resources`, `platform-awt`, `render-awt`, `input-awt`, `audio-javasound`
- Types: `Board`, `BoardView`, `BoardInput`, `GameSounds`, `TicTacToeScene`, `TicTacToeDesktop`
- Example: `TicTacToeDesktop`
- Since: 11.0.0

One class per role: `Board` holds the rules and no engine type; `BoardView` loads a `SheetGroup` on enter, draws with `Sprite.render(commands, x, y)` and `BitmapFont.draw`, and maps a mouse point to a cell; `BoardInput` reads actions from `BindingsBuilder` bindings, advancing its `InputState` once per step; `GameSounds` plays three WAV files loaded through a `ShortSoundCache`; `TicTacToeScene` loads in `enter`, plays in `update`, only draws in `render`, releases in `exit`; `TicTacToeDesktop` opens the window. The images and sounds are packaged next to the classes (`ClassPathProvider`). `TicTacToeSceneTest` plays whole rounds headless

## Make a small platform game step by step: a level made in Tiled, a hero with gravity, run, jump and collisions, a following camera, a parallax background, coins, a patrolling enemy and a goal (the platform game of the tutorial website)

- Module: `examples` over `composition`, `ecs`, `traits`, `tilemap`, `camera`, `graphics`, `scenery`, `input-api`, `audio-api`, `resources`, `platform-awt`, `render-awt`, `input-awt`, `audio-javasound`
- Types: `Platformer`, `PlatformerAssets`, `PlatformerSounds`, `LevelWorld`, `Fox`, `FoxControl`, `Hedgehogs`, `Patrol`, `Coins`, `Area`, `Level`, `PlatformerCamera`, `LevelView`, `PlatformerDesktop`
- Example: `PlatformerDesktop`
- Since: 11.0.0

One class per role: `PlatformerAssets` loads the level with `TiledMapLoader.loadLayers(sheets, key)`, the sprite sheets (pivots at the feet), a font and two `ParallaxLayer`s; `LevelWorld` registers the traits and the standard systems; `Fox` creates the hero and `FoxControl`, a `GameSystem` at slot 500, turns its actions into velocity and jump; `Hedgehogs` patrol, `Coins` and `Area` hold the overlap rules; `Level` places everything from the objects of the Tiled map and plays the rules in the step hook; `PlatformerCamera` follows the fox with a dead zone, inside the map; `LevelView` draws what moves, interpolated; `Platformer` wires `GameWiring` and `WorldScene.builder(...).tileMap(map, collision).background(...).onStep(level::update).layers(view::render)`. `PlatformerTest` plays the level headless with key events
