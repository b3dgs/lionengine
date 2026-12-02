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
package com.b3dgs.lionengine.tilemap;

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Reference {@link TileMapLoader} of the loader suite, reading the in-memory test format through {@link Resources}
 * (REQ-MAP-004, ADR-0045, ADR-0088).
 *
 * <p>
 * The format is UTF-8 text, one item per line, values separated by one space:
 * </p>
 *
 * <pre>
 * lionengine.test.map
 * tileset tiles.png 16 16 3 6
 * size 4 2
 * 0 1 . 5
 * . . 2 .
 * </pre>
 *
 * <p>
 * The first line names the format. The {@code tileset} line gives the image path relative to the folder of the map,
 * the tile width and height in pixels, the columns of the image and the number of tiles. The {@code size} line gives
 * the width and height in tiles. Then come the rows of the map from the top row, each with one value per column:
 * {@code .} for {@link TileMap#EMPTY} or a tile index from {@code 0}. The tileset id is the key of the map. Any other
 * content is a {@link DefinitionException} located at its line and column.
 * </p>
 *
 * @since 11.0.0
 */
public final class MemoryTileMapLoader implements TileMapLoader
{
    /** First line of the format. */
    public static final String FORMAT = "lionengine.test.map";
    /** Prefix of the tileset line. */
    public static final String TILESET = "tileset";
    /** Prefix of the size line. */
    public static final String SIZE = "size";
    /** Value of an empty cell. */
    public static final String EMPTY = ".";

    /** Separator of the values. */
    private static final String SPACE = " ";
    /** Values of the tileset line. */
    private static final int TILESET_VALUES = 6;
    /** Values of the size line. */
    private static final int SIZE_VALUES = 3;
    /** Index of the tile height in the tileset line. */
    private static final int TILE_HEIGHT = 3;
    /** Index of the columns in the tileset line. */
    private static final int COLUMNS = 4;
    /** Index of the tile count in the tileset line. */
    private static final int COUNT = 5;
    /** Lines before the rows. */
    private static final int HEADER = 3;
    /** Largest size of a file in bytes. */
    private static final long MAX_SIZE = 1L << 20;

    /** The resources of the maps. */
    private final Resources resources;

    /**
     * Creates the loader.
     *
     * @param resources The resources the maps are read from.
     */
    public MemoryTileMapLoader(Resources resources)
    {
        super();

        this.resources = resources;
    }

    /**
     * Creates the error of a value.
     *
     * @param key The map key.
     * @param line The line, from {@code 0}.
     * @param message The message.
     * @return The error.
     */
    private static DefinitionException error(ResourceKey key, int line, String message)
    {
        return new DefinitionException(message, key.path(), line + 1, 1, null);
    }

    /**
     * Parses a positive integer.
     *
     * @param key The map key.
     * @param line The line, from {@code 0}.
     * @param value The text.
     * @return The value.
     * @throws DefinitionException If the text is not a positive integer.
     */
    private static int positive(ResourceKey key, int line, String value)
    {
        final int result = parse(key, line, value);
        if (result < 1)
        {
            throw error(key, line, "Not positive: " + value);
        }
        return result;
    }

    /**
     * Parses an integer.
     *
     * @param key The map key.
     * @param line The line, from {@code 0}.
     * @param value The text.
     * @return The value.
     * @throws DefinitionException If the text is not an integer.
     */
    private static int parse(ResourceKey key, int line, String value)
    {
        try
        {
            return Integer.parseInt(value);
        }
        catch (final NumberFormatException exception)
        {
            final DefinitionException error = error(key, line, "Not an integer: " + value);
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Splits a line and checks its prefix and number of values.
     *
     * @param key The map key.
     * @param lines The lines.
     * @param line The line, from {@code 0}.
     * @param prefix The expected first value.
     * @param count The expected number of values.
     * @return The values.
     * @throws DefinitionException If the line does not match.
     */
    private static String[] split(ResourceKey key, String[] lines, int line, String prefix, int count)
    {
        final String[] values = lines[line].split(SPACE, -1);
        if (values.length != count || !prefix.equals(values[0]))
        {
            throw error(key, line, "Expected " + prefix + " with " + (count - 1) + " values: " + lines[line]);
        }
        return values;
    }

    @Override
    public TileMap load(SheetGroup group, ResourceKey key)
    {
        TiledMapLoader.checkNotNull(group, "Group");
        TiledMapLoader.checkNotNull(key, "Key");
        TiledMapLoader.checkUsable(group);
        final String text = new String(ResourcePaths.read(resources, key, MAX_SIZE), StandardCharsets.UTF_8);
        final String[] lines = text.split("\n", -1);
        if (lines.length < HEADER || !FORMAT.equals(lines[0]))
        {
            throw error(key, 0, "Not a test map");
        }
        final String[] tileset = split(key, lines, 1, TILESET, TILESET_VALUES);
        final String[] size = split(key, lines, 2, SIZE, SIZE_VALUES);
        final int width = positive(key, 2, size[1]);
        final int height = positive(key, 2, size[2]);
        final int count = positive(key, 1, tileset[COUNT]);
        final int[] cells = readCells(key, lines, width, height, count);

        final ResourceKey image;
        try
        {
            image = ResourcePaths.resolve(key, tileset[1]);
        }
        catch (final IllegalArgumentException exception)
        {
            throw error(key, 1, exception.getMessage());
        }
        final int columns = positive(key, 1, tileset[COLUMNS]);
        final SheetGrid grid = new SheetGrid(positive(key, 1, tileset[2]),
                                             positive(key, 1, tileset[TILE_HEIGHT]),
                                             columns,
                                             (count + columns - 1) / columns,
                                             0,
                                             0);
        addSheet(group, key, image, grid, count);
        final TileMap map = new TileMap(group, key, width, height);
        System.arraycopy(cells, 0, map.getCells(), 0, cells.length);
        return map;
    }

    /**
     * Reads the rows of the map.
     *
     * @param key The map key.
     * @param lines The lines.
     * @param width The width in tiles.
     * @param height The height in tiles.
     * @param count The number of tiles.
     * @return The cells from the bottom row.
     * @throws DefinitionException If a row or a value is not valid.
     */
    private static int[] readCells(ResourceKey key, String[] lines, int width, int height, int count)
    {
        final int rows = lines.length - HEADER;
        if (rows != height && !(rows == height + 1 && lines[lines.length - 1].isEmpty()))
        {
            throw error(key, lines.length - 1, "Expected " + height + " rows");
        }
        final int[] cells = new int[width * height];
        for (int row = 0; row < height; row++)
        {
            final int line = HEADER + row;
            final String[] values = lines[line].split(SPACE, -1);
            if (values.length != width)
            {
                throw error(key, line, "Expected " + width + " values: " + lines[line]);
            }
            for (int tx = 0; tx < width; tx++)
            {
                cells[(height - 1 - row) * width + tx] = readTile(key, line, values[tx], count);
            }
        }
        return cells;
    }

    /**
     * Reads a tile.
     *
     * @param key The map key.
     * @param line The line.
     * @param value The text.
     * @param count The number of tiles.
     * @return The tile or {@link TileMap#EMPTY}.
     * @throws DefinitionException If the tile is not valid.
     */
    private static int readTile(ResourceKey key, int line, String value, int count)
    {
        if (EMPTY.equals(value))
        {
            return TileMap.EMPTY;
        }
        final int tile = parse(key, line, value);
        if (tile < 0 || tile >= count)
        {
            throw error(key, line, "Tile outside the tileset: " + value);
        }
        return tile;
    }

    /**
     * Adds the tileset sheet to the group, or checks the one already there.
     *
     * @param group The group.
     * @param key The map key, the sheet id.
     * @param image The image key.
     * @param grid The grid.
     * @param count The number of tiles.
     * @throws DefinitionException If the grid does not fit the image or the sheet of the group differs.
     */
    private static void addSheet(SheetGroup group, ResourceKey key, ResourceKey image, SheetGrid grid, int count)
    {
        if (group.has(key))
        {
            final SpriteSheet sheet = group.get(key);
            if (sheet.getCellWidth() != grid.cellWidth() || sheet.getCellCount() < count)
            {
                throw error(key, 1, "Tileset differs from the sheet of the group");
            }
            return;
        }
        try
        {
            group.add(key, image, grid);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = error(key, 1, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }
}
