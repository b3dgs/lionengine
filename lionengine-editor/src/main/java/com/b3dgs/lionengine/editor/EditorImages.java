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
package com.b3dgs.lionengine.editor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.graphics.imageio.ImageIoDecoder;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The images of the editor (ADR-0469): the one place that gives an image cache its decoders, so that the checks, the
 * imports, the views and the window read the same images. The decoders of the engine read {@code png} and {@code gif},
 * the {@link ImageIoDecoder} reads {@code jpg}, {@code jpeg} and {@code bmp}.
 *
 * @since 11.0.0
 */
public final class EditorImages
{
    /** The extensions the ImageIO decoder reads, which the decoders of the engine do not. */
    private static final String[] IMAGE_IO =
    {
        "jpg", "jpeg", "bmp"
    };

    /**
     * Creates an image cache over the textures of a view.
     *
     * @param resources The resources the images are read from (never {@code null}).
     * @param textures The texture store of the render backend of the view (never {@code null}).
     * @return The image cache, owned by the calling thread (ADR-0055).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static ImageCache createCache(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final ImageIoDecoder decoder = new ImageIoDecoder();
        for (final String extension : IMAGE_IO)
        {
            cache.setDecoder(extension, decoder);
        }
        return cache;
    }

    /**
     * Creates an image cache whose images are read and never drawn: a check, an import, a copy of the pixels.
     *
     * @param resources The resources the images are read from (never {@code null}).
     * @return The image cache, owned by the calling thread (ADR-0055), over textures that hold nothing.
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public static ImageCache createCache(Resources resources)
    {
        return createCache(resources, new HeadlessTextures());
    }

    /**
     * Encodes a picture into a PNG file.
     *
     * @param picture The picture.
     * @return The content of the file.
     * @throws IOException If it cannot be encoded.
     */
    static byte[] encode(PixelBuffer picture) throws IOException
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new PngEncoder().encode(picture, bytes);
        return bytes.toByteArray();
    }

    /**
     * Private constructor.
     */
    private EditorImages()
    {
        throw new UnsupportedOperationException();
    }
}
