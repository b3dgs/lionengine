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

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.imageio.ImageIoDecoder;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The images of {@link DesertRun} on the desktop: packaged with the classes, served by a {@link ClassPathProvider}, the
 * JPEG decoded by the ImageIO decoder (REQ-SPRITE-009, ADR-0105, ADR-0116).
 */
final class DesertFiles
{
    /** Largest pixel count of an image decoded by ImageIO: 1024 by 1024. */
    static final int MAX_PIXELS = 1024 * 1024;

    /** Root of the packaged files in the class path: the folder {@link DesertRun#FOLDER} next to the scene class. */
    private static final String ROOT = DesertRun.class.getPackageName().replace('.', '/') + "/" + DesertRun.FOLDER;

    /**
     * Returns the resources of the example: the files of its folder, packaged with the classes.
     *
     * @return The resources holding {@link DesertRun#BACKDROP} and {@link DesertRun#RUNNER_IMAGE}.
     */
    static Resources createResources()
    {
        return new Resources(new ClassPathProvider(DesertRun.class.getClassLoader(), ROOT));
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
     * Private constructor.
     */
    private DesertFiles()
    {
        throw new UnsupportedOperationException();
    }
}
