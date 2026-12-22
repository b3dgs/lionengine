---
title: Collisions
description: Trouver les tuiles solides autour d'un objet, et détecter les objets qui se chevauchent ou entrent dans une zone.
source: 8f6e44c4f127
examples:
  - TileCollisionExample
  - CollisionExample
  - OneWayPlatformExample
  - SlopeTilesExample
---

# Collisions

Un jeu doit savoir qui touche quoi : le héros et le sol, une balle et une autre balle, un joueur et une zone de déclenchement. Dans cette page, vous demandez à une carte de tuiles ses tuiles solides, puis vous détectez des objets qui se chevauchent.

Le code vient des exemples `TileCollisionExample` et `CollisionExample`.

## L'idée

Les collisions sont de deux sortes, que le moteur garde séparées :

| Quoi | Qui répond | Exemple |
|---|---|---|
| Un objet contre les **tuiles** de la carte | la `TileMap`, qui liste les boîtes solides d'une zone | `TileCollisionExample` |
| Un objet contre **d'autres objets** | un `CollisionSystem`, qui trouve les boîtes qui se chevauchent | `CollisionExample` |

Les deux travaillent sur des boîtes, en mètres, avec l'axe Y vers le haut. Les deux s'exécutent dans l'étape de mise à jour, jamais dans l'étape de rendu.

## Marquer les tuiles solides

Une tuile n'est solide que si vous le dites. Ici, la roche est solide et l'herbe est un décor que les objets traversent. Une carte chargée depuis Tiled prend cela d'une propriété de la tuile : vous ne l'écrivez donc pas en code.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileCollisionExample.java#tile-collision-map{java}

`setPlacement` place la carte dans le monde : son origine et la taille d'une tuile en mètres. Les pixels ne servent qu'au dessin.

## Demander les tuiles solides d'une zone

Donnez à la carte une zone et un tableau de boîtes. Elle écrit dans le tableau les boîtes solides qu'elle trouve et renvoie leur nombre. La zone et le tableau vous appartiennent : la requête n'alloue rien à chaque pas.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileCollisionExample.java#tile-collision-query{java}

La carte est un `ShapeQuery`. C'est la requête que le `CollisionSystem` standard fait pour repousser un objet en mouvement hors des tuiles : vous lui donnez la carte, et l'objet se pose sur le sol et s'arrête aux murs. `LandingExample` le montre avec un objet qui saute.

## Détecter les objets qui se chevauchent

Les objets ont besoin d'un `Transformable` pour la position et d'un `Collidable` pour la boîte. Le `CollisionSystem` trouve leurs stockages dans le monde : enregistrez donc les traits avant de le créer. Dans le pas, il s'exécute après le mouvement.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/traits/Arena.java#collision-world{java}

Les couches décident qui voit qui. Chaque `Collidable` a une couche et un masque, et deux objets ne sont détectés que si chaque masque inclut la couche de l'autre. Un déclencheur est une zone : il est détecté comme un objet, mais il ne bloque jamais.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/traits/Arena.java#collision-arena{java}

## Réagir aux événements

Entre ces objets, le système ne fait que **détecter** : il ne déplace rien. Il vous dit quand deux objets commencent à se chevaucher et quand ils s'arrêtent, par un `CollisionListener`. Faites ce que le jeu demande dans ces deux méthodes.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/traits/CollisionExample.java#collision-listener{java}

Lancez `CollisionExample` et lisez le journal : les deux balles entrent dans la zone, se rencontrent, se traversent et sortent. Le fantôme, sur une couche que personne d'autre ne regarde, n'est jamais signalé.

::: tip Pour aller plus loin
Les tuiles peuvent être plus que des blocs solides. `OneWayPlatformExample` fait des plateformes que l'on traverse par en dessous, et `SlopeTilesExample` fait des collines et des rampes dont la hauteur du sol se lit à n'importe quelle position.
:::
