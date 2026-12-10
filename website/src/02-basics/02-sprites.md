---
title: Show and move sprites
description: Load images, make sprites from them, move them in the update step and draw them in the render step.
examples:
  - SpriteExample
  - HeroScene
---

# Show and move sprites

A sprite is something you draw: a position, a scale, a rotation, a layer and the frame of an image to show. In this page you show two sprites, a sign that stays still and a hero that walks and turns.

All the code comes from the scene of the example `SpriteExample`.

## The idea

A sprite **holds no image**: it only points to one. The images belong to the scene, which loads them when it starts and releases them when it ends. This keeps memory under control: you always know who must free what.

A scene has four moments that matter here:

| Moment | What you do |
|---|---|
| `enter` | load the images and create the sprites |
| `update` | change the sprites, at a fixed rate |
| `render` | draw the sprites, once per displayed frame |
| `exit` | release the images |

## Load the images and create the sprites

The hero comes from a sprite sheet: one image cut into frames of 16 by 16 pixels. A `SheetGroup` loads the sheet through the `ImageCache` and cuts it with a `SheetGrid`. The sign is a whole image, loaded from the cache directly.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-load{java}

A few things to notice:

- `setFrame` chooses which cell of the sheet the hero shows;
- the hero is drawn at twice its size, and on a higher layer than the sign, so it passes in front of it;
- the sign's pivot is moved to its top-left corner, so that its position is the position of that corner.

## Move them in the update step

The update step runs at a fixed rate, whatever the speed of the screen. It receives the length of a step in seconds: multiply your speeds by it, and the game runs at the same speed everywhere.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-update{java}

The scene remembers the previous position of the hero. You will see why in the next step.

## Draw them in the render step

Rendering never changes the game: it only adds one draw command per sprite to the command buffer of the frame.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-render{java}

The screen often refreshes between two update steps. `alpha` tells you where you are between them, from 0 to 1: drawing the hero between its previous and its current position makes the movement smooth on any screen.

![The sign in the top-left corner and the hero, drawn at twice its size, walking to the right on a black background](/shots/sprite.png)

## Release the images

When the scene ends, it gives its images back.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-release{java}

::: tip Going further
Animate the hero with the frames of its sheet, tint it, or share one image between many sprites: the other pages of this chapter build on this one.
:::
