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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemCatalogLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * What the rules read, loaded once with the assets: the tile map of each landscape, created empty over its tileset and
 * written again by each match, and the catalog of the crops.
 *
 * <p>
 * The tile maps ask their sheet group, which serves only the thread that loaded it (ADR-0018, ADR-0055): they are all
 * created here, on that thread, and closed with the assets. Two matches running at the same time need two of these.
 * </p>
 *
 * @since 11.0.0
 */
public final class RidgeData
{
    /** The catalog of the crops. */
    public static final ResourceKey CROPS = new ResourceKey("items/crops.json");

    /** The ground of each landscape. */
    private final Ground[] grounds = new Ground[Landscape.COUNT];
    /** The catalog. */
    private final ItemCatalog catalog;
    /** The crops of the catalog. */
    private final CropTable cropTable;

    /**
     * Loads the data.
     *
     * @param resources The resources of the game.
     * @param group The sheet group the tilesets join.
     */
    public RidgeData(Resources resources, SheetGroup group)
    {
        super();

        final TilesetLoader loader = new TilesetLoader(resources);
        for (final Landscape landscape : Landscape.values())
        {
            final ResourceKey key = landscape.getTileset();
            loader.load(group, key);
            final TileMap map = new TileMap(group, key, Tuning.COLUMNS, Tuning.ROWS);
            loader.load(group, key).apply(map.getTileset());
            map.setPlacement(0.0, 0.0, Tuning.TILE);
            grounds[landscape.ordinal()] = new Ground(map);
        }
        catalog = new ItemCatalogLoader(resources).load(CROPS);
        cropTable = new CropTable(catalog);
    }

    /**
     * Returns the ground of a landscape.
     *
     * @param landscape The landscape.
     * @return The ground, as the last match left it.
     */
    Ground getGround(Landscape landscape)
    {
        return grounds[landscape.ordinal()];
    }

    /**
     * Returns the tile map of a landscape, to prepare its drawing.
     *
     * @param landscape The landscape.
     * @return The map, owned by the data.
     */
    public TileMap getMap(Landscape landscape)
    {
        return grounds[landscape.ordinal()].getMap();
    }

    /**
     * Returns the numbers of the crops.
     *
     * @return The crops.
     */
    public CropTable getCrops()
    {
        return cropTable;
    }

    /**
     * Returns the catalog of the crops, with their icons.
     *
     * @return The catalog.
     */
    public ItemCatalog getCatalog()
    {
        return catalog;
    }

    /**
     * Closes the tile maps.
     */
    public void close()
    {
        for (final Ground ground : grounds)
        {
            ground.getMap().close();
        }
    }
}
