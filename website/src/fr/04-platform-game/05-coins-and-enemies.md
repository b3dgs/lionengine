---
title: Pièces et ennemis
description: Ramasser des pièces avec un test de recouvrement de rectangles, et faire aller et venir des hérissons le long d'un chemin.
source: 8fa6605a488b
examples:
  - Area
  - Coins
  - Hedgehogs
  - Patrol
---

# Pièces et ennemis

À la fin de cette page, le niveau contient douze pièces qui disparaissent quand le renard les touche, et deux hérissons qui vont et viennent. Le code vient des exemples `Area`, `Coins`, `Patrol` et `Hedgehogs`.

## L'idée

Presque tout le gameplay est une question sur des rectangles : le renard touche-t-il cette pièce, ce hérisson, cette tanière ? Deux choix gardent les réponses simples :

- la question est de l'arithmétique simple sur quatre nombres, dans une classe qui ne connaît aucun type du moteur : un test unitaire peut donc la poser sans fenêtre ;
- les pièces et les hérissons viennent des objets du niveau Tiled : un concepteur en ajoute un dans l'éditeur.

## Une zone

`Area` est un rectangle du niveau, en mètres, Y vers le haut. Le chargeur du niveau donne déjà le coin et la taille d'un objet dans cette convention : les nombres sont donc gardés tels quels.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Area.java#area-of{java}

Deux rectangles se recouvrent quand chacun commence avant la fin de l'autre, sur les deux axes. Des bords qui se touchent ne se recouvrent pas.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Area.java#area-overlaps{java}

## Les pièces

Une pièce est un objet de type `coin` du niveau, un rectangle d'une tuile. `Coins` garde une zone et un drapeau par pièce, et les compte. Les pièces ne sont pas des objets du monde : une liste fixe suffit au jeu.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Coins.java#coins-collect{java}

Chaque pièce n'est prise qu'une fois. La méthode répond avec le nombre de pièces prises par cet appel, ce qui permet aux règles de jouer un seul son pour elles.

## La marche d'un hérisson

`Patrol` est la marche : à partir de la position et de la vitesse du hérisson, elle répond la vitesse du pas suivant. À une extrémité, il fait demi-tour ; entre les deux, il continue. Elle valide ses arguments : un chemin aux extrémités inversées échoue tout de suite.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Patrol.java#patrol{java}

## Les hérissons

`Hedgehogs` crée un objet du monde pour chaque objet `hedgehog` du niveau : le chemin est le rectangle sur le sol, et le hérisson part de son extrémité droite. Il n'a qu'une position et une vitesse, ni gravité ni boîte de collision : il reste donc sur son chemin.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Hedgehogs.java#hedgehog-create{java}

`Hedgehogs` est aussi un système. À chaque pas, il demande à la patrouille de chaque hérisson une vitesse, et le système de déplacement standard le déplace.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Hedgehogs.java#hedgehog-patrol{java}

Enfin, un hérisson ne blesse pas tout seul. Ce sont les règles du niveau qui demandent si une boîte, celle du renard, en touche un.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Hedgehogs.java#hedgehog-touch{java}

::: tip Pour aller plus loin
Ajoutez un type de pièce qui en vaut cinq, ou un hérisson qui s'arrête une seconde à chaque extrémité. Comme `Patrol` est une classe simple, commencez par un test unitaire, comme `PatrolTest`.
:::
