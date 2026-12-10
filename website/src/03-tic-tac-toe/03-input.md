---
title: Reading the input
description: Bind keys and the mouse to actions, and turn them into one chosen cell per update step.
examples:
  - BoardInput
---

# Reading the input

At the end of this page the game reacts to the keyboard and to the mouse: the arrows (or W, A, S, D) move a cursor, Enter or Space places a mark, and a click places a mark on the cell under the pointer. The code comes from the example `BoardInput`.

## The idea

The game never asks "is the key A down?". It asks "was the action *left* pressed?". An `Action` is a name for something the player wants, and a binding links it to one or several physical inputs. The code that plays the game does not change when you add a gamepad or let the player remap a key.

A second choice: the class does not change the board. It only answers with the cell that the player chose, or with "no cell". The scene decides what to do with it.

## Actions and bindings

Each action is digital: pressed or not. Two keys can be bound to the same action, here the arrows and W, A, S, D. The left button of the mouse is an action as well.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardInput.java#input-bindings{java}

## One step at a time

The method `update` runs once per update step of the game. It starts with `advance` on the `InputState`, which moves the state to the next step: after that, `wasPressed` tells what was pressed since the previous step.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardInput.java#input-update{java}

A few things to notice:

- the cursor moves **one cell per press**, not one cell per step. A held key does not make it run across the board;
- `Math.floorMod` makes the cursor wrap around: leaving the right edge brings it back on the left;
- a click is only used when the pointer is inside the frame, and when the position is on the board (`BoardView.cellAt`). A click on a cell also moves the cursor there;
- when there is no click, Enter or Space chooses the cell under the cursor;
- the result is a cell number, or `Board.NO_CELL` when the player chose nothing in this step.

::: tip Both devices at once
The keyboard and the mouse are two devices, but one `InputState` reads both. The window code of the last page connects them to it; this class does not know which devices exist.
:::

## Test it

`BoardInputTest` presses keys and moves the pointer straight on the `InputState`, in a unit test with no window.

::: tip Going further
Bind a gamepad button to `PLACE`, or add an action that undoes the last mark.
:::
