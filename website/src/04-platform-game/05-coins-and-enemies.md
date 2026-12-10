---
title: Coins and enemies
description: Collect coins with a rectangle overlap test, and make hedgehogs walk back and forth along a path.
examples:
  - Area
  - Coins
  - Hedgehogs
  - Patrol
---

# Coins and enemies

At the end of this page the level holds twelve coins that disappear when the fox touches them, and two hedgehogs that walk back and forth. The code comes from the examples `Area`, `Coins`, `Patrol` and `Hedgehogs`.

## The idea

Most gameplay is a question about rectangles: does the fox touch this coin, this hedgehog, this den? Two choices keep the answers simple:

- the question is plain arithmetic on four numbers, in a class that knows no engine type, so a unit test can ask it without a window;
- coins and hedgehogs come from the objects of the Tiled level, so a designer adds one in the editor.

## An area

`Area` is a rectangle of the level, in meters, Y up. The loader of the level already gives the corner and the size of an object in that convention, so the numbers are kept as they are.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Area.java#area-of{java}

Two rectangles overlap when each one starts before the other ends, on both axes. Touching edges do not overlap.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Area.java#area-overlaps{java}

## Coins

A coin is an object of type `coin` of the level, a rectangle of one tile. `Coins` keeps one area and one flag per coin, and counts them. Coins are not objects of the world: a fixed list is all the game needs.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Coins.java#coins-collect{java}

Each coin is taken once. The method answers with the number of coins taken by this call, which lets the rules play one sound for them.

## The walk of a hedgehog

`Patrol` is the walk: from the position and the velocity of the hedgehog, it answers the velocity for the next step. At an end it turns back; between the ends it keeps going. It validates its arguments, so a path with swapped ends fails at once.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Patrol.java#patrol{java}

## The hedgehogs

`Hedgehogs` creates one object of the world for each `hedgehog` object of the level: the path is the rectangle on the ground, and the hedgehog starts at its right end. It has a position and a velocity only, no gravity and no collision box, so it stays on its path.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Hedgehogs.java#hedgehog-create{java}

`Hedgehogs` is also a system. At each step it asks the patrol of each hedgehog for a velocity, and the standard movement system moves it.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Hedgehogs.java#hedgehog-patrol{java}

Finally, a hedgehog does not hurt by itself. The rules of the level ask whether a box, the box of the fox, touches one.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Hedgehogs.java#hedgehog-touch{java}

::: tip Going further
Add a type of coin worth five, or a hedgehog that stops for a second at each end. Because `Patrol` is a plain class, start with a unit test, like `PatrolTest`.
:::
