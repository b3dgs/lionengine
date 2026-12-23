---
title: Caméra et arrière-plan
description: Suivre le renard avec une caméra fluide qui reste dans le niveau, et ajouter des plans d'arrière-plan qui défilent plus lentement.
source: 6dba42a32fc8
examples:
  - PlatformerCamera
  - PlatformerAssets
---

# Caméra et arrière-plan

À la fin de cette page, la vue suit le renard à travers le niveau sans jamais montrer ce qui est en dehors, et les collines de l'arrière-plan bougent plus lentement que le sol. Le code vient des exemples `PlatformerCamera` et `PlatformerAssets`.

## L'idée

Le niveau est plus large que l'écran. Une caméra répond à la question : quelle partie du monde est à l'écran ? Le monde est en mètres ; la caméra en montre une largeur fixe et la projette sur les pixels de l'image, si bien qu'une tuile a toujours la même taille à l'écran.

Suivre le renard n'est agréable que si la caméra ne copie pas chacun de ses mouvements. Trois choix donnent un résultat calme :

- une **zone morte** : le renard bouge librement autour du centre avant que la caméra ne bouge du tout ;
- un **rattrapage fluide** : la caméra rejoint le renard avec une constante de temps, au lieu de lui sauter dessus ;
- des **limites** : la caméra ne quitte jamais la carte, donc aucun vide n'est montré.

## La caméra

`PlatformerCamera` construit une `Camera` pour l'image, lui donne les limites de la carte, et lance le suivi sur l'identifiant du renard. Un `WorldFollowLookup` lit la position de cet objet dans le monde à chaque pas, ce qui explique que la caméra n'ait besoin d'aucune référence à la classe `Fox`.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerCamera.java#camera{java}

Remarquez les deux dernières lignes du constructeur. `snap` centre la caméra sur le renard d'un coup, sans le rattrapage fluide, pour que la première image soit déjà juste. Un objet `Views` regroupe les vues de l'image : ici une seule vue sur toute l'image. Un écran partagé serait une seconde vue.

## Les plans d'arrière-plan

Un objet lointain semble bouger plus lentement qu'un objet proche quand on marche. La parallaxe dessine l'arrière-plan ainsi : chaque plan bouge d'un **facteur** du défilement de la caméra. Un `ParallaxLayer`, du module `lionengine-scenery`, prend une image et un facteur.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerAssets.java#background{java}

- le ciel a un facteur de 0 sur les deux axes : il ne bouge jamais, et il n'est pas répété, une image aussi grande que l'image de jeu ;
- les collines suivent un quart du défilement, sont répétées horizontalement et placées plus bas dans l'image (le décalage). Le sol du niveau cache leur bas.

Les plans sont dessinés avant la carte de tuiles, dans l'ordre où ils sont ajoutés à la scène (voir la page du câblage) : le ciel d'abord, puis les collines, puis les tuiles, puis les objets, chacun par-dessus le précédent.

::: tip Pour aller plus loin
Essayez un autre facteur pour les collines, comme 0,5, et regardez comment la profondeur change. Ajoutez un troisième plan de buissons proches avec un facteur supérieur à celui des collines mais inférieur à 1.
:::
