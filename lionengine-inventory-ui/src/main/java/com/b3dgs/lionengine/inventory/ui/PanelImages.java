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
package com.b3dgs.lionengine.inventory.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The images of a panel, acquired from the cache when the panel is created and released when it is closed: the
 * background, the cell images of the grid areas and the icons of the item definitions, each key acquired once
 * (REQ-INV-012, ADR-0171 decision 4, ADR-0177).
 */
final class PanelImages
{
    /** The images by resource key. */
    private final Map<String, Image> images = new HashMap<>();
    /** The images in the order of their acquisition, released in that order. */
    private final List<Image> acquired = new ArrayList<>();

    /**
     * Acquires the images of a panel; on a failure, releases those already acquired before the exception propagates.
     *
     * @param cache The image cache.
     * @param layout The layout, giving the background and the cell images.
     * @param definitions The item definitions, giving the icons.
     * @throws IllegalArgumentException If an image key is not a valid resource key.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     * @throws IllegalStateException If an image would exceed the limit of the cache, or if called on another thread
     *             than the owner of the cache.
     */
    PanelImages(ImageCache cache, PanelLayout layout, List<ItemDefinition> definitions)
    {
        super();

        boolean complete = false;
        try
        {
            if (layout.hasBackground())
            {
                acquire(cache, layout.background());
            }
            final List<GridArea> grids = layout.grids();
            final int gridCount = grids.size();
            for (int i = 0; i < gridCount; i++)
            {
                final GridArea grid = grids.get(i);
                if (grid.hasCell())
                {
                    acquire(cache, grid.cell());
                }
            }
            final int count = definitions.size();
            for (int i = 0; i < count; i++)
            {
                acquire(cache, definitions.get(i).getIcon());
            }
            complete = true;
        }
        finally
        {
            if (!complete)
            {
                release();
            }
        }
    }

    /**
     * Acquires the image of a key, unless it is already acquired.
     *
     * @param cache The image cache.
     * @param key The resource key of the image.
     */
    private void acquire(ImageCache cache, String key)
    {
        images.computeIfAbsent(key, k ->
        {
            final Image image = cache.load(new ResourceKey(k));
            acquired.add(image);
            return image;
        });
    }

    /**
     * Returns the image of a key. Allocates nothing.
     *
     * @param key The resource key of the image.
     * @return The image, {@code null} if the panel did not acquire it.
     */
    Image get(String key)
    {
        return images.get(key);
    }

    /**
     * Releases every image acquired, in the order of their acquisition.
     */
    void release()
    {
        final int count = acquired.size();
        for (int i = 0; i < count; i++)
        {
            acquired.get(i).release();
        }
        acquired.clear();
        images.clear();
    }
}
