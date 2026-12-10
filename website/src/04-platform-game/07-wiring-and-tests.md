---
title: Wiring and tests
description: Build the scene that runs the level, open the window, and test the whole game without a display.
examples:
  - Platformer
  - PlatformerDesktop
---

# Wiring and tests

At the end of this page you know how the classes are tied to the game loop, and how a test plays the game without a window. The code comes from the examples `Platformer` and `PlatformerDesktop`.

## The idea

So far every class does one small thing. `Platformer` ties them together with the **composition** style of the engine: no base class to extend. You create the objects, and a `GameWiring` runs the loop with a scene that you describe.

The window, the keyboard and the sound device are not in `Platformer`: they come from outside. That is what makes the whole game testable.

## The resources

The images, sounds and the level sit next to the classes, in the folder of the package. A `ClassPathProvider` finds them in the class path.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Platformer.java#platformer-resources{java}

## The scene

`start` builds a `WorldScene` from the pieces of the previous pages and starts the loop with it.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Platformer.java#scene-wiring{java}

Read the builder as the order of a frame:

- the **step**: the world updates the objects (control, hedgehogs, jump, gravity, movement, collisions with the tiles), then `onStep` plays the rules of the level, then the camera follows;
- the **frame**: the two background layers, the tile map, then the `layers` callback, which draws the objects.

## The window

`PlatformerDesktop` is the only class that names AWT. It creates an `AwtPlatform` with a logical frame, and a window two times larger, scaled to fit.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerDesktop.java#desktop-main{java}

The wiring takes the platform, the clock and the audio as **parameters**:

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerDesktop.java#desktop-wire{java}

The keyboard of the window is connected to the input state of the game by an `AwtInput`, through the inbox of the loop, and the audio backend is opened on the same inbox. To run the game somewhere else, such as a phone, you only replace this class.

## Test the whole game without a window

The class `PlatformerTest` calls the same `wire` method with a headless platform, a recording renderer, a clock the test advances by hand, and a fake audio backend. It sends the events of real keys, and checks:

- the fox falls, lands, and jumps with its sound;
- running right takes the three coins of the ground, with one sound each;
- a hedgehog and a pit send the fox back to the start, with the hurt sound;
- the den clears the level, and the fox no longer obeys the keys;
- a frame draws the sky first, and closing the game releases its images.

The rules are also tested alone, with no world at all: `AreaTest`, `CoinsTest`, `PatrolTest` and `LevelViewTest` call plain methods with plain numbers. That is the reward for keeping the rules free of engine types.

::: tip Going further
Run the whole module build with `mvn -B -pl lionengine-examples -am verify`: it compiles every example and runs these tests, so a change to the engine that breaks the game is caught at once.
:::
