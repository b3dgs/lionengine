---
title: Les mécanismes de base
description: La boucle de jeu, les scènes, les ressources et les commandes de rendu, les quatre mécanismes que tout jeu LionEngine utilise.
source: d60e918d0fba
examples:
  - GameLoopExample
  - SceneExample
  - ResourcesExample
  - SpriteExample
---

# Les mécanismes de base

Tout jeu utilise les mêmes quatre mécanismes : une boucle qui fait avancer le temps, des scènes qui découpent le jeu, des ressources qui chargent des fichiers, et des commandes de rendu qui dessinent. À la fin de cette page, vous savez suivre une image de l'horloge jusqu'à l'écran.

Les extraits viennent des exemples `GameLoopExample`, `SceneExample`, `ResourcesExample` et `SpriteExample`. Les trois premiers tournent sans fenêtre : vous pouvez les lancer comme de simples programmes Java.

## L'idée

| Mécanisme | En une phrase |
|---|---|
| Boucle de jeu | Fait avancer la simulation par pas fixes et dessine une fois par tour. |
| Scènes | Découpent le jeu en parties : une intro, un menu, un niveau. |
| Ressources | Trouvent et chargent un fichier à partir d'une clé comme `sprites/hero.png`. |
| Commandes de rendu | Le jeu dit quoi dessiner ; un moteur de rendu le dessine. |

## La boucle de jeu

La simulation avance toujours par **pas fixes**, 60 par seconde par défaut, quelle que soit la vitesse de la machine. Le dessin se fait une fois par tour de boucle et mélange les deux derniers pas, pour que le mouvement reste fluide.

1. Livrer ce qui est arrivé depuis le dernier tour : entrées, événements de fenêtre, chargements terminés.
2. Ajouter le temps réel écoulé à une réserve de temps.
3. Tant que la réserve contient un pas, exécuter un pas de mise à jour et le retirer de la réserve.
4. Dessiner une fois.

Une machine lente exécute plusieurs pas avant un dessin : elle saute des dessins, jamais des pas. C'est pourquoi le jeu se comporte de la même façon à toute cadence d'images.

Vous donnez à une `GameLoop` deux rappels, un pour la mise à jour et un pour le rendu :

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/runtime/GameLoopExample.java#loop-callbacks{java}

À noter :

- `update` reçoit la durée d'un pas en secondes : multipliez vos vitesses par elle ;
- `render` reçoit `alpha`, l'endroit où l'on se trouve entre les deux derniers pas, de 0 à 1 ;
- la boucle lit elle-même une `Clock`. La plateforme lui donne l'horloge du système ; l'exemple lui en donne une simulée, donc il s'exécute instantanément et donne toujours le même résultat.

## Les scènes

Une scène est une partie du jeu. Une seule est active, et un `SceneManager` passe de l'une à l'autre entre deux tours, jamais au milieu d'un pas. Une scène a un cycle de vie :

| Moment | Ce que vous faites |
|---|---|
| `enter` | charger ce dont la scène a besoin |
| `update` et `render` | tournent à chaque tour |
| `exit` | la scène est quittée |
| `dispose` | libérer ce que la scène a chargé |

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/runtime/SceneExample.java#scene-lifecycle{java}

Une scène demande la suivante avec `switchTo`, et le changement s'applique à la prochaine frontière d'image :

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/runtime/SceneExample.java#scene-switch{java}

Quand un jeu a beaucoup de scènes, un `SceneFlow` déclare les liens en un seul endroit : les scènes disent seulement ce qui s'est passé, et le flux décide où aller. Voir `SceneFlowExample`.

## Les ressources et leurs clés

Un fichier a une **clé**, une `ResourceKey` comme `text/greeting.txt`. Votre jeu n'ouvre jamais un chemin : il construit un `Resources` avec une liste ordonnée de fournisseurs (un dossier, une archive, un stockage en mémoire, les assets Android) et demande la clé. Le premier fournisseur qui l'a répond.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-keys{java}

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-read{java}

Remarquez que le code qui ouvre le flux le ferme, et qu'une clé qu'aucun fournisseur n'a lève une `ResourceException`. Les fournisseurs donnent le même jeu sur le bureau et sur Android : seule la liste des fournisseurs change.

## Dessiner avec des commandes de rendu

Votre jeu ne dessine pas de pixels. Pendant l'étape de rendu, il ajoute des **commandes** à un `CommandBuffer` : quelle image, où, de quelle taille, sur quelle couche. Un `RenderBackend` les présente : un moteur Java AWT, un moteur OpenGL, ou un moteur d'enregistrement pour les tests.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-render{java}

Le rendu ne change jamais l'état du jeu : il décrit seulement une image. C'est pourquoi le même jeu peut être dessiné par n'importe quel moteur de rendu.

## La plateforme fait tout tourner

La plateforme ouvre la fenêtre, possède le fil qui exécute la boucle, et vous transmet ses événements. Un seul fil, le fil d'exécution, possède tout l'état du jeu. Les autres fils, comme la fenêtre ou la sortie sonore, n'y touchent jamais : ils déposent des messages dans une boîte de réception que la boucle vide au début de chaque tour.

![Un panneau dans le coin en haut à gauche et un héros qui marche vers la droite sur un fond noir, dessinés par les commandes de rendu d'une scène](/shots/sprite.png)

::: tip Pour aller plus loin
Le chapitre « Les bases » s'appuie sur ces quatre mécanismes, en commençant par les sprites. Pour tout ce qu'un jeu peut faire d'autre, lisez la page suivante.
:::
