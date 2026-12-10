---
title: Playing the sounds
description: Load short sounds when the game starts, play one when a mark is placed or a round ends, and release them at the end.
examples:
  - GameSounds
---

# Playing the sounds

At the end of this page the game makes a sound when a mark is placed, another when a player wins and a third for a draw. The code comes from the example `GameSounds`.

## The idea

The sounds of a game are loaded once and played often. Like the images, they belong to the scene: it loads them when it starts and releases them when it ends. A class of its own, `GameSounds`, gives them a name each, so the scene says `playWin()` and not "play this file with that volume".

The three sounds are short effects, so they are `ShortSound` objects, decoded once and kept in memory. The previous chapter explains the two kinds of sound.

## Load

The sounds are read from the same resources as the images, through a cache.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/GameSounds.java#sounds-load{java}

## Play

Playing goes through the `Audio` of the game. One small method per sound keeps the scene readable.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/GameSounds.java#sounds-play{java}

## Release

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/GameSounds.java#sounds-release{java}

::: tip What to notice
`GameSounds` receives the `Audio` from outside and does not create it. The desktop class chooses the audio backend, and a test gives a fake one: the sounds are played without any speaker. The last page shows how the test counts the sounds played.
:::

::: tip Going further
Add a sound when the cursor moves, or play a piece of music with a `LongSound` while the game runs.
:::
