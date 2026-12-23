---
title: Ouvrir la fenêtre et jouer
description: Créer la fenêtre, câbler la boucle de jeu, lancer le jeu et tester le jeu entier sans écran.
source: 495f30335d6e
examples:
  - TicTacToeDesktop
  - TicTacToeScene
  - MovingRectangleDesktop
  - LaunchExample
---

# Ouvrir la fenêtre et jouer

À la fin de cette page, vous lancez le jeu, et vous savez comment un test le joue sans fenêtre. Le code vient de l'exemple `TicTacToeDesktop`.

## L'idée

La scène ignore tout de la plateforme. Une dernière classe crée ce dont la scène a besoin et démarre la boucle. C'est la seule classe du jeu qui nomme AWT, et la seule que vous changez pour faire tourner le jeu ailleurs.

## La fenêtre

La fenêtre du bureau est une `AwtPlatform` : elle est créée avec la taille de l'image logique, une demande d'affichage en fenêtre quatre fois plus grande que l'image (pour que les petits pixels restent lisibles), et une politique de mise à l'échelle qui fait tenir l'image dans la fenêtre. Un `AwtRenderBackend` y dessine les images.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeDesktop.java#desktop-main{java}

## Le câblage

`wire` construit tout ce dont la scène a besoin, et prend le moteur de rendu, l'horloge et l'audio en paramètres, pas comme des choix figés. C'est ce qui la rend testable.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/tutorial/tictactoe/TicTacToeDesktop.java#desktop-wire{java}

L'ordre compte :

1. un `GameWiring` vient d'abord, sur la plateforme et son moteur de rendu : il crée la boucle de jeu, qui met la scène à jour à rythme fixe et dessine après les mises à jour, et le tampon où la scène place les commandes de dessin de chaque image ;
2. l'`InputState` utilise les liaisons du jeu, et `AwtInput` y connecte la fenêtre, pour le clavier et la souris, par la boîte de réception de la boucle ;
3. le moteur audio s'ouvre sur la même boîte de réception, et le câblage met les sons en pause quand le jeu passe en arrière-plan ;
4. la scène est créée avec tout cela. La méthode `run` la donne ensuite au câblage, qui démarre la plateforme avec elle, et ferme tout une fois la fenêtre fermée.

::: tip Le chemin court
Le morpion crée lui-même sa fenêtre, pour montrer chaque partie. Un jeu qui n'a besoin de rien de particulier donne ses options et une fabrique de sa première scène à `AwtLauncher`, qui fait le reste : l'exemple `MovingRectangleDesktop` est un jeu entier lancé ainsi, et `LaunchExample` y ajoute les entrées, les sons et les sauvegardes.
:::

## Le lancer

Il vous faut le JDK 21 ou une version plus récente, Maven 3.9 et un écran. Depuis la racine du dépôt, construisez une fois, puis démarrez la classe :

```bash
mvn -B -q install -DskipTests
```

```bash
mvn -B -q -pl lionengine-examples dependency:build-classpath -Dmdep.includeScope=runtime -Dmdep.outputFile=target/examples-cp.txt
```

```bash
java -cp "lionengine-examples/target/classes:$(cat lionengine-examples/target/examples-cp.txt)" com.b3dgs.lionengine.examples.tutorial.tictactoe.TicTacToeDesktop
```

Sous Windows, séparez les chemins du chemin de classes par `;` au lieu de `:`. Ou lancez `TicTacToeDesktop` depuis votre IDE.

![Le morpion après une victoire : les trois croix d'une diagonale sont mises en valeur et le message dit que X gagne et qu'Entrée recommence](/shots/tic-tac-toe.png)

## Tester le jeu entier sans fenêtre

La classe `TicTacToeSceneTest` appelle la même méthode `wire` avec une plateforme sans affichage, un moteur de rendu qui enregistre, une horloge que le test avance à la main et un faux moteur audio. Elle joue ensuite de vraies manches :

- une manche gagnée au clavier, où chaque marque joue son son et la dernière joue celui d'une victoire, puis Entrée commence une nouvelle manche ;
- une manche nulle à la souris, où un clic sur une case prise est refusé sans son ;
- une image dessinée et enregistrée, puis la scène quittée et ses images libérées.

Le test envoie à la plateforme les événements d'un vrai clavier et d'une vraie souris : il couvre donc ensemble les entrées, les règles, les sons et le dessin, en une fraction de seconde.

::: tip Pour aller plus loin
Idées pour prolonger le jeu :

- jouer contre l'ordinateur : une classe qui choisit une case pour O, de même forme que `BoardInput`, qui répond par une case ;
- ajouter un écran-titre comme seconde scène, et passer au jeu depuis lui ;
- garder un score pour chaque joueur et le dessiner ;
- animer les marques quand elles apparaissent, avec la page sur l'animation du chapitre précédent.
:::
