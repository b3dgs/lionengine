---
layout: home
title: LionEngine
description: Learn LionEngine step by step, from the first sprite to a platform game.
hero:
  name: LionEngine
  text: 2D games in Java, step by step
  tagline: A small, modular engine for desktop, Android and the web. Learn its pieces one by one, then build two games with them.
  image:
    src: /logo.svg
    alt: The LionEngine lion head on a gear
  actions:
    - theme: brand
      text: Start the guide
      link: /01-engine/
    - theme: alt
      text: Jump to the first game
      link: /03-tic-tac-toe/
    - theme: alt
      text: Play the showcase games
      link: /05-play/
features:
  - icon:
      src: /icons/engine.svg
      alt: A gear
    title: 1. The engine
    details: What LionEngine is, how a game runs inside it, and what it can do for you.
    link: /01-engine/
  - icon:
      src: /icons/basics.svg
      alt: Three blocks
    title: 2. The basics
    details: Resources, sprites, sound, tile maps, collisions and particles, one small example at a time.
    link: /02-basics/
  - icon:
      src: /icons/tictactoe.svg
      alt: A Tic Tac Toe grid
    title: 3. A first game
    details: Tic Tac Toe with a board, a cursor, sounds and a winner, built class by class.
    link: /03-tic-tac-toe/
  - icon:
      src: /icons/platformer.svg
      alt: A fox jumping between platforms
    title: 4. A platform game
    details: Run, jump and collect in a scrolling level, in the spirit of the Fox Hop showcase game.
    link: /04-platform-game/
---

<script setup>
import { withBase } from 'vitepress'
</script>

<div class="vp-doc" style="max-width: 688px; margin: 48px auto 0;">

## See the engine at work

<video controls preload="none" :poster="withBase('/trailer/crimson-fell.png')" width="640" height="360" style="width: 100%; height: auto; image-rendering: pixelated;" aria-label="Trailer of Crimson Fell, a medieval duel made with LionEngine">
  <source src="https://lionengine.b3dgs.com/v11/videos/crimson-fell-trailer.mp4" type="video/mp4">
</video>

This is Crimson Fell, one of the showcase games that come with the engine: one minute, with sound. Every picture is the game itself. Its soldiers are skeleton figures that change weapon and armor, the sky goes from dawn to night, the weather is made of particles, the view widens when the soldiers part, and a heavy blow slows the time down.

You can [play it in your browser](/05-play/), with seven others. You will not build this game here, but the guide teaches the same pieces: sprites, sound, particles, collisions and a scene that scrolls.

## Who is this guide for?

You know Java well enough to write classes, interfaces and lambdas, and you know what a game loop and a sprite are. You do not need to know LionEngine: the guide starts from nothing.

Every piece of code you see here comes from an example that the engine builds and tests, so it compiles and runs with the engine version the guide covers: **LionEngine 11.x**.

</div>
