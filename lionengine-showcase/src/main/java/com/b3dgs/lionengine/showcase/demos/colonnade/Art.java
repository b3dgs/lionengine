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
package com.b3dgs.lionengine.showcase.demos.colonnade;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The images of the demo, loaded once and released with it (REQ-RES-002, ADR-0304).
 *
 * <p>
 * Eight PNG files drawn by the script {@code lionengine-showcase/src/assets/generate-colonnade-assets.py} at 32 pixels
 * per meter, the scale of the demo at its reference depth. The keys are relative to the folder of the demos.
 * </p>
 */
final class Art
{
    /** Night sky and ground, the size of the frame. */
    static final ResourceKey BACKDROP = new ResourceKey("images/colonnade/backdrop.png");
    /** Far line of mountains, repeated side by side. */
    static final ResourceKey RIDGE = new ResourceKey("images/colonnade/ridge.png");
    /** Near line of mountains, repeated side by side. */
    static final ResourceKey HILLS = new ResourceKey("images/colonnade/hills.png");
    /** Column, 40 by 160 pixels: 1.25 m by 5 m. */
    static final ResourceKey PILLAR = new ResourceKey("images/colonnade/pillar.png");
    /** Gate, 288 by 208 pixels: 9 m by 6.5 m. */
    static final ResourceKey ARCH = new ResourceKey("images/colonnade/arch.png");
    /** Joint of the paving, 224 by 8 pixels: 7 m by 0.25 m. */
    static final ResourceKey SLAB = new ResourceKey("images/colonnade/slab.png");
    /** Cypress, 96 by 160 pixels: 3 m by 5 m. */
    static final ResourceKey TREE = new ResourceKey("images/colonnade/tree.png");
    /** Firefly, 24 by 24 pixels. */
    static final ResourceKey GLOW = new ResourceKey("images/colonnade/glow.png");

    /** The keys, in the order of the images. */
    private static final ResourceKey[] KEYS =
    {
        BACKDROP, RIDGE, HILLS, PILLAR, ARCH, SLAB, TREE, GLOW
    };

    /** The images, in the order of the keys. */
    private final Image[] images = new Image[KEYS.length];

    /**
     * Loads the images.
     *
     * @param cache The image cache of the demo.
     */
    Art(ImageCache cache)
    {
        super();

        for (int i = 0; i < KEYS.length; i++)
        {
            images[i] = cache.load(KEYS[i]);
        }
    }

    /**
     * Returns a loaded image.
     *
     * @param key One of the keys of this class.
     * @return The image.
     * @throws IllegalArgumentException If the key is not one of this class.
     */
    Image get(ResourceKey key)
    {
        for (int i = 0; i < KEYS.length; i++)
        {
            if (KEYS[i].equals(key))
            {
                return images[i];
            }
        }
        throw new IllegalArgumentException("Not an image of the demo: " + key);
    }

    /**
     * Releases the images.
     */
    void release()
    {
        for (final Image image : images)
        {
            image.release();
        }
    }
}
