---
title: Charger des ressources et les partager
description: Nommer vos données avec des clés de ressource, les lire par des fournisseurs et partager les images décodées avec le cache d'images.
source: b1860ec87379
examples:
  - ResourcesExample
  - ArchiveExample
  - ImageCacheExample
---

# Charger des ressources et les partager

Images, sons et textes sont les données de votre jeu. Dans cette page, vous nommez une donnée avec une clé, vous la lisez depuis un dossier, la mémoire ou une archive, et vous chargez une image pour deux utilisateurs sans la décoder deux fois.

Le code vient des exemples `ResourcesExample`, `ArchiveExample` et `ImageCacheExample`.

## L'idée

Votre code ne sait jamais où se trouve un fichier. Il demande une **clé de ressource**, comme `text/greeting.txt`, et un objet `Resources` la trouve. `Resources` tient une liste de **fournisseurs**, dans l'ordre de recherche : le premier qui possède la clé répond.

| Fournisseur | Où sont les données |
|---|---|
| `FileProvider` | un dossier du jeu |
| `MemoryProvider` | des octets en mémoire |
| `ArchiveProvider` | une archive ZIP |

C'est aussi ainsi que fonctionne un mod : placez son fournisseur en premier, et ses fichiers remplacent ceux du jeu portant la même clé.

## Nommer les données

Une clé est un simple chemin relatif. Gardez vos clés dans des constantes : une faute de frappe est alors trouvée par le compilateur.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-keys{java}

## Choisir les fournisseurs

Construisez `Resources` une seule fois, au démarrage du jeu, et donnez-le à vos scènes. Ici la mémoire passe en premier, puis le dossier des données du jeu.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-providers{java}

## Lire un fichier

`open` donne un flux. Le flux appartient au code qui l'ouvre, qui le ferme : utilisez un `try` avec ressources. Une clé qu'aucun fournisseur ne possède lève une `ResourceException`, dont la raison dit ce qui s'est passé.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-read{java}

L'écriture est identique, avec `openWrite` : les données vont au premier fournisseur qui accepte l'écriture.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-write{java}

## Lire depuis une archive

Un jeu livre souvent ses données dans une seule archive. Un `ArchiveProvider` la lit, et un `FileProvider` pour un dossier de mod passe avant lui. Le jeu possède le fournisseur d'archive et le ferme quand plus rien ne lit à travers lui.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ArchiveExample.java#archive-providers{java}

## Partager des images avec le cache

Décoder une image coûte du temps et de la mémoire. Un `ImageCache` la décode une fois et donne la même image à tous ceux qui chargent sa clé. Chaque utilisateur libère ce qu'il a chargé ; l'image quitte le cache quand son dernier utilisateur la libère.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ImageCacheExample.java#image-cache-share{java}

Ici le niveau et son affichage tête haute chargent tous deux l'image du héros, et dessinent avec une seule texture. Une copie modifiée des pixels peut entrer dans le cache comme image dérivée, avec sa propre texture.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ImageCacheExample.java#image-cache-derive{java}

À la sortie, libérez chaque poignée que vous avez prise.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ImageCacheExample.java#image-cache-release{java}

::: tip Pour aller plus loin
`ImageCache.size()` indique si une scène a libéré tout ce qu'elle a chargé : vérifiez-le dans vos tests. Le cache peut aussi recevoir une limite de mémoire ; voir sa Javadoc.
:::
