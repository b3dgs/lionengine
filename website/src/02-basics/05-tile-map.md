---
title: Tile map and camera
description: Load a tile map from a file, draw the part you see, and make a camera follow a target inside the map.
examples:
  - TileMapLoadExample
  - TileMapRenderExample
  - CameraFollowExample
  - CameraBoundsExample
---

# Tile map and camera

A level is rarely one big picture: it is a grid of small tiles, and the game shows the part around the player. In this page you load a tile map, draw the visible part of it, then move a camera that follows a hero and never leaves the map.

The code comes from the examples `TileMapLoadExample`, `TileMapRenderExample`, `CameraFollowExample` and `CameraBoundsExample`.

## The idea

A `TileMap` is a grid of cells. Each cell holds the number of a tile, or nothing. The pictures of the tiles live in one tileset image, cut in a grid, and the map only keeps the numbers: a long level costs little memory.

Drawing is separate from storing. The map draws **only the tiles of a rectangle** that you give it, so its cost depends on the size of the screen, not on the size of the level. The `Camera` tells which rectangle that is.

## Load a map from a file

You rarely write a level in code. A loader reads it from a file: `TiledMapLoader` reads the maps made with the Tiled editor. The map file points to its tileset, and the loader finds the image through your `Resources`.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileMapLoadExample.java#map-load{java}

A file the loader cannot use is refused with a `DefinitionException` that names the file, the line and the field. `TileMapLoadExample` shows the message for a map with a feature the loader does not read.

## Build a map in code

For a test or a small level, you can also fill the cells yourself. The first tileset cell is the ground and the second one a platform.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileMapRenderExample.java#map-build{java}

## Draw the visible part

The render step clears a `CommandBuffer`, then asks the map to add the commands of the tiles in a rectangle: its position in the map, in pixels, and its size. Here the view starts half a tile to the right.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileMapRenderExample.java#map-render{java}

The map sits on its own layer, so it is drawn under your sprites. Reading the map never changes it.

![A short strip of tiles: a row of ground with grass on top, and a platform of four planks above it](/shots/tile-map.png)

## Make a camera follow a target

A `Camera` has a frame size in pixels and a view width in meters. It follows an object by asking a lookup where that object is. `snap` puts it on the target at once, so the first frame does not slide in from elsewhere.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/camera/CameraFollowExample.java#camera-follow{java}

Then, at each update step: remember the previous position, move the world, and update the camera. Like every moving object, the camera is interpolated at render time.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/camera/CameraFollowExample.java#camera-step{java}

## Stay inside the map

Without limits, the camera shows empty space when the hero reaches the edge of the level. Give it bounds and it stops at the edges. The same example adds a dead zone, so the camera waits while the target stays near the center, and an offset to look ahead of the hero. Its hero is not an object of a world, so it gives the camera a point with `setTarget`, and needs no lookup.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/camera/CameraBoundsExample.java#camera-bounds{java}

::: tip Going further
`Camera` can also zoom and shake: see `CameraZoomExample` and `CameraShakeExample`. `TileMapChunksExample` draws a long map with fewer commands, and `AnimatedTilesExample` animates a tile of the tileset.
:::
