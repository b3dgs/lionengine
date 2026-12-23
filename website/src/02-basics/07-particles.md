---
title: Particles
description: Make sparks and smoke with particle emitters, from code or from a definition file.
examples:
  - ParticleExample
  - ParticleLoaderExample
---

# Particles

Sparks, smoke, dust: effects made of many tiny short-lived pieces. In this page you describe a spark and a smoke, start two emitters, and draw them.

The code comes from the examples `ParticleExample` and `ParticleLoaderExample`.

## The idea

Two objects work together:

- a `ParticleDefinition` **describes** one kind of particle: where it starts, how fast and in which direction it goes, how long it lives, how its size, color and opacity change;
- a `ParticleEmitter` **makes** the particles from a definition, moves them and draws them.

The definition is built once and can feed as many emitters as you need. An emitter keeps its particles in a pool of fixed size and allocates nothing once it is created.

## Describe the sparks

A `ParticleDefinitionBuilder` sets only what you care about; everything else keeps a default. The sparks leave upward in a wide fan, fall under gravity, turn from yellow to red, fade out, and are drawn additively so they light what they cover.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleExample.java#particle-sparks{java}

`smokeDefinition` of the same example describes the other kind: it gives a rate, an area, a drag and an easing curve instead of a single burst.

## Start the emitters

The game owns the emitters: it places them, gives them a layer and starts them. A `burst` makes a fixed number of particles at once, like a hit. `start` makes particles without end, like a fire.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleExample.java#particle-start{java}

## Update them

Particles move with the update step, like everything else: pass the length of the step.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleExample.java#particle-update{java}

## Draw them

The render step adds the particles to the command buffer, using the scale and the offsets of the view of your camera (`CameraView`) and the interpolation of the loop. The emitter that is drawn first is below the next one by its layer.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleExample.java#particle-render{java}

![Orange sparks bursting on the right and a gray puff of smoke rising on the left, on a black background](/shots/particles.png)

## Read a definition from a file

A designer can tune an effect without touching the code if the definition is data. `ParticleLoader` reads it through your `Resources`; every member of the file is optional and keeps the default of the builder when it is missing.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleLoaderExample.java#particle-load{java}

A mistake in the file is a `DefinitionException` that names the file, the line, the column and the field: `ParticleLoaderExample` shows it with a broken file.

::: tip Going further
The same file format and the loader are described in the Javadoc of `ParticleLoaderExample`, with the sparks written as data.
:::
