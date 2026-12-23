---
title: Capacités avancées
description: Ce qu'un jeu peut ajouter aux mécanismes de base, regroupé par thème.
source: 0d270fbafb9a
---

# Capacités avancées

Quand les mécanismes de base tournent, le moteur offre bien d'autres domaines. Cette page est une carte : elle les regroupe par thème et nomme chacun, pour que vous sachiez ce qui existe avant d'en avoir besoin.

Tous les domaines listés ici sont *Disponibles* : ils sont implémentés, testés et ont un exemple. La liste complète, avec son état, se trouve dans `docs/engine-features.md` du dépôt.

## L'idée

Vous n'ajoutez une capacité que si votre jeu en a besoin. Chacune est un module que vous reliez, avec son propre exemple dans `lionengine-examples`. Rien ici n'est obligatoire.

| Thème | Domaines |
|---|---|
| Monde et gameplay | objets, cartes de tuiles, caméra, collision, corps rigides, IA de jeu, stratégie en temps réel |
| Effets graphiques | lumières, effets de trame, profondeur, sol en perspective, particules, atlas de textures |
| Interface et texte | texte, widgets d'interface, inventaire, interpolations et minuteurs |
| Son et entrées | audio, entrées |
| Joueurs et réseau | multijoueur et réseau, données de sauvegarde |
| Outils | composition de scène, capture d'image, surcouche de débogage, éditeur |

## Monde et gameplay

Les objets de jeu sont construits à partir de comportements composables et traités par des systèmes ordonnés. Les cartes de tuiles chargent les niveaux, avec collision de tuiles, et une caméra suit, zoome et tremble. La collision est cinématique (cercles, rayons, déplacements balayés), et un module optionnel ajoute les corps rigides. L'IA de jeu couvre la recherche de chemin, le pilotage et les machines à états, et un domaine de stratégie en temps réel ajoute unités, ordres et brouillard de guerre par-dessus.

![Le jeu Bog and Bone : une scène de stratégie en temps réel avec une mini-carte, un fouilleur gobelin sélectionné, ses boutons de commande et une base attaquée](/shots/bog-and-bone.png)

## Effets graphiques

Les lumières et effets de couche ajoutent des lueurs et des ombres avec des modes de fusion. Les effets de trame changent les couleurs de l'image ligne par ligne, pour un dégradé ou une ligne d'eau. La profondeur donne un aspect 2,5D à un couloir ou à un vol, et le sol en perspective dessine un terrain qui fuit vers l'horizon. Les particules et un atlas de textures complètent l'ensemble.

![Un couloir de colonnes devant des montagnes, dessiné avec un effet de profondeur : les colonnes grandissent en se rapprochant](/shots/depth-scene.png)

![Un sol vert à damier qui fuit vers l'horizon sous une chaîne de montagnes et des nuages, avec des lignes de texte montrant les réglages de l'effet](/shots/perspective-floor.png)

## Interface et texte

Le texte est dessiné à partir de polices bitmap, et les widgets d'interface font les menus et les panneaux. Le domaine de l'inventaire range les objets dans une grille, avec un panneau pour l'afficher. Les interpolations, minuteurs et courbes d'accélération animent des valeurs dans le temps sans code de votre part dans l'étape de mise à jour.

## Son et entrées

L'audio joue des sons courts sur des voix avec priorités et lit la musique en flux, avec des groupes de volume. Les entrées associent clavier, souris, tactile et manettes à des actions : les joueurs peuvent les remapper, et un même code de jeu fonctionne avec n'importe quel périphérique.

## Joueurs et réseau

Le multijoueur utilise une machine comme serveur, la référence du jeu, avec de la prédiction pour le joueur local. Il apporte une liste de joueurs et un chat. Les données de sauvegarde conservent la progression d'un joueur.

![Le jeu Star Moth : un jeu de tir où un vaisseau lance des traits bleus sur des astéroïdes devant une nébuleuse violette, avec un score et des vies en haut](/shots/star-moth.png)

## Outils

La composition de scène fournit une scène prête à l'emploi : un monde, ses vues pour l'écran partagé, une carte de tuiles, un fond défilant et de la musique. La capture d'image lit l'image qui vient d'être dessinée, pour une capture d'écran ou un test. Une surcouche de débogage affiche les durées d'image, les appels de dessin et les boîtes de collision. Un éditeur de bureau modifie les fichiers de données de votre jeu, ses niveaux compris, et les montre dessinés par le moteur.

::: tip Pour aller plus loin
Les jeux de `lionengine-showcase` utilisent beaucoup de ces domaines ensemble. Les chapitres suivants en construisent deux petits, pas à pas.
:::
