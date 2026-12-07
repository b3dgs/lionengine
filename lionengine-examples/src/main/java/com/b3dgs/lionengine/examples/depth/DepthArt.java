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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The images of the depth examples and the cache that loads them from the files packaged with the classes
 * (REQ-DOC-001, REQ-RES-002, ADR-0140, ADR-0254).
 *
 * <p>
 * Five PNG files drawn by the script {@code lionengine-examples/src/assets/generate-depth.py}, at 16 pixels per meter:
 * the scale of the examples at their reference depth. A class-path provider serves each one under its key, from the
 * folder {@link #ROOT}.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthArt
{
    /** Folder of the class path the keys are relative to. */
    public static final String ROOT = "com/b3dgs/lionengine/examples";
    /** Pillar, 16 by 48 pixels: 1 m by 3 m at the reference depth. */
    public static final ResourceKey PILLAR = DepthSceneExample.PILLAR;
    /** Mountains, 160 by 60 pixels, repeated side by side. */
    public static final ResourceKey MOUNTAINS = DepthSceneExample.MOUNTAINS;
    /** Door, 48 by 64 pixels: 3 m by 4 m at the reference depth. */
    public static final ResourceKey DOOR = new ResourceKey("depth/door.png");
    /** Asteroid, 32 by 32 pixels: 2 m across at the reference depth. */
    public static final ResourceKey ASTEROID = new ResourceKey("depth/asteroid.png");
    /** Star, 8 by 8 pixels. */
    public static final ResourceKey STAR = new ResourceKey("depth/star.png");

    /**
     * Creates the image cache of a game that shows the examples: the files of the class path, decoded by the built-in
     * PNG decoder.
     *
     * @param textures The texture store of the render backend (never {@code null}).
     * @return The cache, owned by the caller and by the thread that first uses it.
     */
    public static ImageCache createCache(TextureStore textures)
    {
        return new ImageCache(new Resources(new ClassPathProvider(DepthArt.class.getClassLoader(), ROOT)), textures);
    }

    /**
     * Private constructor.
     */
    private DepthArt()
    {
        throw new UnsupportedOperationException();
    }
}
