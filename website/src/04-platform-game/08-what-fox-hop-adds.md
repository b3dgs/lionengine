---
title: What Fox Hop adds
description: What the full showcase game has on top of the tutorial game, and where to read it.
---

# What Fox Hop adds

The tutorial game is small on purpose: one level, one fox, one kind of enemy. Fox Hop, the platform game of the engine showcase, is a complete game built with the same ideas. This page lists what it adds, so that you know what to look for when you read its sources.

![Fox Hop, the platform game of the showcase: a fox in a meadow with hedgehogs, coins and platforms](/shots/fox-hop.png)

Read its code in the [showcase sources](https://github.com/b3dgs/lionengine/tree/main/lionengine-showcase), in the package `meadow` and in the classes it shares with the other showcase games.

## A bigger world

- more enemies: beetles that walk fast, bees and bats that fly, and hedgehogs the fox can stomp, where the hedgehogs of the tutorial only hurt;
- bonus blocks, lives and health with hearts, a score and a time on the display;
- one-way planks, slopes, a moving plank over a pit, a lift and a crate that can be pushed;
- an optional stretch with rigid bodies of the dynamics module: crates to knock over, and a post that topples into a bridge.

## A richer picture

- a background in perspective (a plain that ends in a river, a ceiling of clouds) as well as the parallax layers of this chapter;
- effects drawn over the level: a coin rising from a block, the points of a stomp, the mark of a hit, a splash on the water;
- a camera that shakes on a hit;
- music, which the tutorial game does not have, as well as the sounds.

## A complete game around the level

- a menu with options, kept in a settings file between two runs: the lives and the health, the volumes of music and effects, the display, the keys (the player binds them by pressing them), and an optional CRT filter;
- six languages: English, French, Spanish, German, Portuguese and Italian, each with its strings file. The game takes the language of the system on the first run, and every text the player sees is in these files, never in the code;
- gamepads, with hot-plug and rumble;
- virtual touch buttons, shown when the game is played by touch;
- an Android launcher in the `android/showcase` folder of the repository, which runs the same game code.

## What to take from it

Look at how the large game is organized, not at its length. The ideas are the ones you used here:

- the fox and the monsters are objects of a world with standard systems;
- the level is data, loaded from a file: the level format of the engine, where the tutorial game reads a Tiled map;
- the rules, the drawing and the sounds are separate;
- the platform, the renderer and the audio come from outside the game, so the same code runs on the desktop and on Android.

::: tip Going further
Start from the tutorial game and add one thing from this list: a second kind of enemy is the closest to what you have written, and a menu is the biggest step.
:::
