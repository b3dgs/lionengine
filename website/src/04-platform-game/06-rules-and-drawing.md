---
title: Rules and drawing
description: Play the rules of the game at each step, then draw the objects of the level and play the sounds.
examples:
  - Level
  - LevelView
  - PlatformerSounds
---

# Rules and drawing

At the end of this page the game has its rules (coins, hedgehogs, pits, the den), its drawing, and its four sounds. The code comes from the examples `Level`, `LevelView` and `PlatformerSounds`.

## The idea

Three jobs are kept apart:

- the **world** moves the objects (previous pages);
- the **rules** look at the result and decide what it means: a coin is taken, the fox is hurt, the level is cleared;
- the **view** draws what the level contains, and never changes it.

Because of this split, the rules run at a fixed rate with the update steps, and the drawing runs once per frame, with its own timing.

## The level

`Level` owns the world, the fox, the hedgehogs, the coins, the den and the camera. It creates all of them from the objects of the Tiled level: the start of the fox, then the coins, the paths of the hedgehogs and the den.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Level.java#level-create{java}

The call to `flush` makes the objects created above alive in the world. The camera is created last, because it follows the fox, which must exist.

## The rules

After the world has moved everything, the scene calls `update`, once per step. While the level is not cleared, the rules run in a fixed order.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Level.java#level-rules{java}

Read `play` as a list of questions:

1. did the fox just take off? Play the jump sound;
2. does the fox touch coins? Count them, and play the coin sound once;
3. is the fox inside the den? The level is cleared;
4. otherwise, did the fox fall into a pit, or touch a hedgehog? Put it back.

Falling into a pit is only a height test: the fox is lost when its feet go one meter under the bottom of the map.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Level.java#level-restart{java}

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Level.java#level-goal{java}

Notice that `restart` also snaps the camera to the fox, so that the view does not travel back across the level. The coins already taken stay taken.

## Which frame of the fox?

The fox sheet holds one animation for standing still, one for running, and a cell for rising and another for falling. A static method chooses the cell from the state of the fox, so that you can test it with plain numbers.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/LevelView.java#view-fox-frame{java}

The run animation advances with the **distance** run, not with the time: the feet follow the ground, and the fox does not skate.

## Drawing

`LevelView` is called once per displayed frame, after the background and the tile map. It draws in order, each command covering the ones before: the den, the coins, the hedgehogs, the fox (unless the level is cleared and it is inside the den), then the counter.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/LevelView.java#view-render{java}

The fox is the most interesting one. Its position is **interpolated** between the last two steps, so that it moves smoothly at any frame rate, and the world is converted from meters with Y up to pixels with Y down. A negative horizontal scale mirrors the sprite to face its run.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/LevelView.java#view-fox{java}

## The sounds

`PlatformerSounds` decodes each short WAV file once, when the game is created. Before the audio backend of the platform is attached, playing does nothing, so the game also runs without sound.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerSounds.java#sounds-load{java}

Playing returns at once: the game never waits for a sound.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerSounds.java#sounds-play{java}

::: tip Going further
Add a counter of the times the fox was hurt with the text of `LevelView`, or a seventh sound. A new sound is a new file in the resources, a key, and one more call in `Level`.
:::
