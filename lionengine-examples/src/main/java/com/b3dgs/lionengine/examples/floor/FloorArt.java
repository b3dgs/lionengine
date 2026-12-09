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
package com.b3dgs.lionengine.examples.floor;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The images of the perspective floor example and the cache that loads them from the files packaged with the classes
 * (REQ-DOC-001, REQ-RES-002, ADR-0140, ADR-0289).
 *
 * <p>
 * Three PNG files drawn by the script {@code lionengine-examples/src/assets/generate-floor.py}. A class-path provider
 * serves each one under its key, from the folder {@link #ROOT}.
 * </p>
 *
 * @since 11.0.0
 */
public final class FloorArt
{
    /** Folder of the class path the keys are relative to. */
    public static final String ROOT = "com/b3dgs/lionengine/examples";
    /**
     * Floor, 256 by 96 pixels, drawn in perspective for the scales {@code 0.5} and {@code 2}: bands of equal depth,
     * opaque. The low bits of the channels of each pixel hold its column, for the tests.
     */
    public static final ResourceKey FLOOR = new ResourceKey("floor/floor.png");
    /** Clouds, 256 by 96 pixels, drawn in perspective: fully opaque or fully transparent pixels. */
    public static final ResourceKey CLOUDS = new ResourceKey("floor/clouds.png");
    /** Mountains and sky, 256 by 168 pixels, opaque, repeated side by side. */
    public static final ResourceKey MOUNTAINS = new ResourceKey("floor/mountains.png");

    /**
     * Creates the image cache of a game that shows the example: the files of the class path, decoded by the built-in
     * PNG decoder.
     *
     * @param textures The texture store of the render backend (never {@code null}).
     * @return The cache, owned by the caller and by the thread that first uses it.
     */
    public static ImageCache createCache(TextureStore textures)
    {
        return new ImageCache(new Resources(new ClassPathProvider(FloorArt.class.getClassLoader(), ROOT)), textures);
    }

    /**
     * Private constructor.
     */
    private FloorArt()
    {
        throw new UnsupportedOperationException();
    }
}
