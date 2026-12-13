---
title: Open the window and play
description: Create the window, wire the game loop, run the game, and test the whole game without a display.
examples:
  - TicTacToeDesktop
  - TicTacToeScene
---

# Open the window and play

At the end of this page you run the game, and you know how a test plays it without a window. The code comes from the example `TicTacToeDesktop`.

## The idea

The scene knows nothing about the platform. One last class creates what the scene needs and starts the loop. It is the only class of the game that names AWT, and the only one you change to run the game somewhere else.

## The window

The window of the desktop is an `AwtPlatform`: it is created with the size of the logical frame, a request for a windowed display four times larger than the frame (so that the small pixels are readable), and a scaling policy that fits the frame in the window. An `AwtRenderBackend` draws the frames in it.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeDesktop.java#desktop-main{java}

## The wiring

`wire` builds everything the scene needs, and it takes the backend, the clock and the audio as parameters, not as fixed choices. That is what makes it testable.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeDesktop.java#desktop-wire{java}

The order matters:

1. a `CommandBuffer` collects the draw commands of a frame, and a `SceneManager` holds the current scene;
2. the `GameLoop` runs the updates at a fixed rate, and renders after them: it clears the buffer, asks the scene to render, and presents the buffer;
3. the `InputState` uses the bindings of the game, and `AwtInput` connects the window to it, for the keyboard and the mouse;
4. the scene is created with all of this and made the current one.

## Run it

You need JDK 21 or later and Maven 3.9, and a display. From the root of the repository, build once, then start the class:

```bash
mvn -B -q install -DskipTests
```

```bash
mvn -B -q -pl lionengine-examples dependency:build-classpath -Dmdep.includeScope=runtime -Dmdep.outputFile=target/examples-cp.txt
```

```bash
java -cp "lionengine-examples/target/classes:$(cat lionengine-examples/target/examples-cp.txt)" com.b3dgs.lionengine.examples.tutorial.tictactoe.TicTacToeDesktop
```

On Windows, separate the paths of the class path with `;` instead of `:`. Or run `TicTacToeDesktop` from your IDE.

![Tic Tac Toe after a win: the three crosses of a diagonal are highlighted and the message says that X wins and that Enter starts again](/shots/tic-tac-toe.png)

## Test the whole game without a window

The class `TicTacToeSceneTest` calls the same `wire` method with a headless platform, a recording renderer, a clock the test advances by hand and a fake audio backend. It then plays real rounds:

- a round won with the keys, where each mark plays its sound and the last one plays the sound of a win, then Enter starts a new round;
- a round drawn with the mouse, where a click on a taken cell is refused without a sound;
- a frame drawn and recorded, then the scene left and its images released.

The test sends the events of a real keyboard and a real mouse to the platform, so it covers the input, the rules, the sounds and the drawing together, in a fraction of a second.

::: tip Going further
Ideas to extend the game:

- play against the computer: a class that chooses a cell for O, in the same shape as `BoardInput`, which answers with a cell;
- add a title screen as a second scene, and switch to the game from it;
- keep a score for each player and draw it;
- animate the marks when they appear, with the animation page of the previous chapter.
:::
