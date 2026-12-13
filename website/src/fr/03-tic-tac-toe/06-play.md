---
title: Ouvrir la fenêtre et jouer
description: Créer la fenêtre, câbler la boucle de jeu, lancer le jeu et tester le jeu entier sans écran.
source: 232c435235cf
examples:
  - TicTacToeDesktop
  - TicTacToeScene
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

1. un `CommandBuffer` rassemble les commandes de dessin d'une image, et un `SceneManager` tient la scène courante ;
2. la `GameLoop` exécute les mises à jour à rythme fixe, puis le rendu : elle vide le tampon, demande à la scène de dessiner, et présente le tampon ;
3. l'`InputState` utilise les liaisons du jeu, et `AwtInput` y connecte la fenêtre, pour le clavier et la souris ;
4. la scène est créée avec tout cela et devient la scène courante.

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
