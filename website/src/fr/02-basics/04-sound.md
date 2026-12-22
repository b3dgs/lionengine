---
title: Jouer des sons et de la musique
description: Jouer des sons courts et de la musique en flux, les arrêter et régler leur volume.
source: 436f82ee5854
examples:
  - ShortSoundExample
  - LongSoundExample
  - AudioControlsExample
  - JavaSoundExample
---

# Jouer des sons et de la musique

Dans cette page, vous jouez un bruit de pas et une explosion, lancez la musique d'un menu et réglez le volume. Rien n'est dessiné : il n'y a donc pas de capture d'écran.

Le code vient des exemples `ShortSoundExample`, `LongSoundExample`, `AudioControlsExample` et `JavaSoundExample`.

## L'idée

Il y a deux sortes de sons :

| Sorte | À utiliser pour | Comment il est tenu |
|---|---|---|
| `ShortSound` | les effets : pas, tirs | décodé une fois, gardé en mémoire |
| `LongSound` | la musique, l'ambiance | lu en flux depuis son fichier |

Un jeu crée un seul `Audio` au-dessus d'un moteur audio, et joue tous ses sons par lui. Jouer un son donne une **voix**, un nombre qui sert à arrêter un son court ou à le mettre en pause.

## Les sons courts

`Audio` a un nombre limité de voix. Ici il y en a deux, et la politique vole la voix du son le plus ancien et le moins important quand aucune n'est libre.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/ShortSoundExample.java#short-sound-audio{java}

Chargez les sons au début de la scène, pour que jouer ne décode jamais. Donnez une priorité à chaque lecture : une explosion prend la place d'un pas, mais un pas lointain ne peut prendre la place de rien de plus important.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/ShortSoundExample.java#short-sound-play{java}

Libérez les sons à la fin de la scène.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/ShortSoundExample.java#short-sound-release{java}

## La musique

Un `LongSound` est lu en flux : la musique peut être aussi longue que vous voulez. Préparez-le d'abord, pour qu'il démarre aussitôt, puis jouez-le. Gardez le `LongSound` : il s'arrête, se met en pause et s'éteint en fondu lui-même, sans sa voix.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/LongSoundExample.java#long-sound-theme{java}

Une `Playlist` joue plusieurs pistes l'une après l'autre.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/LongSoundExample.java#long-sound-playlist{java}

## Volume et pause

Le volume d'une voix est le volume général d'`Audio` multiplié par le volume de son son. Un son long peut boucler, ce qui convient à l'ambiance. Quand l'application passe en arrière-plan, un appel met toutes les voix en pause, et un appel les reprend.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/AudioControlsExample.java#audio-controls-enter{java}

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/AudioControlsExample.java#audio-controls-pause{java}

## Choisir le moteur audio

`Audio` parle à un `AudioBackend`, qui produit le vrai son. La logique de votre jeu ne connaît que `AudioBackend` : elle fonctionne donc aussi dans les tests sans carte son. Seul le démarrage de l'application crée le vrai.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/audio/JavaSoundExample.java#java-sound-backend{java}

::: tip Le moteur audio d'un jeu de bureau
Un jeu de bureau choisit `JavaSoundBackend`, auquel il donne la boîte de réception de sa boucle de jeu, et le ferme à la fin, comme le `try` ci-dessus.
:::
