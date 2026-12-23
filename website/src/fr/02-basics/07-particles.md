---
title: Particules
description: Faire des étincelles et de la fumée avec des émetteurs de particules, en code ou depuis un fichier de définition.
source: bbef7a95661c
examples:
  - ParticleExample
  - ParticleLoaderExample
---

# Particules

Étincelles, fumée, poussière : des effets faits de nombreux petits morceaux de courte durée. Dans cette page, vous décrivez une étincelle et une fumée, vous démarrez deux émetteurs et vous les dessinez.

Le code vient des exemples `ParticleExample` et `ParticleLoaderExample`.

## L'idée

Deux objets travaillent ensemble :

- une `ParticleDefinition` **décrit** une sorte de particule : où elle naît, à quelle vitesse et dans quelle direction elle part, combien de temps elle vit, comment sa taille, sa couleur et son opacité changent ;
- un `ParticleEmitter` **fabrique** les particules à partir d'une définition, les déplace et les dessine.

La définition se construit une fois et peut alimenter autant d'émetteurs que nécessaire. Un émetteur garde ses particules dans un réservoir de taille fixe et n'alloue rien une fois créé.

## Décrire les étincelles

Un `ParticleDefinitionBuilder` ne règle que ce qui vous importe ; le reste garde une valeur par défaut. Les étincelles partent vers le haut en un large éventail, tombent sous la gravité, passent du jaune au rouge, s'effacent, et sont dessinées en additif pour éclairer ce qu'elles couvrent.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleExample.java#particle-sparks{java}

`smokeDefinition` du même exemple décrit l'autre sorte : elle donne un débit, une zone, une traînée et une courbe d'adoucissement au lieu d'une seule rafale.

## Démarrer les émetteurs

Le jeu possède les émetteurs : il les place, leur donne une couche et les démarre. Un `burst` fait d'un coup un nombre fixe de particules, comme un impact. `start` fait des particules sans fin, comme un feu.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleExample.java#particle-start{java}

## Les mettre à jour

Les particules avancent avec le pas de mise à jour, comme tout le reste : passez-leur la durée du pas.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleExample.java#particle-update{java}

## Les dessiner

L'étape de rendu ajoute les particules au tampon de commandes, avec l'échelle et les décalages de la vue de votre caméra (`CameraView`) et l'interpolation de la boucle. L'émetteur dessiné en premier est sous le suivant grâce à sa couche.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleExample.java#particle-render{java}

![Des étincelles orange qui jaillissent à droite et un nuage de fumée grise qui monte à gauche, sur fond noir](/shots/particles.png)

## Lire une définition dans un fichier

Un graphiste peut régler un effet sans toucher au code si la définition est une donnée. `ParticleLoader` la lit par vos `Resources` ; chaque membre du fichier est facultatif et garde la valeur par défaut du constructeur quand il manque.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ParticleLoaderExample.java#particle-load{java}

Une erreur dans le fichier est une `DefinitionException` qui donne le fichier, la ligne, la colonne et le champ : `ParticleLoaderExample` le montre avec un fichier cassé.

::: tip Pour aller plus loin
Le format du fichier et le chargeur sont décrits dans la Javadoc de `ParticleLoaderExample`, avec les étincelles écrites sous forme de données.
:::
