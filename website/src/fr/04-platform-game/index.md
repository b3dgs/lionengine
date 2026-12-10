---
title: Un jeu de plates-formes
description: Un jeu de plates-formes à défilement dans l'esprit de Fox Hop, construit classe par classe.
source: c5dca02f81b5
---

# ![](/icons/platformer.svg) Un jeu de plates-formes

Le dernier chapitre construit un vrai jeu d'action : un renard qui court et saute dans un niveau qui défile, avec des hérissons à éviter, des pièces à ramasser et une tanière à atteindre, sous une caméra qui le suit.

![Fox Hop, le jeu de plates-formes de la vitrine : un renard dans une prairie, des plates-formes et des objets à ramasser](/shots/fox-hop.png)

Vous construisez pas à pas un jeu plus petit que Fox Hop, le jeu de plates-formes de la vitrine du moteur :

- un niveau dessiné dans un éditeur de cartes (Tiled), chargé comme carte de tuiles avec ses objets ;
- un renard avec gravité, sauts et collisions contre le niveau ;
- une caméra qui suit le renard, et des plans d'arrière-plan qui défilent plus lentement ;
- des pièces à ramasser, des hérissons qui vont et viennent, et une tanière qui termine le niveau ;
- des sons pour un saut, une pièce, un renard blessé et un niveau terminé (le jeu n'a pas de musique).

Le jeu est découpé en petites classes, et chaque page en explique une ou deux, dans l'ordre où vous les écririez :

| Page | Classes | Rôle |
|---|---|---|
| Le plan | toutes | ce que fait le jeu, et comment le lancer |
| Le niveau | `PlatformerAssets`, `LevelWorld` | le niveau Tiled, les images, le monde des objets |
| Le renard | `Fox`, `FoxControl` | le héros : gravité, course et saut |
| Caméra et arrière-plan | `PlatformerCamera` | suivre le renard, plans en parallaxe |
| Pièces et ennemis | `Area`, `Coins`, `Hedgehogs`, `Patrol` | ce qu'il faut ramasser et éviter |
| Règles et dessin | `Level`, `LevelView`, `PlatformerSounds` | ce qui se passe à chaque pas, et ce qui est dessiné |
| Câblage et tests | `Platformer`, `PlatformerDesktop` | la scène, la fenêtre, et un test sans affichage |
| Ce que Fox Hop ajoute | | ce que le jeu complet de la vitrine ajoute par-dessus |

Le code complet est un exemple du moteur : il compile donc toujours.
