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
package com.b3dgs.lionengine.showcase.bog.app;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Maps;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;

/**
 * The tile counts the game reads its auto-tiling rules with ({@link Game#getTileCounts(Resources, TextureStore)}): the
 * rules of each layer ({@link Maps}) for the tileset of that layer in Mire Crossing, loaded as {@link Maps} loads it,
 * and the rules of the fog ({@link Veil#RULES}) for the grid of its sheets.
 */
final class TileCounts
{
    /**
     * Reads the tile counts.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the tileset images, released before the return.
     * @return The tile counts, by the key of the rules file.
     */
    static Map<ResourceKey, Integer> read(Resources resources, TextureStore textures)
    {
        final Map<ResourceKey, Integer> counts = new HashMap<>();
        final SheetGroup group = new SheetGroup(new ImageCache(resources, textures));
        try
        {
            final TiledLayers loaded = new TiledMapLoader(resources).loadLayers(group, Maps.CROSSING_KEY);
            for (int layer = 0; layer < Maps.RULES.size(); layer++)
            {
                final int tiles = loaded.layers().getMap(Level.NAMES.get(layer)).getTileset().getTileCount();
                counts.put(new ResourceKey(Maps.RULES.get(layer)), Integer.valueOf(tiles));
            }
            loaded.layers().close();
        }
        finally
        {
            group.release();
        }
        counts.put(Veil.RULES, Integer.valueOf(Veil.TILES));
        return counts;
    }

    /**
     * Private constructor.
     */
    private TileCounts()
    {
        throw new UnsupportedOperationException();
    }
}
