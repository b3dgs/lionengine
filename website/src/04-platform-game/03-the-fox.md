---
title: The fox
description: Give the hero its traits, bind the keys to actions, and let gravity and the jump system do the rest.
examples:
  - Fox
  - FoxControl
---

# The fox

At the end of this page the fox falls onto the ground, runs left and right with the keys, and jumps higher when you hold the key longer. The code comes from the examples `Fox` and `FoxControl`.

## The idea

The fox is not a class with a big `update` method. It is an object of the world, with traits, and two small pieces of code around it:

- `Fox` creates the object and sets its traits: a size, a gravity, a collision box and a jump;
- `FoxControl` is a system that reads the player and tells the other systems what the fox wants.

The control does not move the fox. It only sets its horizontal velocity and says whether the jump is held. The standard systems of the world do the rest, so gravity, collisions and jumps work for any object that has the traits.

## The traits

The constants of the fox (its size, run speed, jump impulse, gravity, fastest fall and jump cut) are at the top of `Fox`, with their units: meters and seconds. The position of an object is its **center**, while the level gives the **feet** of the fox, so `Fox` converts between the two.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Fox.java#fox-traits{java}

Notice `setVariableHeight(true)` and `setCutFactor`: releasing the jump early cuts the rise, so the player controls the height of the jump with the length of the press. This is a trait of the standard jump system, not code of the game.

## Actions and bindings

Like in the Tic Tac Toe chapter, the game never asks "is the key D down?". It asks for an action. Here the run is an **analog** action, from -1 (left) to 1 (right), and the jump is a **digital** one, held or not. Several keys can feed the same action: the arrows, A and D, the space bar, up and W.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/FoxControl.java#control-bindings{java}

## The control

The control is a `GameSystem`: the world calls its `update` at each step, at its slot, before the jump system. It turns the actions into the intent of the fox.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/FoxControl.java#control-update{java}

A few things to notice:

- the horizontal velocity is set from the action and the speed, and the vertical one is kept, because gravity and the jump own it;
- the facing of the fox is remembered, so that the drawing can mirror the sprite;
- `isDown` tells whether the jump is held, and the jump system starts a jump only when the fox stands on a floor.

## Reacting to a jump

The sound of a jump must play once, when the fox leaves the ground, not at each step of the rise. `react` compares the floor state of this step with the previous one, and answers `true` at the step of a take-off.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Fox.java#fox-react{java}

## Putting the fox back

When a hedgehog or a pit sends the fox back to the start, `respawn` places it again with a null velocity, and when the level is cleared `stop` turns its control off.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Fox.java#fox-respawn{java}

::: tip Going further
Change the gravity or the jump impulse at the top of `Fox` and run the game: a floaty fox and a heavy fox only differ by a few numbers. A double jump would need a second trait or a counter in `FoxControl`.
:::
