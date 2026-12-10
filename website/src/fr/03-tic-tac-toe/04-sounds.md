---
title: Jouer les sons
description: Charger des sons courts au démarrage du jeu, en jouer un quand une marque est posée ou qu'une manche se termine, et les libérer à la fin.
source: 000318fc3300
examples:
  - GameSounds
---

# Jouer les sons

À la fin de cette page, le jeu fait un bruit quand une marque est posée, un autre quand un joueur gagne et un troisième pour une partie nulle. Le code vient de l'exemple `GameSounds`.

## L'idée

Les sons d'un jeu sont chargés une fois et joués souvent. Comme les images, ils appartiennent à la scène : elle les charge au début et les libère à la fin. Une classe à part, `GameSounds`, donne un nom à chacun, pour que la scène dise `playWin()` et non « joue ce fichier avec ce volume ».

Les trois sons sont de courts effets : ce sont donc des `ShortSound`, décodés une fois et gardés en mémoire. Le chapitre précédent explique les deux sortes de sons.

## Charger

Les sons sont lus dans les mêmes ressources que les images, par un cache.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/GameSounds.java#sounds-load{java}

## Jouer

Jouer passe par l'`Audio` du jeu. Une petite méthode par son garde la scène lisible.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/GameSounds.java#sounds-play{java}

## Libérer

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/GameSounds.java#sounds-release{java}

::: tip À remarquer
`GameSounds` reçoit l'`Audio` de l'extérieur et ne le crée pas. La classe du bureau choisit le moteur audio, et un test en donne un faux : les sons sont joués sans aucun haut-parleur. La dernière page montre comment le test compte les sons joués.
:::

::: tip Pour aller plus loin
Ajoutez un son quand le curseur bouge, ou jouez une musique avec un `LongSound` pendant la partie.
:::
