---
title: Play sounds and music
description: Play short sounds and streamed music, stop them and set their volume.
examples:
  - ShortSoundExample
  - LongSoundExample
  - AudioControlsExample
  - JavaSoundExample
---

# Play sounds and music

In this page you play a footstep and an explosion, start the music of a menu, and set the volume. Nothing is drawn, so there is no screenshot.

The code comes from the examples `ShortSoundExample`, `LongSoundExample`, `AudioControlsExample` and `JavaSoundExample`.

## The idea

There are two kinds of sound:

| Kind | Use it for | How it is held |
|---|---|---|
| `ShortSound` | effects: steps, shots | decoded once, kept in memory |
| `LongSound` | music, ambience | streamed from its file |

A game creates one `Audio` over an audio backend, and plays every sound through it. Playing a sound gives a **voice**, a number you use to stop or pause a short sound.

## Short sounds

`Audio` has a limited number of voices. Here there are two, and the policy steals the voice of the oldest and least important sound when none is free.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/ShortSoundExample.java#short-sound-audio{java}

Load the sounds when the scene starts, so that playing never decodes. Give each play a priority: an explosion takes the place of a footstep, but a distant footstep cannot take the place of anything more important.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/ShortSoundExample.java#short-sound-play{java}

Release the sounds when the scene ends.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/ShortSoundExample.java#short-sound-release{java}

## Music

A `LongSound` is streamed, so music can be as long as you want. Prepare it first, so that it starts at once, then play it. Keep the `LongSound`: it stops, pauses and fades out by itself, without its voice.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/LongSoundExample.java#long-sound-theme{java}

A `Playlist` plays several tracks one after the other.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/LongSoundExample.java#long-sound-playlist{java}

## Volume and pause

The volume of a voice is the master volume of `Audio` times the volume of its sound. A long sound can loop, which suits ambience. When the application goes to the background, one call pauses every voice, and one call resumes them.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/AudioControlsExample.java#audio-controls-enter{java}

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/AudioControlsExample.java#audio-controls-pause{java}

## Choose the audio backend

`Audio` talks to an `AudioBackend`, which makes the real sound. Your game logic only knows `AudioBackend`, so it also runs in tests without a sound device. Only the start of the application creates the real one.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/JavaSoundExample.java#java-sound-backend{java}

::: tip The audio backend of a desktop game
A desktop game picks `JavaSoundBackend`, given the inbox of its game loop, and closes it at the end, as the `try` above does.
:::
