# Particles

Many short-lived images that move by themselves, such as sparks, smoke, dust or rain: a pooled emitter driven by a definition, written in code or in a file.

- State: Available
- Modules: `graphics`
- Requirements: `REQ-PART-001` to `REQ-PART-006`
- Decision records (the reasons, opened by number): ADR-0013, ADR-0026, ADR-0032, ADR-0194, ADR-0196, ADR-0211, ADR-0214, ADR-0292, ADR-0331, ADR-0461, ADR-0484, ADR-0508

## What it does

- `ParticleEmitter` throws particles at once or at a rate, moves them, and draws them as render commands, without an allocation after its creation.
- `ParticleDefinition` says how they appear, move and look; the same one serves any number of emitters.
- `ParticleLoader` reads a definition from a `lionengine.particles` file.
- An emitter takes a tint, the light of the scene, at any frame.
- An emitter may have a ground: its particles die on it, stay where they landed, or bounce first, and the game reads where they landed.
- The definition of a living emitter can be changed, which the editor uses.

## Rules

Units: meters, seconds, degrees counter-clockwise, Y up.

### Pool

- The capacity is fixed at the creation. A particle asked for while the pool is full is dropped and counted by `getDropped()`, which counts since the creation.
- The living particles keep their order, the oldest first, which is the order of drawing.

### Emission

- `burst(count)` adds particles at once; a negative count is refused.
- Between `start()` and `stop()`, each update adds the whole part of the rate times its seconds and carries the fraction. `stop()` and `clear()` drop the fraction; `clear()` removes the particles and keeps the emitter emitting.
- A new particle appears around the position of the emitter: at the point, or uniformly in the rectangle or the ellipse (`CIRCLE`) of the width and height of the area. Moving the emitter moves the next particles only.
- Each particle draws its values from the `RandomSource` of the game, in this order: the place (`x` then `y` in a rectangle; the radius, as the square root of a fraction, then the angle in an ellipse; nothing for a point), the direction, the speed, the life, the start size, the end size, the rotation, the spin, then the frame for `RANDOM` with several frames. The same seed, calls and steps give the same particles on every platform.
- The direction is uniform in the spread centered on the angle.

### Motion

- `update(seconds)` takes the seconds of the update step times the time scale; the emission comes after the motion.
- The age grows and the particle is removed once it reaches its life. Else the velocity becomes `(velocity + gravity * seconds) / (1 + drag * seconds)`, then the position and the rotation advance.

### Ground

- `setGround(metersY)` gives the emitter a horizontal floor over the whole width of the world, from the next update; `NO_GROUND`, the default, removes it, and `getGround()` reads it. Another infinity or `NaN` is an `IllegalArgumentException`. The height belongs to the emitter, because it is the one of the place where the effect is used; what happens there belongs to the definition.
- A particle meets the ground in an update of more than `0` seconds in which it goes down and ends at the height of the ground or under it. It ends that update on the ground, at the place where it met it, turned up to that moment; the rest of the step is lost. A particle whose age reaches its life in that update is removed before, and does not land.
- While it has made fewer than `bounces` bounces, it bounces: its speed downwards is multiplied by `restitution` and turned upwards, its speed along the ground and its spin are multiplied by `1 - friction`, from the next update.
- Else it lands. `DIE`: that update removes it, and it is not drawn on the ground. `STAY`: it neither moves nor turns any more, whatever the gravity, and keeps the angle it had; its age goes on, so that its size, its color, its opacity and its frame go on to their end, and its life ends as if it flew.
- A particle under the ground, born there or passed by a ground that was raised, goes up freely; the first update in which it goes down puts it on the ground where it is, a contact as another.
- A particle that landed stays where it is when the ground moves or is removed.
- `getLandingCount()` and `getLandingX(index)` give the particles that landed in the last update, dead or at rest, the oldest first, for a mark or a sound; a bounce is not a landing. The next update, `clear()` and `close()` forget them; an index outside them is an `IndexOutOfBoundsException`. Their height is the one of the ground at that update.
- The ground draws no number: with the same seed, an emitter that has one throws the same particles as an emitter that has none, as long as its pool has room for the same number of them.

### Drawing

- `render(commands, scale, offsetX, offsetY, factor)` takes `getScale()`, `getOffsetX()` and `getOffsetY()` of the `CameraView` of the frame and the presentation factor of the loop, in `[0, 1]`. A particle is at `x * scale + offsetX`, `offsetY - y * scale`; its position and its rotation are interpolated.
- The size, the color and the opacity go from their start to their end along the easing over `age / life`. The size is the width of the image in meters, never below `0`; the opacity is clamped to `[0, 1]`. A particle of size or opacity `0` adds no entry.
- A scale that is not finite and positive, an offset that is not finite or a factor outside `[0, 1]` is an `IllegalArgumentException`.
- The image is a white pixel of the emitter, tinted by the color, or the cells of a `SpriteSheet` from the first to the last frame of the definition: one drawn at random and kept (`ParticleFrames.RANDOM`), or in order over the life (`LIFE`). The particle turns around the center of its cell.
- `setTint(argb)`, `CommandBuffer.NO_TINT` by default, multiplies the color of every living particle at the next drawing, channel by channel, each rounded to the nearest (`Argb.multiply`); its alpha is the one of the tint of the entry, multiplied with the opacity by the backend, as for a [sprite](sprite.md). A tint of alpha `0` adds no entry.
- Every blend mode takes the tint, `ADDITIVE` included: the tint says how much the scene lets through, and a glow it darkens adds less. A game leaves the emitter of what gives its own light without tint.
- The entries take the blend mode of the definition and the layer of the emitter (`setLayer`, `0` by default).

### Definition

Every value has a default; `ParticleRange` is a minimum and a maximum, drawn by each particle.

| Builder | Default | Accepted |
|---|---|---|
| `rate` | `0`, bursts only | particles per second, `0` or more |
| `area` | `POINT` | a shape, a width and a height of `0` or more |
| `direction` | every direction | an angle, a spread in `[0, 360]` |
| `speed` | `1` m/s | a range of `0` or more |
| `life` | `1` s | a positive range |
| `gravity` | `(0, 0)` | an acceleration in m/s² |
| `drag` | `0` | a rate per second, `0` or more |
| `ground` | `DIE`, `0` bounces, restitution `0.5`, friction `0.5` | a `ParticleContact` (`DIE`, `STAY`), a number of bounces of `0` or more, two shares in `[0, 1]`; without effect on an emitter without ground |
| `size` | `0.25` m, start and end | two ranges of `0` or more |
| `color` | white, start and end | `0xRRGGBB` |
| `opacity` | `1`, start and end | `[0, 1]` |
| `easing` | `LINEAR` | an `Easing` |
| `rotation` | `0` and no spin | two ranges, degrees and degrees per second |
| `frames` | `0` to `0`, `RANDOM` | a last frame not before the first, a cell of the image |
| `blend` | `NORMAL` | a `BlendMode` |

### Changing the definition

- `setDefinition(definition)` keeps the carried fraction, the capacity, the position, the layer, the tint, the ground, the random source, the image and the emission. The next particles are those of the new definition.
- A living particle keeps the values drawn when it appeared. What is read from the definition at each update or drawing (gravity, drag, what happens on the ground, colors, opacities, easing, blend mode, choice of frames) follows the new one; a particle that landed stays.
- A definition whose first or last frame differs from the emitter's is an `IllegalArgumentException`, and the emitter is left as it is.

## API

Module `graphics`; signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt).

| Type | Role | Example |
|---|---|---|
| `ParticleEmitter` | the pool, the emission, the motion and the drawing | `ParticleExample` |
| `ParticleDefinition`, `ParticleDefinitionBuilder`, `ParticleRange`, `ParticleArea`, `ParticleFrames` | the definition in code | `ParticleExample` |
| `ParticleContact`, `ParticleEmitter.setGround`, `getLandingCount`, `getLandingX`, `setTint` | the ground, where particles land, the tint | `ParticleGroundExample` |
| `ParticleLoader` | the definition from a file | `ParticleLoaderExample` |

In the showcase, the dust and the splinters of Crimson Fell take the light of the hour, and the splinters bounce on three grounds, one behind the other.

## Files and formats

- `"format": "lionengine.particles"`, version `1`, one definition per file, every other member optional with the default above.
- Members: `rate`, `area` (`shape`, `width`, `height`), `direction` (`angle`, `spread`), `speed`, `life`, `gravity` (two numbers), `drag`, `ground` (`contact`, `bounces`, `restitution`, `friction`), `size` (`start`, `end`), `color` (`start`, `end`, as `#RRGGBB`), `opacity` (`start`, `end`), `easing`, `rotation` (`start`, `spin`), `frames` (`first`, `last`, `choice`), `blend`. The names of the enumerations are written as in code. A speed, a life, a size, a rotation or a spin is a number or `[min, max]`.
- A mistake is a `DefinitionException` with the file, the line and the member, dotted in a group (`size.start`).

## Lifecycle and threads

- The game owns the emitter: it creates it, updates it in its update step, draws it in its render phase and closes it with its scene. `close()` releases the white pixel; a sheet stays to the one who acquired it, and an emitter whose sheet is released refuses to draw. Every change after `close()` is an `IllegalStateException`.
- Runtime thread only; a definition is immutable and shared by any thread.
- Emitters may share a random source: the order of their calls is then part of the sequence.
- Nothing allocates after the constructor.

## Platforms

The same bits on the desktop and on Android: the sines and cosines are those of `Angles` of `core`.

## Editor impact

- `ParticleLoader.getSchema()` gives the schema. `rate`, `speed`, `life`, `gravity` and `drag` are `basic`, the numbers a thumb tunes in the [in-game editor](in-game-editor.md).
- The members of `ground` have a row in the inspector. The view of the particle tab gives its emitter no ground, so that they change nothing in it.
- The particle tab of [`desktop-editor.md`](desktop-editor.md) edits a file with a view of its emitter; `ParticleReloader` of `edit-live` applies a change to a running game.

## Tests

- `ParticleRangeTest`, `ParticleDefinitionBuilderTest`, `ParticleEmitterTest`: the defaults, each refusal, the pool, the motion, the curves, the same particles for the same seed, the change of the definition, no allocation.
- `ParticleGroundTest`: the particles that die, stay and bounce, their places, those born under the ground, the landings, the ground and the definition that change, the same landings for the same seed, no allocation. `ParticleTintTest`: the color and the alpha, on every blend mode.
- `ParticleLoaderTest`, `ParticleSchemaTest` and `ParticleSchemaContractTest`: the file, each mistake at its line, and the schema.
- `ParticleExampleTest`, `ParticleLoaderExampleTest` and `ParticleGroundExampleTest`; the showcase games throw particles read from their files, checked by their `GameTest`.

## Not done

- Particles meet nothing but one horizontal ground by emitter: no height by place or by particle, no wall, no ceiling, no contact between particles or with the shapes of a level. The view of the editor has no ground.
- A particle that lands takes no other frame, size or life, a bounce is not reported, and a landing says neither the speed nor the frame of its particle.
- Particles do not emit others, leave trails, nor follow a curve of more than two keys; the only forces are one constant acceleration and a drag.
- Particles are neither objects of the ECS nor replicated: an effect belongs to the client that draws it.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 350
-->
