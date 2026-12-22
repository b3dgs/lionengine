---
title: Collisions
description: Find the solid tiles around an object, and detect objects that overlap or enter a zone.
examples:
  - TileCollisionExample
  - CollisionExample
  - OneWayPlatformExample
  - SlopeTilesExample
---

# Collisions

A game must know what touches what: the hero and the ground, a ball and another ball, a player and a trigger zone. In this page you ask a tile map for its solid tiles, then detect objects that overlap.

The code comes from the examples `TileCollisionExample` and `CollisionExample`.

## The idea

Collisions come in two kinds, and the engine keeps them apart:

| What | Who answers | Example |
|---|---|---|
| An object against the **tiles** of the map | the `TileMap`, which lists the solid boxes in an area | `TileCollisionExample` |
| An object against **other objects** | a `CollisionSystem`, which finds the boxes that overlap | `CollisionExample` |

Both work on boxes, in meters, with the Y axis going up. Both run in the update step, never in the render step.

## Mark the solid tiles

A tile is solid only if you say so. Here the rock is solid and the grass is a decoration the objects walk through. A map loaded from Tiled takes this from a tile property, so you do not write it in code.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileCollisionExample.java#tile-collision-map{java}

`setPlacement` puts the map in the world: its origin and the size of a tile in meters. The pixels are only for drawing.

## Ask for the solid tiles of an area

Give the map an area and an array of boxes. It writes the solid boxes it finds into the array and returns how many there are. You own the area and the array, so the query allocates nothing at each step.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileCollisionExample.java#tile-collision-query{java}

The map is a `ShapeQuery`. This is the query the standard `CollisionSystem` makes to push a moving object out of the tiles: you give it the map, and the object lands on the ground and stops at the walls. `LandingExample` shows it with a jumping object.

## Detect objects that overlap

Objects need a `Transformable` for the position and a `Collidable` for the box. The `CollisionSystem` finds their storages in the world, so register the traits before you create it. In the step, it runs after the movement.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/traits/Arena.java#collision-world{java}

Layers decide who sees whom. Each `Collidable` has a layer and a mask, and two objects are detected only if each mask includes the layer of the other. A trigger is a zone: it is detected like any object, but it never blocks.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/traits/Arena.java#collision-arena{java}

## React to the events

Between these objects, the system only **detects**: it moves nothing. It tells you when two objects start to overlap and when they stop, through a `CollisionListener`. Do what the game needs in these two methods.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/traits/CollisionExample.java#collision-listener{java}

Run `CollisionExample` and read the log: the two balls enter the zone, meet, pass through each other and leave. The ghost, on a layer nobody else looks at, is never reported.

::: tip Going further
Tiles can be more than solid blocks. `OneWayPlatformExample` makes platforms you jump through from below, and `SlopeTilesExample` makes hills and ramps whose floor height is read at any position.
:::
