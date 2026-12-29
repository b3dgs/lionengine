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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileStagger;

/**
 * The reading of the root of a level file: its header, its size, its layers, its properties and its references, each
 * value read through its parameter of {@link LevelSchema}, then every member checked as read.
 */
final class LevelFile
{
    /** Error start: a level of more cells per layer than an array holds. */
    static final String ERROR_CELLS = "Level of ";
    /** Error start: a layer name given twice. */
    static final String ERROR_NAME = "Layer name given twice: ";
    /** Error start: a level property without a schema of the level properties. */
    static final String ERROR_NO_SCHEMA = "Level property without a schema of the level properties: ";
    /** Error start: a required level property missing. */
    static final String ERROR_MISSING = "Missing level property: ";
    /** Error start: level properties that are not an object. */
    static final String ERROR_PROPERTIES = "Level properties must be an object, found ";

    /**
     * Reads a level, then checks that every member was read.
     *
     * @param file The configuration of the root object of the document (never {@code null}).
     * @param properties The schema of the level properties, {@code null} for none.
     * @param check The check of the values of the objects, {@code null} for none.
     * @param tilesets The tilesets of the level, against which the cells of the tile layers are checked; {@code null}
     *            to leave the cells unchecked.
     * @param links The check of the links of the exits, {@code null} to leave them unchecked.
     * @return The level.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of the
     *             wrong kind, refused by its parameter or by a rule of the format, a link of an exit is refused, or
     *             the check refuses values.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a tileset file cannot be read.
     */
    static Level read(Configuration file,
                      Schema properties,
                      ValuesCheck check,
                      LevelTilesets tilesets,
                      LevelLinks links)
    {
        LevelSchema.HEADER.read(file);
        final int width = LevelSchema.WIDTH.readInt(file);
        final int height = LevelSchema.HEIGHT.readInt(file);
        if ((long) width * height > TileMap.MAX_CELLS)
        {
            throw file.createError(LevelSchema.HEIGHT.getName(),
                                   ERROR_CELLS + width + " x " + height + " cells, above the limit of "
                                                                 + TileMap.MAX_CELLS + " cells of a tile layer");
        }
        final double tileSize = LevelSchema.TILE_SIZE.readDouble(file);
        LevelGrid grid = LevelGrid.SQUARE;
        final Configuration cells = LevelSchema.GRID_MEMBER.read(file);
        if (cells != null)
        {
            grid = readGrid(cells, width, height);
        }
        if (tilesets != null && !grid.isSquare())
        {
            tilesets.allowSizes();
        }
        final LevelPlaces places = new LevelPlaces();
        final List<LevelLayer> layers = readLayers(file, width, height, check, tilesets, places);
        final JsonObject values = readProperties(file, properties);
        final LevelReferences references = readReferences(file);
        final TileHeights heights = readHeights(file, grid, width, height);
        file.checkAllRead();
        if (links != null)
        {
            places.checkLinks(links);
        }
        return new Level(width, height, tileSize, layers, values, references, grid, heights);
    }

    /**
     * Reads the heights of the ground.
     *
     * @param file The configuration of the file.
     * @param grid The grid of the level.
     * @param width The width of the level.
     * @param height The height of the level.
     * @return The heights, {@code null} for a flat ground.
     * @throws DefinitionException If the grid is square, or the heights are refused.
     */
    private static TileHeights readHeights(Configuration file, LevelGrid grid, int width, int height)
    {
        final Configuration entry = LevelSchema.HEIGHTS_MEMBER.read(file);
        TileHeights heights = null;
        if (entry != null)
        {
            if (grid.isSquare())
            {
                throw file.createError(LevelSchema.HEIGHTS_MEMBER.getName(), Level.ERROR_HEIGHTS);
            }
            heights = HeightRows.read(entry, width, height);
        }
        return heights;
    }

    /**
     * Reads the shape of the grid.
     *
     * @param entry The configuration of the grid.
     * @param width The width of the level.
     * @param height The height of the level.
     * @return The grid.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, has no meaning for the shape,
     *             or a map of the size of the level would be too large on the image.
     */
    static LevelGrid readGrid(Configuration entry, int width, int height)
    {
        final GridShape shape = GridShape.valueOf(LevelSchema.GRID_SHAPE.read(entry));
        final int cellWidth = LevelSchema.GRID_CELL_WIDTH.readInt(entry);
        final int cellHeight = LevelSchema.GRID_CELL_HEIGHT.readInt(entry);
        final int sideLength = LevelSchema.GRID_SIDE_LENGTH.readInt(entry);
        final String name = LevelSchema.GRID_STAGGER.read(entry);
        TileStagger stagger = null;
        if (name != null)
        {
            stagger = TileStagger.valueOf(name);
        }
        else if (shape == GridShape.HEXAGONAL)
        {
            stagger = TileStagger.ODD_ROWS;
        }
        try
        {
            final LevelGrid grid = new LevelGrid(shape, cellWidth, cellHeight, sideLength, stagger);
            grid.createLayout(width, height);
            return grid;
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = entry.createError(LevelSchema.GRID_SHAPE.getName(),
                                                                exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads a particle emitter.
     *
     * @param emitter The configuration of the emitter.
     * @return The emitter.
     * @throws DefinitionException If a member is missing, of the wrong type or refused.
     */
    static LevelEmitter readEmitter(Configuration emitter)
    {
        final ResourceKey file = ResourceKey.read(emitter, LevelSchema.EMITTER_FILE);
        final double x = LevelSchema.EMITTER_X.readDouble(emitter);
        final double y = LevelSchema.EMITTER_Y.readDouble(emitter);
        return new LevelEmitter(file, x, y);
    }

    /**
     * Reads the layers, their names unique.
     *
     * @param file The configuration of the file.
     * @param width The width of the level.
     * @param height The height of the level.
     * @param check The check of the values of the objects, {@code null} for none.
     * @param tilesets The tilesets of the level, {@code null} to leave the cells unchecked.
     * @param places The reading of the entries, the checkpoints and the exits of the level.
     * @return The layers.
     * @throws DefinitionException If a layer is refused, or its name was given to a layer before it.
     */
    private static List<LevelLayer> readLayers(Configuration file,
                                               int width,
                                               int height,
                                               ValuesCheck check,
                                               LevelTilesets tilesets,
                                               LevelPlaces places)
    {
        final List<Configuration> records = LevelSchema.LAYERS.read(file);
        final int count = records.size();
        final List<LevelLayer> layers = new ArrayList<>(count);
        final Set<String> names = new HashSet<>();
        for (int i = 0; i < count; i++)
        {
            final Configuration entry = records.get(i);
            final LevelLayer layer = LayerFile.read(entry, width, height, check, tilesets, places);
            if (!names.add(layer.name()))
            {
                throw entry.createError(LevelSchema.LAYER_NAME.getName(), ERROR_NAME + layer.name());
            }
            layers.add(layer);
        }
        return layers;
    }

    /**
     * Reads the level properties: the values of the schema of the game, or none without schema.
     *
     * @param file The configuration of the file.
     * @param schema The schema of the level properties, {@code null} for none.
     * @return The properties as read, an empty object if none.
     * @throws DefinitionException If the properties are not an object, a property is given without schema, or a value
     *             is missing, of the wrong type or refused by its parameter, or not read by any.
     */
    private static JsonObject readProperties(Configuration file, Schema schema)
    {
        final JsonValue value = LevelSchema.PROPERTIES.read(file);
        JsonObject properties = JsonContent.EMPTY;
        if (value != null)
        {
            if (value.getKind() != JsonValue.Kind.OBJECT)
            {
                throw file.createError(LevelSchema.PROPERTIES.getName(), ERROR_PROPERTIES + value.getKind());
            }
            properties = value.asObject();
        }
        if (schema == null)
        {
            checkNoProperty(properties);
        }
        else if (value == null)
        {
            checkNoneRequired(file, schema);
        }
        else
        {
            final Configuration configuration = new Configuration(properties);
            SchemaValues.read(schema, configuration);
            configuration.checkAllRead();
        }
        return properties;
    }

    /**
     * Checks that a level read without a schema of its properties has none.
     *
     * @param properties The properties.
     * @throws DefinitionException At the first member that is not a comment.
     */
    private static void checkNoProperty(JsonObject properties)
    {
        final int count = properties.size();
        for (int i = 0; i < count; i++)
        {
            final String name = properties.getKey(i);
            if (!Configuration.COMMENT.equals(name))
            {
                throw new DefinitionException(ERROR_NO_SCHEMA + name,
                                              properties.getValue(i),
                                              null,
                                              LevelSchema.PROPERTIES.getName());
            }
        }
    }

    /**
     * Checks that a level without properties needs none: every property of the schema has a default.
     *
     * @param file The configuration of the file.
     * @param schema The schema of the level properties.
     * @throws DefinitionException If a property is required, located at the root of the file.
     */
    private static void checkNoneRequired(Configuration file, Schema schema)
    {
        try
        {
            SchemaValues.read(schema, new Configuration(JsonContent.EMPTY));
        }
        catch (final DefinitionException exception)
        {
            final DefinitionException error = file.createError(LevelSchema.PROPERTIES.getName(),
                                                               ERROR_MISSING + exception.getParameter());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads the references of the level.
     *
     * @param file The configuration of the file.
     * @return The references.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, or a key is not valid.
     */
    private static LevelReferences readReferences(Configuration file)
    {
        final List<Configuration> emitters = LevelSchema.PARTICLES.read(file);
        final int emitterCount = emitters.size();
        final List<LevelEmitter> particles = new ArrayList<>(emitterCount);
        for (int i = 0; i < emitterCount; i++)
        {
            particles.add(readEmitter(emitters.get(i)));
        }
        final String backgroundsName = LevelSchema.BACKGROUNDS.getName();
        final int backgroundCount = LevelSchema.BACKGROUNDS.read(file).size();
        final List<ResourceKey> backgrounds = new ArrayList<>(backgroundCount);
        if (backgroundCount > 0)
        {
            final JsonArray array = file.getArray(backgroundsName);
            for (int i = 0; i < backgroundCount; i++)
            {
                backgrounds.add(LevelErrors.key(file, backgroundsName, array.get(i)));
            }
        }
        return new LevelReferences(particles, backgrounds, ResourceKey.read(file, LevelSchema.MUSIC));
    }

    /**
     * Private constructor.
     */
    private LevelFile()
    {
        throw new UnsupportedOperationException();
    }
}
