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
package com.b3dgs.lionengine.examples.graphics;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.imageio.ImageIoDecoder;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads a PNG image and a BMP image through one image cache, the BMP with the optional ImageIO decoder (REQ-SPRITE-009,
 * REQ-SPRITE-002, REQ-SPR-001).
 *
 * <p>
 * The cache decodes PNG with the built-in decoder. For any other format, the game registers the desktop decoder of the
 * {@code graphics-imageio} module explicitly, one extension at a time, here {@code bmp} and {@code jpg}; nothing is
 * registered by itself (ADR-0020). The decoder takes the pixel limit of the game, here far below the default, so that
 * an oversized file from an untrusted source is refused with an {@code ImageDecodingException} before its pixels are
 * allocated (ADR-0054). The module is desktop only: an Android game registers its own decoder module instead.
 * </p>
 *
 * @since 11.0.0
 */
public final class ImageFormatsExample
{
    /** Key of the PNG image, in the game data. */
    public static final ResourceKey SPRITE = new ResourceKey("sprites/hero.png");
    /** Key of the BMP image, in the game data. */
    public static final ResourceKey BACKGROUND = new ResourceKey("backgrounds/sky.bmp");
    /** Largest pixel count of an image decoded by ImageIO: 4096 by 4096. */
    public static final int MAX_PIXELS = 4096 * 4096;

    /**
     * Private constructor.
     */
    private ImageFormatsExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads {@link #SPRITE} and {@link #BACKGROUND}, then releases them.
     *
     * @param resources The resources holding both images.
     * @param textures The texture store of the render backend.
     * @return The size of the background and its top-left pixel, and the number of cached images while in use.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final ImageIoDecoder decoder = new ImageIoDecoder(MAX_PIXELS);
        cache.setDecoder("bmp", decoder);
        cache.setDecoder("jpg", decoder);

        final Image sprite = cache.load(SPRITE);
        final Image background = cache.load(BACKGROUND);
        final Result result = new Result(background.getWidth(),
                                         background.getHeight(),
                                         background.getPixel(0, 0),
                                         cache.size());
        sprite.release();
        background.release();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param width The width of the background in pixels.
     * @param height The height of the background in pixels.
     * @param topLeft The top-left pixel of the background, packed {@code 0xAARRGGBB}.
     * @param cached The number of cached images while both were in use.
     * @since 11.0.0
     */
    public record Result(int width, int height, int topLeft, int cached)
    {
        // Value type of the example.
    }
}
