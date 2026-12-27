# Skeleton figures

A figure made of several pictures that move by their joints (cutout animation): a definition of bones, slots and keyed animations, written in code or in a file, and one instance per figure that plays, blends, turns, dresses and cuts it.

- State: Available
- Modules: `graphics` (package `graphics.skeleton`), `examples`
- Requirements: `REQ-SKEL-001` to `REQ-SKEL-007`
- Decision records (the reasons, opened by number): ADR-0014, ADR-0016, ADR-0032, ADR-0331, ADR-0339, ADR-0501

## What it does

- Describes a figure once: a tree of bones, the pictures of a sprite sheet shown on them in a drawing order, and named animations by keys.
- Gives each figure its own pose: an animation, a second one over some bones, a blend at each change, a time given by the rules of the game, a bone turned or aimed by code.
- Changes what a slot shows (a piece of armor, another weapon), hides it, or hides a limb with everything that follows it.
- Tells where a bone is on the frame, for an emitter, a trail or a sound, and turns a part into a free sprite.

Nothing in it knows what the figure is. One picture per pose is an animated sprite ([`animated-sprite.md`](animated-sprite.md)).

```java
SkeletonDefinition definition = new SkeletonLoader(resources).load(ROBOT);
for (ResourceKey sheet : definition.getSheets())
{
    new SheetLoader(resources).load(sheets, sheet);
}
Skeleton robot = new Skeleton(definition, sheets);
robot.setPosition(80.0, 150.0);
robot.setAttachment("hat", "cap");
robot.getBase().play("walk");
robot.getOverlay().play("greet", 0.1);   // the front arm only, over the walk

robot.update(step);                      // in the update step
robot.render(commands);                  // in the render phase
```

## Rules

Lengths in pixels, times in seconds, angles in degrees.

### Axes

- The figure has an origin and two axes, X to the right, Y down, in pixels of the art. Each bone has a joint and its own two axes, which turn about it.
- A rotation is counter-clockwise as seen on the screen (ADR-0016). At `0` the axes of a bone are parallel to those of its parent, and its pictures are seen as they are drawn in their sheet.
- A place in the axes of a bone at the rotation `r` is `(x cos r + y sin r, y cos r - x sin r)` in those of its parent.

### Bones

- `new SkeletonBone(name, parent, x, y, rotation)`: the joint at rest is at `(x, y)` from the joint of the parent, in the axes of the parent, the rotation relative to it. A bone without parent (`null`) is placed from the origin of the figure; there may be several.
- A parent is declared before its children. A name is unique, and not empty.
- A bone without slot is a marker whose place a game reads, such as the tip of a blade.

### Slots

- `new SkeletonSlot(name, bone, attachments, empty)`: a place in the drawing order, on a bone, with named attachments, at least one. The slots are drawn in the order they are declared, the first behind.
- A slot shows its first attachment at the creation of a figure, or nothing when it is `empty`. `new SkeletonSlot(name, bone, picture)` has one attachment, of the name of the slot.
- `new SkeletonPicture(sheet, frame, pivotX, pivotY)`: a cell of a sheet, named by its id in the `SheetGroup`, usually the key of its definition file. The pivot, in pixels from the top-left corner of the frame, is the point laid on the joint; it may lie outside the frame. Without pivot (`SkeletonPicture.SHEET_PIVOT`), it is the one of the sheet.

### Animations

- `SkeletonAnimation`: a duration, a loop mode of `AnimationLoop`, and for some bones a track of keys. Built by `SkeletonAnimationBuilder`: `bone(name)`, then `key(seconds)` and its values, in time order, from `0` to the duration.
- A key holds a rotation, a move of the joint in the axes of the parent, and two scales along the axes of the bone, zero or positive. They add to the rest: `0`, `(0, 0)`, `1` and `1` by default.
- Between two keys each value goes from one to the other along the `Easing` of the first, `LINEAR` by default. Before its first key a bone has the values of the first one, after its last key those of the last one. A scale brought under zero by an easing that overshoots is zero.
- The rotation goes by the shortest way (`SkeletonTurn.SHORTEST`), a half turn exactly counter-clockwise, or from number to number when the first key says `AS_WRITTEN`: from `0` to `360`, a whole turn.
- `ONCE` stays at its end. `LOOP` starts again at `0` when it reaches the duration: a loop that closes gives its last key, at the duration, the values of its first one. `PING_PONG` goes to the duration, then back.
- A time less than a nanosecond before the end of a pass is its end, so that 30, 60 and 120 steps per second end an animation at the same moment, exactly on its last key.
- An animation names its bones: the same one serves every skeleton that has them. A bone it moves must be in the skeleton.

### Playing

- A figure has two players, `getBase()` and `getOverlay()`. The base moves the whole figure: a bone without track is at rest. Over it, the overlay takes the bones its animation has a track for, and leaves the others to the base.
- `play(name)` starts an animation at `0`, also when it is the one played: call it when the state of the game changes, not at each step. `stop()` leaves it: the figure at rest for the base, the pose of the base for the overlay.
- `play(name, seconds)` and `stop(seconds)` blend: the pose shown at the call is kept, then left linearly for the new animation, which plays meanwhile. A rotation takes the shortest way from the pose left to the pose the figure blends to when the first step of the blend begins, after a `setTime` called before that step, then keeps its side, also when that pose turns past the opposite of the pose left. A call during a blend starts from the pose shown. The blend of the overlay moves the bones of the animation it leaves and of the one it takes only.
- `Skeleton.update(step)` advances both players: the time by the step times `setSpeed(factor)`, `1` by default, zero or positive, kept from an animation to the next one; the blend by the step.
- At a speed of `0`, `setTime(seconds)` gives the pose of a time since the start: an animation driven by the rules, such as the progress of a blow. Past the end it is the end, or the place in the pass for the two modes that go on.
- `isFinished()` tells that a `ONCE` animation is at its end. `getAnimation()` is the name played, `null` for none; `getTime()` the place in the keys.

### Bones turned by the game

- `setBoneOffset(bone, degrees)` adds a turn over the animations, `0` by default. `setBoneAim(bone, degrees)` imposes the angle of the bone in the axes of the figure, whatever the bones above it, its animations and its offset; `clearBoneAim(bone)` gives it back.
- What follows a bone turns with it. Both hold until they are changed, whatever is played.

### Place

- The joint of a bone is the one of its parent, plus its place at rest and its move, scaled by the parent and turned with it; its rotation is the sum of those above it and its own.
- The scale of a bone stretches its own pictures and moves the joints of its children along its axes. The children keep their own scale: every part stays a scaled and turned rectangle, which a render command can draw.
- The figure is mirrored about the vertical axis of its origin (`setMirrored`), scaled (`setScale`, one positive number for both axes, the pixels of the frame in a pixel of the art), turned (`setRotation`), then moved (`setPosition`, in pixels of the logical frame, Y down), all about its origin.
- `getBoneX`, `getBoneY`, `getBoneRotation`, `getBoneScaleX` and `getBoneScaleY` give the joint of a bone and what its pictures are drawn with, on the frame; the horizontal scale is negative on a mirrored figure. They answer for the last call, before or after `update`, and for a hidden bone too. The picture of a slot has its pivot on the joint of its bone.
- A game that thinks in meters leaves the position at `(0, 0)` and the scale at `1`: the places are then pixels of the art from the origin, mirrored and turned as the figure is.

### Slots of a figure

- `setAttachment(slot, name)` changes the picture, `null` for none. `setSlotVisible(slot, visible)` hides a slot and keeps its attachment.
- `setBoneVisible(bone, false)` hides the slots of the bone and of every bone under it: a limb that is gone. Shown again, what is hidden on its own under it stays hidden.
- `isSlotVisible(slot)` tells whether the slot is drawn; `isBoneVisible(bone)` whether neither the bone nor one above it is hidden.
- `createSprite(slot)` gives a new `Sprite` with the picture of the slot exactly where it is, hidden or not: a part that leaves the figure. A slot without attachment is an `IllegalStateException`.
- `setVariant(sheet, image)` draws the pictures of a sheet from another image of its size, such as one baked by the cache: the colors of a team, a white figure during a hit. `null` for the image of the sheet.

### Drawing

- `render(commands)` adds one entry per slot drawn, in the order of the slots, with the tint (`setTint`), the alpha (`setAlpha`) and the layer (`setLayer`) of the figure. `render(commands, x, y)` and `render(commands, x, y, scale)` take a place computed for the frame, interpolated or projected, without changing the figure.
- Each part is faded on its own: where two of them overlap, the one behind is seen through the other.
- A frame without pixel adds no entry. An image released is an `IllegalStateException`, and nothing is added.

### Refusals

- A name the skeleton does not have, a sheet that is not in the group: an `IllegalStateException` that names it, `Bone not in the skeleton: d`. A value that is not finite, negative where it cannot be, a frame outside its sheet at the creation of the figure: an `IllegalArgumentException`. Nothing is changed.

## API

Package `com.b3dgs.lionengine.graphics.skeleton` of the module `graphics`; signatures: [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt). Example: `SkeletonExample`. In the showcase, the soldiers of Crimson Fell are one skeleton file: their gear are attachments, a cut limb a hidden slot.

| Type | Role |
|---|---|
| `SkeletonDefinition`, `SkeletonDefinitionBuilder` | what the figures of a kind are made of |
| `SkeletonBone`, `SkeletonSlot`, `SkeletonPicture` | a bone, a slot and one of its attachments |
| `SkeletonAnimation`, `SkeletonAnimationBuilder`, `SkeletonTurn` | an animation by keys |
| `SkeletonLoader` | the definition from a file |
| `Skeleton` | a figure |
| `SkeletonPlayer` | the base or the overlay of a figure |

## Files and formats

`lionengine.skeleton`, version `1`, one skeleton per file; `comment` is accepted at every level, any other member is refused.

| Member | Default | Meaning |
|---|---|---|
| `sheet` | none | id of the sheet of the attachments that name none |
| `bones` | required, at least one | list, a parent before its children: `name`, required; `parent`; `x`, `y`, pixels, `0`; `rotation`, degrees, `0` |
| `slots` | none | list in drawing order: `name` and `bone`, required; `attachments`, required, by name, at least one, the first one shown first; `empty`, `false` |
| `animations` | none | by name: `duration`, seconds, positive, and `loop` (`once`, `loop` or `ping-pong`), required; `bones`, by name of a bone, the list of its keys |

- An attachment: `frame`, required, a cell number; `sheet`, the one of the file when absent; `pivotX`, `pivotY`, pixels, those of the sheet when absent.
- A key: `time`, seconds, required; `rotation`, degrees, `0`; `x`, `y`, pixels, `0`; `scaleX`, `scaleY`, `1`; `easing`, a name of `Easing`, `LINEAR`; `turn`, `SHORTEST` or `AS_WRITTEN`, `SHORTEST`.
- A mistake is a `DefinitionException` with the file, the line, the column and the path: a wrong value, a name given twice, a bone not declared before, a slot without attachment, an attachment without sheet, keys out of order or after the end. The sheets are not read: a frame outside its sheet is refused when a figure is created.

## Lifecycle and threads

- A definition is immutable, holds no image and serves any number of figures on any thread. A figure is used on the runtime thread.
- The images belong to the `SheetGroup` given at the creation of a figure, whose handle the figure does not keep. A figure releases nothing.
- The setters and `update` belong to the update phase; rendering changes nothing (REQ-ANIM-003).
- Nothing allocates after the creation of a figure, but `createSprite`.
- `graphics.skeleton` uses the sprite sheets, the images and the sprites of `graphics`, which does not know it.

## Platforms

The same bits on the desktop and on Android: the sines and cosines are those of `Angles` of `core`.

## Editor impact

The format is registered by `EngineExtension` with the schema of `SkeletonLoader.getSchema()`: a file is validated, described by a JSON Schema, edited in the inspector, changed by a journal, and saved as it was written. The sheets it names are not looked for. The place, the move and the rotation of a bone and of a key, and the duration of an animation, are its `basic` parameters.

## Tests

- `SkeletonBoneTest`, `SkeletonPictureTest`, `SkeletonSlotTest`, `SkeletonDefinitionTest`: the values, the copies and the refusals.
- `SkeletonAnimationTest`: the values between the keys, the ways of a rotation, the end of each loop mode.
- `SkeletonPlayerTest`: the same end at 30, 60, 120 and 144 steps per second, the speed, the time given, the blends at `0`, a half and `1`, interrupted and cut, past the opposite angle, the overlay.
- `SkeletonTest`: the places of three bones computed by hand, moved, scaled, mirrored and turned; the parts that never come apart; the commands; the attachments, the hidden bones, the variants, the sprite of a part.
- `SkeletonAllocationTest`: 10,000 steps and frames without allocation.
- `SkeletonLoaderTest`, `SkeletonSchemaContractTest`: the file, each mistake at its line, and the schema; `RoundTripTest.testSkeletonRoundTrip` (`editor`).
- `SkeletonExampleTest` (`examples`), and on an Android device or emulator `GraphicsTest.testSkeleton` of `android/verification`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- No inverse kinematics, no mesh, no physics of the parts.
- No pose between two steps: a figure is drawn as the last update left it, at a position that may be interpolated.
- The drawing order does not change with an animation, and a slot has no animation of its own frames.
- More than two animations at once; the weight of the overlay, bone by bone.
- The normal map and the raster of a figure, the animation states of an object ([`game-ai.md`](game-ai.md)) driving one.
- A view of a skeleton in the editor, and its live reload.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 105
-->
