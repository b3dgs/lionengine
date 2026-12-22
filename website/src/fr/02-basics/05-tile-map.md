---
title: Carte de tuiles et caméra
description: Charger une carte de tuiles depuis un fichier, dessiner la partie visible, et faire suivre une cible par une caméra qui reste dans la carte.
source: 518cecf4dedb
examples:
  - TileMapLoadExample
  - TileMapRenderExample
  - CameraFollowExample
  - CameraBoundsExample
---

# Carte de tuiles et caméra

Un niveau est rarement une grande image : c'est une grille de petites tuiles, et le jeu montre la partie autour du joueur. Dans cette page, vous chargez une carte de tuiles, vous dessinez la partie visible, puis vous déplacez une caméra qui suit un héros sans jamais sortir de la carte.

Le code vient des exemples `TileMapLoadExample`, `TileMapRenderExample`, `CameraFollowExample` et `CameraBoundsExample`.

## L'idée

Une `TileMap` est une grille de cellules. Chaque cellule contient le numéro d'une tuile, ou rien. Les images des tuiles sont dans une seule image de jeu de tuiles, découpée en grille, et la carte ne garde que les numéros : un long niveau coûte peu de mémoire.

Dessiner et stocker sont deux choses séparées. La carte dessine **uniquement les tuiles d'un rectangle** que vous lui donnez : son coût dépend donc de la taille de l'écran, pas de celle du niveau. La `Camera` dit de quel rectangle il s'agit.

## Charger une carte depuis un fichier

On écrit rarement un niveau en code. Un chargeur le lit dans un fichier : `TiledMapLoader` lit les cartes faites avec l'éditeur Tiled. Le fichier de la carte désigne son jeu de tuiles, et le chargeur trouve l'image grâce à vos `Resources`.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileMapLoadExample.java#map-load{java}

Un fichier que le chargeur ne sait pas utiliser est refusé par une `DefinitionException` qui donne le fichier, la ligne et le champ. `TileMapLoadExample` montre le message pour une carte qui utilise une fonction que le chargeur ne lit pas.

## Construire une carte en code

Pour un test ou un petit niveau, vous pouvez aussi remplir les cellules vous-même. La première case du jeu de tuiles est le sol et la deuxième une plateforme.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileMapRenderExample.java#map-build{java}

## Dessiner la partie visible

L'étape de rendu vide un `CommandBuffer`, puis demande à la carte d'y ajouter les commandes des tuiles d'un rectangle : sa position dans la carte, en pixels, et sa taille. Ici, la vue commence une demi-tuile à droite.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tilemap/TileMapRenderExample.java#map-render{java}

La carte est sur sa propre couche : elle est donc dessinée sous vos sprites. Lire la carte ne la modifie jamais.

![Une courte bande de tuiles : une rangée de sol avec de l'herbe dessus, et une plateforme de quatre planches au-dessus](/shots/tile-map.png)

## Faire suivre une cible par une caméra

Une `Camera` a une taille de cadre en pixels et une largeur de vue en mètres. Elle suit un objet en demandant à un lookup où il se trouve. `snap` la place tout de suite sur la cible, pour que la première image ne glisse pas depuis ailleurs.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/camera/CameraFollowExample.java#camera-follow{java}

Ensuite, à chaque pas de mise à jour : retenir la position précédente, déplacer le monde et mettre à jour la caméra. Comme tout objet qui bouge, la caméra est interpolée au moment du rendu.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/camera/CameraFollowExample.java#camera-step{java}

## Rester dans la carte

Sans limites, la caméra montre du vide quand le héros atteint le bord du niveau. Donnez-lui des bornes et elle s'arrête aux bords. Le même exemple ajoute une zone morte, pour que la caméra attende tant que la cible reste près du centre, et un décalage pour regarder devant le héros. Son héros n'est pas un objet d'un monde : l'exemple donne donc un point à la caméra avec `setTarget`, sans lookup.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/camera/CameraBoundsExample.java#camera-bounds{java}

::: tip Pour aller plus loin
`Camera` sait aussi zoomer et trembler : voir `CameraZoomExample` et `CameraShakeExample`. `TileMapChunksExample` dessine une longue carte avec moins de commandes, et `AnimatedTilesExample` anime une tuile du jeu de tuiles.
:::
