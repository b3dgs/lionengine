---
title: A platform game
description: A scrolling platform game in the spirit of Fox Hop, built class by class.
---

# ![](/icons/platformer.svg) A platform game

The last chapter builds a real action game: a fox that runs and jumps through a scrolling level, with hedgehogs to avoid, coins to collect and a den to reach, under a camera that follows it.

![Fox Hop, the platform game of the showcase: a fox in a meadow, platforms and collectibles](/shots/fox-hop.png)

You build a smaller game than Fox Hop, the platform game of the engine showcase, step by step:

- a level made in a map editor (Tiled), loaded as a tile map with its objects;
- a fox with gravity, jumps and collisions against the level;
- a camera that follows the fox, and background layers that move slower;
- coins to collect, hedgehogs that walk back and forth, and a den that ends the level;
- sounds for a jump, a coin, a hurt fox and a cleared level (the game has no music).

The game is split into small classes, and each page explains one or two of them, in the order you would write them:

| Page | Classes | Role |
|---|---|---|
| The plan | all of them | what the game does, and how to run it |
| The level | `PlatformerAssets`, `LevelWorld` | the Tiled level, the images, the world of objects |
| The fox | `Fox`, `FoxControl` | the hero: gravity, run and jump |
| Camera and background | `PlatformerCamera` | following the fox, parallax layers |
| Coins and enemies | `Area`, `Coins`, `Hedgehogs`, `Patrol` | the things to collect and to avoid |
| Rules and drawing | `Level`, `LevelView`, `PlatformerSounds` | what happens at each step, and what is drawn |
| Wiring and tests | `Platformer`, `PlatformerDesktop` | the scene, the window, and a headless test |
| What Fox Hop adds | | what the full showcase game has on top |

The full code is an example of the engine, so it always compiles.
