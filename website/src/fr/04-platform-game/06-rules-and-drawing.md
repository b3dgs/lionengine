---
title: Règles et dessin
description: Jouer les règles du jeu à chaque pas, puis dessiner les objets du niveau et jouer les sons.
source: e95e115a8217
examples:
  - Level
  - LevelView
  - PlatformerSounds
---

# Règles et dessin

À la fin de cette page, le jeu a ses règles (pièces, hérissons, trous, tanière), son dessin et ses quatre sons. Le code vient des exemples `Level`, `LevelView` et `PlatformerSounds`.

## L'idée

Trois travaux sont séparés :

- le **monde** déplace les objets (pages précédentes) ;
- les **règles** regardent le résultat et décident ce qu'il signifie : une pièce est prise, le renard est blessé, le niveau est terminé ;
- la **vue** dessine ce que contient le niveau, et ne le modifie jamais.

Grâce à cette séparation, les règles s'exécutent à cadence fixe avec les pas de mise à jour, et le dessin une fois par image, avec son propre rythme.

## Le niveau

`Level` possède le monde, le renard, les hérissons, les pièces, la tanière et la caméra. Il crée tout cela à partir des objets du niveau Tiled : le départ du renard, puis les pièces, les chemins des hérissons et la tanière.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Level.java#level-create{java}

L'appel à `flush` rend vivants dans le monde les objets créés plus haut. La caméra est créée en dernier, parce qu'elle suit le renard, qui doit exister.

## Les règles

Une fois que le monde a tout déplacé, la scène appelle `update`, une fois par pas. Tant que le niveau n'est pas terminé, les règles s'exécutent dans un ordre fixe.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Level.java#level-rules{java}

Lisez `play` comme une liste de questions :

1. le renard vient-il de décoller ? Jouer le son du saut ;
2. le renard touche-t-il des pièces ? Les compter, et jouer une seule fois le son de pièce ;
3. le renard est-il dans la tanière ? Le niveau est terminé ;
4. sinon, le renard est-il tombé dans un trou, ou a-t-il touché un hérisson ? Le remettre au départ.

Tomber dans un trou est un simple test de hauteur : le renard est perdu quand ses pieds passent un mètre sous le bas de la carte.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Level.java#level-restart{java}

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Level.java#level-goal{java}

Remarquez que `restart` recale aussi la caméra sur le renard, pour que la vue ne traverse pas tout le niveau en sens inverse. Les pièces déjà prises restent prises.

## Quelle image du renard ?

La feuille du renard contient une animation à l'arrêt, une animation de course, et une cellule pour la montée et une autre pour la chute. Une méthode statique choisit la cellule à partir de l'état du renard, ce qui permet de la tester avec de simples nombres.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/LevelView.java#view-fox-frame{java}

L'animation de course avance avec la **distance** parcourue, pas avec le temps : les pieds suivent le sol, et le renard ne patine pas.

## Dessiner

`LevelView` est appelée une fois par image affichée, après l'arrière-plan et la carte de tuiles. Elle dessine dans l'ordre, chaque commande recouvrant les précédentes : la tanière, les pièces, les hérissons, le renard (sauf si le niveau est terminé et qu'il est dans la tanière), puis le compteur.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/LevelView.java#view-render{java}

Le renard est le plus intéressant. Sa position est **interpolée** entre les deux derniers pas, pour qu'il bouge de façon fluide quelle que soit la cadence d'affichage, et le monde est converti des mètres avec Y vers le haut en pixels avec Y vers le bas. Une échelle horizontale négative retourne le sprite pour qu'il regarde dans le sens de sa course.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/LevelView.java#view-fox{java}

## Les sons

`PlatformerSounds` décode chaque petit fichier WAV une fois, à la création du jeu. Tant que le moteur audio de la plateforme n'est pas attaché, jouer ne fait rien : le jeu fonctionne donc aussi sans son.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerSounds.java#sounds-load{java}

Jouer rend la main tout de suite : le jeu n'attend jamais un son.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerSounds.java#sounds-play{java}

::: tip Pour aller plus loin
Ajoutez un compteur des fois où le renard a été blessé avec le texte de `LevelView`, ou un cinquième son. Un nouveau son est un nouveau fichier dans les ressources, une clé, et un appel de plus dans `Level`.
:::
