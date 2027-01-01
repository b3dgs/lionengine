---
title: Jouer aux jeux
description: Neuf petits jeux et une démo faits avec LionEngine, à jouer dans le navigateur.
source: ea9baf548738
---

<script setup>
import { withBase } from 'vitepress'
</script>

# Jouer aux jeux

Ces neuf jeux et cette démo sont fournis avec le moteur. Ils tournent ici, dans votre navigateur, à partir du même code Java que les versions pour le bureau et Android. Cliquez pour jouer : il n'y a rien à installer.

<p><a class="launcher" :href="withBase('/play/')" target="_self">Ouvrir le lanceur des jeux</a> pour choisir avec les flèches ou une manette, sur toute la fenêtre.</p>

<div class="games">
<a :href="withBase('/play/?arg=fox-hop')" target="_self">
  <img src="../../../../docs/images/showcase-fox-hop.png" width="640" height="360" alt="Fox Hop : un renard dans une prairie">
  <strong>Fox Hop</strong>
  <span>Un jeu de plates-formes dans une prairie, avec un niveau que vous pouvez modifier.</span>
</a>
<a :href="withBase('/play/?arg=crimson-fell')" target="_self">
  <img src="../../../../docs/images/showcase-crimson-fell.png" width="640" height="360" alt="Crimson Fell : deux soldats croisent le fer">
  <strong>Crimson Fell</strong>
  <span>Un duel médiéval, à un ou deux joueurs, par tous les temps.</span>
</a>
<a :href="withBase('/play/?arg=windfall-ridge')" target="_self">
  <img src="../../../../docs/images/showcase-windfall-ridge.png" width="640" height="360" alt="Windfall Ridge : des chariots se lancent des légumes d'une colline à l'autre">
  <strong>Windfall Ridge</strong>
  <span>Un jeu d'artillerie au tour par tour, sur un sol que chaque tir creuse.</span>
</a>
<a :href="withBase('/play/?arg=grim-hollow')" target="_self">
  <img src="../../../../docs/images/showcase-grim-hollow.png" width="640" height="360" alt="Grim Hollow : un héros parmi les squelettes, la nuit">
  <strong>Grim Hollow</strong>
  <span>Un jeu d'action et de butin avec un inventaire, des arcs et une carte aléatoire.</span>
</a>
<a :href="withBase('/play/?arg=bog-and-bone')" target="_self">
  <img src="../../../../docs/images/showcase-bog-and-bone.png" width="640" height="360" alt="Bog and Bone : un village gobelin dans un marais">
  <strong>Bog and Bone</strong>
  <span>Un jeu de stratégie en temps réel, gobelins contre squelettes. Jouez-y à la souris.</span>
</a>
<a :href="withBase('/play/?arg=copper-coast')" target="_self">
  <img src="../../../../docs/images/showcase-copper-coast.png" width="640" height="360" alt="Copper Coast : un cabriolet sur une route côtière">
  <strong>Copper Coast</strong>
  <span>Une course sur route au bord de la mer.</span>
</a>
<a :href="withBase('/play/?arg=star-moth')" target="_self">
  <img src="../../../../docs/images/showcase-star-moth.png" width="640" height="360" alt="Star Moth : un vaisseau en forme de papillon parmi les ennemis">
  <strong>Star Moth</strong>
  <span>Un jeu de tir dans une nébuleuse.</span>
</a>
<a :href="withBase('/play/?arg=pearl-puff')" target="_self">
  <img src="../../../../docs/images/showcase-pearl-puff.png" width="640" height="360" alt="Pearl Puff : un poisson-globe dans un labyrinthe de corail">
  <strong>Pearl Puff</strong>
  <span>Une course-poursuite dans un récif de corail, à un ou deux joueurs.</span>
</a>
<a :href="withBase('/play/?arg=neon-rally')" target="_self">
  <img src="../../../../docs/images/showcase-neon-rally.png" width="640" height="360" alt="Neon Rally : deux raquettes et une balle sur une grille de néon">
  <strong>Neon Rally</strong>
  <span>Un jeu de balle à deux raquettes, contre l'ordinateur ou un ami.</span>
</a>
<a :href="withBase('/play/?arg=moonlit-colonnade')" target="_self">
  <img src="../../../../docs/images/showcase-moonlit-colonnade.png" width="640" height="360" alt="Moonlit Colonnade : une marche entre des colonnes sous la lune">
  <strong>Moonlit Colonnade</strong>
  <span>Une courte démo de profondeur : une marche sans fin, la nuit. Faites glisser pour vous diriger.</span>
</a>
</div>

## Avant de jouer

- **Commandes.** Chaque menu montre ses touches. Une manette répond dès que vous appuyez sur l'un de ses boutons, et un téléphone ou une tablette affiche des boutons à l'écran : tenez-le à l'horizontale.
- **Son.** Un navigateur reste muet jusqu'à votre première touche ou pression. C'est une règle des navigateurs, pas un défaut.
- **Plein écran.** Choisissez-le dans les options du jeu, ou appuyez sur `F11`.
- **Sauvegardes.** Vos réglages et vos records restent dans ce navigateur, sur cet appareil.
- **Quitter.** `QUITTER` dans le menu, ou le bouton de retour du navigateur.

::: tip Pour aller plus loin
Un jeu arrive sur le web par un petit `main` à lui, `WebLauncher` avec les options et la scène : le code du jeu ne change pas. Les [capacités avancées](/fr/01-engine/03-advanced-capabilities) disent ce que le moteur sait faire d'autre.
:::
