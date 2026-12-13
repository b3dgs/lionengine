---
title: The plan
description: What the platform game does, how its classes fit together, and how to run it.
examples:
  - Platformer
  - PlatformerDesktop
---

# The plan

At the end of this page you know what the game does, which class does what, and you have run it. The code of the whole chapter is the package `tutorial.platformer` of `lionengine-examples`, and its entry point is `PlatformerDesktop`.

![The platform game: the fox jumps over a bench in a meadow, the counter in the top-left corner shows 3 coins out of 12](/shots/platformer.png)

## The idea

The player controls a fox in a side view. The level is one long strip, wider than the screen, so the camera scrolls to follow the fox. The rules fit in a few lines:

- the arrows or A and D make the fox run, and the space bar, the up arrow or W make it jump (a longer press, a higher jump);
- coins are collected by touching them, and a counter shows how many are taken;
- hedgehogs walk back and forth. A hedgehog that touches the fox, or a fall into a pit, puts the fox back at the start (the coins taken stay taken);
- the den at the end of the level clears it: the fox hides inside and the message *LEVEL CLEAR!* appears.

A level is data, not code. It is a Tiled map with a tile layer and an object layer: the start of the fox, the coins, the paths of the hedgehogs and the den are objects placed in the editor. The game reads them when it starts.

## Units and coordinates

The game logic works in meters and seconds, with X to the right and Y **up**. One tile of the level is one meter. Only the drawing converts to pixels, with Y down. Keeping the two apart makes the rules simpler to read and to test.

## The classes

Each class has one job, and most of them know very little about the engine:

| Class | Job |
|---|---|
| `PlatformerAssets` | loads the level, the sprite sheets, the font and the background images |
| `LevelWorld` | the world of objects and the systems that move them |
| `Fox`, `FoxControl` | the fox, and the control that turns the keys into a run and a jump |
| `PlatformerCamera` | the camera that follows the fox |
| `Area`, `Patrol` | plain arithmetic: rectangles and the walk of a hedgehog, no engine type |
| `Coins`, `Hedgehogs` | the things to collect and to avoid |
| `Level` | the rules, played after the world has moved |
| `LevelView` | draws the objects of the level |
| `PlatformerSounds` | the four sounds |
| `Platformer` | the scene, wired to the game loop |
| `PlatformerDesktop` | the window, the keyboard and the sound device |

Notice that the rules (`Level`, `Coins`, `Area`, `Patrol`) and the drawing (`LevelView`) are separate classes. The rules never draw, and the drawing never changes the game.

## Run it

You need JDK 21 or later and Maven 3.9, and a display. From the root of the repository, build once, then start the class:

```bash
mvn -B -q install -DskipTests
```

```bash
mvn -B -q -pl lionengine-examples dependency:build-classpath -Dmdep.includeScope=runtime -Dmdep.outputFile=target/examples-cp.txt
```

```bash
java -cp "lionengine-examples/target/classes:$(cat lionengine-examples/target/examples-cp.txt)" com.b3dgs.lionengine.examples.tutorial.platformer.PlatformerDesktop
```

On Windows, separate the paths of the class path with `;` instead of `:`. Or run `PlatformerDesktop` from your IDE. Close the window to stop the game.

::: tip Going further
Read the classes in the order of the pages, and run the game after each one. The next page starts with the level, because every other class reads from it.
:::
