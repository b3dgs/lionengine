---
title: Animate a sprite
description: Cut a sprite sheet into frames and play an animation with an animated sprite in the update step.
examples:
  - AnimatedSpriteExample
  - AnimatorExample
---

# Animate a sprite

An animation shows the frames of a sprite sheet one after the other. In this page you make a hero walk by playing four frames in a loop.

The code comes from the examples `AnimatedSpriteExample` and `AnimatorExample`.

## The idea

An `Animation` only **describes** a sequence: which cells of the sheet, how long each one lasts and what happens at the end. It plays nothing by itself. An `Animator` plays it: you give it the time that passes, and it tells you which cell to draw.

An `AnimatedSprite` joins a `Sprite` and an `Animator`, so you update and draw it as one thing.

## Describe the animation

The walk uses the four cells of the hero sheet, 0.1 second each, and starts again when it ends.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/WalkingHero.java#walk-animation{java}

An animation can also last different times per frame, and be played once instead of looping. The attack of `AnimatorExample` has a short wind-up, a long strike, and stops on its last frame.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/AnimatorExample.java#animator-attack{java}

## Play it

Create the animated sprite from a sprite and start the animation when the state of your game changes, not at every step.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/WalkingHero.java#walk-create{java}

## Advance it in the update step

The animation moves with the update step, like the position: pass it the length of the step. The speed of the animation then depends on the time, not on the speed of the screen.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/WalkingHero.java#walk-update{java}

## Draw it in the render step

The render step only reads: it draws the frame chosen by the last update, at a position interpolated with `alpha`, as on the sprite page.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/WalkingHero.java#walk-render{java}

![The hero, one of its walking frames, drawn on a black background](/shots/animation.png)

::: tip Going further
`Animator` can pause and resume, and tells when a once-only animation is finished: `AnimatorExample` shows it. `AnimationDefinitionExample` reads the animations of a sheet from a definition file instead of code.
:::
