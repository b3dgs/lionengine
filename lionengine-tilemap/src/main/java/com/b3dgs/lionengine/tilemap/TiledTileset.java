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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The tileset of a Tiled map, embedded in the map or read from its {@code .tsj} file, and its sheet in the group
 * (ADR-0032, ADR-0088).
 *
 * <p>
 * Fields read: {@code image} (the path of the image, relative to the file of the tileset; a tileset without one, an
 * image collection, is refused), {@code tilewidth}, {@code tileheight}, {@code columns} and {@code tilecount}
 * (positive), {@code margin} and {@code spacing} (zero or positive, {@code 0} by default). The grid of the sheet has
 * {@code columns} columns and as many rows as {@code tilecount} needs. Other fields, properties included, are ignored.
 * </p>
 */
final class TiledTileset
{
    /** Field of the tile width. */
    static final String TILE_WIDTH = "tilewidth";
    /** Field of the tile height. */
    static final String TILE_HEIGHT = "tileheight";
    /** Field of the first global tile id. */
    static final String FIRST_GID = "firstgid";
    /** Field of the image path. */
    private static final String IMAGE_FIELD = "image";
    /** Field of the columns. */
    private static final String COLUMNS = "columns";
    /** Field of the number of tiles. */
    private static final String TILE_COUNT = "tilecount";
    /** Field of the margin. */
    private static final String MARGIN = "margin";
    /** Field of the spacing. */
    private static final String SPACING = "spacing";
    /** Error message of a value that is not positive. */
    private static final String ERROR_POSITIVE = "Not positive: ";
    /** Error message of a negative value. */
    private static final String ERROR_NEGATIVE = "Negative: ";

    /** The id of the sheet. */
    private final ResourceKey id;
    /** The configuration of the tileset, for the errors. */
    private final Configuration configuration;
    /** The image key. */
    private final ResourceKey image;
    /** The grid of the sheet. */
    private final SheetGrid grid;
    /** The number of tiles. */
    private final int tileCount;

    /**
     * Reads a tileset.
     *
     * @param id The id of its sheet, the key of its file: the {@code .tsj} file, or the map for an embedded tileset.
     * @param configuration The tileset object.
     * @throws DefinitionException If a field is missing or not valid.
     */
    TiledTileset(ResourceKey id, Configuration configuration)
    {
        super();

        this.id = id;
        this.configuration = configuration;
        image = readImage(id, configuration);
        final int tileWidth = readPositive(configuration, TILE_WIDTH);
        final int tileHeight = readPositive(configuration, TILE_HEIGHT);
        final int columns = readPositive(configuration, COLUMNS);
        tileCount = readPositive(configuration, TILE_COUNT);
        final int rows = (int) ((tileCount + (long) columns - 1L) / columns);
        grid = new SheetGrid(tileWidth,
                             tileHeight,
                             columns,
                             rows,
                             readNotNegative(configuration, MARGIN),
                             readNotNegative(configuration, SPACING));
    }

    /**
     * Reads a required positive integer.
     *
     * @param configuration The object.
     * @param name The field.
     * @return The value.
     * @throws DefinitionException If the field is missing, not an {@code int}, or not positive.
     */
    static int readPositive(Configuration configuration, String name)
    {
        final int value = configuration.getInt(name);
        if (value <= 0)
        {
            throw configuration.createError(name, ERROR_POSITIVE + value);
        }
        return value;
    }

    /**
     * Reads an optional integer, zero or positive, {@code 0} by default.
     *
     * @param configuration The object.
     * @param name The field.
     * @return The value.
     * @throws DefinitionException If the field is not an {@code int} or is negative.
     */
    private static int readNotNegative(Configuration configuration, String name)
    {
        final int value = configuration.getInt(name, 0);
        if (value < 0)
        {
            throw configuration.createError(name, ERROR_NEGATIVE + value);
        }
        return value;
    }

    /**
     * Reads the image path and resolves it relative to the file of the tileset.
     *
     * @param file The key of the file of the tileset.
     * @param configuration The tileset object.
     * @return The image key.
     * @throws DefinitionException If the tileset has no image or its path is not valid.
     */
    private static ResourceKey readImage(ResourceKey file, Configuration configuration)
    {
        final String path = configuration.getString(IMAGE_FIELD, null);
        if (path == null)
        {
            throw configuration.createError(IMAGE_FIELD,
                                            "Tileset without an image: image collections are not supported");
        }
        return resolve(configuration, IMAGE_FIELD, file, path);
    }

    /**
     * Resolves a path relative to a file.
     *
     * @param configuration The object holding the path, for the error.
     * @param name The field of the path.
     * @param file The key of the file that names the path.
     * @param path The path.
     * @return The key.
     * @throws DefinitionException If the path is not valid.
     */
    static ResourceKey resolve(Configuration configuration, String name, ResourceKey file, String path)
    {
        try
        {
            return ResourcePaths.resolve(file, path);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = configuration.createError(name, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Checks that the tiles have the size of the tiles of the map.
     *
     * @param tileWidth The tile width of the map.
     * @param tileHeight The tile height of the map.
     * @throws DefinitionException If a size differs.
     */
    void checkTileSize(int tileWidth, int tileHeight)
    {
        if (grid.cellWidth() != tileWidth || grid.cellHeight() != tileHeight)
        {
            throw configuration.createError(TILE_WIDTH,
                                            "Tile size differs from the map: "
                                                        + grid.cellWidth()
                                                        + 'x'
                                                        + grid.cellHeight()
                                                        + ", map "
                                                        + tileWidth
                                                        + 'x'
                                                        + tileHeight);
        }
    }

    /**
     * Returns the id of the sheet.
     *
     * @return The key of the file of the tileset.
     */
    ResourceKey getId()
    {
        return id;
    }

    /**
     * Returns the number of tiles.
     *
     * @return The number of tiles, positive.
     */
    int getTileCount()
    {
        return tileCount;
    }

    /**
     * Puts the sheet in a group, or checks the sheet already there under its id: its cells must have the tile size
     * and be at least as many as the tiles.
     *
     * @param group The group.
     * @throws DefinitionException If the grid does not fit in the image, or the sheet of the group differs.
     * @throws IllegalStateException If the image would exceed the limit of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     */
    void addTo(SheetGroup group)
    {
        if (group.has(id))
        {
            final SpriteSheet sheet = group.get(id);
            if (sheet.getCellWidth() != grid.cellWidth()
                || sheet.getCellHeight() != grid.cellHeight()
                || sheet.getCellCount() < tileCount)
            {
                throw configuration.createError(TILE_COUNT, "Tileset differs from the sheet of the group: " + id);
            }
        }
        else
        {
            try
            {
                group.add(id, image, grid);
            }
            catch (final IllegalArgumentException exception)
            {
                final DefinitionException error = configuration.createError(IMAGE_FIELD, exception.getMessage());
                error.initCause(exception);
                throw error;
            }
        }
    }
}
