---
title: Camera and background
description: Follow the fox with a smooth camera kept inside the level, and add background layers that scroll slower.
examples:
  - PlatformerCamera
  - PlatformerAssets
---

# Camera and background

At the end of this page the view follows the fox through the level without ever showing what is outside it, and the hills in the background move slower than the ground. The code comes from the examples `PlatformerCamera` and `PlatformerAssets`.

## The idea

The level is wider than the screen. A camera answers the question: which part of the world is on screen? The world is in meters; the camera shows a fixed width of it and maps it to the pixels of the frame, so a tile is always the same size on screen.

Following the fox looks good only if the camera does not copy every move of it. Three choices give a calm result:

- a **dead zone**: the fox moves freely around the center before the camera moves at all;
- a **smooth catch-up**: the camera reaches the fox with a time constant, instead of jumping to it;
- **bounds**: the camera never leaves the map, so no empty space is shown.

## The camera

`PlatformerCamera` builds a `Camera` for the frame, gives it the bounds of the map, and starts the follow on the ID of the fox. A `WorldFollowLookup` reads the position of that object in the world at each step, which is why the camera needs no reference to the `Fox` class.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerCamera.java#camera{java}

Notice the last two lines of the constructor. `snap` centers the camera on the fox at once, without the smooth catch-up, so the first image is already right. A `Views` object holds the views of the frame: here one view over the whole frame. A split screen would be a second view.

## Background layers

A far object seems to move slower than a near one when you walk. Parallax draws the background this way: each layer moves by a **factor** of the scroll of the camera. A `ParallaxLayer`, from the module `lionengine-scenery`, takes an image and a factor.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerAssets.java#background{java}

- the sky has a factor of 0 on both axes, so it never moves, and it is not repeated: one image as large as the frame;
- the hills follow a quarter of the scroll, are repeated horizontally and sit lower in the frame (the offset). The ground of the level hides their bottom.

The layers are drawn before the tile map, in the order they are added to the scene (see the wiring page): the sky first, then the hills, then the tiles, then the objects, each one over the previous.

::: tip Going further
Try another factor for the hills, such as 0.5, and watch how the depth changes. Add a third layer of near bushes with a factor greater than the hills but smaller than 1.
:::
