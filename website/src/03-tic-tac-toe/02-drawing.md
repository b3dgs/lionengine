---
title: Drawing the board
description: Lay out the board, load a sheet of pieces and a font, and draw the state of the rules with sprites and text.
examples:
  - BoardView
---

# Drawing the board

At the end of this page the board is on the screen: a grid, the marks, a cursor, a highlighted winning line and a line of text. It comes from the example `BoardView`, which only reads the board and never changes it.

## The idea

The view answers one question: "given this board, what do I draw?". It holds no rule. This is the mirror of the previous page: the rules know nothing about drawing, and the view knows nothing about who is allowed to play.

The game has a small logical screen. The window is bigger, and the engine scales the frame to fit: you draw in logical pixels and forget the window size.

## The layout

The numbers of the layout are constants. The cells are square, separated by lines, and the board is centered on the width of the frame.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-layout{java}

## Load the images and the font

The game uses three images, all packaged next to the classes: a background that already shows the empty grid, a sheet of pieces (X, O, the cursor and a highlight) and a font. As in the sprites page, the images belong to a `SheetGroup`, which is released as one when the scene ends.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-load{java}

A few things to notice:

- the pieces sheet is cut into cells with a `SheetGrid`, and one `Sprite` shows one cell at a time: `setFrame` picks which;
- the font is a `BitmapFont`: an image with one glyph per cell, and the string of the characters it contains. The glyphs are white, and the color is given when the text is drawn.

## Draw a frame

Each frame is drawn from the board, from back to front: the background, then for each cell the highlight (on the winning line) and the mark, then the cursor, then the texts.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-render{java}

The cursor is hidden once the round is over, so the final position stays clear.

## The message

The message depends on the state of the board: whose turn it is, who has won, or a draw. Its color is the color of the player. The text is built in one `StringBuilder` that is reused, instead of creating a new string for every frame.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-message{java}

## From a pixel to a cell

The mouse gives a position in logical pixels. The view turns it into a cell, or into "no cell" when the position is outside the board. The page about input uses this method.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-cell-at{java}

## Release

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-release{java}

![A grid of three by three cells with three orange crosses on a highlighted diagonal and two teal circles, under the title and above the message announcing that X wins](/shots/tic-tac-toe.png)

::: tip Going further
Change the colors, or draw the winning line with a thicker highlight. Only the view changes: the rules stay as they are.
:::
