---
title: Qu'est-ce que LionEngine
description: Le but de LionEngine, sa conception modulaire, les plateformes où il tourne, et ce qu'il ne fait pas.
source: aefbd3a9c719
---

# Qu'est-ce que LionEngine

LionEngine est une bibliothèque pour créer des jeux 2D en Java. À la fin de cette page, vous savez ce qu'elle vous apporte, comment elle est découpée en modules, où elle tourne, et ce que vous n'y trouverez pas.

## L'idée

LionEngine est une **bibliothèque**, pas un outil qui fait le jeu à votre place. Vous écrivez votre jeu en Java contre de petits contrats du moteur, et le moteur l'exécute dans une fenêtre de bureau, sur Android, ou sans aucune fenêtre, dans un test.

Trois principes façonnent tout le reste :

- **Le cœur ne connaît aucun frontal.** Rien dans les règles du moteur ne dépend d'un système de fenêtres, d'une API graphique, d'une bibliothèque audio ou d'un périphérique d'entrée. Ce sont des modules enfichables qui implémentent les contrats du moteur.
- **Le même jeu partout.** Le code de votre jeu ne parle qu'aux contrats : une scène tourne donc sans changement sur toutes les plateformes.
- **Testable et prévisible.** La simulation avance par pas fixes, et un jeu entier peut tourner dans un test unitaire, sans écran ni carte son.

## Ne prendre que ce qu'il faut

Le moteur est un ensemble de petits modules, une bibliothèque chacun. Un jeu relie ceux qu'il utilise : un jeu sans objets ne relie pas les modules d'objets, et le réseau est optionnel.

| Couche | Ce qu'elle contient | Modules |
|---|---|---|
| Cœur | unités, fichiers de données, journal, ressources | `lionengine-core`, `lionengine-resources` |
| Exécution | la boucle de jeu, les scènes, les événements | `lionengine-runtime` |
| Médias | images, sprites, arrière-plans, sons | `lionengine-graphics`, `lionengine-scenery`, `lionengine-audio-api` |
| Monde | objets, traits, caméra, cartes de tuiles | `lionengine-ecs`, `lionengine-traits`, `lionengine-camera`, `lionengine-tilemap` |
| Plateforme et frontaux | fenêtre, dessin, entrées, sortie audio | vous les choisissez, voir ci-dessous |

Les quatre premières couches sont **libres de tout frontal** : elles se compilent et tournent de la même façon partout où votre jeu tourne. La dernière est la seule qui change d'une cible à l'autre.

## Choisir une plateforme et un frontal

Une plateforme ouvre la fenêtre (ou la surface Android) et fait tourner la boucle. Un moteur de rendu dessine l'image. Les entrées et l'audio ont leurs propres modules. Vous en choisissez un de chaque pour votre cible :

| Cible | Plateforme | Moteur de rendu |
|---|---|---|
| Bureau, Java AWT | `AwtPlatform` | `AwtRenderBackend` |
| Bureau, OpenGL | `LwjglPlatform` | `GlRenderBackend` |
| Android | `AndroidPlatform` | `GlRenderBackend` |
| Test, sans fenêtre | `HeadlessPlatform` | `RecordingBackend` |

::: tip Le même code, trois écrans
Les exemples de `lionengine-examples` font tourner une même scène sans changement sur AWT, LWJGL et Android. Seul le lanceur diffère : il crée pour vous la plateforme, le moteur de rendu, les entrées et le son.
:::

## Bureau et Android

Sur le bureau, vous pouvez dessiner avec Java AWT, qui n'exige pas de carte graphique, ou avec OpenGL via LWJGL. Sur Android, le moteur dessine avec OpenGL ES. Les entrées suivent la même règle : clavier, souris et manettes sur le bureau, tactile et manettes sur Android, tous lus à travers les mêmes actions dans votre jeu.

Vous n'écrivez pas de code de plateforme dans la logique de votre jeu. Si un type de votre jeu mentionne une fenêtre, un canevas ou une activité, quelque chose est mal placé.

## Ce que LionEngine n'est pas

- **Pas un créateur de jeux visuel.** Vous écrivez le jeu en Java. Un éditeur de bureau accompagne le moteur, mais il est optionnel : il modifie les fichiers de données d'un jeu (niveaux, objets, planches de sprites, particules). Vous pouvez aussi dessiner vos cartes avec un éditeur extérieur comme Tiled.
- **Pas un moteur 3D.** Il dessine en 2D, avec des effets de profondeur et de perspective qui restent en 2D.
- **Pas un moteur de physique complet dans son cœur.** La collision est cinématique. Les corps rigides existent comme module optionnel.
- **Pas un langage de script.** Votre jeu est du code Java.
- **Pas un service en ligne.** Le multijoueur existe, mais pas le jumelage de joueurs, les listes de serveurs ni les relais.

::: tip Pour aller plus loin
La page suivante montre comment un jeu tourne dans le moteur : la boucle, les scènes, les ressources et le dessin.
:::
