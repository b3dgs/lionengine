# ADR-0501 — Skeleton figures in `graphics`: bones, slots and keyed animations

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (request of 2026-12-24: a new showcase game, a fighting game whose soldiers wear chosen weapons and pieces of armor and lose their limbs, "add new Engine features as needed (avoid specific in showcase if it worth the effort)"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-SKEL-001` to `REQ-SKEL-007` (new, Should, VALIDATED); keeps `REQ-ANIM-003`, `REQ-SPRITE-003`, `REQ-SPRITE-007`, `REQ-SPRITE-010`, `REQ-DET-003`, `REQ-PERF-001`, `REQ-DEF-001`, `REQ-DEF-002`, `REQ-EDIT-002`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

The engine draws a sprite turned about a pivot, scaled, mirrored and tinted, and plays animations made of the cells of a sheet. A figure whose gear, weapon and color change, and whose arm may come off, needs one drawing per combination and per pose that way: 4 weapons, 3 grades of 4 pieces of armor and 20 poses are thousands of cells. Such a figure is drawn from its parts, moved by their joints: about 14 pictures, and animations that are numbers. Nothing in the engine composes the place of a part from the one it hangs on, nor goes from an angle to another along a curve. The need is that of any game with a large figure (a boss, a machine, a puppet), so the feature knows no soldier.

## Decision

1. **Placement and names.** A new package `com.b3dgs.lionengine.graphics.skeleton` of the module `graphics`, over the sheets, the images and the sprites of the root package, which does not know it. No new module: no dependency is added. `SkeletonDefinition` (immutable, shared) and its builder; `SkeletonBone`, `SkeletonSlot`, `SkeletonPicture`; `SkeletonAnimation` and its builder, `SkeletonTurn`; `SkeletonLoader`; `Skeleton`, one figure; `SkeletonPlayer`. Plain objects owned, updated and drawn by the game, as the emitters of [ADR-0211](0211-particle-emitters-in-graphics.md).
2. **Axes.** Everything is in pixels of the art, X to the right and Y down, as every picture of the engine, and in degrees counter-clockwise as seen on the screen ([ADR-0016](0016-angle-range-and-normalization.md)). A joint is placed in the axes of its parent. At a rotation of `0` a bone shows its pictures as they are drawn: the figure may be cut out of one drawing with every rotation at `0`, or have its limbs drawn lying to the right and turned at rest. A slot has therefore no rotation of its own, and its pivot is its only place.
3. **A part stays a render command.** An entry of the command buffer is scaled, then turned ([ADR-0026](0026-graphics-pixels-cache-transforms-animation-and-commands.md)); it cannot be sheared. The scale of a bone is therefore not inherited: it stretches the pictures of the bone and moves the joints of its children along its axes, which keeps the figure together and is what a stretch looks like. The scale of a figure is one number for both axes, and its mirror a flag: mirrored, the angles and the horizontal scales change sign, and the entry is exact.
4. **Keys add to the rest.** A key gives a rotation, a move and two scales relative to the bone at rest, so that `0` everywhere is the figure as defined, a bone without track is at rest, and an animation serves two skeletons of different sizes. The easing and the way of the rotation belong to the first of two keys. The rotation goes by the shortest way, since the keys of a person cross `0` without thinking of it; `AS_WRITTEN` is for whole turns. One track per bone holds all its values: simpler to write by hand than a track per value, at the price of a key repeated when two values do not change together.
5. **Time.** `AnimationLoop` gives the three modes, with the times of a continuous animation: a loop shows its last key for no time, so its author repeats the first key at the duration. A time less than a nanosecond before the end is the end: thirty steps of `1 / 60` do not add up to `0.5` exactly, and an animation of half a second must not last one step more at one rate than at another.
6. **Blend from the pose shown.** A change keeps the pose shown and leaves it linearly while the new animation plays. The animation left does not go on under the blend: a blend is short, one pose is kept instead of a list of animations, and a change during a blend, which a game of reflexes makes all the time, starts from what is seen.
7. **Two animations.** The overlay takes the bones its animation has keys for, without a mask nor a weight to declare: the animation says what it moves. Its blends move the bones of the animation it leaves and of the one it takes, and never slow the base.
8. **Time driven by the rules.** `setSpeed(0)` and `setTime(seconds)` in place of a second way to pose: the blends and the overlay work the same under a pose whose time is the progress of a blow.
9. **Turns of the game.** `setBoneOffset` adds an angle, `setBoneAim` imposes one in the axes of the figure, over the animations and out of the blends.
10. **The pose is computed when it is asked.** The setters, `update` and the queries come in any order in a step; the joints are placed again only when something changed. A frame reads them without computing anything again, and nothing allocates.
11. **Names, not indexes.** The calls of a figure take the names of the bones, the slots, the attachments and the animations; an unknown name is an `IllegalStateException` that names it, as an animation a sheet does not have. A lookup in a hash map of a text costs far less than the entry it leads to.
12. **Pictures.** An attachment names the id of a sheet of the `SheetGroup` given to the figure, and a cell by its number, since the cells of a sheet have no name. `setVariant` draws a sheet from another image: team colors are baked by the cache ([ADR-0057](0057-template-color-mapping-exact-argb-keys-first-in-the-transform.md)), a tint cannot give them. The definition does not load the sheets: `getSheets()` lists them, and a definition read by a tool or a server has no image.
13. **The part that leaves.** `createSprite(slot)` gives a sprite with the entry of the part; the game hides the bone and moves the sprite by its own rules. The rotation of a whole figure (`setRotation`) lets a limb of several parts be a small skeleton of its own that spins.
14. **File.** `lionengine.skeleton`, version `1`, strict JSON through the schemas of [ADR-0331](0331-parameter-schemas-of-definition-factories.md) and [ADR-0339](0339-schema-constraints-counts-ranges-colors-and-cross-member-checks.md), registered by `EngineExtension`: the editor validates a file, describes it, edits it and writes it back. Lists for the bones and the slots, whose order counts, maps by name for the attachments, the animations and the tracks. A slot starts with its first attachment, or `empty` for the gear a game puts on. The errors a parameter cannot state (a name twice, a parent after its child, keys out of order) are located by the reader.
15. **Requirements.** A family of its own, `REQ-SKEL-*`: a figure is neither a sprite nor an animation of cells.

## Options considered

### The figure in the showcase game

Rejected: the composition of joints, the blends, the file and its errors are the same for any figure, and a game would have no schema for the editor.

### A module of its own

Rejected for now: eleven public types and no dependency that `graphics` does not have; the package keeps the boundary, and a module may be made of it without changing a type.

### Matrices per bone, the scale inherited

What the tools of skeletal animation do. Rejected: a bone turned under a stretched one is sheared, which neither the render command nor the renderers draw; adding a matrix to every entry of the engine costs all of them for one feature.

### Both animations going on during a blend

Rejected: a third change during a blend needs three animations, or a jump. The pose kept is the difference a player cannot see in a tenth of a second.

### Reading the files of an existing tool

Rejected: their formats and runtimes have licenses of their own, and hold meshes, constraints and curves this feature does not have.

## Consequences

- Positive consequences: a figure with any gear from a few pictures and a file; animations as text, checked, edited and versioned; the place of a bone for the particles and the sounds; the base of a boss, a crane or a puppet as of a soldier.
- Costs / constraints: one render command per part; no shear, no mesh, no inverse kinematics: a hand that holds a haft is keyed; the pose moves at the rate of the steps, not between them.
- Impact on modules and APIs: `graphics` gains the package `graphics.skeleton`; `editor` registers the format; no other module and no dependency changes.
- Impact on tests and documentation (including Android/DEX compatibility): unit, allocation and schema suites of the package, `RoundTripTest.testSkeletonRoundTrip`, `SkeletonExampleTest`, `GraphicsTest.testSkeleton` on Android; records, `switch` expressions, `Angles` and the collections used are those the shared code already runs on the Android minimum. Documents: the feature page [`../features/skeleton.md`](../features/skeleton.md), the requirements, the traceability, the API index, the glossary.

## Validation

The request is the owner's, of 2026-12-24; the details are reviewed in the pull request.
