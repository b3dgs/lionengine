---
title: Le renard
description: Donner ses traits au héros, lier les touches à des actions, et laisser la gravité et le système de saut faire le reste.
source: d39eb5ba1038
examples:
  - Fox
  - FoxControl
---

# Le renard

À la fin de cette page, le renard tombe sur le sol, court à gauche et à droite avec les touches, et saute plus haut quand vous maintenez la touche plus longtemps. Le code vient des exemples `Fox` et `FoxControl`.

## L'idée

Le renard n'est pas une classe avec une grosse méthode `update`. C'est un objet du monde, avec des traits, et deux petits morceaux de code autour :

- `Fox` crée l'objet et règle ses traits : une taille, une gravité, une boîte de collision et un saut ;
- `FoxControl` est un système qui lit le joueur et dit aux autres systèmes ce que veut le renard.

Le contrôle ne déplace pas le renard. Il règle seulement sa vitesse horizontale et indique si le saut est maintenu. Les systèmes standard du monde font le reste : la gravité, les collisions et les sauts fonctionnent donc pour tout objet qui a les traits.

## Les traits

Les constantes du renard (sa taille, sa vitesse de course, l'impulsion du saut, la gravité, la chute la plus rapide et la coupure du saut) sont en haut de `Fox`, avec leurs unités : mètres et secondes. La position d'un objet est son **centre**, alors que le niveau donne les **pieds** du renard : `Fox` convertit entre les deux.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Fox.java#fox-traits{java}

Remarquez `setVariableHeight(true)` et `setCutFactor` : relâcher le saut tôt coupe la montée, de sorte que le joueur règle la hauteur du saut par la durée de l'appui. C'est un trait du système de saut standard, pas du code du jeu.

## Actions et liaisons

Comme dans le chapitre du morpion, le jeu ne demande jamais « la touche D est-elle enfoncée ? ». Il demande une action. Ici, la course est une action **analogique**, de -1 (gauche) à 1 (droite), et le saut une action **numérique**, maintenue ou non. Plusieurs touches peuvent alimenter la même action : les flèches, A et D, la barre d'espace, haut et W.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/FoxControl.java#control-bindings{java}

## Le contrôle

Le contrôle est un `GameSystem` : le monde appelle son `update` à chaque pas, à son emplacement, avant le système de saut. Il transforme les actions en intention du renard.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/FoxControl.java#control-update{java}

À remarquer :

- la vitesse horizontale vient de l'action et de la vitesse de course, et la verticale est conservée, car la gravité et le saut en sont responsables ;
- l'orientation du renard est mémorisée, pour que le dessin puisse retourner le sprite ;
- `isDown` indique si le saut est maintenu, et le système de saut ne démarre un saut que lorsque le renard est sur un sol.

## Réagir à un saut

Le son d'un saut doit être joué une fois, quand le renard quitte le sol, et non à chaque pas de la montée. `react` compare l'état du sol de ce pas avec celui du précédent, et répond `true` au pas d'un décollage.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Fox.java#fox-react{java}

## Remettre le renard

Quand un hérisson ou un trou renvoie le renard au départ, `respawn` le replace avec une vitesse nulle, et quand le niveau est terminé, `stop` coupe son contrôle.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Fox.java#fox-respawn{java}

::: tip Pour aller plus loin
Changez la gravité ou l'impulsion du saut en haut de `Fox` et lancez le jeu : un renard flottant et un renard lourd ne diffèrent que de quelques nombres. Un double saut demanderait un second trait ou un compteur dans `FoxControl`.
:::
