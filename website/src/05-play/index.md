---
title: Play the games
description: Nine small games and a demo made with LionEngine, played in the browser.
---

<script setup>
import { withBase } from 'vitepress'
</script>

# Play the games

These nine games and this demo come with the engine. They run right here, in your browser, from the same Java code as the desktop and Android versions. Click one to play: there is nothing to install.

<p><a class="launcher" :href="withBase('/play/')" target="_self">Open the launcher of the games</a> to choose with the arrows or a gamepad, on the full window.</p>

<div class="games">
<a :href="withBase('/play/?arg=fox-hop')" target="_self">
  <img src="../../../docs/images/showcase-fox-hop.png" width="640" height="360" alt="Fox Hop: a fox in a meadow">
  <strong>Fox Hop</strong>
  <span>A platform game in a meadow, with a level you can edit.</span>
</a>
<a :href="withBase('/play/?arg=crimson-fell')" target="_self">
  <img src="../../../docs/images/showcase-crimson-fell.png" width="640" height="360" alt="Crimson Fell: two soldiers cross blades">
  <strong>Crimson Fell</strong>
  <span>A medieval duel, for one or two players, in every weather.</span>
</a>
<a :href="withBase('/play/?arg=windfall-ridge')" target="_self">
  <img src="../../../docs/images/showcase-windfall-ridge.png" width="640" height="360" alt="Windfall Ridge: carts throw crops across a ridge">
  <strong>Windfall Ridge</strong>
  <span>A turn-based artillery game on a ground that every shot digs.</span>
</a>
<a :href="withBase('/play/?arg=grim-hollow')" target="_self">
  <img src="../../../docs/images/showcase-grim-hollow.png" width="640" height="360" alt="Grim Hollow: a hero among skeletons at night">
  <strong>Grim Hollow</strong>
  <span>A hack and slash with an inventory, bows and a random map.</span>
</a>
<a :href="withBase('/play/?arg=bog-and-bone')" target="_self">
  <img src="../../../docs/images/showcase-bog-and-bone.png" width="640" height="360" alt="Bog and Bone: a goblin village in a bog">
  <strong>Bog and Bone</strong>
  <span>A real-time strategy game, goblins against skeletons. Play it with a mouse.</span>
</a>
<a :href="withBase('/play/?arg=copper-coast')" target="_self">
  <img src="../../../docs/images/showcase-copper-coast.png" width="640" height="360" alt="Copper Coast: a convertible on a coast road">
  <strong>Copper Coast</strong>
  <span>A road racer along the sea.</span>
</a>
<a :href="withBase('/play/?arg=star-moth')" target="_self">
  <img src="../../../docs/images/showcase-star-moth.png" width="640" height="360" alt="Star Moth: a moth-shaped ship among foes">
  <strong>Star Moth</strong>
  <span>A shooter in a nebula.</span>
</a>
<a :href="withBase('/play/?arg=pearl-puff')" target="_self">
  <img src="../../../docs/images/showcase-pearl-puff.png" width="640" height="360" alt="Pearl Puff: a puffer fish in a coral maze">
  <strong>Pearl Puff</strong>
  <span>A maze chase in a coral reef, for one or two players.</span>
</a>
<a :href="withBase('/play/?arg=neon-rally')" target="_self">
  <img src="../../../docs/images/showcase-neon-rally.png" width="640" height="360" alt="Neon Rally: two paddles and a ball over a neon grid">
  <strong>Neon Rally</strong>
  <span>A two-paddle ball game, against the computer or a friend.</span>
</a>
<a :href="withBase('/play/?arg=moonlit-colonnade')" target="_self">
  <img src="../../../docs/images/showcase-moonlit-colonnade.png" width="640" height="360" alt="Moonlit Colonnade: a walk between columns under the moon">
  <strong>Moonlit Colonnade</strong>
  <span>A short demo of depth: an endless walk at night. Drag to steer.</span>
</a>
</div>

## Before you play

- **Controls.** Each menu shows its keys. A gamepad works once you press one of its buttons, and a phone or a tablet gets buttons on the screen: hold it sideways.
- **Sound.** A browser stays silent until your first key or press. This is a rule of browsers, not a bug.
- **Full screen.** Choose it in the options of the game, or press `F11`.
- **Saves.** Your settings and records stay in this browser, on this device.
- **Leaving.** `QUIT` in the menu, or the back button of the browser.

::: tip Going further
A game reaches the web through a small `main` of its own, `WebLauncher` with the options and the scene: the game code does not change. The [advanced capabilities](/01-engine/03-advanced-capabilities) tell what else the engine can do.
:::
