---
title: Afficher et déplacer des sprites
description: Charger des images, en faire des sprites, les déplacer pendant la mise à jour et les dessiner pendant le rendu.
source: 3a40d544279f
examples:
  - SpriteExample
  - HeroScene
---

# Afficher et déplacer des sprites

Un sprite est quelque chose que l'on dessine : une position, une échelle, une rotation, une couche et l'image (ou la case d'une image) à montrer. Dans cette page, vous affichez deux sprites : un panneau immobile et un héros qui marche en tournant.

Tout le code vient de la scène de l'exemple `SpriteExample`.

## L'idée

Un sprite **ne possède pas d'image** : il ne fait que la désigner. Les images appartiennent à la scène, qui les charge à son début et les libère à sa fin. La mémoire reste ainsi sous contrôle : on sait toujours qui doit libérer quoi.

Une scène a quatre moments qui comptent ici :

| Moment | Ce que vous faites |
|---|---|
| `enter` | charger les images et créer les sprites |
| `update` | modifier les sprites, à rythme fixe |
| `render` | dessiner les sprites, une fois par image affichée |
| `exit` | libérer les images |

## Charger les images et créer les sprites

Le héros vient d'une planche de sprites : une image découpée en cases de 16 pixels sur 16. Un `SheetGroup` charge la planche par l'`ImageCache` et la découpe avec un `SheetGrid`. Le panneau est une image entière, chargée directement depuis le cache.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-load{java}

Quelques points à remarquer :

- `setFrame` choisit la case de la planche que montre le héros ;
- le héros est dessiné à deux fois sa taille, et sur une couche plus haute que le panneau : il passe donc devant ;
- le pivot du panneau est placé dans son coin supérieur gauche : sa position est alors celle de ce coin.

## Les déplacer pendant la mise à jour

La mise à jour s'exécute à rythme fixe, quelle que soit la vitesse de l'écran. Elle reçoit la durée d'un pas en secondes : multipliez-y vos vitesses, et le jeu va à la même vitesse partout.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-update{java}

La scène garde la position précédente du héros. L'étape suivante montre pourquoi.

## Les dessiner pendant le rendu

Le rendu ne modifie jamais le jeu : il ajoute seulement une commande de dessin par sprite au tampon de commandes de l'image.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-render{java}

L'écran se rafraîchit souvent entre deux pas de mise à jour. `alpha` indique où l'on se trouve entre eux, de 0 à 1 : dessiner le héros entre sa position précédente et sa position actuelle rend le mouvement fluide sur tout écran.

![Le panneau dans le coin supérieur gauche et le héros, dessiné à deux fois sa taille, qui marche vers la droite sur un fond noir](/shots/sprite.png)

## Libérer les images

Quand la scène se termine, elle rend ses images.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-release{java}

::: tip Pour aller plus loin
Animez le héros avec les cases de sa planche, teintez-le, ou partagez une image entre plusieurs sprites : les autres pages de ce chapitre partent de celle-ci.
:::
