---
title: The rules
description: Keep the rules of the game in a small class that knows nothing about the engine, so you can test it without a window.
examples:
  - Mark
  - Board
---

# The rules

At the end of this page you have the whole logic of Tic Tac Toe in two small classes: who plays, where, and who has won. They come from the example `Board`, and they use no engine type at all.

## The idea

A game is easier to build, and much easier to test, when its rules are separate from its drawing and its input. So the first class of the game draws nothing and reads no key: it only answers questions such as "can I put a mark here?" and "who has won?".

This is a design choice, and it pays three times:

- the rules are **plain Java**, so a unit test runs them in milliseconds, with no window and no sound device;
- the screen and the controls can change (a mouse, a gamepad, a touch screen) without touching the rules;
- a bug in a rule is found in one place.

## The marks

A cell holds a `Mark`: nothing, X or O. The enum also knows how to pass the turn.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Mark.java#mark{java}

## The state of a round

`Board` is the whole state of a round: nine cells, whose turn it is, the winner (if any) and the winning line. The cells are numbered from 0 to 8, row by row, from the top left.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-state{java}

`reset` starts a round: empty cells, and X opens.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-reset{java}

## Place a mark

`place` is the only way to change the board. It returns whether the move was accepted: a move is refused when the cell is taken or when the round is over. Nothing throws for a refused move, because a player who clicks a taken cell is not making an error. The caller simply gets `false` and plays no sound.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-place{java}

## Find a winner

There are only eight winning lines. Listing them is simpler than computing them.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-lines{java}

After each mark, the board checks the lines. The first line made of three equal marks gives the winner and is kept, so that the view can highlight it later.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-winner{java}

::: tip What to notice
Only one thing decides the end of a round: the board is over when there is a winner or when the nine cells are filled. A full board without a winner is a draw.
:::

## Test it

The class `BoardTest` checks every winning line, a win by the second player, a draw, the refused moves, the turns and the reset. None of these tests needs the engine to run, which is exactly why the rules are alone in their class.

::: tip Going further
Change the size of the board to 4 by 4, or add a rule of your own. The next page draws this board.
:::
