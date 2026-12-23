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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * One acquisition of an image held by an {@link ImageCache}: read access to its immutable pixels and its texture, and
 * the release of that acquisition (ADR-0005, ADR-0007, ADR-0019, ADR-0026, REQ-SPRITE-002, REQ-RES-004).
 *
 * <p>
 * Every acquisition returns a new handle, and every handle of one image shares the same pixels and the same texture:
 * the image is decoded once. The code that acquired a handle releases it, normally the scene on exit; the image leaves
 * the cache, and its texture is released, when its last handle is released. Releasing a handle is idempotent: a
 * second release has no effect and does not throw. Once released, a handle gives only its key and its discriminator.
 * </p>
 *
 * <p>
 * The pixels are packed {@code 0xAARRGGBB}, row-major from the top-left, with straight alpha (ADR-0033), and never
 * change: a game that needs modified pixels takes a copy with {@link #copyToBuffer()} and adds it to the cache under
 * a discriminator ({@link ImageCache#add(ResourceKey, String, PixelBuffer)}). Only a development reload
 * ({@link ImageCache#reload(ResourceKey)}) gives a decoded image new pixels, a new size and a new texture, in new
 * arrays: pixels already copied or read keep their values.
 * </p>
 *
 * <p>
 * A packed image ({@link ImageCache#pack(java.util.List)}, ADR-0228) is a region of the texture of an atlas page: its
 * size and pixels are its own, its texture is the one of the page and its source rectangle in a render command starts
 * at {@link #getTextureX()} and {@link #getTextureY()}, which are {@code 0} for an image with its own texture. Code
 * that draws an image without a {@link Sprite} calls {@link #draw(CommandBuffer)} or
 * {@link #draw(CommandBuffer, int, int, int, int)}, which add them (ADR-0461); the two getters are for tools and for
 * what reads the texture itself.
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018); {@link #release()} and {@link #prepare()} throw an
 * {@link IllegalStateException} on another thread than the owner of the cache (ADR-0055).
 * </p>
 *
 * @since 11.0.0
 */
public final class Image
{
    /** Error message of a released handle. */
    private static final String ERROR_RELEASED = "Image released: ";
    /** Name of the render commands, for the messages. */
    private static final String NAME_COMMANDS = "Commands";
    /** Separator of the values in the messages. */
    private static final String SEPARATOR = ", ";

    /**
     * Tells whether a range of pixels is not empty and lies inside an axis of the image.
     *
     * @param start The first pixel.
     * @param length The number of pixels.
     * @param size The size of the image along the axis, in pixels.
     * @return {@code true} if it does.
     */
    private static boolean isInside(int start, int length, int size)
    {
        return start >= 0 && length > 0 && length <= size - start;
    }

    /** The shared image. */
    private final ImageEntry entry;
    /** {@code true} once released. */
    private boolean released;

    /**
     * Creates a handle, for {@link ImageEntry} only.
     *
     * @param entry The shared image, whose reference count includes this handle.
     */
    Image(ImageEntry entry)
    {
        super();

        this.entry = entry;
    }

    /**
     * Returns the resource key of the image.
     *
     * @return The resource key, also after the release.
     */
    public ResourceKey getKey()
    {
        return entry.getKey().key();
    }

    /**
     * Returns the discriminator of the image.
     *
     * @return The discriminator: {@link ImageCache#DECODED} for the image decoded from its resource, otherwise the one
     *         given to {@link ImageCache#add(ResourceKey, String, PixelBuffer)}; also after the release.
     */
    public String getDiscriminator()
    {
        return entry.getKey().discriminator();
    }

    /**
     * Returns the width.
     *
     * @return The width in pixels.
     * @throws IllegalStateException If the handle is released.
     */
    public int getWidth()
    {
        checkAlive();
        return entry.getWidth();
    }

    /**
     * Returns the height.
     *
     * @return The height in pixels.
     * @throws IllegalStateException If the handle is released.
     */
    public int getHeight()
    {
        checkAlive();
        return entry.getHeight();
    }

    /**
     * Returns a pixel.
     *
     * @param x The column, from {@code 0} at the left.
     * @param y The row, from {@code 0} at the top.
     * @return The pixel, packed {@code 0xAARRGGBB} with straight alpha.
     * @throws IllegalStateException If the handle is released.
     * @throws IndexOutOfBoundsException If the pixel is outside the image.
     */
    public int getPixel(int x, int y)
    {
        checkAlive();
        return entry.getPixel(x, y);
    }

    /**
     * Copies the pixels into a new buffer, which the caller owns and may modify; the image does not change.
     *
     * @return The new buffer.
     * @throws IllegalStateException If the handle is released.
     */
    public PixelBuffer copyToBuffer()
    {
        checkAlive();
        return entry.copyToBuffer();
    }

    /**
     * Returns the texture of the image, to draw it with render commands: its own texture, or the texture of its atlas
     * page for a packed image, where the image starts at {@link #getTextureX()} and {@link #getTextureY()}.
     *
     * @return The texture handle of the render backend, shared by every handle of the image and released with the
     *         image (with the last image of its page for a packed image).
     * @throws IllegalStateException If the handle is released.
     */
    public int getTexture()
    {
        checkAlive();
        return entry.getTexture();
    }

    /**
     * Returns the left edge of the image in its texture: the left edge of its source rectangle in a render command.
     *
     * @return The left edge in pixels of the texture, {@code 0} for an image with its own texture, the place of the
     *         image in its page for an image packed by {@link ImageCache#pack(java.util.List)} (ADR-0228); it never
     *         changes while the image is cached.
     * @throws IllegalStateException If the handle is released.
     */
    public int getTextureX()
    {
        checkAlive();
        return entry.getTextureX();
    }

    /**
     * Returns the top edge of the image in its texture: the top edge of its source rectangle in a render command.
     *
     * @return The top edge in pixels of the texture, {@code 0} for an image with its own texture, the place of the
     *         image in its page for an image packed by {@link ImageCache#pack(java.util.List)} (ADR-0228); it never
     *         changes while the image is cached.
     * @throws IllegalStateException If the handle is released.
     */
    public int getTextureY()
    {
        checkAlive();
        return entry.getTextureY();
    }

    /**
     * Adds a render entry drawing the whole image from its texture, packed or not, with the default values of an
     * entry: at the position {@code (0, 0)}, unscaled, opaque, in the layer {@code 0}. Allocates nothing.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @return The commands given, to set the other fields of the entry.
     * @throws IllegalArgumentException If the commands are {@code null}.
     * @throws IllegalStateException If the handle is released; nothing is added then.
     */
    public CommandBuffer draw(CommandBuffer commands)
    {
        checkAlive();
        Checks.notNull(commands, NAME_COMMANDS);
        return commands.add(entry.getTexture(),
                            entry.getTextureX(),
                            entry.getTextureY(),
                            entry.getWidth(),
                            entry.getHeight());
    }

    /**
     * Adds a render entry drawing a rectangle of the image from its texture, packed or not, with the default values of
     * an entry: at the position {@code (0, 0)}, unscaled, opaque, in the layer {@code 0}. Allocates nothing.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param x The left edge of the rectangle, in pixels of the image, from {@code 0}.
     * @param y The top edge of the rectangle, in pixels of the image, from {@code 0}.
     * @param width The width of the rectangle, in pixels (positive).
     * @param height The height of the rectangle, in pixels (positive).
     * @return The commands given, to set the other fields of the entry.
     * @throws IllegalArgumentException If the commands are {@code null}, or the rectangle is empty or not inside the
     *             image; nothing is added then.
     * @throws IllegalStateException If the handle is released; nothing is added then.
     */
    public CommandBuffer draw(CommandBuffer commands, int x, int y, int width, int height)
    {
        checkAlive();
        Checks.notNull(commands, NAME_COMMANDS);
        if (!isInside(x, width, entry.getWidth()) || !isInside(y, height, entry.getHeight()))
        {
            throw new IllegalArgumentException("Rectangle outside the image "
                                               + getKey()
                                               + ": "
                                               + x
                                               + SEPARATOR
                                               + y
                                               + SEPARATOR
                                               + width
                                               + SEPARATOR
                                               + height);
        }
        return commands.add(entry.getTexture(), entry.getTextureX() + x, entry.getTextureY() + y, width, height);
    }

    /**
     * Uploads the texture ahead of its first use, to avoid a hitch at the first frame that draws it (ADR-0026).
     *
     * @throws IllegalStateException If the handle is released, or if called on another thread than the owner of the
     *             cache.
     */
    public void prepare()
    {
        checkAlive();
        entry.prepare();
    }

    /**
     * Tells whether the handle is released.
     *
     * @return {@code true} once {@link #release()} was called.
     */
    public boolean isReleased()
    {
        return released;
    }

    /**
     * Releases this acquisition. Idempotent: a second call has no effect. The last release of an image removes it from
     * the cache and releases its texture.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache; the handle stays
     *             acquired then.
     */
    public void release()
    {
        if (!released)
        {
            entry.release();
            released = true;
        }
    }

    /**
     * Tells whether the image belongs to a cache, for the bake.
     *
     * @param cache The cache.
     * @return {@code true} if the image is held by this cache.
     */
    boolean belongsTo(ImageCache cache)
    {
        return entry.belongsTo(cache);
    }

    /**
     * Returns the cached image this handle acquired, for the package.
     *
     * @return The entry of the cache.
     */
    ImageEntry getEntry()
    {
        return entry;
    }

    /**
     * Tells whether the image is a region of an atlas page, for the package.
     *
     * @return {@code true} for a packed image, also after the release.
     */
    boolean isPacked()
    {
        return entry.isPacked();
    }

    /**
     * Checks that the handle is not released.
     *
     * @throws IllegalStateException If the handle is released.
     */
    private void checkAlive()
    {
        if (released)
        {
            throw new IllegalStateException(ERROR_RELEASED + getKey());
        }
    }
}
