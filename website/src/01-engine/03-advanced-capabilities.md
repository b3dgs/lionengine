---
title: Advanced capabilities
description: What a game can add on top of the base mechanics, grouped by theme.
---

# Advanced capabilities

Once the base mechanics run, the engine offers many more areas. This page is a map: it groups them by theme and names each one, so you know what exists before you need it.

Every area listed here is *Available*: it is implemented, tested and has an example. The full list, with its state, is in `docs/engine-features.md` of the repository.

## The idea

You add a capability only when your game needs it. Each one is a module you link, with its own example in `lionengine-examples`. Nothing here is mandatory.

| Theme | Areas |
|---|---|
| World and gameplay | objects, tile maps, camera, collision, rigid bodies, game AI, real-time strategy |
| Graphics effects | lights, raster effects, depth, perspective floor, particles, texture atlas |
| Interface and text | text, interface widgets, inventory, tweens and timers |
| Sound and input | audio, input |
| Players and network | multiplayer and network, save data |
| Tools | scene composition, frame capture, debug overlay, editor |

## World and gameplay

Game objects are built from composable behaviors and processed by ordered systems. Tile maps load levels, with tile collision, and a camera follows, zooms and shakes. Collision is kinematic (circles, rays, swept moves), and an optional module adds rigid bodies. Game AI covers path finding, steering and state machines, and a real-time strategy area adds units, orders and fog of war on top.

![The game Bog and Bone: a real-time strategy scene with a mini-map, a selected goblin digger, its command buttons and a base under attack](/shots/bog-and-bone.png)

## Graphics effects

Lights and layer effects add glows and shadows with blend modes. Raster effects change the colors of the image line by line, for a gradient or a water line. Depth gives a 2.5D look to a corridor or a flight, and the perspective floor draws a ground that recedes to the horizon. Particles and a texture atlas complete the set.

![A corridor of columns in front of mountains, drawn with a depth effect: the columns grow as they get closer](/shots/depth-scene.png)

![A green checkered floor receding to the horizon under a mountain range and clouds, with a line of text showing the settings of the effect](/shots/perspective-floor.png)

## Interface and text

Text is drawn from bitmap fonts, and interface widgets make menus and panels. The inventory area holds items in a grid, with a panel to show it. Tweens, timers and easing animate values over time without code of your own in the update step.

## Sound and input

Audio plays short sounds on voices with priorities and streams music, with volume groups. Input maps keys, mouse, touch and gamepads to actions, so players can rebind them and one game code works with any device.

## Players and network

Multiplayer uses one machine as the server, the reference of the game, with prediction for the local player. It brings a player list and a chat. Save data stores the progress of a player.

![The game Star Moth: a shooter where a ship fires blue bolts at asteroids in front of a purple nebula, with a score and lives at the top](/shots/star-moth.png)

## Tools

Scene composition gives a ready-made scene: a world, its views for split screen, a tile map, a scrolling background and music. Frame capture reads the frame that was just drawn, for a screenshot or a test. A debug overlay shows frame times, draw calls and collision boxes. A desktop editor edits the data files of your game, its levels included, and shows them drawn by the engine.

::: tip Going further
The games of `lionengine-showcase` use many of these areas together. The next chapters build two small ones, step by step.
:::
