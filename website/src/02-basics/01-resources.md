---
title: Load resources and share them
description: Name your data with resource keys, read it through providers and share decoded images with the image cache.
examples:
  - ResourcesExample
  - ArchiveExample
  - ImageCacheExample
---

# Load resources and share them

Images, sounds and texts are the data of your game. In this page you name a piece of data with a key, read it from a folder, from memory or from an archive, and load one image for two users without decoding it twice.

The code comes from the examples `ResourcesExample`, `ArchiveExample` and `ImageCacheExample`.

## The idea

Your code never knows where a file lives. It asks for a **resource key**, such as `text/greeting.txt`, and a `Resources` object finds it. `Resources` holds a list of **providers**, in lookup order: the first one that has the key answers.

| Provider | Where the data is |
|---|---|
| `FileProvider` | a folder of the game |
| `MemoryProvider` | bytes held in memory |
| `ArchiveProvider` | a ZIP archive |

This is also how a mod works: put its provider first, and its files replace the game's files with the same key.

## Name the data

A key is a plain relative path. Keep your keys in constants, so that a typo is found by the compiler.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-keys{java}

## Choose the providers

Build `Resources` once, when the game starts, and give it to your scenes. Here memory comes first, then the folder of the game data.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-providers{java}

## Read a file

`open` gives a stream. The stream belongs to the code that opens it, which closes it: use a `try` with resources. A key that no provider has raises a `ResourceException`, whose reason tells what went wrong.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-read{java}

Writing is the same, with `openWrite`: the data goes to the first provider that accepts writes.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ResourcesExample.java#resource-write{java}

## Read from an archive

A game often ships its data as one archive. An `ArchiveProvider` reads it, and a `FileProvider` for a mod folder comes before it. The game owns the archive provider and closes it when nothing reads through it any more.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/resources/ArchiveExample.java#archive-providers{java}

## Share images with the cache

Decoding an image takes time and memory. An `ImageCache` decodes it once and hands the same image to everyone who loads its key. Each user releases what it loaded; the image leaves the cache when its last user releases it.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ImageCacheExample.java#image-cache-share{java}

Here the level and its heads-up display both load the hero image, and both draw with one texture. A modified copy of the pixels can join the cache as a derived image, with its own texture.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ImageCacheExample.java#image-cache-derive{java}

On exit, release every handle you took.

<<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/ImageCacheExample.java#image-cache-release{java}

::: tip Going further
`ImageCache.size()` tells whether a scene released everything it loaded: check it in your tests. The cache can also be given a memory limit; see its Javadoc.
:::
