---
title: Ce que Fox Hop ajoute
description: Ce que le jeu complet de la vitrine ajoute au jeu du tutoriel, et où le lire.
source: 48da36d64c4d
---

# Ce que Fox Hop ajoute

Le jeu du tutoriel est petit exprès : un niveau, un renard, un seul type d'ennemi. Fox Hop, le jeu de plates-formes de la vitrine du moteur, est un jeu complet construit avec les mêmes idées. Cette page liste ce qu'il ajoute, pour que vous sachiez quoi chercher en lisant ses sources.

![Fox Hop, le jeu de plates-formes de la vitrine : un renard dans une prairie avec des hérissons, des pièces et des plates-formes](/shots/fox-hop.png)

Lisez son code dans les [sources de la vitrine](https://github.com/b3dgs/lionengine/tree/main/lionengine-showcase), dans le paquet `meadow` et dans les classes qu'il partage avec les autres jeux de la vitrine.

## Un monde plus grand

- plus d'ennemis : des scarabées qui marchent vite, des abeilles et des chauves-souris qui volent, et des hérissons que le renard peut écraser, là où ceux du tutoriel ne font que blesser ;
- des blocs bonus, des vies et une santé en cœurs, un score et un temps à l'affichage ;
- des planches à sens unique, des pentes, une planche mobile au-dessus d'un trou, un ascenseur et une caisse que l'on peut pousser ;
- un passage facultatif avec des corps rigides du module de dynamique : des caisses à renverser, et un poteau qui bascule pour former un pont.

## Une image plus riche

- un arrière-plan en perspective (une plaine qui finit dans une rivière, un plafond de nuages) en plus des plans en parallaxe de ce chapitre ;
- des effets dessinés par-dessus le niveau : une pièce qui sort d'un bloc, les points d'un écrasement, la marque d'un coup, une éclaboussure sur l'eau ;
- une caméra qui tremble sur un coup ;
- de la musique, que le jeu du tutoriel n'a pas, en plus des sons.

## Un jeu complet autour du niveau

- un menu avec des options, conservées dans un fichier de réglages entre deux lancements : les vies et la santé, les volumes de la musique et des effets, l'affichage, les touches (le joueur les lie en les pressant), et un filtre CRT facultatif ;
- six langues : anglais, français, espagnol, allemand, portugais et italien, chacune avec son fichier de textes. Le jeu prend la langue du système au premier lancement, et chaque texte que voit le joueur est dans ces fichiers, jamais dans le code ;
- des manettes, avec branchement à chaud et vibration ;
- des boutons tactiles virtuels, affichés quand le jeu se joue au toucher ;
- un lanceur Android dans le dossier `android/showcase` du dépôt, qui fait tourner le même code de jeu.

## Ce qu'il faut en retenir

Regardez comment le grand jeu est organisé, pas sa longueur. Les idées sont celles que vous avez utilisées ici :

- le renard et les monstres sont des objets d'un monde avec des systèmes standard ;
- le niveau est une donnée, chargée depuis un fichier : le format de niveau du moteur, là où le jeu du tutoriel lit une carte Tiled ;
- les règles, le dessin et les sons sont séparés ;
- la plateforme, le moteur de rendu et l'audio viennent de l'extérieur du jeu, si bien que le même code tourne sur le bureau et sur Android.

::: tip Pour aller plus loin
Partez du jeu du tutoriel et ajoutez une chose de cette liste : un second type d'ennemi est le plus proche de ce que vous avez écrit, et un menu est la plus grande marche.
:::
