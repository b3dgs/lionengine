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

import java.io.IOException;
import java.io.InputStream;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.imageio.ImageIoDecoder;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * The images of {@link DesertRun} on the desktop: packaged with the classes, served by a {@link StreamProvider}, the
 * JPEG decoded by the ImageIO decoder (REQ-SPRITE-009, ADR-0105, ADR-0116).
 */
final class DesertFiles
{
    /** Largest pixel count of an image decoded by ImageIO: 1024 by 1024. */
    static final int MAX_PIXELS = 1024 * 1024;

    /** Separator of the folder and the key in a class-path name. */
    private static final String SEPARATOR = "/";
    /** Error message of a file that is not packaged. */
    private static final String ERROR_MISSING = "Packaged file not found: ";

    /**
     * Returns the resources of the example: its two images, packaged with the classes.
     *
     * @return The resources holding {@link DesertRun#BACKDROP} and {@link DesertRun#RUNNER_IMAGE}.
     */
    static Resources createResources()
    {
        final StreamProvider files = new StreamProvider();
        for (final ResourceKey key : new ResourceKey[]
        {
            DesertRun.BACKDROP, DesertRun.RUNNER_IMAGE
        })
        {
            files.register(key, () -> open(key));
        }
        return new Resources(files);
    }

    /**
     * Creates the image cache of the example, with the ImageIO decoder registered for {@code jpg}.
     *
     * @param textures The texture store of the render backend.
     * @return The image cache.
     */
    static ImageCache createCache(TextureStore textures)
    {
        final ImageCache cache = new ImageCache(createResources(), textures);
        cache.setDecoder("jpg", new ImageIoDecoder(MAX_PIXELS));
        return cache;
    }

    /**
     * Opens a packaged image; package-private for the test of a missing file.
     *
     * @param key The key of the image, its path in the folder {@link DesertRun#FOLDER}.
     * @return The stream, owned by the caller.
     * @throws IOException If the image is not packaged.
     */
    static InputStream open(ResourceKey key) throws IOException
    {
        final InputStream stream = DesertRun.class.getResourceAsStream(DesertRun.FOLDER + SEPARATOR + key.path());
        if (stream == null)
        {
            throw new IOException(ERROR_MISSING + key.path());
        }
        return stream;
    }

    /**
     * Private constructor.
     */
    private DesertFiles()
    {
        throw new UnsupportedOperationException();
    }
}
