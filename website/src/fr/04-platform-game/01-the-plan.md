---
title: Le plan
description: Ce que fait le jeu de plates-formes, comment ses classes s'assemblent, et comment le lancer.
source: 33ae85481c28
examples:
  - Platformer
  - PlatformerDesktop
---

# Le plan

À la fin de cette page, vous savez ce que fait le jeu, quelle classe fait quoi, et vous l'avez lancé. Le code de tout le chapitre est le paquet `tutorial.platformer` de `lionengine-examples`, et son point d'entrée est `PlatformerDesktop`.

![Le jeu de plates-formes : le renard saute par-dessus un banc dans une prairie, le compteur en haut à gauche indique 3 pièces sur 12](/shots/platformer.png)

## L'idée

Le joueur contrôle un renard en vue de côté. Le niveau est une longue bande, plus large que l'écran : la caméra défile donc pour suivre le renard. Les règles tiennent en quelques lignes :

- les flèches ou A et D font courir le renard, et la barre d'espace, la flèche haut ou W le font sauter (un appui plus long, un saut plus haut) ;
- les pièces se ramassent en les touchant, et un compteur montre combien sont prises ;
- les hérissons vont et viennent. Un hérisson qui touche le renard, ou une chute dans un trou, remet le renard au départ (les pièces prises restent prises) ;
- la tanière à la fin du niveau le termine : le renard s'y cache et le message *LEVEL CLEAR!* apparaît.

Un niveau est une donnée, pas du code. C'est une carte Tiled avec une couche de tuiles et une couche d'objets : le départ du renard, les pièces, les chemins des hérissons et la tanière sont des objets placés dans l'éditeur. Le jeu les lit au démarrage.

## Unités et coordonnées

La logique du jeu travaille en mètres et en secondes, avec X vers la droite et Y vers le **haut**. Une tuile du niveau vaut un mètre. Seul le dessin convertit en pixels, avec Y vers le bas. Garder les deux séparés rend les règles plus simples à lire et à tester.

## Les classes

Chaque classe a un seul travail, et la plupart connaissent très peu le moteur :

| Classe | Travail |
|---|---|
| `PlatformerAssets` | charge le niveau, les feuilles de sprites, la police et les images d'arrière-plan |
| `LevelWorld` | le monde des objets et les systèmes qui les déplacent |
| `Fox`, `FoxControl` | le renard, et le contrôle qui transforme les touches en course et en saut |
| `PlatformerCamera` | la caméra qui suit le renard |
| `Area`, `Patrol` | de l'arithmétique simple : des rectangles et la marche d'un hérisson, sans type du moteur |
| `Coins`, `Hedgehogs` | ce qu'il faut ramasser et éviter |
| `Level` | les règles, jouées après que le monde a tout déplacé |
| `LevelView` | dessine les objets du niveau |
| `PlatformerSounds` | les quatre sons |
| `Platformer` | la scène, câblée à la boucle de jeu |
| `PlatformerDesktop` | la fenêtre, le clavier et la carte son |

Remarquez que les règles (`Level`, `Coins`, `Area`, `Patrol`) et le dessin (`LevelView`) sont des classes séparées. Les règles ne dessinent jamais, et le dessin ne modifie jamais le jeu.

## Le lancer

Il faut le JDK 21 ou une version plus récente, Maven 3.9 et un écran. Depuis la racine du dépôt, construisez une fois, puis lancez la classe :

```bash
mvn -B -q install -DskipTests
```

```bash
mvn -B -q -pl lionengine-examples dependency:build-classpath -Dmdep.includeScope=runtime -Dmdep.outputFile=target/examples-cp.txt
```

```bash
java -cp "lionengine-examples/target/classes:$(cat lionengine-examples/target/examples-cp.txt)" com.b3dgs.lionengine.examples.tutorial.platformer.PlatformerDesktop
```

Sous Windows, séparez les chemins du classpath par `;` au lieu de `:`. Ou lancez `PlatformerDesktop` depuis votre IDE. Fermez la fenêtre pour arrêter le jeu.

::: tip Pour aller plus loin
Lisez les classes dans l'ordre des pages, et lancez le jeu après chacune. La page suivante commence par le niveau, parce que toutes les autres classes y puisent.
:::
