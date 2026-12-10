---
title: Lire les entrées
description: Lier des touches et la souris à des actions, et en tirer une seule case choisie par pas de mise à jour.
source: b0d980f0658e
examples:
  - BoardInput
---

# Lire les entrées

À la fin de cette page, le jeu réagit au clavier et à la souris : les flèches (ou W, A, S, D) déplacent un curseur, Entrée ou Espace pose une marque, et un clic pose une marque sur la case sous le pointeur. Le code vient de l'exemple `BoardInput`.

## L'idée

Le jeu ne demande jamais « la touche A est-elle enfoncée ? ». Il demande « l'action *gauche* a-t-elle été pressée ? ». Une `Action` est le nom de ce que veut le joueur, et une liaison la relie à une ou plusieurs entrées physiques. Le code qui joue ne change pas quand vous ajoutez une manette ou laissez le joueur réassigner une touche.

Second choix : la classe ne modifie pas le plateau. Elle répond seulement avec la case choisie par le joueur, ou avec « aucune case ». C'est la scène qui décide quoi en faire.

## Actions et liaisons

Chaque action est numérique : pressée ou non. Deux touches peuvent être liées à la même action, ici les flèches et W, A, S, D. Le bouton gauche de la souris est aussi une action.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardInput.java#input-bindings{java}

## Un pas à la fois

La méthode `update` s'exécute une fois par pas de mise à jour du jeu. Elle commence par `advance` sur l'`InputState`, qui fait passer l'état au pas suivant : ensuite, `wasPressed` indique ce qui a été pressé depuis le pas précédent.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/BoardInput.java#input-update{java}

À remarquer :

- le curseur se déplace **d'une case par pression**, pas d'une case par pas. Une touche maintenue ne le fait pas traverser le plateau ;
- `Math.floorMod` fait faire le tour au curseur : sortir par le bord droit le ramène à gauche ;
- un clic n'est pris en compte que si le pointeur est dans l'image et que la position est sur le plateau (`BoardView.cellAt`). Un clic sur une case y déplace aussi le curseur ;
- sans clic, Entrée ou Espace choisit la case sous le curseur ;
- le résultat est un numéro de case, ou `Board.NO_CELL` quand le joueur n'a rien choisi pendant ce pas.

::: tip Deux périphériques à la fois
Le clavier et la souris sont deux périphériques, mais un seul `InputState` lit les deux. Le code de fenêtre de la dernière page les y connecte ; cette classe ne sait pas quels périphériques existent.
:::

## La tester

`BoardInputTest` presse des touches et déplace le pointeur directement sur l'`InputState`, dans un test unitaire sans fenêtre.

::: tip Pour aller plus loin
Liez un bouton de manette à `PLACE`, ou ajoutez une action qui annule la dernière marque.
:::
