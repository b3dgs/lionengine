---
title: Dessiner le plateau
description: Disposer le plateau, charger une planche de pièces et une police, et dessiner l'état des règles avec des sprites et du texte.
source: 5b7c50aa57d0
examples:
  - BoardView
---

# Dessiner le plateau

À la fin de cette page, le plateau est à l'écran : une grille, les marques, un curseur, une ligne gagnante mise en valeur et une ligne de texte. Il vient de l'exemple `BoardView`, qui lit le plateau sans jamais le modifier.

## L'idée

La vue répond à une seule question : « vu ce plateau, que dois-je dessiner ? ». Elle ne contient aucune règle. C'est le miroir de la page précédente : les règles ignorent tout du dessin, et la vue ignore qui a le droit de jouer.

Le jeu a un petit écran logique. La fenêtre est plus grande, et le moteur met l'image à l'échelle pour qu'elle y tienne : vous dessinez en pixels logiques et oubliez la taille de la fenêtre.

## La disposition

Les nombres de la disposition sont des constantes. Les cases sont carrées, séparées par des lignes, et le plateau est centré sur la largeur de l'image.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-layout{java}

## Charger les images et la police

Le jeu utilise trois images, toutes empaquetées à côté des classes : un fond qui montre déjà la grille vide, une planche de pièces (X, O, le curseur et une mise en valeur) et une police. Comme dans la page sur les sprites, les images appartiennent à un `SheetGroup`, libéré d'un bloc à la fin de la scène.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-load{java}

À remarquer :

- la planche de pièces est découpée en cases avec une `SheetGrid`, et un `Sprite` montre une case à la fois : `setFrame` choisit laquelle ;
- la police est une `BitmapFont` : une image avec un glyphe par case, et la chaîne des caractères qu'elle contient. Les glyphes sont blancs, et la couleur est donnée au moment de dessiner le texte.

## Dessiner une image

Chaque image est dessinée à partir du plateau, de l'arrière vers l'avant : le fond, puis pour chaque case la mise en valeur (sur la ligne gagnante) et la marque, puis le curseur, puis les textes.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-render{java}

Le curseur est caché quand la manche est terminée, pour que la position finale reste dégagée.

## Le message

Le message dépend de l'état du plateau : à qui est le tour, qui a gagné, ou une partie nulle. Sa couleur est celle du joueur. Le texte est construit dans un seul `StringBuilder` réutilisé, au lieu de créer une nouvelle chaîne à chaque image.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-message{java}

## D'un pixel à une case

La souris donne une position en pixels logiques. La vue la transforme en case, ou en « aucune case » quand la position est hors du plateau. La page sur les entrées utilise cette méthode.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-cell-at{java}

## Libérer

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardView.java#view-release{java}

![Une grille de trois sur trois cases avec trois croix orange sur une diagonale mise en valeur et deux ronds turquoise, sous le titre et au-dessus du message qui annonce que X gagne](/shots/tic-tac-toe.png)

::: tip Pour aller plus loin
Changez les couleurs, ou dessinez la ligne gagnante avec une mise en valeur plus épaisse. Seule la vue change : les règles restent telles quelles.
:::
