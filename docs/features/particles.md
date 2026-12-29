# Particles

Many short-lived images that move by themselves, such as sparks, smoke, dust or rain: a pooled emitter driven by a definition, written in code or in a file; an effect of several emitters, such as an explosion; and a precipitation, which feeds an emitter so that a rain or a snow fills a view.

- State: Available
- Modules: `graphics`, `scenery`
- Requirements: `REQ-PART-001` to `REQ-PART-015`
- Decision records (the reasons, opened by number): ADR-0013, ADR-0026, ADR-0032, ADR-0194, ADR-0196, ADR-0211, ADR-0214, ADR-0292, ADR-0331, ADR-0461, ADR-0483, ADR-0484, ADR-0508, ADR-0509, ADR-0510, ADR-0512, ADR-0527, ADR-0531, ADR-0539, ADR-0541, ADR-0556

## What it does

- `ParticleEmitter` throws particles at once or at a rate, moves them, and draws them as render commands, without an allocation after its creation but the texture of its white pixel.
- `ParticleDefinition` says how they appear, move and look; the same one serves any number of emitters.
- `ParticleLoader` reads a definition from a `lionengine.particles` file.
- An emitter takes a tint, the light of the scene, at any frame.
- An emitter may have a ground: its particles die on it, stay where they landed, or bounce first, and the game reads where they landed. The ground may have a depth, as a floor seen from the side: what lands then lies across a band, not on a line.
- An emitter may have a floor of any shape, such as the tiles and the slopes of a level. Its particles land on it as on the ground, or splash on it, go on hidden and show again lower, as a rain over a bridge and under it.
- A game may draw the particles its own way, as streaks of whole pixels, with a painter.
- `ParticleBank` keeps the emitters of a scene together, each read from its file: one call throws, updates, draws or closes.
- `ParticleEffect` starts several emitters together at a place, each with its burst, its delay and its duration, read from a `lionengine.particle-effect` file: the flash, the sparks and the smoke of an explosion. It plays at several places at once.
- An emitter has a wind, for a smoke that leans or a gust, and a scale of its rate, for a shower that thickens and thins, both changed at any step. An image may point where its particle goes, as a streak of rain.
- `Precipitation` keeps a view full of the particles of an emitter, at the same density wherever the camera goes, whatever its zoom and the wind: a rain, a snow, a mist that drifts. Its large particles may fall faster than its small ones.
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
- `setSizeVelocity(x, y)`, `(0, 0)` by default, gives the largest particles this velocity more and the smallest its opposite; one between them has the part of its place in the range of start sizes, `0` in the middle, and so has every particle of a definition of one start size. A particle is born with it and the drag keeps it: it tends to `wind + gravity / drag` and this velocity. A change reaches the living particles by the drag; without drag, the next particles only. It draws no number.
- `burst(count, width, height)` throws in a rectangle of this size around the position instead of the area of the definition, with the same draws as a `RECTANGLE`.
- `keepInside(left, bottom, right, top)` removes at once the particles whose place is outside the rectangle, its edges inside, an infinite edge for no limit. They are not counted as dropped, and the landings of the last update stay.
- `keepOutside(first, left, bottom, right, top, seconds)` removes at once the particles of index `first` and above that are inside the rectangle, its edges outside, once it is carried for these seconds by the velocity of their size. They are neither dropped nor landed.
- Each particle draws its values from the `RandomSource` of the game, in this order: the place (`x` then `y` in a rectangle; the radius, as the square root of a fraction, then the angle in an ellipse; nothing for a point), the direction, the speed, the life, the start size, the end size, the rotation, the spin, the frame for `RANDOM` with several frames, then its place on a ground with a depth. It draws one more each time it crosses a floor with a gap. The same seed, calls and steps give the same particles on every platform.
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
- `getLandingCount()`, `getLandingX(index)`, `getLandingY(index)` and `getLandingSize(index)` give the particles that landed in the last update, dead or at rest, and those that crossed a [floor](#floor) with a gap, the oldest first, for a mark or a sound; a bounce is not a landing, and a particle lands once by update at most. The next update, `clear()` and `close()` forget them; an index outside them is an `IndexOutOfBoundsException`. Their height is the one of the ground at that update, the one of the particle on a ground with a depth, or that of the floor. Their size, in meters, is the one they had at the landing: the start size taken to the end size along the easing at that age, which is `getSize` of its `ParticleValues` for a size that does not change.
- `keepAboveGround()` removes at once the particles in flight under their ground, for a burst over an area that crosses it. They are neither dropped nor landed; those that landed stay.
- A ground of one height draws no number: with the same seed, an emitter that has one throws the same particles as an emitter that has none, as long as its pool has room for the same number of them. A ground with a depth draws one by particle, after all its others.

### Floor

- `setFloor(floor)` gives the emitter a floor of any shape beside its ground, from the next update; `null`, the default, removes it. `ParticleFloor.cross(x, fromY, toY)` returns the highest floor in `[toY, fromY]` at a place, `NO_GROUND` for none. A height outside that way is no floor.
- The floor is asked for each particle in flight that goes down, first at the horizontal position it has at the end of the step. When nothing is met there and the particle moved sideways, it is asked at the position the step started from, between the same heights; a floor met there counts only if the floor at the end of the step is above the height the particle left, by its sideways move at most. The particle lands at the position that was asked. The floor is met from above only, and one floor by step at most. A particle passes through a floor that rises by more than its sideways move in the step (a wall, a slope over 45 degrees), a slope that rises faster than the particle falls, and any floor it meets while it goes up. A floor overhead, lower than the sideways move, may be taken for the rise of the one under the particle. A particle whose age reaches its life in that update is removed before.
- The highest of the floor and the ground is met first, the ground when they are at the same height.
- Without a gap, a particle meets the floor as the ground: it bounces, dies or stays by the contact of the definition, the bounces on both counted together. It ends that update at the height of the floor, moved along it and turned for the whole step.
- `setFloorGap(range)` makes the particles cross the floor, from the next update; `null`, the default, removes the gap, and a range that goes under `0` is an `IllegalArgumentException`. A particle that crosses is one landing of the update, at the place asked and the height of the floor. It keeps its velocity and is hidden for a way drawn from the range, in meters along its path from the floor, then shown again. A gap of `0` hides nothing.
- A hidden particle lives, moves and counts in `getCount()`; it is not drawn. One that was hidden when the update began is not told as a landing: it crosses another floor in silence, hidden for the longest of its two ways, and meets the ground as the others. One that comes to rest there while hidden stays hidden.
- The gap draws one number by crossing, from the random source of the emitter. A floor without gap draws none, nor does a gap without floor.
- The particles that landed stay when the floor changes; those hidden when the floor or the gap changes keep the way they drew.
- The emitter calls the floor on the thread of its update: a game creates it once, and it allocates nothing.

### Drawing

- `render(commands, scale, offsetX, offsetY, factor)` takes `getScale()`, `getOffsetX()` and `getOffsetY()` of the `CameraView` of the frame and the presentation factor of the loop, in `[0, 1]`. A particle is at `x * scale + offsetX`, `offsetY - y * scale`; its position and its rotation are interpolated.
- The size, the color and the opacity go from their start to their end along the easing over `age / life`. The size is the width of the image in meters, never below `0`; the opacity is clamped to `[0, 1]`. A particle of size or opacity `0` adds no entry.
- A particle hidden under a floor adds no entry.
- A scale that is not finite and positive, an offset that is not finite or a factor outside `[0, 1]` is an `IllegalArgumentException`.
- The image is a white pixel of the emitter, a texture made by its first `render` without a painter, even when no particle shows, and tinted by the color; an emitter that a painter always draws makes none. Or it is the cells of a `SpriteSheet` from the first to the last frame of the definition: one drawn at random and kept (`ParticleFrames.RANDOM`), or in order over the life (`LIFE`). The particle turns around the center of its cell.
- An `aligned` definition turns the image to the velocity of the particle after the last update, its rotation added: an image drawn pointing to the right points where the particle goes. A particle that landed keeps the direction it had.
- `getReach()` is half the diagonal of the image at the largest size of the definition: a particle farther than that from a view does not show in it.
- `setTint(argb)`, `CommandBuffer.NO_TINT` by default, multiplies the color of every living particle at the next drawing, channel by channel, each rounded to the nearest (`Argb.multiply`); its alpha is the one of the tint of the entry, multiplied with the opacity by the backend, as for a [sprite](sprite.md). A tint of alpha `0` adds no entry.
- Every blend mode takes the tint, `ADDITIVE` included: the tint says how much the scene lets through, and a glow it darkens adds less. A game leaves the emitter of what gives its own light without tint.
- The entries take the blend mode of the definition and the layer of the emitter (`setLayer`, `0` by default).
- `render(commands, scale, offsetX, offsetY, factor, painter)` gives each particle that is not hidden to a `ParticlePainter`, the oldest first, instead of drawing its image: the emitter, the index of the particle and the interpolated place of its center in the frame, in pixels. The painter adds the entries it wants. Neither the layer, the tint, the blend mode nor the curves are applied for it, and it receives the particles of size or opacity `0` too.
- `getParticles()` gives the `ParticleValues` of the emitter, always the same object, which follows it and allocates nothing. By the index of a particle, in `[0, getCount())`, an `IndexOutOfBoundsException` outside it, so for every index once the emitter is closed: `getVelocityX` and `getVelocityY`, its velocity after the last update; `getSize`, the start size it drew at its birth, whatever its age; `getShare`, its age divided by its life, in `[0, 1)`; `getWay`, the meters it made along its path since it was shown again under a floor, for an opacity that grows from there: infinite if it was never hidden, negative while it is hidden, the way left.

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

- `setDefinition(definition)` keeps the carried fraction, the capacity, the position, the layer, the tint, the ground, the floor and its gap, the wind, the velocity, the velocity by size, the scale of the rate, the random source, the image and the emission. The next particles are those of the new definition.
- A living particle keeps the values drawn when it appeared. What is read from the definition at each update or drawing (gravity, drag, what happens on the ground and on the floor, colors, opacities, easing, blend mode, alignment, choice of frames) follows the new one; a particle that landed stays.
- A definition whose first or last frame differs from the emitter's is an `IllegalArgumentException`, and the emitter is left as it is.

### Bank

- `new ParticleBank(resources, textures)` keeps the emitters of a scene, one by definition file. `new ParticleBank(resources)` is a bank whose particles are all drawn from sheets.
- `add(file, capacity, random, layer)` creates an emitter of squares, an `IllegalStateException` in a bank without texture store; `add(file, capacity, random, layer, sheet)` one drawn from a sheet. The index of an emitter is its rank of addition, from `0`: the order of the updates and of the drawing.
- `add` and `get(index)` return the emitter, for its ground, its floor, its wind, its tint or its rate. The game neither updates nor closes it.
- `burst(index, particles, x, y)` moves the emitter there, then bursts.
- `emit(index, owed, x, y)` throws there the whole part of the particles owed and returns the fraction, which the game adds to those of the next step: one count by thing that emits, so that several fires share one emitter. Without a whole particle, the emitter does not move.
- `update(seconds)`, `clear()` and `render(commands, scale, offsetX, offsetY, factor)` go to every emitter; `getCount()` and `getDropped()` are the sums of theirs. `clear()` leaves the fractions owed to the game.

### Effect

- `new ParticleEffect(definition, plays, random, textures)`, or with `sheets` before the textures (a function from the id of a sheet to the sheet loaded, for the parts that name one), makes one emitter by part. `plays`, at least `1`, is the most plays at once.
- `play(x, y)` starts the effect at a place and returns a handle, never `0`. When every play is taken, it throws nothing and returns `ParticleEffect.NO_PLAY`. A game that lets the effect end forgets the handle.
- `move(play, x, y)` moves the place, for the next particles only; `stop(play)` ends the play, its particles going on to the end of their life; `isPlaying(play)` tells of it. The handle of a play that ended does nothing.
- A part (`ParticleEffectPart`) has its particles, a sheet or none, a capacity shared by every play, a timing, an offset from the place in meters, Y up, and a layer added to the one of the effect.
- The timing (`ParticleEffectTiming`) throws the `burst` once the `delay` has passed, in the call to `play` without a delay; then the rate of the definition for the `duration`, `ENDLESS` until `stop`. Each play carries its own fraction of a particle. A part that throws nothing is refused.
- A play ends with its last part. `getPlaying()` counts the plays, `getCount()` and `getDropped()` the particles of every part.
- `update(seconds)`: the particles move first, then the plays throw, the oldest first, part by part. `render(commands, scale, offsetX, offsetY, factor)` draws the parts in their order. `clear()` ends the plays and removes the particles.
- `getEmitter(part)` gives the emitter of a part for its ground, its floor, its wind, its tint or the scale of its rate. The game does not move, start, update, draw nor close it.

### Precipitation

- `new Precipitation(emitter)`, in `scenery`, feeds an emitter the game created. The game gives the emitter its wind, its ground, its tint and its layer, draws it, reads its landings and closes it. The precipitation updates it, places it and gives it its velocity: the game calls neither `update`, `setPosition`, `setVelocity`, `setSizeVelocity` nor `start` on it. The rate, its scale and the area of the definition are not used.
- `setDensity(particlesPerSquareMeter)`, `0` by default, is the number of particles in flight by square meter of the world shown, so that a view twice as wide and as high holds four times as many.
- `update(seconds, viewLeft, viewBottom, viewWidth, viewHeight)`, once by step, takes the rectangle of the world the view shows at the end of the step, as `CameraView` gives it after a sample at `1`.
- The fall is one velocity, shared by all the particles unless it has a spread. With a drag, it starts at `wind + gravity / drag` and then follows the wind by the law of the particles; without drag, it is the mean velocity of the definition. A particle is born with the velocity its definition draws, the mean of it replaced by the fall: with a drag, the direction and the speed of the definition only scatter the particles. A definition with a gravity and no drag speeds up as it goes, and thins toward the bottom.
- `setFallSpread(share)`, in `[0, 1]`, `0` by default, has the particles of the largest start size of the definition fall faster by this share, those of the smallest slower by it, the others in proportion to their start size. The share is one of `gravity / drag`, or of the mean velocity of the definition without drag; the wind carries them all alike, so that the slow ones lean more. The density by square meter is the same for every size. It draws no number, and changes nothing for a definition of one start size.
- The area filled is the view and that of the step before, with a margin on each side of the reach of the image and the fall of one step, that of the fastest particle, cut at the ground. A particle that leaves it is removed. On a ground with a depth, it is cut at the lowest height, and no particle is born under its own: the fall is whole at the highest height and thins to nothing at the lowest, as its particles land.
- At each step, the area filled before is carried by the fall; what it no longer covers of the new one gets new particles at the density, uniformly: above for a rain, on the side of the wind, on the side a camera discovers. So no particle appears where the view showed something, under any wind and any move of the camera.
- The new particles take the density of the step: a shower that starts comes from above and from the wind, and one that ends leaves the same way. The first update, the one after `clear()`, and one whose view shares nothing with the last fill the whole area at once, at the density set.
- The life of the definition is at least the time the slowest particle takes to cross the view, at its largest: a shorter one leaves the bottom empty. In a still air without gravity, nothing leaves, and the particles are not replaced at the end of their life.
- The capacity of the emitter is at least the density times the largest area filled, margins included, with some room: the count is random. `getDropped()` tells that it was too small.
- One precipitation has one depth. A game that wants far flakes, smaller and slower, makes one emitter and one precipitation by depth, gives each the rectangle shown at its depth, and draws it at the scale of that depth: `PrecipitationExample` does it with a `Projection`.

## API

Signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt) and, for `Precipitation`, [`lionengine-scenery.txt`](../agent-pack/api/lionengine-scenery.txt).

| Type | Role | Example |
|---|---|---|
| `ParticleEmitter` | the pool, the emission, the motion and the drawing | `ParticleExample` |
| `ParticleDefinition`, `ParticleDefinitionBuilder`, `ParticleRange`, `ParticleArea`, `ParticleFrames` | the definition in code | `ParticleExample` |
| `ParticleContact`, `ParticleEmitter.setGround`, `getLandingCount`, `getLandingX`, `getLandingY`, `getLandingSize`, `setTint` | the ground, its depth, where particles land and their size, the tint | `ParticleGroundExample` |
| `ParticleFloor`, `ParticleEmitter.setFloor`, `setFloorGap` | the floor of any shape, crossed or not | `ParticleFloorExample` |
| `ParticlePainter`, `ParticleEmitter.render` with a painter | the particles drawn by the game | `ParticleFloorExample` |
| `ParticleEmitter.getParticles`, `ParticleValues` | the velocity, the size, the share of the life and the way of a particle, by index | `ParticleFloorExample` |
| `ParticleBank` | the emitters of a scene together | `ParticleBankExample` |
| `ParticleEffect`, `ParticleEffectLoader`, `ParticleEffectDefinition`, `ParticleEffectPart`, `ParticleEffectTiming` (`graphics.effect`) | several emitters started together at a place | `ParticleEffectExample` |
| `ParticleEmitter.setWind`, `setRateScale` | the wind, the strength of the emission | `ParticleWindExample` |
| `ParticleDefinitionBuilder.aligned` | the image turned where the particle goes | `PrecipitationExample` |
| `ParticleEmitter.setVelocity`, `setSizeVelocity`, `burst` in a rectangle, `keepInside`, `keepOutside`, `keepAboveGround`, `getReach` | particles placed from outside | `Precipitation` itself |
| `Precipitation` (`scenery`), `setFallSpread` | a rain or a snow that fills a view, the fall by size | `PrecipitationExample` |
| `ParticleLoader` | the definition from a file | `ParticleLoaderExample` |

In the showcase, the blood, the splinters and the dust of Crimson Fell take the light of the hour, and the blood and the splinters fall on a ground with a depth, the drops leaving a spot where they land. Its rain, its snow and the grains of its gales are a precipitation at each of three depths, in the gusts of its weather. The rain of Grim Hollow, seen from above, is a precipitation without ground, in pixels of the frame, so that its density is the same at every zoom of the camera. In Windfall Ridge, the wind of the match blows on every emitter, a blast plays an effect of several emitters, and what falls lands on the tiles through a floor. In Star Moth, what bursts plays an effect of three parts: shards, a light, then embers.

## Files and formats

- `"format": "lionengine.particles"`, version `1`, one definition per file, every other member optional with the default above.
- Members: `rate`, `area` (`shape`, `width`, `height`), `direction` (`angle`, `spread`), `speed`, `life`, `gravity` (two numbers), `drag`, `ground` (`contact`, `bounces`, `restitution`, `friction`), `size` (`start`, `end`), `color` (`start`, `end`, as `#RRGGBB`), `opacity` (`start`, `end`), `easing`, `rotation` (`start`, `spin`, `aligned`), `frames` (`first`, `last`, `choice`), `blend`. The names of the enumerations are written as in code. A speed, a life, a size, a rotation or a spin is a number or `[min, max]`.
- A mistake is a `DefinitionException` with the file, the line and the member, dotted in a group (`size.start`).

An effect is a file `"format": "lionengine.particle-effect"`, version `1`, whose member `parts` is a list of at least one object:

| Member | Default | Accepted |
|---|---|---|
| `particles` | required | the key of a `lionengine.particles` file |
| `sheet` | squares | the id of a sprite sheet, loaded by the game (`ParticleEffectDefinition.getSheets()`) |
| `capacity` | `64` | `1` or more |
| `burst` | `0` | `0` or more |
| `delay`, `duration` | `0` | seconds, `0` or more |
| `endless` | `false` | `true` instead of a duration |
| `offset` | `[0, 0]` | meters, Y up |
| `layer` | `0` | an integer |

## Lifecycle and threads

- The game owns the emitter: it creates it, updates it in its update step, draws it in its render phase and closes it with its scene. `close()` releases the white pixel, if a render made it; a sheet stays to the one who acquired it, and an emitter whose sheet is released refuses to draw. Every change after `close()` is an `IllegalStateException`.
- A bank owns the emitters it creates, neither the random sources nor the sheets. Its `close()` closes them all, and may be called again; then `get`, `getCount` and `getDropped` still answer, and every other call is an `IllegalStateException`.
- Runtime thread only; a definition is immutable and shared by any thread.
- Emitters may share a random source: the order of their calls is then part of the sequence.
- An effect owns its emitters, neither the random source nor the sheets. After `close()`, its counts are `0` and every change or drawing is an `IllegalStateException`.
- A precipitation owns nothing: it is dropped with its emitter, and refuses to update once this one is closed.
- Nothing allocates after the constructors, nor in a bank once its emitters are added, but the white pixel at the first render without a painter.

## Platforms

The same bits on the desktop and on Android: the sines and cosines are those of `Angles` of `core`, the angle of an aligned image that of `StrictMath.atan2`.

## Editor impact

- `ParticleLoader.getSchema()` gives the schema. `rate`, `speed`, `life`, `gravity` and `drag` are `basic`, the numbers a thumb tunes in the [in-game editor](in-game-editor.md).
- The members of `ground` have a row in the inspector. The view of the particle tab gives its emitter neither ground nor floor, so that they change nothing in it. A floor and its gap are given in code: no file holds them. It has no wind either; `rotation.aligned` shows in it. The spread of the fall is given in code, on the precipitation: no file holds it.
- `ParticleEffectLoader.getSchema()` gives the schema of an effect. The editor opens the file with its inspector, checks it, with the particle files it names, and creates one; it has no view that plays it.
- The particle tab of [`desktop-editor.md`](desktop-editor.md) edits a file with a view of its emitter; `ParticleReloader` of `edit-live` applies a change to a running game.

## Tests

- `ParticleRangeTest`, `ParticleDefinitionBuilderTest`, `ParticleEmitterTest`: the defaults, each refusal, the pool, the motion, the curves, the same particles for the same seed, the change of the definition, no allocation.
- `ParticleGroundTest`: the particles that die, stay and bounce, their places, those born under the ground, the landings, the ground and the definition that change, the same landings for the same seed, no allocation. `ParticleGroundDepthTest`: the heights spread over the depth of a ground, kept through the bounces and a ground that moves, the landing heights, the numbers drawn, the particles removed under their ground. `ParticleTintTest`: the color and the alpha, on every blend mode.
- `ParticleFloorTest`: the floor crossed, the hidden way, the slope, the hole, the ground under and over the floor, the contact without gap, the rest after a bounce, a second floor crossed while hidden, the heights outside the way, the numbers drawn, the refusals, no allocation. `ParticlePainterTest`: the places given, the tint and the opacity left to the painter, the texture made on demand, the refusals. `ParticleValuesTest`: each value of a particle at its index, the same view for the life of the emitter, the indices refused, the close. `ParticleSizeVelocityTest`: the velocity by size with and without drag, the particles removed inside a rectangle, the size of a landing on the ground and on a floor, the refusals.
- `ParticleBankTest`: the order, the layers, the update, the counts, the fraction owed, the sheets, the close, the refusals, no allocation.
- `ParticleEffectTest`: the burst, the delay, the rate and the duration by play, the endless part, the handles, the plays refused, the offsets and the layers, the same particles for the same calls, the close, no allocation. `ParticleEffectLoaderTest` and `ParticleEffectSchemaContractTest`: the file, each mistake at its line, and the schema.
- `ParticleWindTest`: the velocity reached with and without drag, the gusts, the particles at rest, the scale of the rate, the aligned image. `ParticlePlacementTest`: the velocity given, the burst in a rectangle, the particles kept inside one, the reach.
- `PrecipitationTest`: the density by cell of the view at two zooms, under gusts, for drops and flakes, while the view moves and grows; no birth in a view already filled; the ground, with a depth or not, and the landings, the shower that starts and ends, the same particles for the same calls, and without a spread, no allocation. `PrecipitationSpreadTest`: the speeds by size, the density by size under gusts and in a moving view, no birth in a view already filled, no allocation.
- `ParticleLoaderTest`, `ParticleSchemaTest` and `ParticleSchemaContractTest`: the file, each mistake at its line, and the schema.
- `ParticleExampleTest`, `ParticleLoaderExampleTest`, `ParticleGroundExampleTest`, `ParticleWindExampleTest`, `ParticleFloorExampleTest`, `ParticleBankExampleTest`, `ParticleEffectExampleTest` and `PrecipitationExampleTest`; the showcase games throw particles read from their files, checked by their `GameTest`.

## Not done

- Particles meet only the ground and the floor of their emitter, from above: no wall, no ceiling, no contact between particles. The engine makes no floor from the tiles or the shapes of a level: the game writes the `ParticleFloor` that reads them. The view of the editor has neither ground nor floor.
- The depth of a ground changes only where a particle lands: the particles are drawn from the oldest to the newest, not from the farthest to the nearest, and a far one is not smaller. A game that needs either makes one emitter by depth.
- A particle that lands takes no other frame, size or life, a bounce is not reported, and a landing says neither the speed, the frame nor the index of its particle.
- A particle that crosses a floor goes on: a rain is not thinned from one floor to the next.
- Particles do not emit others, leave trails, nor follow a curve of more than two keys; the only forces are one constant acceleration and a drag toward one wind by emitter: no wind by place, no turbulence, no flutter of a flake.
- A precipitation does not know the floor of its emitter: its drops meet it as they fall, but the area it fills, at the start or where the camera goes, is filled under the floors too. It has no file: the game gives its density and its wind.
- An effect plays no sound, shakes no camera and lights nothing: the game does it where it plays the effect. A part neither turns nor scales with the play.
- Particles are neither objects of the ECS nor replicated: an effect belongs to the client that draws it.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 350
-->
