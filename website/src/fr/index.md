---
layout: home
title: LionEngine
description: Apprendre LionEngine pas à pas, du premier sprite au jeu de plates-formes.
source: cc8ca5fb49e2
hero:
  name: LionEngine
  text: Des jeux 2D en Java, pas à pas
  tagline: Un moteur léger et modulaire pour le bureau, Android et le web. Découvrez ses briques une à une, puis construisez deux jeux avec elles.
  image:
    src: /logo.svg
    alt: La tête de lion de LionEngine sur un engrenage
  actions:
    - theme: brand
      text: Commencer le guide
      link: /fr/01-engine/
    - theme: alt
      text: Aller au premier jeu
      link: /fr/03-tic-tac-toe/
    - theme: alt
      text: Jouer aux jeux de démonstration
      link: /fr/05-play/
features:
  - icon:
      src: /icons/engine.svg
      alt: Un engrenage
    title: 1. Le moteur
    details: Ce qu'est LionEngine, comment un jeu s'y déroule, et ce qu'il peut faire pour vous.
    link: /fr/01-engine/
  - icon:
      src: /icons/basics.svg
      alt: Trois blocs
    title: 2. Les bases
    details: Ressources, sprites, son, cartes de tuiles, collisions et particules, un petit exemple à la fois.
    link: /fr/02-basics/
  - icon:
      src: /icons/tictactoe.svg
      alt: Une grille de morpion
    title: 3. Un premier jeu
    details: Un morpion avec un plateau, un curseur, des sons et un gagnant, construit classe par classe.
    link: /fr/03-tic-tac-toe/
  - icon:
      src: /icons/platformer.svg
      alt: Un renard qui saute entre des plates-formes
    title: 4. Un jeu de plates-formes
    details: Courir, sauter et ramasser dans un niveau qui défile, dans l'esprit du jeu Fox Hop de la vitrine.
    link: /fr/04-platform-game/
---

<script setup>
import { withBase } from 'vitepress'
</script>

<div class="vp-doc" style="max-width: 688px; margin: 48px auto 0;">

## Le moteur à l'œuvre

<video controls preload="none" :poster="withBase('/trailer/crimson-fell.png')" width="640" height="360" style="width: 100%; height: auto; image-rendering: pixelated;" aria-label="Bande-annonce de Crimson Fell, un duel médiéval réalisé avec LionEngine">
  <source src="https://lionengine.b3dgs.com/v11/videos/crimson-fell-trailer.mp4" type="video/mp4">
</video>

Voici Crimson Fell, l'un des jeux de démonstration fournis avec le moteur : une minute, avec le son. Chaque image est le jeu lui-même. Ses soldats sont des figures à squelette qui changent d'arme et d'armure, le ciel passe de l'aube à la nuit, la météo est faite de particules, la vue s'élargit quand les soldats s'éloignent, et un coup violent ralentit le temps.

Vous pouvez [y jouer dans votre navigateur](/fr/05-play/), avec sept autres. Vous ne construirez pas ce jeu ici, mais le guide enseigne les mêmes pièces : sprites, son, particules, collisions et une scène qui défile.

## À qui s'adresse ce guide ?

Vous connaissez assez Java pour écrire des classes, des interfaces et des lambdas, et vous savez ce que sont une boucle de jeu et un sprite. Inutile de connaître LionEngine : le guide part de zéro.

Chaque morceau de code présenté ici vient d'un exemple que le moteur compile et teste : il compile et s'exécute avec la version du moteur que couvre le guide, **LionEngine 11.x**.

</div>
