---
title: La scène
description: Relier les règles, la vue, les entrées et les sons dans le cycle de vie d'une scène, et lancer une nouvelle manche.
source: 7ec36337587b
examples:
  - TicTacToeScene
---

# La scène

À la fin de cette page, les quatre parties du jeu travaillent ensemble : un joueur choisit une case, les règles acceptent ou refusent le coup, un son est joué, la vue montre le résultat, et une nouvelle manche commence quand la précédente est terminée. Le code vient de l'exemple `TicTacToeScene`.

## L'idée

La scène est la colle, et elle doit rester mince. Elle possède un `Board`, une `BoardView`, un `BoardInput` et un `GameSounds`, et ne fait que trois choses : les démarrer, faire passer l'information de l'un à l'autre à chaque pas, et les libérer.

| Moment | Ce que fait la scène |
|---|---|
| `enter` | charger les images et les sons, commencer une manche |
| `update` | lire l'entrée, jouer la case choisie |
| `render` | dessiner le plateau |
| `exit` | libérer les images et les sons |

## D'où viennent les fichiers

La scène donne au jeu ses `Resources` : ici les fichiers sont lus dans le chemin de classes, dans le dossier du jeu, et sont donc empaquetés avec les classes.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-resources{java}

## Entrer

La scène charge ce dont elle a besoin, puis commence une manche. Commencer une manche est le même code que d'en commencer une nouvelle : une remise à zéro du plateau et du curseur.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-enter{java}

## Mettre à jour

C'est toute la boucle de jeu du morpion. L'entrée répond par une case ou par rien. Quand la manche est terminée, une case choisie commence une nouvelle manche : c'est pourquoi le message dit « ENTER: AGAIN », et un clic fait de même. Sinon, la case est jouée.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-update{java}

## Jouer un coup

Le plateau décide si le coup est accepté. Alors seulement la scène choisit un son : celui d'une victoire, d'une partie nulle ou celui d'une marque ordinaire. Un coup refusé est silencieux.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-play{java}

## Dessiner

La scène ne dessine rien elle-même : elle donne à la vue le plateau et le curseur.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-render{java}

## Sortir

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeScene.java#scene-exit{java}

::: tip À remarquer
Rien dans la scène ne dépend d'une fenêtre, d'AWT ou d'un périphérique audio : elle reçoit les `Resources`, l'`Audio`, l'`InputState` et le tampon de commandes par son constructeur. C'est ce qui permet à un test de jouer tout le jeu, comme le montre la page suivante.
:::

::: tip Pour aller plus loin
Ajoutez un score qui compte les manches gagnées par chaque joueur, et montrez-le dans la vue. La scène le fait passer du plateau à la vue.
:::
