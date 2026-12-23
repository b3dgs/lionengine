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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemCatalogLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The level, the layers of the random hollows and the catalog of the items, loaded headless as the game loads them, for
 * the tests of the rules; and what tells the tile a cell of a map draws.
 */
public final class Fixtures implements AutoCloseable
{
    /** Width of the view of the game, in pixels, as the application sets it. */
    public static final int WIDTH = 640;
    /** Height of the view of the game, in pixels, as the application sets it. */
    public static final int HEIGHT = 360;
    /** Catalog of the items. */
    private static final ResourceKey ITEMS = new ResourceKey("inventory/items.json");

    /**
     * Returns the first cell of a tile in a map, row by row from the bottom.
     *
     * @param map The map.
     * @param tile The tile.
     * @return The column and the row, {@code null} if no cell holds the tile.
     */
    public static int[] find(TileMap map, int tile)
    {
        for (int y = 0; y < map.getHeight(); y++)
        {
            for (int x = 0; x < map.getWidth(); x++)
            {
                if (!map.isEmpty(x, y) && map.get(x, y) == tile)
                {
                    return new int[]
                    {
                        x, y
                    };
                }
            }
        }
        return null;
    }

    /**
     * Renders the view of one cell of a map and returns the index of the entry of that cell: drawn at the top-left
     * corner of the view when upright, at its center when oriented.
     *
     * @param commands The command buffer, empty.
     * @param map The map.
     * @param x The column.
     * @param y The row.
     * @return The entry of the cell, {@code -1} if none.
     */
    static int render(CommandBuffer commands, TileMap map, int x, int y)
    {
        final int size = map.getTileWidth();
        map.render(commands, x * size, y * size, size, size);
        final float half = size / 2.0F;
        final RenderCommand command = new RenderCommand();
        for (int entry = 0; entry < commands.size(); entry++)
        {
            commands.readEntry(entry, command);
            final float left = command.getX();
            final float top = command.getY();
            final boolean corner = Float.compare(left, 0.0F) == 0 && Float.compare(top, 0.0F) == 0;
            final boolean center = Float.compare(left, half) == 0 && Float.compare(top, half) == 0;
            if (corner || center)
            {
                return entry;
            }
        }
        return -1;
    }

    /**
     * Returns the tile drawn by a cell of a map: the frame its animation reached, for an animated tile.
     *
     * @param map The map.
     * @param x The column.
     * @param y The row.
     * @return The tile whose cell of the sheet is the source of the entry of the cell, {@code -1} if none.
     */
    public static int drawn(TileMap map, int x, int y)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, WIDTH);
        final int entry = render(commands, map, x, y);
        final SpriteSheet sheet = map.getTileset().getSheet();
        final RenderCommand command = new RenderCommand();
        for (int tile = 0; entry >= 0 && tile < sheet.getCellCount(); tile++)
        {
            commands.readEntry(entry, command);
            final boolean column = sheet.getCellX(tile) == command.getSourceX();
            if (column && sheet.getCellY(tile) == command.getSourceY())
            {
                return tile;
            }
        }
        return -1;
    }

    /** The sheets, which hold the tileset. */
    private final SheetGroup group;
    /** The level. */
    private final Level level;
    /** The layers the random hollows are drawn in. */
    private final List<TileMap> wilds;
    /** The catalog of the items. */
    private final ItemCatalog catalog;

    /**
     * Loads the level, the layers and the catalog.
     */
    Fixtures()
    {
        super();
        final Resources resources = PackagedResources.create(Level.class);
        group = new SheetGroup(new ImageCache(resources, new RecordingBackend().getTextureStore()));
        level = Level.load(resources, group);
        wilds = Wilds.layers(group, level.getThings().getTileset());
        catalog = new ItemCatalogLoader(resources).load(ITEMS);
    }

    /**
     * Returns the level.
     *
     * @return The level.
     */
    Level getLevel()
    {
        return level;
    }

    /**
     * Makes a random hollow, drawn over the one made before.
     *
     * @param seed The seed.
     * @return The random level, the drawn level if none could be made, as in the game.
     */
    Level createWilds(long seed)
    {
        final Level created = Wilds.create(wilds, seed);
        return created == null ? level : created;
    }

    /**
     * Returns the catalog of the items.
     *
     * @return The catalog.
     */
    ItemCatalog getCatalog()
    {
        return catalog;
    }

    @Override
    public void close()
    {
        for (final TileMap map : wilds)
        {
            map.close();
        }
        level.close();
        group.release();
    }
}
