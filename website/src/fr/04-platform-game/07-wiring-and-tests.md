---
title: Câblage et tests
description: Construire la scène qui fait tourner le niveau, ouvrir la fenêtre, et tester le jeu entier sans affichage.
source: f826585caa46
examples:
  - Platformer
  - PlatformerDesktop
---

# Câblage et tests

À la fin de cette page, vous savez comment les classes sont reliées à la boucle de jeu, et comment un test joue le jeu sans fenêtre. Le code vient des exemples `Platformer` et `PlatformerDesktop`.

## L'idée

Jusqu'ici, chaque classe fait une petite chose. `Platformer` les relie avec le style par **composition** du moteur : pas de classe de base à étendre. Vous créez les objets, et un `GameWiring` fait tourner la boucle avec une scène que vous décrivez.

La fenêtre, le clavier et la carte son ne sont pas dans `Platformer` : ils viennent de l'extérieur. C'est ce qui rend le jeu entier testable.

## Les ressources

Les images, les sons et le niveau sont à côté des classes, dans le dossier du paquet. Un `ClassPathProvider` les trouve dans le classpath.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Platformer.java#platformer-resources{java}

## La scène

`start` construit un `WorldScene` avec les pièces des pages précédentes et lance la boucle avec elle.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/Platformer.java#scene-wiring{java}

Lisez la construction de la scène comme l'ordre d'une image :

- le **pas** : le monde met à jour les objets (contrôle, hérissons, saut, gravité, déplacement, collisions avec les tuiles), puis `onStep` joue les règles du niveau, puis la caméra suit ;
- l'**image** : les deux plans d'arrière-plan, la carte de tuiles, puis le rappel `layers`, qui dessine les objets.

## La fenêtre

`PlatformerDesktop` est la seule classe qui nomme AWT. Elle crée une `AwtPlatform` avec une image logique, et une fenêtre deux fois plus grande, mise à l'échelle pour s'y ajuster.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerDesktop.java#desktop-main{java}

Le câblage prend la plateforme, l'horloge et l'audio comme **paramètres** :

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/platformer/PlatformerDesktop.java#desktop-wire{java}

Le clavier de la fenêtre est relié à l'état d'entrée du jeu par un `AwtInput`, à travers la boîte de réception de la boucle, et le moteur audio est ouvert sur la même boîte. Pour faire tourner le jeu ailleurs, sur un téléphone par exemple, il suffit de remplacer cette classe.

## Tester le jeu entier sans fenêtre

La classe `PlatformerTest` appelle la même méthode `wire` avec une plateforme sans affichage, un moteur de rendu qui enregistre, une horloge que le test avance à la main et un faux moteur audio. Elle envoie les événements de vraies touches, et vérifie :

- le renard tombe, atterrit, et saute avec son son ;
- courir vers la droite prend les trois pièces du sol, avec un son chacune ;
- un hérisson et un trou renvoient le renard au départ, avec le son de blessure ;
- la tanière termine le niveau, et le renard n'obéit plus aux touches ;
- une image dessine d'abord le ciel, et fermer le jeu libère ses images.

Les règles sont aussi testées seules, sans aucun monde : `AreaTest`, `CoinsTest`, `PatrolTest` et `LevelViewTest` appellent des méthodes simples avec de simples nombres. C'est la récompense d'avoir gardé les règles libres de tout type du moteur.

::: tip Pour aller plus loin
Lancez la construction complète du module avec `mvn -B -pl lionengine-examples -am verify` : elle compile tous les exemples et exécute ces tests, donc un changement du moteur qui casse le jeu est détecté tout de suite.
:::
