---
title: The scene
description: Tie the rules, the view, the input and the sounds together in the life cycle of a scene, and start a new round.
examples:
  - TicTacToeScene
---

# The scene

At the end of this page the four parts of the game work together: a player chooses a cell, the rules accept or refuse the move, a sound plays, the view shows the result, and a new round starts when the previous one is over. The code comes from the example `TicTacToeScene`.

## The idea

The scene is the glue, and it should stay thin. It owns one `Board`, one `BoardView`, one `BoardInput` and one `GameSounds`, and it does only three things: it starts them, it passes information from one to the next at each step, and it releases them.

| Moment | What the scene does |
|---|---|
| `enter` | load the images and the sounds, start a round |
| `update` | read the input, play the chosen cell |
| `render` | draw the board |
| `exit` | release the images and the sounds |

## Where the files come from

The scene gives the game its `Resources`: here the files are read from the class path, in the folder of the game, so they are packaged with the classes.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-resources{java}

## Enter

The scene loads what it needs, then starts a round. Starting a round is the same code as starting a new one: a reset of the board and of the cursor.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-enter{java}

## Update

This is the whole game loop of Tic Tac Toe. The input answers with a cell or with nothing. When the round is over, a chosen cell starts a new round: this is why the message says "ENTER: AGAIN", and a click does the same. Otherwise the cell is played.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-update{java}

## Play a move

The board decides if the move is accepted. Only then does the scene choose a sound: the sound of a win, of a draw or the sound of an ordinary mark. A refused move is silent.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-play{java}

## Render

The scene draws nothing by itself: it gives the view the board and the cursor.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-render{java}

## Exit

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-exit{java}

::: tip What to notice
Nothing in the scene depends on a window, on AWT or on a sound device: it receives the `Resources`, the `Audio`, the `InputState` and the command buffer from its constructor. This is what lets a test run the whole game, as the next page shows.
:::

::: tip Going further
Add a score that counts the rounds won by each player, and show it in the view. The scene passes it from the board to the view.
:::
