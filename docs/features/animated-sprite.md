# Animated sprite

An animation is a list of cells of a sprite sheet with their durations and a loop mode; an animated sprite plays it on a sprite, advanced by the update step.

- State: Available
- Modules: `graphics`
- Requirements: `REQ-ANIM-001` to `REQ-ANIM-003`, `REQ-SPR-002`
- Decision records (the reasons, opened by number): ADR-0003, ADR-0017, ADR-0026, ADR-0033, ADR-0058, ADR-0461

## What it does

- Defines an animation in code or in the definition file of a sprite sheet.
- Plays, pauses, resumes, stops and replaces it on a sprite, in one of three loop modes.
- Gives the cell to show at a time or at a progress, without any playback state.

The animations tied to the states of an object (`AnimationStates`) are in [`game-ai.md`](game-ai.md); the animated tiles in [`tile-map-extensions.md`](tile-map-extensions.md).

## Rules

Durations and steps are in seconds; a frame is the index of a cell of the sheet.

### Animation

- `Animation` is immutable: at least one frame, each index zero or positive, a cell allowed to repeat; one duration for all the frames or one per frame, each positive and finite; a loop mode. The arrays are copied. An invalid value is an `IllegalArgumentException`.
- Loop modes, `AnimationLoop`, with the word of the definition file: `ONCE` (`once`) stops on the last frame, `LOOP` (`loop`) starts again at the first, `PING_PONG` (`ping-pong`) goes forward then backward, each end frame shown once per turn (`0 1 2 1 0 1 …`).
- Two animations are equal when their frames, their durations by frame and their loop mode are.
- `getDuration()` is the length of one pass; that of a ping-pong goes forward and back, each end frame counted once.
- `getFrameAt(seconds)` gives the cell an animator shows at that time: a negative time gives the first one, `ONCE` stays on the last. `getFrameAtProgress(progress)` gives that of a part of the pass, clamped to `[0, 1]`. A time that is not finite and a progress that is not a number are refused.
- An index outside the frames of the animation is an `IndexOutOfBoundsException`.

### Animator

| Call | Valid | Effect |
|---|---|---|
| `play(animation)` | in every state | starts at the first frame, `PLAYING` |
| `pause()` | `PLAYING` | keeps the frame and the time spent in it, `PAUSED` |
| `resume()` | `PAUSED` | goes on, `PLAYING` |
| `stop()` | in every state | back to the first frame, `STOPPED` |
| `replace(animation)` | once an animation was played | keeps the state, the frame index and the time spent in it; an index past the last frame becomes the last one at its start |

- Any other call is an `IllegalStateException` that names the state, `Animator STOPPED, cannot pause`, and changes nothing. An animator starts `STOPPED`, without an animation.
- `update(stepSeconds)` advances only while `PLAYING`; the step is zero or positive and finite. When the time spent in a frame reaches its duration, that duration is taken off and the next frame starts: the time left carries over, and a long step crosses several frames.
- `ONCE` is `FINISHED` when its last frame was shown for its whole duration. It stays on that frame and drops the time left.
- Reading changes nothing. `getFrame()` without an animation is an `IllegalStateException`.

### Animated sprite

- `AnimatedSprite` joins a `Sprite`, which keeps its transform, colors, layer, normal map and raster (`getSprite()`), and an animator.
- `play` and `replace` first check that every frame of the animation is a frame of the sprite: an `IllegalArgumentException` changes nothing.
- `play`, `replace`, `stop` and `update` give the frame of the animator to the sprite. Before the first play, the sprite keeps its own frame.
- `render(commands)` and `render(commands, x, y)` only read: an interpolated position never changes the frame nor the time.

## API

Module `graphics`; signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt).

| Type | Example |
|---|---|
| `Animation`, `AnimationLoop`, `SpriteSheet.getAnimation(name)` | `AnimationDefinitionExample` |
| `Animator`, `AnimatorState` | `AnimatorExample` |
| `AnimatedSprite` | `AnimatedSpriteExample` |

## Files and formats

The object `animations` of a sheet definition ([`sprite-sheet.md`](sprite-sheet.md)), one member per named animation:

| Member | Value |
|---|---|
| `frames` | required; at least one cell number of the sheet, zero or positive |
| `frameDuration` | required; the duration of every frame, positive |
| `frameDurations` | optional; one positive duration per frame, in place of `frameDuration` |
| `loop` | required; `once`, `loop` or `ping-pong` |

A wrong value is a `DefinitionException` with the file, the line, the column and the path. `getAnimationNames()` keeps the order of the file; `getAnimation(name)` of a name the sheet lacks is an `IllegalStateException`. A sheet made in code has no animation.

## Lifecycle and threads

Runtime thread only. An animated sprite holds the state of its playback; the images stay with their cache. Nothing allocates after the construction.

## Editor impact

The members above are parameters of the schema of the sheet, read by the sheet tab of the editor, which lists, edits and plays the animations ([`object-editors.md`](object-editors.md)).

## Tests

- `AnimationTest`, `AnimationTimeTest`: values, refusals, the cell at a time against the animator in the three modes.
- `AnimatorTest`: every call in every state, the loop modes, the carried time, long steps, no allocation.
- `AnimatedSpriteTest`: the frames drawn, a render that changes nothing, frames outside the sheet, no allocation.
- `SheetLoaderTest`, `SpriteSheetTest`: the animations of a definition file.
- `AnimatedSpriteExampleTest`: 144 Hz of rendering over 60 steps per second ends where an animator advanced by the same steps ends.
- On an Android device or emulator: `GraphicsTest` of `android/verification`.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 100
-->
