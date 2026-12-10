---
title: Le moteur
description: Ce qu'est LionEngine, comment un jeu s'y déroule, et ce qu'il sait faire.
source: 3bf61a5af72b
---

# ![](/icons/engine.svg) Le moteur

LionEngine est un moteur Java pour les jeux 2D, sur le bureau et sur Android. Il est fait de petits modules : vous prenez ceux dont votre jeu a besoin, et rien d'autre ne vient avec.

Ce chapitre donne la vue d'ensemble avant tout code :

- **ce qu'est le moteur**, ce qu'il n'est pas, et comment ses modules s'assemblent ;
- **les mécanismes de base** que tout jeu utilise : la boucle de jeu et ses pas de mise à jour fixes, les scènes, les ressources, et le dessin par commandes de rendu ;
- **les capacités avancées** à ajouter plus tard : physique, recherche de chemin, lumières, effets de profondeur, multijoueur et plus encore.

::: tip Ordre de lecture
Lisez ce chapitre une fois, rapidement. Les chapitres suivants reviennent sur chaque mécanisme avec du vrai code.
:::
