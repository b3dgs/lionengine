---
title: Animer un sprite
description: Découper une planche de sprites en cases et jouer une animation avec un sprite animé pendant la mise à jour.
source: 344603cdee9a
examples:
  - AnimatedSpriteExample
  - AnimatorExample
---

# Animer un sprite

Une animation montre les cases d'une planche de sprites l'une après l'autre. Dans cette page, vous faites marcher un héros en jouant quatre cases en boucle.

Le code vient des exemples `AnimatedSpriteExample` et `AnimatorExample`.

## L'idée

Une `Animation` ne fait que **décrire** une suite : quelles cases de la planche, combien de temps dure chacune et ce qui se passe à la fin. Elle ne joue rien toute seule. Un `Animator` la joue : vous lui donnez le temps qui passe, et il vous dit quelle case dessiner.

Un `AnimatedSprite` réunit un `Sprite` et un `Animator` : vous le mettez à jour et le dessinez comme une seule chose.

## Décrire l'animation

La marche utilise les quatre cases de la planche du héros, 0,1 seconde chacune, et recommence à la fin.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/WalkingHero.java#walk-animation{java}

Une animation peut aussi durer un temps différent par case, et se jouer une seule fois au lieu de boucler. L'attaque de `AnimatorExample` a une courte préparation, un long coup, et s'arrête sur sa dernière case.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/AnimatorExample.java#animator-attack{java}

## La jouer

Créez le sprite animé à partir d'un sprite et lancez l'animation quand l'état de votre jeu change, pas à chaque pas.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/WalkingHero.java#walk-create{java}

## La faire avancer pendant la mise à jour

L'animation avance avec le pas de mise à jour, comme la position : donnez-lui la durée du pas. Sa vitesse dépend alors du temps, pas de la vitesse de l'écran.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/WalkingHero.java#walk-update{java}

## La dessiner pendant le rendu

Le rendu ne fait que lire : il dessine la case choisie par la dernière mise à jour, à une position interpolée avec `alpha`, comme dans la page des sprites.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/WalkingHero.java#walk-render{java}

![Le héros, dans l'une de ses cases de marche, dessiné sur un fond noir](/shots/animation.png)

::: tip Pour aller plus loin
`Animator` peut se mettre en pause et reprendre, et indique quand une animation jouée une seule fois est terminée : `AnimatorExample` le montre. `AnimationDefinitionExample` lit les animations d'une planche dans un fichier de définition plutôt que dans le code.
:::
