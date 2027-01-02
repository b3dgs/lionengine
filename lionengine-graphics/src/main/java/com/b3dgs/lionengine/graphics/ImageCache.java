/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.graphics;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.AsyncLoading;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.ThreadConfinement;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Cache of decoded images, owned by the game and shared by its scenes (ADR-0005, ADR-0007, ADR-0018, ADR-0019,
 * ADR-0026, ADR-0047, ADR-0055, ADR-0056, REQ-SPRITE-002, REQ-SPRITE-004, REQ-RES-004, REQ-RES-005, REQ-RT-003,
 * REQ-RT-005, REQ-SPR-001).
 *
 * <p>
 * An image is cached under its resource key and a discriminator: {@link #DECODED} for the image decoded from the
 * resource, any other string for an image derived from it, such as a modified copy or a color variant baked with
 * {@link #bake(Image, ColorTransform)}.
 * {@link #load(ResourceKey)} decodes the image at its first acquisition, through {@link Resources} and the decoder
 * registered for the extension of the key, then shares it: every acquisition returns a new {@link Image} handle on the
 * same immutable pixels and texture. Each handle is released by the code that acquired it; an image leaves the cache,
 * and its texture is released, with its last handle. Nothing is evicted automatically.
 * </p>
 *
 * <p>
 * Memory: {@link #getUsedBytes()} counts 4 bytes per cached pixel, and 1 byte per pixel of an index map baked by
 * {@link #bakeIndexMap(Image, RasterPalette)}. A limit in bytes is opt-in, none by default
 * ({@link #NO_LIMIT}): with a limit, an image that would exceed it is refused with an {@link IllegalStateException}
 * and nothing is cached, since every cached image is in use and nothing can be evicted (ADR-0055).
 * </p>
 *
 * <p>
 * Decoders are chosen by the extension of the last segment of the key, after its last dot, compared exactly (asset
 * names are lower case, ADR-0023). The built-in {@link PngDecoder} and {@link GifDecoder}, with their default limits
 * (ADR-0054, ADR-0120), are registered for {@code png} and {@code gif}; {@link #setDecoder(String, ImageDecoder)}
 * replaces them (for example with a lower pixel limit) or adds other formats, such as the optional decoder modules;
 * nothing is discovered (ADR-0020).
 * </p>
 *
 * <p>
 * Textures: the cache creates the texture of an image when the image enters the cache (no GPU work happens then), and
 * releases it when the image leaves; the pixels are shared read-only with the texture store (ADR-0047), which keeps
 * them to upload the texture again after a lost rendering context, so a context loss needs nothing from the cache. The
 * upload happens at the first frame that draws the image, or at {@link Image#prepare()}. During development,
 * {@link #reload(ResourceKey)} decodes an image again after its file changed (ADR-0019).
 * </p>
 *
 * <p>
 * Pixels (ADR-0641): on a backend that draws with the graphics card, each image is in memory twice, in the card and in
 * the Java heap. {@link #setPixelsDropped(boolean)} lets the pixels read from a file leave the heap once they are
 * uploaded; they are read again from the file after a lost rendering context, or when the game asks for them.
 * </p>
 *
 * <p>
 * Texture atlas (ADR-0228): {@link #pack(List)} decodes a list of images at once and packs them into the shared
 * textures of a few pages, returning an {@link ImageAtlas} that holds them; every later acquisition of a packed key,
 * by {@link #load(ResourceKey)} or a loader, shares the packed image while it is cached, so that the sprites, tiles,
 * glyphs and particles drawn from those images share a few textures and the renderer draws them in fewer calls. A
 * packed image starts at {@link Image#getTextureX()} and {@link Image#getTextureY()} in the texture of its page. An
 * atlas packed when the game was built is loaded by {@link AtlasLoader} (ADR-0568).
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018). The cache is not thread-safe and loading workers never touch it; the thread
 * of its first operation becomes its owner, and every operation of the cache, and the release and preparation of its
 * handles, on another thread throws an {@link IllegalStateException} (ADR-0055) while the owner thread lives. The
 * decoders may be registered before the first operation on any thread, the one that wires the game, without making it
 * the owner; once the owner thread has ended, the next thread becomes the owner, so the game releases its images
 * after the loop has stopped (ADR-0119). Loading is synchronous with
 * {@link #load(ResourceKey)}, or asynchronous with {@link #loadAsync(ResourceKey, WorkerPool, Inbox)}: decoded on a
 * loading worker, cached on the runtime thread at inbox delivery (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class ImageCache
{
    /** Discriminator of the image decoded from its resource: empty. */
    public static final String DECODED = "";
    /** Discriminator of the image of a sheet trimmed by an atlas file (ADR-0568). */
    static final String TRIMMED = "trimmed";
    /** Limit of a cache without limit, in bytes: the default. */
    public static final long NO_LIMIT = Long.MAX_VALUE;

    /** Bytes held per cached pixel: one packed {@code int}. */
    private static final long BYTES_PER_PIXEL = 4L;

    /** Extension of the PNG images. */
    private static final String PNG = "png";
    /** Extension of the GIF images. */
    private static final String GIF = "gif";
    /** Separator of an extension. */
    private static final char DOT = '.';
    /** Name of the key argument, for the messages. */
    private static final String NAME_KEY = "Key";
    /** Name of the discriminator argument, for the messages. */
    private static final String NAME_DISCRIMINATOR = "Discriminator";
    /** Error message of an invalid extension. */
    private static final String ERROR_EXTENSION = "Extension empty or with a dot: ";
    /** Error message of a key without decoder. */
    private static final String ERROR_NO_DECODER = "No image decoder for the extension of: ";
    /** Error message of an empty discriminator given to add. */
    private static final String ERROR_DECODED = "Discriminator empty: the decoded image of a key comes from load: ";
    /** Error message of an image already cached. */
    private static final String ERROR_CACHED = "Image already cached: ";
    /** Error message of an image not cached. */
    private static final String ERROR_NOT_CACHED = "Image not cached: ";
    /** Separator of a key and its discriminator in messages. */
    private static final String SEPARATOR = " / ";
    /** Separator of a key and a detail in messages. */
    private static final String COLON = ": ";
    /** Separator of the discriminator of a source and the transform of its baked variant. */
    private static final String BAKED = "+";
    /** Error message of an image of another cache. */
    private static final String ERROR_OTHER_CACHE = "Image of another cache: ";
    /** Error message of a released image. */
    private static final String ERROR_RELEASED = "Image released: ";
    /** Error message of a limit that is not positive. */
    private static final String ERROR_MAX_BYTES = "Limit not positive: ";
    /** Error message of an exceeded limit: key. */
    private static final String ERROR_LIMIT = "Image cache limit exceeded by ";
    /** Error message of an exceeded limit: bytes needed. */
    private static final String ERROR_LIMIT_NEEDED = " bytes needed, ";
    /** Error message of an exceeded limit: bytes used. */
    private static final String ERROR_LIMIT_USED = " of ";
    /** Error message of an exceeded limit: unit. */
    private static final String ERROR_LIMIT_UNIT = " bytes used";
    /** Error message of a packed image reloaded with another size. */
    private static final String ERROR_PACKED_SIZE = "Packed image reloaded with another size, pack it again: ";

    /**
     * Returns the bytes held by pixels.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return The bytes, 4 per pixel.
     */
    static long bytes(int width, int height)
    {
        return BYTES_PER_PIXEL * width * height;
    }

    /** The resources of the images. */
    private final Resources resources;
    /** The texture store of the render backend. */
    private final TextureStore textures;
    /** Decoders by extension. */
    private final Map<String, ImageDecoder> decoders = new HashMap<>();
    /** Cached images. */
    private final Map<ImageKey, ImageEntry> entries = new HashMap<>();
    /** Baked index maps, by the key of their image followed by the source key of their palette. */
    private final Map<ImageKey, IndexMapEntry> indexMaps = new HashMap<>();
    /** The runtime thread check. */
    private final ThreadConfinement thread = new ThreadConfinement("ImageCache");
    /** The limit of the cached pixels in bytes, {@link #NO_LIMIT} if none. */
    private final long maxBytes;
    /** The bytes held by the cached pixels. */
    private long usedBytes;
    /** {@code true} if the pixels of the next images read from a file are dropped once uploaded. */
    private boolean pixelsDropped;
    /** {@code true} if the textures of the next images are smooth. */
    private boolean smooth;

    /**
     * Creates an empty cache without limit, with {@link PngDecoder} registered for {@code png} and {@link GifDecoder}
     * for {@code gif}.
     *
     * @param resources The resources the images are read from (never {@code null}).
     * @param textures The texture store of the render backend, which receives the texture of every cached image
     *            (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public ImageCache(Resources resources, TextureStore textures)
    {
        this(resources, textures, NO_LIMIT);
    }

    /**
     * Creates an empty cache with a limit, with {@link PngDecoder} registered for {@code png} and {@link GifDecoder}
     * for {@code gif}.
     *
     * @param resources The resources the images are read from (never {@code null}).
     * @param textures The texture store of the render backend, which receives the texture of every cached image
     *            (never {@code null}).
     * @param maxBytes The limit of the cached pixels in bytes, 4 per pixel (positive; {@link #NO_LIMIT} for none).
     * @throws IllegalArgumentException If an argument is {@code null} or the limit is not positive.
     */
    public ImageCache(Resources resources, TextureStore textures, long maxBytes)
    {
        super();

        Checks.notNull(resources, "Resources");
        Checks.notNull(textures, "Textures");
        if (maxBytes <= 0L)
        {
            throw new IllegalArgumentException(ERROR_MAX_BYTES + maxBytes);
        }
        this.resources = resources;
        this.textures = textures;
        this.maxBytes = maxBytes;
        decoders.put(PNG, new PngDecoder());
        decoders.put(GIF, new GifDecoder());
    }

    /**
     * Registers the decoder of an extension, replacing the previous one.
     *
     * @param extension The extension, without dot, compared exactly with the end of the keys (not empty).
     * @param decoder The decoder (never {@code null}).
     * @throws IllegalArgumentException If the extension is {@code null}, empty or has a dot, or the decoder is
     *             {@code null}.
     * @throws IllegalStateException If called on another thread than the owner of the cache; before its first use, the
     *             cache has no owner and any thread may register decoders, the thread that wires the game (ADR-0119).
     */
    public void setDecoder(String extension, ImageDecoder decoder)
    {
        thread.checkConfiguration();
        Checks.notNull(extension, "Extension");
        Checks.notNull(decoder, "Decoder");
        if (extension.isEmpty() || extension.indexOf(DOT) >= 0)
        {
            throw new IllegalArgumentException(ERROR_EXTENSION + extension);
        }
        decoders.put(extension, decoder);
    }

    /**
     * Sets whether the pixels of the images read from a file leave the memory once the graphics card has them
     * (ADR-0641, REQ-SPRITE-024). By default they stay until the image is released.
     *
     * <p>
     * It holds for the images that enter the cache after the call, by {@link #load(ResourceKey)},
     * {@link #loadAsync(ResourceKey, WorkerPool, Inbox)}, a loader, or {@link AtlasLoader} for the pages of an atlas
     * file: a game sets it once when it creates the cache, or around the loading of some images. The images made by
     * code keep their pixels: {@link #add(ResourceKey, String, PixelBuffer)},
     * {@link #bake(Image, ColorTransform)}, the pages of {@link #pack(List)}, and a page of an atlas file once
     * {@link #reload(ResourceKey)} changed an image of it.
     * </p>
     *
     * <p>
     * Dropped pixels are decoded again from their file, on the runtime thread, when the texture is uploaded after a
     * lost rendering context, and when the game reads them ({@link Image#getPixel(int, int)},
     * {@link Image#copyToBuffer()}, a bake, a tile map that draws its chunks): they then stay until the next upload.
     * So read the pixels while the game loads, before the first frame that draws the image, and do not drop those of an
     * image read all along. A file that can no longer be read then throws the exception of
     * {@link #load(ResourceKey)}, which leaves the frame being drawn after a lost context. A backend that draws from
     * the pixels themselves, such as the AWT one, keeps them whatever this value. {@link #getUsedBytes()} counts
     * the same bytes, those of the textures.
     * </p>
     *
     * @param pixelsDropped {@code true} to drop the pixels once uploaded, {@code false} to keep them.
     * @throws IllegalStateException If called on another thread than the owner of the cache; before its first use, the
     *             cache has no owner and any thread may set it.
     */
    public void setPixelsDropped(boolean pixelsDropped)
    {
        thread.checkConfiguration();
        this.pixelsDropped = pixelsDropped;
    }

    /**
     * Makes the textures of the images that enter the cache after the call smooth or sharp
     * ({@link com.b3dgs.lionengine.render.TextureSampling}, ADR-0643, REQ-SPRITE-025): loaded, added, baked, packed,
     * or the pages of an atlas file. Sharp by default, which suits pixel art. A game with both kinds of art sets
     * {@code true} to load the detailed one, then {@code false}. An image keeps the sampling it entered with: an image
     * already cached does not change, and neither does one decoded again by {@link #reload(ResourceKey)}.
     *
     * <p>
     * An image loaded by {@link #loadAsync(ResourceKey, WorkerPool, Inbox)} enters the cache at its delivery. The
     * images of a page have a border of one pixel, enough for a smooth page drawn at its own size or larger; drawn
     * smaller, an image may show a trace of its neighbors in the page: do not pack such images.
     * </p>
     *
     * @param smooth {@code true} for smooth textures, {@code false} for sharp ones.
     * @throws IllegalStateException If called on another thread than the owner of the cache; before its first use, the
     *             cache has no owner and any thread may set it.
     */
    public void setSmooth(boolean smooth)
    {
        thread.checkConfiguration();
        this.smooth = smooth;
    }

    /**
     * Acquires the image decoded from a resource: decoded at its first acquisition, shared afterwards.
     *
     * @param key The resource key (never {@code null}).
     * @return A new handle on the image, to release once it is no longer needed.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws ResourceException If the resource is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws ImageDecodingException If no decoder is registered for the extension of the key, or the content is not
     *             a valid image; the message starts with the key.
     * @throws IllegalStateException If the image would exceed the limit of the cache, or if called on another thread
     *             than the owner of the cache.
     */
    public Image load(ResourceKey key)
    {
        thread.check();
        Checks.notNull(key, NAME_KEY);
        final ImageEntry entry = entries.get(new ImageKey(key, DECODED));
        final Image image;
        if (entry == null)
        {
            image = insert(key, decode(key));
        }
        else
        {
            image = entry.acquire();
        }
        return image;
    }

    /**
     * Requests the image decoded from a resource without waiting: read and decoded on a loading worker, cached on the
     * runtime thread when the inbox delivers it (ADR-0018, ADR-0019, ADR-0055, REQ-RT-004).
     *
     * <p>
     * The worker only reads the resource and decodes it, and never touches the cache; at the delivery, on the runtime
     * thread, the pixels enter the cache under the thread check and the limit, as with {@link #load(ResourceKey)}, or
     * an image cached meanwhile under the same key is shared and the pixels are discarded. An image already cached
     * gives a handle ready at once, a key without decoder a handle failed at once. A request cancelled before the
     * delivery caches nothing. The image of a ready handle is a new acquisition, released by the code that made the
     * request, cancelled or not.
     * </p>
     *
     * @param key The resource key (never {@code null}).
     * @param workers The loading worker pool of the platform (never {@code null}).
     * @param inbox The inbox of the game loop, delivered on the runtime thread (never {@code null}).
     * @return The handle of the image: failed with the {@link ResourceException} of a missing or unreadable resource,
     *         the {@link ImageDecodingException} of invalid content or of a key without decoder, or the
     *         {@link IllegalStateException} of the limit.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If called on another thread than the owner of the cache, or if the pool is closed.
     */
    public AsyncHandle<Image> loadAsync(ResourceKey key, WorkerPool workers, Inbox inbox)
    {
        thread.check();
        Checks.notNull(key, NAME_KEY);
        Checks.notNull(workers, "Workers");
        Checks.notNull(inbox, "Inbox");
        final ImageEntry entry = entries.get(new ImageKey(key, DECODED));
        final ImageDecoder decoder = decoders.get(key.getExtension());
        final AsyncHandle<Image> handle;
        if (entry != null)
        {
            handle = AsyncLoading.ready(entry.acquire());
        }
        else if (decoder == null)
        {
            handle = AsyncLoading.failed(new ImageDecodingException(ERROR_NO_DECODER + key));
        }
        else
        {
            handle = AsyncLoading.submit(workers, inbox, () -> read(key, decoder), pixels -> insert(key, pixels));
        }
        return handle;
    }

    /**
     * Adds a copy of pixels to the cache as an image derived from a resource, for example a modified copy of its
     * decoded image (ADR-0026, REQ-SPR-001).
     *
     * @param key The resource key the image derives from (never {@code null}).
     * @param discriminator The discriminator of the derived image (not empty: {@link #DECODED} is reserved for the
     *            decoded image).
     * @param pixels The pixels, copied: the caller keeps its buffer (never {@code null}).
     * @return A new handle on the image, to release once it is no longer needed.
     * @throws IllegalArgumentException If an argument is {@code null} or the discriminator is empty.
     * @throws IllegalStateException If an image is already cached under this key and discriminator, if the image
     *             would exceed the limit of the cache, or if called on another thread than the owner of the cache.
     */
    public Image add(ResourceKey key, String discriminator, PixelBuffer pixels)
    {
        thread.check();
        Checks.notNull(key, NAME_KEY);
        Checks.notNull(discriminator, NAME_DISCRIMINATOR);
        Checks.notNull(pixels, "Pixels");
        if (discriminator.isEmpty())
        {
            throw new IllegalArgumentException(ERROR_DECODED + key);
        }
        final ImageKey imageKey = new ImageKey(key, discriminator);
        if (entries.containsKey(imageKey))
        {
            throw new IllegalStateException(ERROR_CACHED + key + SEPARATOR + discriminator);
        }
        reserve(key, bytes(pixels.getWidth(), pixels.getHeight()), 0L);
        return store(imageKey, pixels.getWidth(), pixels.getHeight(), pixels.copyPixels());
    }

    /**
     * Bakes a color transform into a variant of an image, on the CPU, and caches it (ADR-0026, ADR-0056,
     * REQ-SPRITE-004).
     *
     * <p>
     * The variant is an image derived from the key of the source, cached under the discriminator of the source
     * followed by {@code +} and the canonical text of the transform ({@link ColorTransform#toString()}), for example
     * {@code +mask(#FFFFFF,1.0)}: every code baking the same transform of the same image shares one variant, decoded
     * images and derived images alike, and releases its own handle. The variant is computed once from the pixels of
     * the source, with {@link ColorTransform#apply(int)}, and gets its own texture; the source never changes, and a
     * development reload of the source leaves the variant unchanged. An identity transform gives a new handle on the
     * source image itself. To bake only what a render command cannot carry, give
     * {@link ColorTransform#getBakedPart()}.
     * </p>
     *
     * @param source The image to transform, from this cache (never {@code null}).
     * @param transform The color transform (never {@code null}).
     * @return A new handle on the variant, to release once it is no longer needed.
     * @throws IllegalArgumentException If an argument is {@code null}, or the image belongs to another cache.
     * @throws IllegalStateException If the image is released, if the variant would exceed the limit of the cache, or
     *             if called on another thread than the owner of the cache.
     */
    public Image bake(Image source, ColorTransform transform)
    {
        thread.check();
        Checks.notNull(source, "Source");
        Checks.notNull(transform, "Transform");
        if (!source.belongsTo(this))
        {
            throw new IllegalArgumentException(ERROR_OTHER_CACHE + source.getKey());
        }
        final ResourceKey key = source.getKey();
        if (source.isReleased())
        {
            throw new IllegalStateException(ERROR_RELEASED + key);
        }
        final Image variant;
        if (transform.isIdentity())
        {
            variant = acquire(key, source.getDiscriminator());
        }
        else
        {
            final ImageKey imageKey = new ImageKey(key, source.getDiscriminator() + BAKED + transform);
            final ImageEntry entry = entries.get(imageKey);
            if (entry == null)
            {
                variant = insertBaked(imageKey, source.copyToBuffer(), transform);
            }
            else
            {
                variant = entry.acquire();
            }
        }
        return variant;
    }

    /**
     * Bakes the index map of an image for a palette, and caches it (ADR-0245, ADR-0249, REQ-RASTER-004): the slot of
     * each pixel among the source colors of the palette, one byte per pixel, which lets the image be drawn with a
     * palette per line ({@link Sprite#setRaster(IndexMap, LinePalette)}).
     *
     * <p>
     * The index map is cached under the key and the discriminator of the image followed by {@code +} and the source
     * key of the palette ({@link RasterPalette#getSourceKey()}): every code baking the same image for palettes of the
     * same source colors shares one index map, computed once from the pixels of the image, and releases its own
     * handle. It is created in the texture store at the place of the image in its texture, also for a packed image,
     * and counts one byte per pixel in the memory of the cache. The image never changes, and a development reload of
     * the image leaves the index map unchanged, as a baked variant.
     * </p>
     *
     * <p>
     * An index map is shared only for the image it was computed from, as it is cached now: after the image left the
     * cache and was cached again (other pixels added under its key, the image packed into an atlas) or was reloaded,
     * this method computes a new index map, and the handles of the earlier one keep it, with its bytes, until they
     * are released. The code that drew with the earlier one sets the new one
     * ({@link Sprite#setRaster(IndexMap, LinePalette)}).
     * </p>
     *
     * @param image The image, from this cache (never {@code null}).
     * @param palette The palette whose source colors give the slots (never {@code null}).
     * @return A new handle on the index map, to release once it is no longer needed.
     * @throws IllegalArgumentException If an argument is {@code null}, or the image belongs to another cache.
     * @throws IllegalStateException If the image is released, if the index map would exceed the limit of the cache,
     *             or if called on another thread than the owner of the cache.
     * @throws UnsupportedOperationException If the texture store holds no raster resource.
     */
    public IndexMap bakeIndexMap(Image image, RasterPalette palette)
    {
        thread.check();
        Checks.notNull(image, "Image");
        Checks.notNull(palette, "Palette");
        if (!image.belongsTo(this))
        {
            throw new IllegalArgumentException(ERROR_OTHER_CACHE + image.getKey());
        }
        final ResourceKey key = image.getKey();
        if (image.isReleased())
        {
            throw new IllegalStateException(ERROR_RELEASED + key);
        }
        final ImageKey mapKey = new ImageKey(key, image.getDiscriminator() + BAKED + palette.getSourceKey());
        return indexMaps.compute(mapKey, (cached, entry) -> share(cached, entry, image, palette)).acquire();
    }

    /**
     * Returns the index map to share for an image and a palette: the one cached under their key if it was computed
     * from the image as it is cached now, otherwise a new one, which takes its place under the key.
     *
     * @param mapKey The key of the index map.
     * @param entry The index map cached under the key, {@code null} for none.
     * @param image The image, alive.
     * @param palette The palette.
     * @return The index map, without the handle of this call yet.
     * @throws IllegalStateException If a new index map would exceed the limit of the cache; nothing is changed then.
     */
    private IndexMapEntry share(ImageKey mapKey, IndexMapEntry entry, Image image, RasterPalette palette)
    {
        if (entry != null && entry.isOf(image))
        {
            return entry;
        }
        return bakeEntry(mapKey, image, palette);
    }

    /**
     * Bakes the index map of an image for a palette and counts its bytes.
     *
     * @param mapKey The key of the index map.
     * @param image The image, alive.
     * @param palette The palette.
     * @return The index map, without handle yet.
     * @throws IllegalStateException If the index map would exceed the limit of the cache; nothing is counted then.
     */
    private IndexMapEntry bakeEntry(ImageKey mapKey, Image image, RasterPalette palette)
    {
        final long bytes = (long) image.getWidth() * image.getHeight();
        reserve(image.getKey(), bytes, 0L);
        final IndexMapEntry entry = IndexMapEntry.bake(this, mapKey, image, palette);
        usedBytes += bytes;
        return entry;
    }

    /**
     * Packs images into the pages of an atlas of the default page size, {@link ImageAtlas#DEFAULT_PAGE_SIZE}
     * (ADR-0228).
     *
     * @param keys The resource keys of the images, each once (never {@code null}).
     * @return A new atlas holding one handle on each image, to release once they are no longer needed.
     * @throws IllegalArgumentException If the list is {@code null}, or a key is {@code null} or repeated.
     * @throws ResourceException If a resource is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE});
     *             nothing is cached then.
     * @throws ImageDecodingException If no decoder is registered for the extension of a key, or a content is not a
     *             valid image; the message starts with the key, and nothing is cached then.
     * @throws IllegalStateException If the pages and the images would exceed the limit of the cache, nothing being
     *             cached then, or if called on another thread than the owner of the cache.
     * @see #pack(List, int)
     */
    public ImageAtlas pack(List<ResourceKey> keys)
    {
        return pack(keys, ImageAtlas.DEFAULT_PAGE_SIZE);
    }

    /**
     * Packs images into the pages of an atlas (ADR-0228, REQ-ATLAS-001).
     *
     * <p>
     * Each image not cached yet is decoded, then the images are placed into pages of at most the page size on each
     * side, each with a border of one pixel repeating its edges ({@link ImageAtlas#SPACING} pixels between two
     * images), sorted by descending height, then descending width, then the order of the list, each in the first page
     * with room at the lowest top edge, then the leftmost; each page is cut to its content and gets one texture. The
     * same images in the same order give the same pages and offsets. An image whose bordered size exceeds the page
     * size is cached with its own texture; an image already cached is shared as it is and not decoded again. The pack
     * is atomic: every image is decoded and every byte reserved before anything is cached. {@link #getUsedBytes()}
     * counts each page once and a packed image no bytes of its own. While an image is cached, every acquisition of its
     * key shares it; a page and its texture leave memory with the last of its images.
     * </p>
     *
     * @param keys The resource keys of the images, each once (never {@code null}); an empty list gives an empty atlas.
     * @param pageSize The largest size of a page on each side, in pixels, in {@code [1, ImageAtlas.MAX_PAGE_SIZE]}.
     * @return A new atlas holding one handle on each image, to release once they are no longer needed.
     * @throws IllegalArgumentException If the list is {@code null}, a key is {@code null} or repeated, or the page size
     *             is outside its range.
     * @throws ResourceException If a resource is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE});
     *             nothing is cached then.
     * @throws ImageDecodingException If no decoder is registered for the extension of a key, or a content is not a
     *             valid image; the message starts with the key, and nothing is cached then.
     * @throws IllegalStateException If the pages and the images would exceed the limit of the cache, nothing being
     *             cached then, or if called on another thread than the owner of the cache.
     */
    public ImageAtlas pack(List<ResourceKey> keys, int pageSize)
    {
        thread.check();
        return ImagePacking.pack(this, keys, pageSize);
    }

    /**
     * Acquires an image already cached, decoded or derived, without reading anything.
     *
     * @param key The resource key (never {@code null}).
     * @param discriminator The discriminator, {@link #DECODED} for the decoded image (never {@code null}).
     * @return A new handle on the image, to release once it is no longer needed.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If no image is cached under this key and discriminator (see
     *             {@link #has(ResourceKey, String)}), or if called on another thread than the owner of the cache.
     */
    public Image acquire(ResourceKey key, String discriminator)
    {
        thread.check();
        Checks.notNull(key, NAME_KEY);
        Checks.notNull(discriminator, NAME_DISCRIMINATOR);
        final ImageEntry entry = entries.get(new ImageKey(key, discriminator));
        if (entry == null)
        {
            throw new IllegalStateException(ERROR_NOT_CACHED + key + SEPARATOR + discriminator);
        }
        return entry.acquire();
    }

    /**
     * Tells whether an image is cached.
     *
     * @param key The resource key (never {@code null}).
     * @param discriminator The discriminator, {@link #DECODED} for the decoded image (never {@code null}).
     * @return {@code true} while at least one handle on the image is not released.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    public boolean has(ResourceKey key, String discriminator)
    {
        thread.check();
        Checks.notNull(key, NAME_KEY);
        Checks.notNull(discriminator, NAME_DISCRIMINATOR);
        return entries.containsKey(new ImageKey(key, discriminator));
    }

    /**
     * Returns the number of cached images, for example to check that a scene released everything it acquired. The
     * index maps baked by {@link #bakeIndexMap(Image, RasterPalette)} are not counted here: {@link #getUsedBytes()}
     * counts their bytes, and is {@code 0} once every image and every index map is released.
     *
     * @return The number of images with at least one handle not released.
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    public int size()
    {
        thread.check();
        return entries.size();
    }

    /**
     * Decodes again the image of a resource, during development, after its file changed (ADR-0019, ADR-0055).
     *
     * <p>
     * Only the decoded image ({@link #DECODED}) is read again; images derived from it keep their pixels. A packed image
     * keeps its size and its place in its page, which gets a new texture; another size is refused. On success,
     * every handle on the image gives the new size, pixels and texture: the cache creates the new texture and releases
     * the previous one. Sprite sheets over the image keep the grid computed when they were added: after a reload that
     * changes the size, release and add them again. Call it between two frames, from the update phase or from an
     * inbox event (for example a development key), never while the render phase is writing commands that name the
     * previous texture. On failure the image is unchanged.
     * </p>
     *
     * @param key The resource key of a cached image (never {@code null}).
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws IllegalStateException If the decoded image of the key is not cached, if the new image would exceed the
     *             limit of the cache, if the image is packed and its new size differs, or if called on another thread
     *             than the owner of the cache.
     * @throws ResourceException If the resource is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws ImageDecodingException If the content is not a valid image; the message starts with the key.
     */
    public void reload(ResourceKey key)
    {
        thread.check();
        Checks.notNull(key, NAME_KEY);
        final ImageEntry entry = entries.get(new ImageKey(key, DECODED));
        if (entry == null)
        {
            throw new IllegalStateException(ERROR_NOT_CACHED + key + SEPARATOR + DECODED);
        }
        final PixelBuffer pixels = decode(key);
        final int width = pixels.getWidth();
        final int height = pixels.getHeight();
        if (!entry.isPacked())
        {
            reserve(key, bytes(width, height), entry.getBytes());
        }
        else if (width != entry.getWidth() || height != entry.getHeight())
        {
            throw new IllegalStateException(ERROR_PACKED_SIZE + key);
        }
        entry.replace(width, height, pixels.array());
    }

    /**
     * Returns the memory held by the cached pixels.
     *
     * @return The bytes of the cached images, 4 per pixel, derived images included, and of the baked index maps, 1
     *         per pixel.
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    public long getUsedBytes()
    {
        thread.check();
        return usedBytes;
    }

    /**
     * Returns the limit of the cached pixels.
     *
     * @return The limit in bytes, {@link #NO_LIMIT} if the cache has none.
     */
    public long getMaxBytes()
    {
        return maxBytes;
    }

    /**
     * Checks that the calling thread owns the cache, for the handles.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    void checkThread()
    {
        thread.check();
    }

    /**
     * Returns the texture store, for the entries.
     *
     * @return The texture store.
     */
    TextureStore getTextures()
    {
        return textures;
    }

    /**
     * Returns the trimmed form of the image of a sheet, if an atlas file gave it (ADR-0568).
     *
     * @param key The key of the image.
     * @param grid The grid of the sheet.
     * @return The trimmed image, {@code null} without one for this grid.
     */
    ImageEntry getTrimmed(ResourceKey key, SheetGrid grid)
    {
        final ImageEntry entry = entries.get(new ImageKey(key, TRIMMED));
        final SheetTrim trim = entry == null ? null : entry.getTrim();
        return trim != null && trim.grid().equals(grid) ? entry : null;
    }

    /**
     * Removes an entry whose last handle was released; its page counts its bytes.
     *
     * @param key The key of the entry.
     */
    void remove(ImageKey key)
    {
        entries.remove(key);
    }

    /**
     * Forgets an index map whose last handle was released: its bytes, and its place under its key unless a newer one
     * took it.
     *
     * @param key The key of the index map.
     * @param entry The index map.
     */
    void removeIndexMap(ImageKey key, IndexMapEntry entry)
    {
        indexMaps.remove(key, entry);
        usedBytes -= entry.getBytes();
    }

    /**
     * Counts the bytes of a page entering memory.
     *
     * @param bytes The bytes of its pixels, reserved before.
     */
    void claim(long bytes)
    {
        usedBytes += bytes;
    }

    /**
     * Frees the bytes of a page whose last image left the cache.
     *
     * @param bytes The bytes of its pixels.
     */
    void free(long bytes)
    {
        usedBytes -= bytes;
    }

    /**
     * Caches an entry, whose bytes are counted by its page.
     *
     * @param entry The entry.
     * @return A new handle on it.
     */
    Image store(ImageEntry entry)
    {
        entries.put(entry.getKey(), entry);
        return entry.acquire();
    }

    /**
     * Caches an image with its own texture, the only one of its page.
     *
     * @param imageKey The key of the image, not cached.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param argb The pixels, their bytes reserved, owned by the cache from now on.
     * @return A new handle on it.
     */
    private Image store(ImageKey imageKey, int width, int height, int[] argb)
    {
        return store(ImageEntry.create(this, imageKey, width, height, argb, null));
    }

    /**
     * Tells whether the textures of the images that enter the cache now are smooth.
     *
     * @return {@code true} for smooth textures.
     */
    boolean isSmooth()
    {
        return smooth;
    }

    /**
     * Returns the file to read pixels from once they were dropped.
     *
     * @param key The key of the file that holds them.
     * @return The key, {@code null} if the pixels are kept.
     */
    ResourceKey getFile(ResourceKey key)
    {
        return pixelsDropped ? key : null;
    }

    /**
     * Reads and decodes the image of a key with the decoder of its extension.
     *
     * @param key The resource key.
     * @return The pixels, owned by the caller.
     * @throws ResourceException If the resource is missing or cannot be read.
     * @throws ImageDecodingException If no decoder is registered, or the content is invalid.
     */
    PixelBuffer decode(ResourceKey key)
    {
        return read(key, decoder(key));
    }

    /**
     * Checks that pixels fit the limit of the cache.
     *
     * @param key The resource key of the image, for the message.
     * @param bytes The bytes of the pixels to cache.
     * @param freed The bytes freed at the same time, by an image replaced.
     * @throws IllegalStateException If the pixels would exceed the limit.
     */
    void reserve(ResourceKey key, long bytes, long freed)
    {
        if (bytes > maxBytes - usedBytes + freed)
        {
            throw new IllegalStateException(ERROR_LIMIT
                                            + key
                                            + COLON
                                            + bytes
                                            + ERROR_LIMIT_NEEDED
                                            + usedBytes
                                            + ERROR_LIMIT_USED
                                            + maxBytes
                                            + ERROR_LIMIT_UNIT);
        }
    }

    /**
     * Caches decoded pixels as the decoded image of a key, or shares the image cached meanwhile under that key.
     *
     * @param key The resource key.
     * @param pixels The decoded pixels, taken over without copy.
     * @return A new handle on the image.
     * @throws IllegalStateException If the image would exceed the limit, or if called on another thread than the
     *             owner of the cache.
     */
    Image insert(ResourceKey key, PixelBuffer pixels)
    {
        thread.check();
        final ImageKey imageKey = new ImageKey(key, DECODED);
        final ImageEntry entry = entries.get(imageKey);
        if (entry != null)
        {
            return entry.acquire();
        }
        reserve(key, bytes(pixels.getWidth(), pixels.getHeight()), 0L);
        return store(ImageEntry.create(this,
                                       imageKey,
                                       pixels.getWidth(),
                                       pixels.getHeight(),
                                       pixels.array(),
                                       getFile(key)));
    }

    /**
     * Caches the variant of pixels baked with a color transform.
     *
     * @param imageKey The key and discriminator of the variant.
     * @param pixels A copy of the pixels of the source, transformed in place and taken over without another copy.
     * @param transform The color transform.
     * @return A new handle on the variant.
     * @throws IllegalStateException If the variant would exceed the limit.
     */
    private Image insertBaked(ImageKey imageKey, PixelBuffer pixels, ColorTransform transform)
    {
        reserve(imageKey.key(), bytes(pixels.getWidth(), pixels.getHeight()), 0L);
        final int[] argb = pixels.array();
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] = transform.apply(argb[i]);
        }
        return store(imageKey, pixels.getWidth(), pixels.getHeight(), argb);
    }

    /**
     * Returns the decoder of a key.
     *
     * @param key The resource key.
     * @return The decoder registered for its extension.
     * @throws ImageDecodingException If no decoder is registered.
     */
    private ImageDecoder decoder(ResourceKey key)
    {
        final ImageDecoder decoder = decoders.get(key.getExtension());
        if (decoder == null)
        {
            throw new ImageDecodingException(ERROR_NO_DECODER + key);
        }
        return decoder;
    }

    /**
     * Reads and decodes an image, and closes its stream. Touches no state of the cache, so that a loading worker may
     * run it: the resources and the decoders are thread-safe for reading and decoding.
     *
     * @param key The resource key.
     * @param decoder The decoder of the key.
     * @return The pixels, owned by the caller.
     * @throws ResourceException If the resource is missing or cannot be read.
     * @throws ImageDecodingException If the content is invalid.
     */
    private PixelBuffer read(ResourceKey key, ImageDecoder decoder)
    {
        try (InputStream input = resources.open(key))
        {
            return decoder.decode(input);
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
        catch (final ImageDecodingException exception)
        {
            throw new ImageDecodingException(key + COLON + exception.getMessage(), exception);
        }
    }
}
