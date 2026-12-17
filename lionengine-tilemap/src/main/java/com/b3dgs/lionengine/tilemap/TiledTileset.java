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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The tileset of a Tiled map, embedded in the map or read from its {@code .tsj} file, and its sheet in the group
 * (ADR-0032, ADR-0088).
 *
 * <p>
 * Fields read: {@code name} (for the messages, empty when absent), {@code image} (the path of the image, relative to
 * the file of the tileset; a tileset without one, an
 * image collection, is refused), {@code tilewidth}, {@code tileheight}, {@code columns} and {@code tilecount}
 * (positive), {@code margin} and {@code spacing} (zero or positive, {@code 0} by default). The grid of the sheet has
 * {@code columns} columns and as many rows as {@code tilecount} needs. The custom property {@code autotile} of the
 * tileset, of type {@code string} or {@code file}, names its auto-tiling rules file, relative to the file of the
 * tileset like the image (ADR-0032, ADR-0089). Without it, the first wang set of the array {@code wangsets}, or the
 * one named by the property {@code autotile.wangset}, gives the terrain rules of the tileset ({@link TiledWangSet},
 * REQ-MAP-019, ADR-0319); with it, the wang sets are not read and {@code autotile.wangset} is refused. The optional
 * array {@code tiles} gives per-tile data: each entry an object with its {@code id}, required, below {@code tilecount}
 * and given once, and its custom properties; the
 * property {@code collision}, of type {@code string} (the default type), is {@code "empty"}, {@code "solid"},
 * {@code "one-way"} or {@code "slope"}, and a tile without it is empty (ADR-0032, ADR-0090, ADR-0132). A slope tile
 * has the properties {@code slope-left} and {@code slope-right}, of type {@code float} or {@code int}, the heights of
 * its surface at its left and right edges in {@code [-1, 2]} (REQ-MAP-014, ADR-0229, ADR-0240); on another tile they
 * are ignored. Other fields and properties are ignored; for a property given twice, the first one is read.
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
    /** Field of the name. */
    private static final String FIELD_NAME = "name";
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
    /** Field of the custom properties. */
    static final String PROPERTIES = "properties";
    /** Field of the name of a property. */
    private static final String PROPERTY_NAME = FIELD_NAME;
    /** Field of the type of a property. */
    private static final String PROPERTY_TYPE = "type";
    /** Field of the value of a property. */
    private static final String PROPERTY_VALUE = "value";
    /** Property of the auto-tiling rules file. */
    private static final String AUTOTILE = "autotile";
    /** Property type of a string, the default type of Tiled. */
    private static final String TYPE_STRING = "string";
    /** Property type of a file path. */
    private static final String TYPE_FILE = "file";
    /** Field of the per-tile data. */
    private static final String TILES = "tiles";
    /** Field of the id of a tile. */
    private static final String TILE_ID = "id";
    /** Property of the collision of a tile. */
    private static final String COLLISION = "collision";
    /** Value of an empty tile. */
    private static final String COLLISION_EMPTY = "empty";
    /** Value of a solid tile. */
    private static final String COLLISION_SOLID = "solid";
    /** Value of a one-way platform tile. */
    private static final String COLLISION_ONE_WAY = "one-way";
    /** Value of a slope tile. */
    private static final String COLLISION_SLOPE = "slope";
    /** Property of the height of a slope at the left edge of its tile. */
    private static final String SLOPE_LEFT = "slope-left";
    /** Property of the height of a slope at the right edge of its tile. */
    private static final String SLOPE_RIGHT = "slope-right";
    /** Property type of a decimal number. */
    private static final String TYPE_FLOAT = "float";
    /** Property type of an integer. */
    private static final String TYPE_INT = "int";
    /** The array of the frames of an animated tile. */
    private static final String ANIMATION = "animation";
    /** The tile of a frame. */
    private static final String FRAME_TILE = "tileid";
    /** The duration of a frame, in milliseconds. */
    private static final String FRAME_DURATION = "duration";
    /** Detail of the number of tiles in a message. */
    private static final String TILES_DETAIL = " (tiles: ";
    /** Milliseconds in a second. */
    private static final double MILLISECONDS = 1000.0;

    /** The id of the sheet. */
    private final ResourceKey id;
    /** The configuration of the tileset, for the errors. */
    private final Configuration configuration;
    /** The name, empty when absent. */
    private final String name;
    /** The image key. */
    private final ResourceKey image;
    /** The grid of the sheet. */
    private final SheetGrid grid;
    /** The number of tiles. */
    private final int tileCount;
    /** The key of the auto-tiling rules file, {@code null} if none. */
    private final ResourceKey rulesKey;
    /** The terrain rules of the wang set, {@link AutoTileRules#NONE} with a rules file or without a wang set. */
    private final AutoTileRules wangRules;
    /** The collision of each tile, indexed by tile. */
    private final TileCollision[] collisions;
    /** The left then the right height of each slope tile, at {@code 2 * tile} and {@code 2 * tile + 1}. */
    private final double[] slopes;
    /** The animation of each tile, indexed by tile, {@code null} for a tile without animation. */
    private final Animation[] animations;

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
        name = configuration.getString(FIELD_NAME, "");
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
        rulesKey = readAutoTile(id, configuration);
        wangRules = TiledWangSet.read(configuration, rulesKey != null, tileCount);
        collisions = new TileCollision[tileCount];
        slopes = new double[2 * tileCount];
        animations = new Animation[tileCount];
        readTiles(configuration, collisions, slopes, animations);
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
    static int readNotNegative(Configuration configuration, String name)
    {
        final int value = configuration.getInt(name, 0);
        if (value < 0)
        {
            throw configuration.createError(name, ERROR_NEGATIVE + value);
        }
        return value;
    }

    /**
     * Reads the custom property {@code autotile}, if any, and resolves its path relative to the file of the tileset.
     *
     * @param file The key of the file of the tileset.
     * @param configuration The tileset object.
     * @return The key of the rules file, {@code null} if the tileset has no {@code autotile} property.
     * @throws DefinitionException If the properties are not an array of objects, or the property is not a valid path
     *             of type {@code string} or {@code file}.
     */
    private static ResourceKey readAutoTile(ResourceKey file, Configuration configuration)
    {
        final Configuration property = findProperty(configuration.getArray(PROPERTIES, null), AUTOTILE);
        if (property == null)
        {
            return null;
        }
        return readPath(file, property);
    }

    /**
     * Finds a custom property by its name.
     *
     * @param properties The properties, {@code null} if none.
     * @param name The name of the property.
     * @return The first property of that name, {@code null} if none.
     * @throws DefinitionException If a property is not an object or its name is not a string.
     */
    static Configuration findProperty(JsonArray properties, String name)
    {
        if (properties != null)
        {
            final int count = properties.size();
            for (int i = 0; i < count; i++)
            {
                final JsonObject property = properties.get(i).asObject();
                if (isNamed(property, name))
                {
                    return new Configuration(property);
                }
            }
        }
        return null;
    }

    /**
     * Tells whether a custom property, or another object of Tiled, has a name.
     *
     * @param property The property or object.
     * @param name The name.
     * @return {@code true} if its name is {@code name}.
     * @throws DefinitionException If its name is not a string.
     */
    static boolean isNamed(JsonObject property, String name)
    {
        final JsonValue value = property.get(PROPERTY_NAME);
        return value != null && name.equals(value.asString());
    }

    /**
     * Reads the collision, the slope heights and the animation of the tiles from the optional array {@code tiles}.
     *
     * @param configuration The tileset object.
     * @param collisions The collision of each tile, indexed by tile, filled.
     * @param slopes The left then the right height of each slope tile, at {@code 2 * tile} and {@code 2 * tile + 1},
     *            filled for the slope tiles.
     * @param animations The animation of each tile, indexed by tile, filled; {@code null} for a tile without one.
     * @throws DefinitionException If the array or an entry is not valid.
     */
    private static void readTiles(Configuration configuration,
                                  TileCollision[] collisions,
                                  double[] slopes,
                                  Animation[] animations)
    {
        Arrays.fill(collisions, TileCollision.EMPTY);
        final JsonArray tiles = configuration.getArray(TILES, null);
        if (tiles != null)
        {
            final boolean[] seen = new boolean[collisions.length];
            final int count = tiles.size();
            for (int i = 0; i < count; i++)
            {
                final Configuration tile = new Configuration(tiles.get(i).asObject());
                final int id = readTileId(tile, seen);
                collisions[id] = readCollision(tile);
                if (collisions[id] == TileCollision.SLOPE)
                {
                    slopes[2 * id] = readSlopeHeight(tile, SLOPE_LEFT);
                    slopes[2 * id + 1] = readSlopeHeight(tile, SLOPE_RIGHT);
                }
                animations[id] = readAnimation(tile, collisions.length);
            }
        }
    }

    /**
     * Reads the array {@code animation} of a tile entry: each frame an object of a {@code tileid} in
     * {@code [0, tileCount)} and a {@code duration}, a positive whole number of milliseconds read as
     * {@code duration / 1000} seconds; the animation loops, Tiled's only mode (ADR-0229, ADR-0236).
     *
     * @param tile The tile entry.
     * @param tileCount The number of tiles.
     * @return The animation, {@code null} without array or for an empty array.
     * @throws DefinitionException If the field is not an array of objects, or a frame has a tile id or a duration
     *             missing, not an integer, outside the tileset or not positive.
     */
    private static Animation readAnimation(Configuration tile, int tileCount)
    {
        final JsonArray frames = tile.getArray(ANIMATION, null);
        Animation animation = null;
        if (frames != null && frames.size() > 0)
        {
            final int count = frames.size();
            final int[] tiles = new int[count];
            final double[] durations = new double[count];
            for (int i = 0; i < count; i++)
            {
                final Configuration frame = new Configuration(frames.get(i).asObject());
                tiles[i] = frame.getInt(FRAME_TILE);
                if (tiles[i] < 0 || tiles[i] >= tileCount)
                {
                    throw frame.createError(FRAME_TILE,
                                            "Animation frame outside the tileset: "
                                                        + tiles[i]
                                                        + TILES_DETAIL
                                                        + tileCount
                                                        + ')');
                }
                final int duration = frame.getInt(FRAME_DURATION);
                if (duration <= 0)
                {
                    throw frame.createError(FRAME_DURATION, "Animation frame duration not positive: " + duration);
                }
                durations[i] = duration / MILLISECONDS;
            }
            animation = new Animation(tiles, durations, AnimationLoop.LOOP);
        }
        return animation;
    }

    /**
     * Reads the id of a tile entry and marks it as seen.
     *
     * @param tile The tile entry.
     * @param seen The ids already given, updated.
     * @return The id.
     * @throws DefinitionException If the id is missing, not an {@code int}, outside the tileset or already given.
     */
    private static int readTileId(Configuration tile, boolean[] seen)
    {
        final int id = tile.getInt(TILE_ID);
        if (id < 0 || id >= seen.length)
        {
            throw tile.createError(TILE_ID, "Tile id outside the tileset: " + id + TILES_DETAIL + seen.length + ')');
        }
        if (seen[id])
        {
            throw tile.createError(TILE_ID, "Tile id given twice: " + id);
        }
        seen[id] = true;
        return id;
    }

    /**
     * Reads the property {@code collision} of a tile entry.
     *
     * @param tile The tile entry.
     * @return The collision, {@link TileCollision#EMPTY} without {@code collision} property.
     * @throws DefinitionException If the properties are not an array of objects, or the property is not a string
     *             {@code "empty"}, {@code "solid"}, {@code "one-way"} or {@code "slope"}.
     */
    private static TileCollision readCollision(Configuration tile)
    {
        final Configuration property = findProperty(tile.getArray(PROPERTIES, null), COLLISION);
        if (property == null)
        {
            return TileCollision.EMPTY;
        }
        final String type = property.getString(PROPERTY_TYPE, TYPE_STRING);
        if (!TYPE_STRING.equals(type))
        {
            throw property.createError(PROPERTY_TYPE, "Property collision not a string: " + type);
        }
        final String value = property.getString(PROPERTY_VALUE);
        final TileCollision collision;
        if (COLLISION_SOLID.equals(value))
        {
            collision = TileCollision.SOLID;
        }
        else if (COLLISION_ONE_WAY.equals(value))
        {
            collision = TileCollision.ONE_WAY;
        }
        else if (COLLISION_SLOPE.equals(value))
        {
            collision = TileCollision.SLOPE;
        }
        else if (COLLISION_EMPTY.equals(value))
        {
            collision = TileCollision.EMPTY;
        }
        else
        {
            throw property.createError(PROPERTY_VALUE, "Collision neither empty, solid, one-way nor slope: " + value);
        }
        return collision;
    }

    /**
     * Reads a height of a slope tile: a required property of type {@code float} or {@code int} in {@code [-1, 2]}.
     *
     * @param tile The tile entry, whose property {@code collision} is {@code "slope"}.
     * @param name The name of the property, {@code slope-left} or {@code slope-right}.
     * @return The height, a fraction of the side of a cell.
     * @throws DefinitionException If the property is missing, of another type, not a number or outside
     *             {@code [-1, 2]}.
     */
    private static double readSlopeHeight(Configuration tile, String name)
    {
        final Configuration property = findProperty(tile.getArray(PROPERTIES, null), name);
        if (property == null)
        {
            throw tile.createError(PROPERTIES, "Slope tile without its property " + name);
        }
        final String type = property.getString(PROPERTY_TYPE, TYPE_STRING);
        if (!TYPE_FLOAT.equals(type) && !TYPE_INT.equals(type))
        {
            throw property.createError(PROPERTY_TYPE, "Property " + name + " neither a float nor an int: " + type);
        }
        final double height = property.getDouble(PROPERTY_VALUE);
        if (!Slope.isHeight(height))
        {
            throw property.createError(PROPERTY_VALUE, "Slope height not in [-1, 2]: " + height);
        }
        return height;
    }

    /**
     * Reads the path of the property {@code autotile}.
     *
     * @param file The key of the file of the tileset.
     * @param property The property.
     * @return The key of the rules file.
     * @throws DefinitionException If the type is not {@code string} or {@code file}, or the value is not a valid path.
     */
    private static ResourceKey readPath(ResourceKey file, Configuration property)
    {
        final String type = property.getString(PROPERTY_TYPE, TYPE_STRING);
        if (!TYPE_STRING.equals(type) && !TYPE_FILE.equals(type))
        {
            throw property.createError(PROPERTY_TYPE, "Property autotile neither a string nor a file: " + type);
        }
        return resolve(property, PROPERTY_VALUE, file, property.getString(PROPERTY_VALUE));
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
     * Returns the key of the auto-tiling rules file of the tileset.
     *
     * @return The key, {@code null} if the tileset has no {@code autotile} property.
     */
    ResourceKey getRulesKey()
    {
        return rulesKey;
    }

    /**
     * Returns the terrain rules of the wang set of the tileset (ADR-0319).
     *
     * @return The rules of the wang set read, {@link AutoTileRules#NONE} if the tileset names a rules file or has no
     *         wang set.
     */
    AutoTileRules getWangRules()
    {
        return wangRules;
    }

    /**
     * Sets the collision of the solid, one-way and slope tiles on the tileset of the loaded map, a slope with its
     * heights; the other tiles stay {@link TileCollision#EMPTY}.
     *
     * @param target The tileset of the map, at least as many tiles as this tileset.
     */
    void setCollisions(Tileset target)
    {
        for (int tile = 0; tile < collisions.length; tile++)
        {
            if (collisions[tile] == TileCollision.SLOPE)
            {
                target.setSlope(tile, slopes[2 * tile], slopes[2 * tile + 1]);
            }
            else if (collisions[tile] != TileCollision.EMPTY)
            {
                target.setCollision(tile, collisions[tile]);
            }
        }
    }

    /**
     * Sets the animations of the tiles on the tileset of the loaded map, each starting at its first frame.
     *
     * @param target The tileset of the map, at least as many tiles as this tileset.
     */
    void setAnimations(Tileset target)
    {
        for (int tile = 0; tile < animations.length; tile++)
        {
            if (animations[tile] != null)
            {
                target.setAnimation(tile, animations[tile]);
            }
        }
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
     * Returns the name.
     *
     * @return The field {@code name} of the tileset, empty when absent.
     */
    String getName()
    {
        return name;
    }

    /**
     * Checks the tileset against a group before any sheet enters it (ADR-0291): a sheet already there under its id
     * must have the tile size and at least as many cells as the tiles, and the image of a sheet that is not there must
     * exist.
     *
     * @param group The group.
     * @param resources The resources of the image.
     * @throws DefinitionException If the sheet of the group differs.
     * @throws ResourceException If the image of a sheet not in the group is missing.
     */
    void check(SheetGroup group, Resources resources)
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
        else if (!resources.exists(image))
        {
            throw new ResourceException(image, ResourceException.Reason.MISSING, null);
        }
    }

    /**
     * Puts the sheet in a group, unless the group already holds a sheet under its id, checked by
     * {@link #check(SheetGroup, Resources)}.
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
