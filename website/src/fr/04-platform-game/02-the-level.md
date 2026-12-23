---
title: Le niveau
description: Charger un niveau Tiled et ses images, et créer le monde où vivent les objets.
source: de4cad81c423
examples:
  - PlatformerAssets
  - LevelWorld
---

# Le niveau

À la fin de cette page, le jeu a son niveau chargé, ses images prêtes, et un monde vide avec les systèmes qui déplaceront le renard. Le code vient des exemples `PlatformerAssets` et `LevelWorld`.

## L'idée

Un jeu de plates-formes, c'est surtout son niveau. Dessiner un niveau en code est lent et difficile à modifier : vous le dessinez donc dans un éditeur de cartes, [Tiled](https://www.mapeditor.org/), et le jeu lit le fichier. Le niveau de ce jeu est une carte à deux couches :

- une **couche de tuiles**, de 64 tuiles de large sur 12 de haut, faite des tuiles d'une image de jeu de tuiles. Le jeu de tuiles dit aussi comment chaque tuile entre en collision : pleine, à sens unique (une planche que l'on traverse par en dessous) ou pas du tout ;
- une **couche d'objets** de formes avec un type : `start` (où commence le renard), `coin`, `hedgehog` (le chemin d'une marche) et `goal` (la tanière).

Le fichier du niveau, son jeu de tuiles et toutes les images sont dans les ressources de l'exemple, à côté des classes. L'éditeur donne des positions en pixels avec Y vers le bas. Le chargeur les convertit : vous obtenez des tuiles, c'est-à-dire des mètres, avec Y vers le haut.

## Charger le niveau

`PlatformerAssets` charge tout une fois, à la création du jeu. Le `TiledMapLoader` lit la carte et ses objets dans un `TiledLayers`, qui donne chaque couche de tuiles par son nom, et la carte est placée à l'origine, une tuile valant un mètre.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerAssets.java#assets-level{java}

## Charger les feuilles de sprites

Une image qui contient beaucoup de vignettes dans une grille régulière est une feuille de sprites. Une `SheetGrid` donne la taille d'une cellule, et le pivot est le point de la cellule que l'on dessine à une position : les pieds pour le renard et les hérissons, le centre pour une pièce.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerAssets.java#assets-sheets{java}

Remarquez que la feuille du renard et celle des monstres ont un pivot en bas de la cellule, pour qu'un personnage se tienne exactement sur le sol. Toutes les feuilles partagent un seul `SheetGroup`, qui permet de toutes les libérer en un appel.

## Le monde

Place aux objets. Le monde de ce jeu suit l'idée du système entités-composants : un objet n'est qu'un nombre, un identifiant, et ce qu'il est vient de ses **traits**. Un trait est une petite donnée rangée dans le stockage de son type : une position et une taille (`Transformable`), une vitesse (`Movable`), une gravité (`Gravity`), une boîte de collision (`Collidable`), un saut (`Jumpable`).

`LevelWorld` crée le monde, un stockage par trait, et les systèmes standard qui travaillent dessus.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/LevelWorld.java#world-systems{java}

Chaque système a un emplacement, et les systèmes s'exécutent dans l'ordre de leurs emplacements, à chaque pas :

1. la capture des positions précédentes, pour que le dessin puisse interpoler entre deux pas ;
2. le saut ;
3. la gravité ;
4. le déplacement ;
5. la collision contre les tuiles pleines de la carte.

Le système de collision reçoit sa carte plus tard, de la scène (voir la page du câblage). Un objet ne participe qu'à ce que ses traits permettent : un hérisson a une position et une vitesse, mais ni gravité ni boîte de collision, donc ces systèmes l'ignorent.

::: tip Pour aller plus loin
Ouvrez `level.tmj` et son jeu de tuiles dans Tiled (ressources de l'exemple), ajoutez un objet pièce ou déplacez la tanière, puis lancez le jeu. Aucun changement Java : le niveau est une donnée.
:::
