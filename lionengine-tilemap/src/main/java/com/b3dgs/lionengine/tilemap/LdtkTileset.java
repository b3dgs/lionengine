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

import java.util.Arrays;
import java.util.Locale;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A tileset definition of an LDtk project and its sheet in the group (REQ-MAP-015, ADR-0229, ADR-0264, ADR-0267).
 *
 * <p>
 * Fields read: {@code identifier}, {@code relPath} (the path of the image, relative to the project file; a tileset
 * without one is refused, as is one of LDtk's embedded atlas, {@code embedAtlas}), {@code tileGridSize},
 * {@code __cWid} and {@code __cHei} (positive), {@code padding} and {@code spacing} (zero or positive, {@code 0} by
 * default). The grid of the sheet has square cells of {@code tileGridSize} pixels, {@code __cWid} columns and
 * {@code __cHei} rows, its margin the padding. When {@code tagsSourceEnumUid} is set, the array {@code enumTags} gives
 * the collision: the tiles {@code tileIds} of a value {@code enumValueId} named {@code solid} are
 * {@link TileCollision#SOLID}, those of {@code one-way} or {@code one_way} {@link TileCollision#ONE_WAY}, those of
 * {@code slope} {@link TileCollision#SLOPE} with the heights of their custom data ({@link LdtkSlopes}), case ignored;
 * other values are ignored, and a tile of two of these values is refused. Other fields are ignored. The sheet id is
 * the key of the image.
 * </p>
 */
final class LdtkTileset
{
    /** Field of the image path. */
    private static final String REL_PATH = "relPath";
    /** Field of the embedded atlas. */
    private static final String EMBED_ATLAS = "embedAtlas";
    /** Field of the grid size. */
    private static final String GRID_SIZE = "tileGridSize";
    /** Field of the number of columns. */
    private static final String COLUMNS = "__cWid";
    /** Field of the number of rows. */
    private static final String ROWS = "__cHei";
    /** Field of the margin. */
    private static final String PADDING = "padding";
    /** Field of the spacing. */
    private static final String SPACING = "spacing";
    /** Field of the enum of the tags. */
    private static final String TAGS_SOURCE = "tagsSourceEnumUid";
    /** Field of the tags. */
    private static final String ENUM_TAGS = "enumTags";
    /** Field of the value of a tag. */
    private static final String ENUM_VALUE = "enumValueId";
    /** Field of the tiles of a tag. */
    private static final String TILE_IDS = "tileIds";
    /** Tag of the solid tiles. */
    private static final String SOLID = "solid";
    /** Tag of the one-way tiles. */
    private static final String ONE_WAY = "one-way";
    /** Tag of the one-way tiles, written with an underscore. */
    private static final String ONE_WAY_UNDERSCORE = "one_way";
    /** Tag of the slope tiles. */
    private static final String SLOPE = "slope";
    /** Field of the tileset of a tile rectangle. */
    private static final String RECT_TILESET = "tilesetUid";
    /** Field of the left edge of a tile rectangle. */
    private static final String RECT_X = "x";
    /** Field of the top edge of a tile rectangle. */
    private static final String RECT_Y = "y";
    /** Field of the width of a tile rectangle. */
    private static final String RECT_WIDTH = "w";
    /** Field of the height of a tile rectangle. */
    private static final String RECT_HEIGHT = "h";
    /** Separator of a message and its values. */
    private static final String SEPARATOR = ": ";
    /** Separator of the values of a message. */
    private static final String COMMA = ", ";

    /** The definition, for the errors. */
    private final Configuration configuration;
    /** The identifier, for the messages. */
    private final String identifier;
    /** The id of the sheet, the key of the image. */
    private final ResourceKey id;
    /** The grid of the sheet. */
    private final SheetGrid grid;
    /** The number of tiles. */
    private final int tileCount;
    /** The collision of each tile. */
    private final TileCollision[] collisions;
    /** The heights of the slope tiles. */
    private final LdtkSlopes slopes;

    /**
     * Reads a tileset definition.
     *
     * @param project The key of the project file, the base of the image path.
     * @param object The definition.
     * @throws DefinitionException If a field is missing or not valid.
     */
    LdtkTileset(ResourceKey project, JsonObject object)
    {
        super();

        configuration = new Configuration(object);
        identifier = configuration.getString(LdtkProject.IDENTIFIER);
        id = readImage(project, object);
        final int columns = TiledTileset.readPositive(configuration, COLUMNS);
        final int rows = TiledTileset.readPositive(configuration, ROWS);
        if ((long) columns * rows > TileMap.MAX_TILES)
        {
            throw configuration.createError(COLUMNS, "Too many tiles: " + columns + 'x' + rows);
        }
        tileCount = columns * rows;
        final int size = TiledTileset.readPositive(configuration, GRID_SIZE);
        grid = new SheetGrid(size,
                             size,
                             columns,
                             rows,
                             TiledTileset.readNotNegative(configuration, PADDING),
                             TiledTileset.readNotNegative(configuration, SPACING));
        collisions = readTags(object, configuration, tileCount);
        slopes = new LdtkSlopes(configuration, collisions);
    }

    /**
     * Returns the tile of a tile rectangle, as LDtk gives the value of a {@code Tile} field: the index of its cell in
     * the grid of its tileset, from the top-left cell, row by row. Only the grid of the tileset definition is read,
     * not its image.
     *
     * @param project The project, for the tileset definition.
     * @param rect The rectangle: {@code tilesetUid}, {@code x}, {@code y}, {@code w} and {@code h}, in pixels.
     * @return The index of the tile.
     * @throws DefinitionException If a field is missing or not an integer, no tileset has the uid, its grid is not
     *             valid, or the rectangle is not one cell of its grid.
     */
    static int tileOf(LdtkProject project, Configuration rect)
    {
        final Configuration tileset = new Configuration(project.findTileset(rect,
                                                                            RECT_TILESET,
                                                                            rect.getInt(RECT_TILESET)));
        final int size = TiledTileset.readPositive(tileset, GRID_SIZE);
        final int step = size + TiledTileset.readNotNegative(tileset, SPACING);
        final int padding = TiledTileset.readNotNegative(tileset, PADDING);
        final int column = cellOf(rect, RECT_X, padding, step);
        final int row = cellOf(rect, RECT_Y, padding, step);
        final int columns = TiledTileset.readPositive(tileset, COLUMNS);
        final int rows = TiledTileset.readPositive(tileset, ROWS);
        final boolean sized = rect.getInt(RECT_WIDTH) == size && rect.getInt(RECT_HEIGHT) == size;
        final boolean inside = column >= 0 && row >= 0 && column < columns && row < rows;
        if (!sized || !inside)
        {
            throw rect.createError(RECT_X,
                                   "Tile not one cell of the tileset "
                                           + tileset.getString(LdtkProject.IDENTIFIER)
                                           + SEPARATOR
                                           + rect.getInt(RECT_X)
                                           + COMMA
                                           + rect.getInt(RECT_Y)
                                           + COMMA
                                           + rect.getInt(RECT_WIDTH)
                                           + COMMA
                                           + rect.getInt(RECT_HEIGHT));
        }
        return row * columns + column;
    }

    /**
     * Returns the column or the row of the cell at an edge of a tile rectangle.
     *
     * @param rect The rectangle.
     * @param field The field of the edge, in pixels.
     * @param padding The margin of the grid, in pixels.
     * @param step The size of a cell plus the spacing, in pixels.
     * @return The column or the row, {@code -1} if the edge is not the edge of a cell.
     * @throws DefinitionException If the field is missing or not an integer.
     */
    private static int cellOf(Configuration rect, String field, int padding, int step)
    {
        final int offset = rect.getInt(field) - padding;
        if (offset < 0 || offset % step != 0)
        {
            return -1;
        }
        return offset / step;
    }

    /**
     * Returns the collision of a tag value.
     *
     * @param value The value.
     * @return The collision, {@link TileCollision#EMPTY} for a value without one.
     */
    private static TileCollision collisionOf(String value)
    {
        TileCollision collision = TileCollision.EMPTY;
        if (SOLID.equalsIgnoreCase(value))
        {
            collision = TileCollision.SOLID;
        }
        else if (ONE_WAY.equalsIgnoreCase(value) || ONE_WAY_UNDERSCORE.equalsIgnoreCase(value))
        {
            collision = TileCollision.ONE_WAY;
        }
        else if (SLOPE.equalsIgnoreCase(value))
        {
            collision = TileCollision.SLOPE;
        }
        return collision;
    }

    /**
     * Reads the collision of the tiles from the enum tags.
     *
     * @param object The definition.
     * @param configuration The definition, for the errors.
     * @param tileCount The number of tiles.
     * @return The collision of each tile.
     * @throws DefinitionException If a tag is not valid, a tile of a tag is outside the tileset, or a tile is tagged
     *             with two of solid, one-way and slope.
     */
    private static TileCollision[] readTags(JsonObject object, Configuration configuration, int tileCount)
    {
        final TileCollision[] result = new TileCollision[tileCount];
        Arrays.fill(result, TileCollision.EMPTY);
        if (LdtkProject.isSet(object, TAGS_SOURCE))
        {
            final JsonArray tags = configuration.getArray(ENUM_TAGS);
            final int count = tags.size();
            for (int i = 0; i < count; i++)
            {
                final Configuration tag = new Configuration(tags.get(i).asObject());
                final TileCollision collision = collisionOf(tag.getString(ENUM_VALUE));
                if (collision != TileCollision.EMPTY)
                {
                    readTiles(tag.getArray(TILE_IDS), collision, result);
                }
            }
        }
        return result;
    }

    /**
     * Sets the collision of the tiles of a tag.
     *
     * @param tiles The tiles of the tag.
     * @param collision The collision of the tag.
     * @param result The collision of each tile.
     * @throws DefinitionException If a tile is not an integer, is outside the tileset, or already has another
     *             collision.
     */
    private static void readTiles(JsonArray tiles, TileCollision collision, TileCollision[] result)
    {
        final int count = tiles.size();
        for (int i = 0; i < count; i++)
        {
            final JsonValue value = tiles.get(i);
            final int tile = value.asInt();
            if (tile < 0 || tile >= result.length)
            {
                final String message = "Tile id outside the tileset: " + tile + " (tiles: " + result.length + ')';
                throw new DefinitionException(message,
                                              value,
                                              null,
                                              TILE_IDS);
            }
            if (result[tile] != TileCollision.EMPTY && result[tile] != collision)
            {
                final String tags = nameOf(result[tile]) + " and " + nameOf(collision);
                throw new DefinitionException("Tile tagged " + tags + SEPARATOR + tile, value, null, TILE_IDS);
            }
            result[tile] = collision;
        }
    }

    /**
     * Returns the name of a collision in the messages.
     *
     * @param collision The collision.
     * @return Its name: {@code solid}, {@code one-way} or {@code slope}.
     */
    private static String nameOf(TileCollision collision)
    {
        return collision.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /**
     * Reads the image path and resolves it relative to the project file.
     *
     * @param project The key of the project file.
     * @param object The definition.
     * @return The key of the image.
     * @throws DefinitionException If the tileset is an embedded atlas, has no image, or its path is not valid.
     */
    private ResourceKey readImage(ResourceKey project, JsonObject object)
    {
        if (LdtkProject.isSet(object, EMBED_ATLAS))
        {
            throw configuration.createError(EMBED_ATLAS, "Embedded atlas not supported: " + identifier);
        }
        final String path = LdtkProject.readText(object, REL_PATH);
        if (path == null)
        {
            throw configuration.createError(REL_PATH, "Tileset without image: " + identifier);
        }
        return TiledTileset.resolve(configuration, REL_PATH, project, path);
    }

    /**
     * Returns the id of the sheet.
     *
     * @return The key of the image.
     */
    ResourceKey getId()
    {
        return id;
    }

    /**
     * Returns the identifier.
     *
     * @return The identifier of the definition.
     */
    String getIdentifier()
    {
        return identifier;
    }

    /**
     * Returns the size of the tiles.
     *
     * @return The width and height of a tile, in pixels.
     */
    int getGridSize()
    {
        return grid.cellWidth();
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
     * Checks that another tileset of the same image has the same grid, the sheet being shared.
     *
     * @param other The other tileset, of the same image.
     * @throws DefinitionException If the grids differ.
     */
    void checkSameGrid(LdtkTileset other)
    {
        if (!grid.equals(other.grid))
        {
            throw other.configuration.createError(REL_PATH,
                                                  "Tileset grid differs from " + identifier + " of the same image: "
                                                            + id);
        }
    }

    /**
     * Checks, before any sheet enters the group, the sheet the group holds under the id, or that the image exists:
     * a sheet already there must be a grid whose cells have the tile size and are at least as many as the tiles.
     *
     * @param group The group.
     * @param resources The resources of the image.
     * @throws DefinitionException If the sheet of the group differs.
     * @throws ResourceException If the group has no sheet under the id and the image is missing.
     */
    void check(SheetGroup group, Resources resources)
    {
        if (group.has(id))
        {
            final SpriteSheet sheet = group.get(id);
            if (!fits(sheet))
            {
                throw configuration.createError(REL_PATH, "Tileset differs from the sheet of the group: " + id);
            }
        }
        else if (!resources.exists(id))
        {
            throw new ResourceException(id, ResourceException.Reason.MISSING, null);
        }
    }

    /**
     * Puts the sheet in a group, unless the group already holds it.
     *
     * @param group The group.
     * @throws DefinitionException If the grid does not fit in the image.
     * @throws IllegalStateException If the image would exceed the limit of the cache.
     * @throws ResourceException If the image cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     */
    void addTo(SheetGroup group)
    {
        if (!group.has(id))
        {
            try
            {
                group.add(id, id, grid);
            }
            catch (final IllegalArgumentException exception)
            {
                final DefinitionException error = configuration.createError(REL_PATH, exception.getMessage());
                error.initCause(exception);
                throw error;
            }
        }
    }

    /**
     * Sets the collision of the solid and one-way tiles, and the slope tiles with their heights, on the tileset of a
     * loaded map; the other tiles stay {@link TileCollision#EMPTY}.
     *
     * @param target The tileset of the map, at least as many tiles as this tileset.
     */
    void setCollisions(Tileset target)
    {
        for (int tile = 0; tile < collisions.length; tile++)
        {
            final TileCollision collision = collisions[tile];
            if (collision == TileCollision.SOLID || collision == TileCollision.ONE_WAY)
            {
                target.setCollision(tile, collision);
            }
        }
        slopes.apply(target);
    }

    /**
     * Tells whether a sheet of the group can serve as this tileset.
     *
     * @param sheet The sheet.
     * @return {@code true} if it is a grid of cells of the tile size, at least as many as the tiles.
     */
    private boolean fits(SpriteSheet sheet)
    {
        return sheet.isGrid()
               && sheet.getCellWidth() == grid.cellWidth()
               && sheet.getCellHeight() == grid.cellHeight()
               && sheet.getCellCount() >= tileCount;
    }
}
