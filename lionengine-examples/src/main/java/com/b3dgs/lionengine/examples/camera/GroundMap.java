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
package com.b3dgs.lionengine.examples.camera;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The tile map of {@link CameraExample}: a ground row of 16-pixel tiles at {@code y = 0}, with the scene's handle on
 * its tileset.
 */
final class GroundMap
{
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/ground");
    /** Size of a tile, in pixels. */
    private static final int TILE_SIZE = 16;

    /** The scene's handle on the tileset. */
    private final SheetGroup scene;
    /** The map. */
    private final TileMap map;

    /**
     * Creates the map.
     *
     * @param resources The resources holding the tileset image.
     * @param textures The texture store of the render backend.
     * @param image The key of the tileset image, one tile of 16 by 16 pixels.
     * @param width The width of the map, in tiles.
     * @param height The height of the map, in tiles.
     */
    GroundMap(Resources resources, TextureStore textures, ResourceKey image, int width, int height)
    {
        super();
        scene = new SheetGroup(new ImageCache(resources, textures));
        scene.add(TILES, image, new SheetGrid(TILE_SIZE, TILE_SIZE));
        map = new TileMap(scene, TILES, width, height);
        for (int tx = 0; tx < width; tx++)
        {
            map.set(tx, 0, 0);
        }
    }

    /**
     * Returns the map.
     *
     * @return The map.
     */
    TileMap getMap()
    {
        return map;
    }

    /**
     * Releases the scene's handle and closes the map.
     */
    void close()
    {
        scene.release();
        map.close();
    }
}
