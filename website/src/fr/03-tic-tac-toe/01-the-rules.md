---
title: Les règles
description: Garder les règles du jeu dans une petite classe qui ignore tout du moteur, pour les tester sans fenêtre.
source: c9e512883a35
examples:
  - Mark
  - Board
---

# Les règles

À la fin de cette page, vous avez toute la logique du morpion dans deux petites classes : qui joue, où, et qui a gagné. Elles viennent de l'exemple `Board` et n'utilisent aucun type du moteur.

## L'idée

Un jeu est plus simple à construire, et bien plus simple à tester, quand ses règles sont séparées du dessin et des entrées. La première classe du jeu ne dessine donc rien et ne lit aucune touche : elle répond seulement à des questions comme « puis-je poser une marque ici ? » et « qui a gagné ? ».

C'est un choix de conception, qui rapporte trois fois :

- les règles sont du **Java ordinaire** : un test unitaire les exécute en quelques millisecondes, sans fenêtre ni périphérique audio ;
- l'écran et les commandes peuvent changer (une souris, une manette, un écran tactile) sans toucher aux règles ;
- un défaut dans une règle se trouve à un seul endroit.

## Les marques

Une case contient une `Mark` : rien, X ou O. L'énumération sait aussi passer le tour.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Mark.java#mark{java}

## L'état d'une manche

`Board` est tout l'état d'une manche : neuf cases, le joueur dont c'est le tour, le gagnant (s'il y en a un) et la ligne gagnante. Les cases sont numérotées de 0 à 8, ligne par ligne, depuis le coin supérieur gauche.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-state{java}

`reset` commence une manche : cases vides, et X ouvre.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-reset{java}

## Poser une marque

`place` est le seul moyen de modifier le plateau. Elle renvoie si le coup a été accepté : un coup est refusé quand la case est prise ou quand la manche est terminée. Rien n'est lancé pour un coup refusé, car un joueur qui clique sur une case prise ne commet pas d'erreur. L'appelant reçoit simplement `false` et ne joue aucun son.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-place{java}

## Trouver un gagnant

Il n'y a que huit lignes gagnantes. Les lister est plus simple que de les calculer.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-lines{java}

Après chaque marque, le plateau vérifie les lignes. La première ligne faite de trois marques égales donne le gagnant et est conservée, pour que la vue puisse la mettre en valeur plus tard.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/Board.java#board-winner{java}

::: tip À remarquer
Une seule chose décide de la fin d'une manche : le plateau est terminé quand il y a un gagnant ou que les neuf cases sont remplies. Un plateau plein sans gagnant est une partie nulle.
:::

## Les tester

La classe `BoardTest` vérifie chaque ligne gagnante, une victoire du second joueur, une partie nulle, les coups refusés, les tours et la remise à zéro. Aucun de ces tests n'a besoin du moteur pour s'exécuter, et c'est justement pourquoi les règles sont seules dans leur classe.

::: tip Pour aller plus loin
Passez le plateau à 4 sur 4, ou ajoutez une règle de votre cru. La page suivante dessine ce plateau.
:::
