---
title: The base mechanics
description: The game loop, scenes, resources and render commands, the four mechanics every LionEngine game uses.
examples:
  - GameLoopExample
  - SceneExample
  - ResourcesExample
  - SpriteExample
---

# The base mechanics

Every game uses the same four mechanics: a loop that advances time, scenes that split the game, resources that load files, and render commands that draw. At the end of this page you can follow one frame from the clock to the screen.

The snippets come from the examples `GameLoopExample`, `SceneExample`, `ResourcesExample` and `SpriteExample`. The first three run without a window, so you can run them as plain Java programs.

## The idea

| Mechanic | In one sentence |
|---|---|
| Game loop | Advances the simulation in fixed steps and draws once per turn. |
| Scenes | Split the game into parts: an intro, a menu, a level. |
| Resources | Find and load a file from a key such as `sprites/hero.png`. |
| Render commands | The game says what to draw; a backend draws it. |

## The game loop

The simulation always advances in **fixed steps**, 60 per second by default, whatever the speed of the machine. Drawing happens once per turn of the loop and blends the last two steps, so the motion stays smooth.

1. Deliver what arrived since the last turn: input, window events, finished loads.
2. Add the real time that passed to a time bank.
3. While the bank holds a step, run one update step and take it out of the bank.
4. Draw once.

A slow machine runs several steps before one drawing: it skips drawings, never steps. This is why the game behaves the same at any frame rate.

You give a `GameLoop` two callbacks, one for the update and one for the render:

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/runtime/GameLoopExample.java#loop-callbacks{java}

A few things to notice:

- `update` receives the length of a step in seconds: multiply your speeds by it;
- `render` receives `alpha`, where you are between the last two steps, from 0 to 1;
- the loop itself reads a `Clock`. The platform gives it the system clock; the example gives it a simulated one, so it runs instantly and always gives the same result.

## Scenes

A scene is one part of the game. Exactly one is active, and a `SceneManager` switches between them between two turns, never in the middle of a step. A scene has a lifecycle:

| Moment | What you do |
|---|---|
| `enter` | load what the scene needs |
| `update` and `render` | run each turn |
| `exit` | the scene is left |
| `dispose` | release what the scene loaded |

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/runtime/SceneExample.java#scene-lifecycle{java}

A scene asks for the next one with `switchTo`, and the switch applies at the next frame boundary:

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/runtime/SceneExample.java#scene-switch{java}

When a game has many scenes, a `SceneFlow` declares the links in one place: scenes only say what happened, and the flow decides where to go. See `SceneFlowExample`.

## Resources and resource keys

A file has a **key**, a `ResourceKey` such as `text/greeting.txt`. Your game never opens a path: it builds a `Resources` with an ordered list of providers (a folder, an archive, a memory store, Android assets) and asks for the key. The first provider that has it answers.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-keys{java}

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-read{java}

Notice that the code that opens the stream closes it, and that a key no provider has raises a `ResourceException`. Providers give you the same game on desktop and on Android: only the list of providers changes.

## Draw with render commands

Your game does not draw pixels. In the render step it adds **commands** to a `CommandBuffer`: which image, where, how big, which layer. A `RenderBackend` presents them: a Java AWT one, an OpenGL one, or a recording one for tests.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-render{java}

Rendering never changes the game state: it only describes a frame. This is why the same game can be drawn by any backend.

## The platform runs it all

The platform opens the window, owns the thread that runs the loop, and hands you its events. One thread, the runtime thread, owns the whole game state. Other threads, such as the window or the sound output, never touch it: they drop messages in an inbox that the loop empties at the start of each turn.

![A sign in the top-left corner and a hero walking to the right on a black background, drawn by the render commands of a scene](/shots/sprite.png)

::: tip Going further
The chapter "The basics" builds on these four mechanics, starting with sprites. For everything else a game can do, read the next page.
:::
