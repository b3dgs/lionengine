---
title: What is LionEngine
description: The purpose of LionEngine, its modular design, the platforms it runs on, and what it does not do.
---

# What is LionEngine

LionEngine is a library for making 2D games in Java. At the end of this page you know what it gives you, how it is cut into modules, where it runs, and what you will not find in it.

## The idea

LionEngine is a **library**, not a tool that makes the game for you. You write your game in Java against small engine contracts, and the engine runs it in a desktop window, on Android, or without any window at all, in a test.

Three principles shape everything else:

- **The core knows no frontend.** Nothing in the engine rules depends on a window system, a graphics API, an audio library or an input device. Those are plug-in modules that implement the engine contracts.
- **The same game everywhere.** Your game code talks to the contracts only, so one scene runs unchanged on every platform.
- **Testable and predictable.** The simulation advances in fixed steps, and a whole game can run in a unit test, with no display and no sound device.

## Take only what you need

The engine is a set of small modules, one library each. A game links the ones it uses: a game with no objects does not link the object modules, and networking is optional.

| Layer | What it holds | Modules |
|---|---|---|
| Core | units, data files, logging, resources | `lionengine-core`, `lionengine-resources` |
| Runtime | the game loop, scenes, events | `lionengine-runtime` |
| Media | images, sprites, backgrounds, sounds | `lionengine-graphics`, `lionengine-scenery`, `lionengine-audio-api` |
| World | objects, traits, camera, tile maps | `lionengine-ecs`, `lionengine-traits`, `lionengine-camera`, `lionengine-tilemap` |
| Platform and frontends | window, drawing, input, audio output | you pick them, see below |

The first four layers are **free of any frontend**: they compile and run the same wherever your game runs. The last layer is the only one that changes from one target to another.

## Pick a platform and a frontend

A platform opens the window (or the Android surface) and runs the loop. A render backend draws the frame. Input and audio have their own modules. You choose one of each for your target:

| Target | Platform | Render backend |
|---|---|---|
| Desktop, Java AWT | `AwtPlatform` | `AwtRenderBackend` |
| Desktop, OpenGL | `LwjglPlatform` | `GlRenderBackend` |
| Android | `AndroidPlatform` | `GlRenderBackend` |
| Test, no window | `HeadlessPlatform` | `RecordingBackend` |

::: tip The same code, three screens
The examples of `lionengine-examples` run one scene unchanged on AWT, LWJGL and Android. Only the launcher differs: it creates the platform, the renderer, the input and the sound for you.
:::

## Desktop and Android

On the desktop, you can draw with Java AWT, which needs no graphics card, or with OpenGL through LWJGL. On Android, the engine draws with OpenGL ES. Input follows the same rule: keyboard, mouse and gamepads on the desktop, touch and gamepads on Android, all read through the same actions in your game.

You do not write platform code in your game logic. If a type of your game mentions a window, a canvas or an activity, something is in the wrong place.

## What LionEngine is not

- **Not a visual game maker.** You write the game in Java. A desktop editor comes with the engine, but it is optional: it edits the data files of a game (levels, objects, sprite sheets, particles). You can also draw your maps with an outside editor such as Tiled.
- **Not a 3D engine.** It draws in 2D, with depth and perspective effects that stay 2D.
- **Not a full physics engine in its core.** Collision is kinematic. Rigid bodies exist as an optional module.
- **Not a scripting language.** Your game is Java code.
- **Not an online service.** Multiplayer is there, but matchmaking, server lists and relays are not.

::: tip Going further
The next page shows how a game runs inside the engine: the loop, the scenes, the resources and the drawing.
:::
