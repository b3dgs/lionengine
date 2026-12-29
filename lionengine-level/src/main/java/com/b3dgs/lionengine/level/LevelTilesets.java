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
package com.b3dgs.lionengine.level;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The tileset files of the tile layers of one level (ADR-0381): each read once, without its image, the cell sizes of
 * the tilesets of a level of square cells checked to be one, and the cells of a layer checked against its tileset.
 *
 * <p>
 * Used by one reading of a level or one creation of its maps, on one thread; not shared.
 * </p>
 */
final class LevelTilesets
{
    /** Error start: a tile outside its tileset. */
    static final String ERROR_TILE = "Tile ";
    /** Error start: a diagonal flip of tiles that are not square. */
    static final String ERROR_DIAGONAL = "Diagonal flip of tiles that are not square at tx ";
    /** Error start: a tileset of another cell size than the other tilesets of the level. */
    static final String ERROR_CELL_SIZE = "Tileset of cells of ";
    /** Error part: the column of a cell. */
    private static final String AT = " at tx ";
    /** Error part: the tileset of a cell. */
    private static final String TILESET = ": tileset ";
    /** Error part: the separator of a width and a height. */
    private static final String TIMES = " x ";
    /** Error part: the unit of a cell size. */
    private static final String PIXELS = " pixels";

    /**
     * Checks a cell against the tileset of its layer.
     *
     * @param tile The tile of the cell, {@link TileMap#EMPTY} for an empty cell.
     * @param orientation The orientation of the tile.
     * @param tx The column of the cell, for the message.
     * @param key The key of the tileset, for the message.
     * @param tileset The tileset.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset, or the tile is flipped on its diagonal
     *             while the tiles of the tileset are not square; the message names the column and the tileset.
     */
    static void checkCell(int tile, int orientation, int tx, ResourceKey key, TilesetDefinition tileset)
    {
        if (tile != TileMap.EMPTY)
        {
            final int count = tileset.getTileCount();
            if (tile >= count)
            {
                throw new IllegalArgumentException(ERROR_TILE + tile + AT + tx + " outside the tileset " + key
                                                   + " of " + count + " tiles");
            }
            final SheetGrid grid = tileset.getGrid();
            if (TileOrientation.isDiagonal(orientation) && grid.cellWidth() != grid.cellHeight())
            {
                throw new IllegalArgumentException(ERROR_DIAGONAL + tx + TILESET + key + " of cells of "
                                                   + size(grid) + PIXELS);
            }
        }
    }

    /**
     * Checks the packed cells of a row against the tileset of its layer.
     *
     * @param cells The packed cells of the layer.
     * @param offset The index of the first cell of the row.
     * @param width The number of cells of the row.
     * @param key The key of the tileset, for the message.
     * @param tileset The tileset.
     * @throws IllegalArgumentException At the first cell refused by {@link #checkCell(int, int, int, ResourceKey,
     *             TilesetDefinition)}.
     */
    static void checkRow(int[] cells, int offset, int width, ResourceKey key, TilesetDefinition tileset)
    {
        for (int tx = 0; tx < width; tx++)
        {
            final int cell = cells[offset + tx];
            checkCell(TileRows.tileOf(cell), TileRows.orientationOf(cell), tx, key, tileset);
        }
    }

    /**
     * Returns the size of a cell as a message shows it.
     *
     * @param grid The grid.
     * @return The width and the height of a cell.
     */
    private static String size(SheetGrid grid)
    {
        return grid.cellWidth() + TIMES + grid.cellHeight();
    }

    /** The loader of the tileset files. */
    private final TilesetLoader loader;
    /** The tilesets read, by key. */
    private final Map<ResourceKey, TilesetDefinition> read = new HashMap<>();
    /** The key of the first tileset read, which gives the cell size of the level; {@code null} before. */
    private ResourceKey first;
    /** The grid of the first tileset read; {@code null} before. */
    private SheetGrid cell;
    /** {@code true} if the tilesets may have cells of any size. */
    private boolean anySize;

    /**
     * Creates the tilesets of a level.
     *
     * @param loader The loader of the tileset files.
     */
    LevelTilesets(TilesetLoader loader)
    {
        this.loader = loader;
    }

    /**
     * Lets the next tilesets have cells of any size: those of a level whose grid gives the size of its cells.
     */
    void allowSizes()
    {
        anySize = true;
    }

    /**
     * Returns the tileset of a key, read at the first call, its cell size checked against the first tileset read
     * unless any size is allowed.
     *
     * @param key The key of the tileset file.
     * @return The tileset.
     * @throws IllegalArgumentException If its cells have another size than those of the first tileset read; the
     *             message names both.
     * @throws DefinitionException If the file or its rules file is not valid.
     * @throws ResourceException If the file or its rules file is missing or cannot be read.
     */
    TilesetDefinition get(ResourceKey key)
    {
        TilesetDefinition tileset = read.get(key);
        if (tileset == null)
        {
            tileset = loader.read(key);
            final SheetGrid grid = tileset.getGrid();
            if (cell == null)
            {
                first = key;
                cell = grid;
            }
            else if (!anySize && (grid.cellWidth() != cell.cellWidth() || grid.cellHeight() != cell.cellHeight()))
            {
                throw new IllegalArgumentException(ERROR_CELL_SIZE + size(grid) + PIXELS + TILESET + key
                                                   + ", another size than the cells of " + size(cell) + PIXELS
                                                   + " of the tileset " + first + " of the level");
            }
            read.put(key, tileset);
        }
        return tileset;
    }
}
