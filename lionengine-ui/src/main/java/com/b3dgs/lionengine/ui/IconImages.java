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
package com.b3dgs.lionengine.ui;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The images of the icons of a screen, acquired from the image cache when a page opens, or the first time an icon of
 * their key is drawn for an icon set later, and released at the close of the screen (REQ-UI-007, ADR-0276, ADR-0467).
 *
 * <p>
 * The images are found by an indexed search of their keys, so that an icon already acquired allocates nothing.
 * </p>
 */
final class IconImages implements AutoCloseable
{
    /** The image cache of the game. */
    private final ImageCache cache;
    /** The keys of the images acquired, in the order of their acquisition. */
    private final List<ResourceKey> keys = new ArrayList<>();
    /** The images acquired, at the index of their key. */
    private final List<Image> images = new ArrayList<>();

    /**
     * Creates the images of a screen, none acquired.
     *
     * @param cache The image cache of the game.
     */
    IconImages(ImageCache cache)
    {
        super();

        this.cache = cache;
    }

    /**
     * Releases the images acquired. Idempotent.
     */
    @Override
    public void close()
    {
        final int count = images.size();
        for (int i = 0; i < count; i++)
        {
            images.get(i).release();
        }
        images.clear();
        keys.clear();
    }

    /**
     * Returns the image of an icon, acquired from the cache the first time, and checks the rectangle of the icon.
     *
     * @param icon The icon.
     * @return The image.
     * @throws IllegalStateException If the rectangle leaves the image.
     */
    Image acquire(Icon icon)
    {
        final ResourceKey key = icon.key();
        Image image = null;
        final int count = keys.size();
        for (int i = 0; i < count && image == null; i++)
        {
            if (keys.get(i).equals(key))
            {
                image = images.get(i);
            }
        }
        if (image == null)
        {
            image = cache.load(key);
            keys.add(key);
            images.add(image);
        }
        final boolean wide = icon.x() + icon.width() <= image.getWidth();
        if (!wide || icon.y() + icon.height() > image.getHeight())
        {
            throw new IllegalStateException("Icon outside its image " + key + ": " + icon);
        }
        return image;
    }
}
