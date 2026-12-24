# Particles

Many short-lived images that move by themselves, such as sparks, smoke, dust or rain: a pooled emitter driven by a definition, written in code or in a file; and a precipitation, which feeds one so that a rain or a snow fills a view.

- State: Available
- Modules: `graphics`, `scenery`
- Requirements: `REQ-PART-001` to `REQ-PART-011`
- Decision records (the reasons, opened by number): ADR-0013, ADR-0026, ADR-0032, ADR-0194, ADR-0196, ADR-0211, ADR-0214, ADR-0292, ADR-0331, ADR-0461, ADR-0483, ADR-0484, ADR-0508, ADR-0509, ADR-0510, ADR-0512

## What it does

- `ParticleEmitter` throws particles at once or at a rate, moves them, and draws them as render commands, without an allocation after its creation.
- `ParticleDefinition` says how they appear, move and look; the same one serves any number of emitters.
- `ParticleLoader` reads a definition from a `lionengine.particles` file.
- An emitter takes a tint, the light of the scene, at any frame.
- An emitter may have a ground: its particles die on it, stay where they landed, or bounce first, and the game reads where they landed. The ground may have a depth, as a floor seen from the side: what lands then lies across a band, not on a line.
- An emitter has a wind, for a smoke that leans or a gust, and a scale of its rate, for a shower that thickens and thins, both changed at any step. An image may point where its particle goes, as a streak of rain.
- `Precipitation` keeps a view full of the particles of an emitter, at the same density wherever the camera goes, whatever its zoom and the wind: a rain, a snow, a mist that drifts.
- The definition of a living emitter can be changed, which the editor uses.

## Rules

Units: meters, seconds, degrees counter-clockwise, Y up.

### Pool

- The capacity is fixed at the creation. A particle asked for while the pool is full is dropped and counted by `getDropped()`, which counts since the creation.
- The living particles keep their order, the oldest first, which is the order of drawing.

### Emission

- `burst(count)` adds particles at once; a negative count is refused.
- Between `start()` and `stop()`, each update adds the whole part of the rate times its scale and its seconds, and carries the fraction. `stop()` and `clear()` drop the fraction; `clear()` removes the particles and keeps the emitter emitting.
- A new particle appears around the position of the emitter: at the point, or uniformly in the rectangle or the ellipse (`CIRCLE`) of the width and height of the area. Moving the emitter moves the next particles only.
- `setRateScale(scale)`, `1` by default, `0` or more, multiplies the rate from the next update. At `0`, nothing more is thrown, the living particles go on, `isEmitting()` and the fraction carried stay. It does not scale a burst: the game asks for the number it wants.
- `setVelocity(x, y)`, `(0, 0)` by default, is added to the velocity the definition draws, for the next particles: that of the thing that throws them. It does not move the emitter.
- `burst(count, width, height)` throws in a rectangle of this size around the position instead of the area of the definition, with the same draws as a `RECTANGLE`.
- `keepInside(left, bottom, right, top)` removes at once the particles whose place is outside the rectangle, its edges inside, an infinite edge for no limit. They are not counted as dropped, and the landings of the last update stay.
- Each particle draws its values from the `RandomSource` of the game, in this order: the place (`x` then `y` in a rectangle; the radius, as the square root of a fraction, then the angle in an ellipse; nothing for a point), the direction, the speed, the life, the start size, the end size, the rotation, the spin, the frame for `RANDOM` with several frames, then its place on a ground with a depth. The same seed, calls and steps give the same particles on every platform.
- The direction is uniform in the spread centered on the angle.

### Motion

- `update(seconds)` takes the seconds of the update step times the time scale; the emission comes after the motion.
- The age grows and the particle is removed once it reaches its life. Else the velocity becomes `(velocity + (gravity + drag * wind) * seconds) / (1 + drag * seconds)`, then the position and the rotation advance.
- `setWind(x, y)` gives the emitter the velocity of the air, in meters per second, Y up, `(0, 0)` by default, from the next update and for the living particles too. The drag brings a particle to the velocity of the air instead of to rest: it tends to `wind + gravity / drag`, and `1 / drag` seconds after a change of the wind it has taken about two thirds of it. So a snow of drag `7` falls at `1.4` m/s and follows a gust at once; a rain of drag `0.8` falls at `12` m/s and leans little by little.
- A definition without drag ignores the wind. There is no other force to set on an emitter: a constant acceleration is the `gravity` of the definition. The wind draws no number, and does not move a particle that landed.

### Ground

- `setGround(metersY)` gives the emitter a horizontal floor over the whole width of the world, from the next update; `NO_GROUND`, the default, removes it, and `getGround()` reads it. Another infinity or `NaN` is an `IllegalArgumentException`. The height belongs to the emitter, because it is the one of the place where the effect is used; what happens there belongs to the definition.
- `setGround(lowY, highY)` gives the ground a depth: each particle draws at its birth, uniformly, its place between the two heights, and the height of that place is its ground in every rule below. `lowY` above `highY`, or a height that is not finite, is an `IllegalArgumentException`; `NO_GROUND` is accepted for both at once. With the same height twice, it is the ground of one height.
- `getGround()` is then the lowest height, under which no particle falls, and `getGroundHigh()` the highest; the two are equal for one height.
- A particle keeps its place between the two heights, not its height in meters, when they change. One born before the ground had two heights has the lowest.
- A particle meets the ground in an update of more than `0` seconds in which it goes down and ends at the height of the ground or under it. It ends that update on the ground, at the place where it met it, turned up to that moment; the rest of the step is lost. A particle whose age reaches its life in that update is removed before, and does not land.
- While it has made fewer than `bounces` bounces, it bounces: its speed downwards is multiplied by `restitution` and turned upwards, its speed along the ground and its spin are multiplied by `1 - friction`, from the next update.
- Else it lands. `DIE`: that update removes it, and it is not drawn on the ground. `STAY`: it neither moves nor turns any more, whatever the gravity, and keeps the angle it had; its age goes on, so that its size, its color, its opacity and its frame go on to their end, and its life ends as if it flew.
- A particle under the ground, born there or passed by a ground that was raised, goes up freely; the first update in which it goes down puts it on the ground where it is, a contact as another.
- A particle that landed stays where it is when the ground moves or is removed.
- `getLandingCount()`, `getLandingX(index)` and `getLandingY(index)` give the particles that landed in the last update, dead or at rest, the oldest first, for a mark or a sound; a bounce is not a landing. The next update, `clear()` and `close()` forget them; an index outside them is an `IndexOutOfBoundsException`. Their height is the one of the ground at that update, the one of the particle on a ground with a depth.
- `keepAboveGround()` removes at once the particles in flight under their ground, for a burst over an area that crosses it. They are neither dropped nor landed; those that landed stay.
- A ground of one height draws no number: with the same seed, an emitter that has one throws the same particles as an emitter that has none, as long as its pool has room for the same number of them. A ground with a depth draws one by particle, after all its others.

### Drawing

- `render(commands, scale, offsetX, offsetY, factor)` takes `getScale()`, `getOffsetX()` and `getOffsetY()` of the `CameraView` of the frame and the presentation factor of the loop, in `[0, 1]`. A particle is at `x * scale + offsetX`, `offsetY - y * scale`; its position and its rotation are interpolated.
- The size, the color and the opacity go from their start to their end along the easing over `age / life`. The size is the width of the image in meters, never below `0`; the opacity is clamped to `[0, 1]`. A particle of size or opacity `0` adds no entry.
- A scale that is not finite and positive, an offset that is not finite or a factor outside `[0, 1]` is an `IllegalArgumentException`.
- The image is a white pixel of the emitter, tinted by the color, or the cells of a `SpriteSheet` from the first to the last frame of the definition: one drawn at random and kept (`ParticleFrames.RANDOM`), or in order over the life (`LIFE`). The particle turns around the center of its cell.
- An `aligned` definition turns the image to the velocity of the particle after the last update, its rotation added: an image drawn pointing to the right points where the particle goes. A particle that landed keeps the direction it had.
- `getReach()` is half the diagonal of the image at the largest size of the definition: a particle farther than that from a view does not show in it.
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
| `aligned` | `false` | a boolean: the image turned where the particle goes |
| `frames` | `0` to `0`, `RANDOM` | a last frame not before the first, a cell of the image |
| `blend` | `NORMAL` | a `BlendMode` |

### Changing the definition

- `setDefinition(definition)` keeps the carried fraction, the capacity, the position, the layer, the tint, the ground, the wind, the velocity, the scale of the rate, the random source, the image and the emission. The next particles are those of the new definition.
- A living particle keeps the values drawn when it appeared. What is read from the definition at each update or drawing (gravity, drag, what happens on the ground, colors, opacities, easing, blend mode, alignment, choice of frames) follows the new one; a particle that landed stays.
- A definition whose first or last frame differs from the emitter's is an `IllegalArgumentException`, and the emitter is left as it is.

### Precipitation

- `new Precipitation(emitter)`, in `scenery`, feeds an emitter the game created. The game gives the emitter its wind, its ground, its tint and its layer, draws it, reads its landings and closes it. The precipitation updates it, places it and gives it its velocity: the game calls neither `update`, `setPosition`, `setVelocity` nor `start` on it. The rate, its scale and the area of the definition are not used.
- `setDensity(particlesPerSquareMeter)`, `0` by default, is the number of particles in flight by square meter of the world shown, so that a view twice as wide and as high holds four times as many.
- `update(seconds, viewLeft, viewBottom, viewWidth, viewHeight)`, once by step, takes the rectangle of the world the view shows at the end of the step, as `CameraView` gives it after a sample at `1`.
- The fall is one velocity, shared by all the particles. With a drag, it starts at `wind + gravity / drag` and then follows the wind by the law of the particles; without drag, it is the mean velocity of the definition. A particle is born with the velocity its definition draws, the mean of it replaced by the fall: with a drag, the direction and the speed of the definition only scatter the particles. A definition with a gravity and no drag speeds up as it goes, and thins toward the bottom.
- The area filled is the view and that of the step before, with a margin on each side of the reach of the image and the fall of one step, cut at the ground. A particle that leaves it is removed. On a ground with a depth, it is cut at the lowest height, and no particle is born under its own: the fall is whole at the highest height and thins to nothing at the lowest, as its particles land.
- At each step, the area filled before is carried by the fall; what it no longer covers of the new one gets new particles at the density, uniformly: above for a rain, on the side of the wind, on the side a camera discovers. So no particle appears where the view showed something, under any wind and any move of the camera.
- The new particles take the density of the step: a shower that starts comes from above and from the wind, and one that ends leaves the same way. The first update, the one after `clear()`, and one whose view shares nothing with the last fill the whole area at once, at the density set.
- The life of the definition is at least the time to cross the view, at its largest: a shorter one leaves the bottom empty. In a still air without gravity, nothing leaves, and the particles are not replaced at the end of their life.
- The capacity of the emitter is at least the density times the largest area filled, margins included, with some room: the count is random. `getDropped()` tells that it was too small.
- One precipitation has one depth. A game that wants far flakes, smaller and slower, makes one emitter and one precipitation by depth, gives each the rectangle shown at its depth, and draws it at the scale of that depth: `PrecipitationExample` does it with a `Projection`.

## API

Signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt) and, for `Precipitation`, [`lionengine-scenery.txt`](../agent-pack/api/lionengine-scenery.txt).

| Type | Role | Example |
|---|---|---|
| `ParticleEmitter` | the pool, the emission, the motion and the drawing | `ParticleExample` |
| `ParticleDefinition`, `ParticleDefinitionBuilder`, `ParticleRange`, `ParticleArea`, `ParticleFrames` | the definition in code | `ParticleExample` |
| `ParticleContact`, `ParticleEmitter.setGround`, `getLandingCount`, `getLandingX`, `getLandingY`, `setTint` | the ground, its depth, where particles land, the tint | `ParticleGroundExample` |
| `ParticleEmitter.setWind`, `setRateScale` | the wind, the strength of the emission | `ParticleWindExample` |
| `ParticleDefinitionBuilder.aligned` | the image turned where the particle goes | `PrecipitationExample` |
| `ParticleEmitter.setVelocity`, `burst` in a rectangle, `keepInside`, `keepAboveGround`, `getReach` | particles placed from outside | `Precipitation` itself |
| `Precipitation` (`scenery`) | a rain or a snow that fills a view | `PrecipitationExample` |
| `ParticleLoader` | the definition from a file | `ParticleLoaderExample` |

In the showcase, the blood, the splinters and the dust of Crimson Fell take the light of the hour, and the blood and the splinters fall on a ground with a depth, the drops leaving a spot where they land. Its rain, its snow and the grains of its gales are a precipitation at each of three depths, in the gusts of its weather.

## Files and formats

- `"format": "lionengine.particles"`, version `1`, one definition per file, every other member optional with the default above.
- Members: `rate`, `area` (`shape`, `width`, `height`), `direction` (`angle`, `spread`), `speed`, `life`, `gravity` (two numbers), `drag`, `ground` (`contact`, `bounces`, `restitution`, `friction`), `size` (`start`, `end`), `color` (`start`, `end`, as `#RRGGBB`), `opacity` (`start`, `end`), `easing`, `rotation` (`start`, `spin`, `aligned`), `frames` (`first`, `last`, `choice`), `blend`. The names of the enumerations are written as in code. A speed, a life, a size, a rotation or a spin is a number or `[min, max]`.
- A mistake is a `DefinitionException` with the file, the line and the member, dotted in a group (`size.start`).

## Lifecycle and threads

- The game owns the emitter: it creates it, updates it in its update step, draws it in its render phase and closes it with its scene. `close()` releases the white pixel; a sheet stays to the one who acquired it, and an emitter whose sheet is released refuses to draw. Every change after `close()` is an `IllegalStateException`.
- Runtime thread only; a definition is immutable and shared by any thread.
- Emitters may share a random source: the order of their calls is then part of the sequence.
- A precipitation owns nothing: it is dropped with its emitter, and refuses to update once this one is closed.
- Nothing allocates after the constructors.

## Platforms

The same bits on the desktop and on Android: the sines and cosines are those of `Angles` of `core`, the angle of an aligned image that of `StrictMath.atan2`.

## Editor impact

- `ParticleLoader.getSchema()` gives the schema. `rate`, `speed`, `life`, `gravity` and `drag` are `basic`, the numbers a thumb tunes in the [in-game editor](in-game-editor.md).
- The members of `ground` have a row in the inspector. The view of the particle tab gives its emitter no ground, so that they change nothing in it. It has no wind either; `rotation.aligned` shows in it.
- The particle tab of [`desktop-editor.md`](desktop-editor.md) edits a file with a view of its emitter; `ParticleReloader` of `edit-live` applies a change to a running game.

## Tests

- `ParticleRangeTest`, `ParticleDefinitionBuilderTest`, `ParticleEmitterTest`: the defaults, each refusal, the pool, the motion, the curves, the same particles for the same seed, the change of the definition, no allocation.
- `ParticleGroundTest`: the particles that die, stay and bounce, their places, those born under the ground, the landings, the ground and the definition that change, the same landings for the same seed, no allocation. `ParticleGroundDepthTest`: the heights spread over the depth of a ground, kept through the bounces and a ground that moves, the landing heights, the numbers drawn, the particles removed under their ground. `ParticleTintTest`: the color and the alpha, on every blend mode.
- `ParticleWindTest`: the velocity reached with and without drag, the gusts, the particles at rest, the scale of the rate, the aligned image. `ParticlePlacementTest`: the velocity given, the burst in a rectangle, the particles kept inside one, the reach.
- `PrecipitationTest`: the density by cell of the view at two zooms, under gusts, for drops and flakes, while the view moves and grows; no birth in a view already filled; the ground, with a depth or not, and the landings, the shower that starts and ends, the same particles for the same calls, no allocation.
- `ParticleLoaderTest`, `ParticleSchemaTest` and `ParticleSchemaContractTest`: the file, each mistake at its line, and the schema.
- `ParticleExampleTest`, `ParticleLoaderExampleTest`, `ParticleGroundExampleTest`, `ParticleWindExampleTest` and `PrecipitationExampleTest`; the showcase games throw particles read from their files, checked by their `GameTest`.

## Not done

- Particles meet nothing but one horizontal ground by emitter: no height by place, no wall, no ceiling, no contact between particles or with the shapes of a level. The view of the editor has no ground.
- The depth of a ground changes only where a particle lands: the particles are drawn from the oldest to the newest, not from the farthest to the nearest, and a far one is not smaller. A game that needs either makes one emitter by depth.
- A particle that lands takes no other frame, size or life, a bounce is not reported, and a landing says neither the speed nor the frame of its particle.
- Particles do not emit others, leave trails, nor follow a curve of more than two keys; the only forces are one constant acceleration and a drag toward one wind by emitter: no wind by place, no turbulence, no flutter of a flake.
- A precipitation stops at no roof: it falls over the whole view, down to its ground. It has no file: the game gives its density and its wind.
- Particles are neither objects of the ECS nor replicated: an effect belongs to the client that draws it.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 350
-->
