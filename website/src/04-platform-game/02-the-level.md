---
title: The level
description: Load a Tiled level and its images, and create the world where the objects live.
examples:
  - PlatformerAssets
  - LevelWorld
---

# The level

At the end of this page the game has its level loaded, its images ready, and an empty world with the systems that will move the fox. The code comes from the examples `PlatformerAssets` and `LevelWorld`.

## The idea

A platform game is mostly its level. Drawing a level in code is slow and hard to change, so you draw it in a map editor, [Tiled](https://www.mapeditor.org/), and the game reads the file. The level of this game is a map with two layers:

- a **tile layer**, 64 tiles wide and 12 high, made of the tiles of a tileset image. The tileset also says how each tile collides: solid, one-way (a plank you can jump through from below) or not at all;
- an **object layer** of shapes with a type: `start` (where the fox begins), `coin`, `hedgehog` (the path of a walk) and `goal` (the den).

The level file, its tileset and every image live in the resources of the example, next to the classes. The map editor gives positions in pixels with Y down. The loader converts them: you get tiles, which are meters, with Y up.

## Loading the level

`PlatformerAssets` loads everything once, when the game is created. The `TiledMapLoader` reads the map and its objects into a `TiledLayers`, which gives each tile layer by its name, and the map is placed at the origin, with one tile worth one meter.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerAssets.java#assets-level{java}

## Loading the sprite sheets

An image with many frames in a regular grid is a sprite sheet. A `SheetGrid` gives the size of one cell, and the pivot is the point of the cell that you draw at a position: the feet for the fox and the hedgehogs, the center for a coin.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerAssets.java#assets-sheets{java}

Notice that the fox sheet and the monsters sheet use a pivot at the bottom of the cell, so that a character stands exactly on the ground. All sheets share one `SheetGroup`, so that a single call releases them.

## The world

Now the objects. The world of this game follows the entity component system idea: an object is only a number, an ID, and what it is comes from its **traits**. A trait is a small piece of data kept in the storage of its type: a position and a size (`Transformable`), a velocity (`Movable`), a gravity (`Gravity`), a collision box (`Collidable`), a jump (`Jumpable`).

`LevelWorld` creates the world, one storage per trait, and the standard systems that work on them.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/LevelWorld.java#world-systems{java}

Each system has a slot, and the systems run in the order of their slots, at each step:

1. the capture of the previous positions, so that the drawing can interpolate between two steps;
2. the jump;
3. the gravity;
4. the movement;
5. the collision against the solid tiles of the map.

The collision system receives its tile map later, from the scene (see the wiring page). An object only takes part in what its traits allow: a hedgehog has a position and a velocity, but no gravity and no collision box, so these systems leave it alone.

::: tip Going further
Open `level.tmj` and its tileset in Tiled (resources of the example), add a coin object or move the den, then run the game. No Java changes: the level is data.
:::
