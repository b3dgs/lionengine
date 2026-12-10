---
title: A first game
description: Tic Tac Toe with the engine, built class by class.
---

# ![](/icons/tictactoe.svg) A first game: Tic Tac Toe

Time to put the basics together. In this chapter you build a complete Tic Tac Toe for two players on one computer:

- a board drawn with sprites, and a cursor moved with the keyboard or the mouse;
- the rules in a small class that you can test without a window;
- a sound when a mark is placed, and another when a player wins or the game is drawn;
- a message that shows whose turn it is, who has won or that the game is drawn, and a new round with Enter or a click.

The game is split into small classes, and each page explains one of them, in the order you would write them:

| Page | Class | Role |
|---|---|---|
| The rules | `Mark`, `Board` | the state of a round and its rules, with no engine type |
| Drawing the board | `BoardView` | the layout, the sprites and the text |
| Reading the input | `BoardInput` | the bindings, the keyboard and the mouse |
| Playing the sounds | `GameSounds` | short sounds loaded and played |
| The scene | `TicTacToeScene` | the life cycle that ties them together |
| Open the window and play | `TicTacToeDesktop` | the window, the loop, and a headless test |

The full code is an example of the engine, so it always compiles.
