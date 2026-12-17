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
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;

/**
 * The reading of a layer of a level file and of what it holds: the rows of a tile layer, the objects and the shapes of
 * an object layer, each value read through its parameter of {@link LevelSchema} and the rules beyond the schema checked
 * at their place.
 */
final class LayerFile
{
    /** Error start: a tile layer of another number of rows than the height of the level. */
    static final String ERROR_ROWS = "Tile layer of ";
    /** Error start: a rectangle whose size is not positive. */
    static final String ERROR_RECTANGLE = "Size of a rectangle not positive: ";
    /** Error start: values that are not an object. */
    static final String ERROR_VALUES = "Values of an object must be an object, found ";

    /** The index of the alternative of a tile layer. */
    private static final int TILES = 0;
    /** The index of the alternative of an object file. */
    private static final int OBJECT_FILE = 0;
    /** The index of the width of a rectangle. */
    private static final int WIDTH = 2;
    /** The index of the height of a rectangle. */
    private static final int HEIGHT = 3;

    /**
     * Reads a layer.
     *
     * @param layer The configuration of the layer.
     * @param width The width of the level, the columns of a tile layer.
     * @param height The height of the level, the rows of a tile layer.
     * @param check The check of the values of the objects, {@code null} for none.
     * @param tilesets The tilesets of the level, against which the cells of a tile layer are checked; {@code null} to
     *            leave the cells unchecked.
     * @param places The reading of the entries, the checkpoints and the exits of the level.
     * @return The layer.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, or a rule of a layer is broken.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a tileset file cannot be read.
     */
    static LevelLayer read(Configuration layer,
                           int width,
                           int height,
                           ValuesCheck check,
                           LevelTilesets tilesets,
                           LevelPlaces places)
    {
        final String name = LevelSchema.LAYER_NAME.read(layer);
        final LevelLayer read;
        if (LevelSchema.LAYER_KIND.read(layer) == TILES)
        {
            read = readTiles(layer, name, width, height, tilesets);
        }
        else
        {
            read = readObjects(layer, name, check, places);
        }
        return read;
    }

    /**
     * Reads a placed object, without the check of its values.
     *
     * @param object The configuration of the object.
     * @return The object.
     * @throws DefinitionException If a member is missing, of the wrong type or refused.
     */
    static LevelObject readObject(Configuration object)
    {
        ResourceKey file = null;
        String id = null;
        if (LevelSchema.DEFINITION.read(object) == OBJECT_FILE)
        {
            file = LevelErrors.key(object, LevelSchema.OBJECT_FILE.getName(), LevelSchema.OBJECT_FILE.read(object));
        }
        else
        {
            id = LevelSchema.OBJECT_ID.read(object);
        }
        final String name = LevelSchema.OBJECT_NAME.read(object);
        final double x = LevelSchema.OBJECT_X.readDouble(object);
        final double y = LevelSchema.OBJECT_Y.readDouble(object);
        return new LevelObject(file, id, name, x, y, readValues(object));
    }

    /**
     * Reads the values of a placed object.
     *
     * @param object The configuration of the object.
     * @return The values, {@code null} when absent.
     * @throws DefinitionException If the values are not an object.
     */
    private static JsonObject readValues(Configuration object)
    {
        final JsonValue values = LevelSchema.VALUES.read(object);
        JsonObject read = null;
        if (values != null)
        {
            if (values.getKind() != JsonValue.Kind.OBJECT)
            {
                throw object.createError(LevelSchema.VALUES.getName(), ERROR_VALUES + values.getKind());
            }
            read = values.asObject();
        }
        return read;
    }

    /**
     * Reads a shape.
     *
     * @param shape The configuration of the shape.
     * @return The shape.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, or the size of a rectangle is
     *             not positive.
     */
    static LevelShape readShape(Configuration shape)
    {
        final String name = LevelSchema.SHAPE_NAME.read(shape);
        final LevelShape.Kind kind = LevelShape.Kind.values()[LevelSchema.SHAPE_KIND.read(shape)];
        final List<Double> coordinates = switch (kind)
        {
            case POINT -> LevelSchema.POINT.read(shape);
            case RECTANGLE -> readRectangle(shape);
            case POLYGON -> flatten(LevelSchema.POLYGON.read(shape));
            case POLYLINE -> flatten(LevelSchema.POLYLINE.read(shape));
        };
        return new LevelShape(name, kind, coordinates);
    }

    /**
     * Reads a tile layer.
     *
     * @param layer The configuration of the layer.
     * @param name The name of the layer.
     * @param width The width of the level.
     * @param height The height of the level.
     * @param tilesets The tilesets of the level, {@code null} to leave the cells unchecked.
     * @return The layer.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, the layer has another number of
     *             rows than the height of the level, or a row is refused, located at the row; or the tileset has
     *             another cell size than the tilesets of the layers before, located at the tileset.
     */
    private static TileLayer readTiles(Configuration layer, String name, int width, int height, LevelTilesets tilesets)
    {
        final String tilesetName = LevelSchema.TILESET.getName();
        final ResourceKey tileset = LevelErrors.key(layer, tilesetName, LevelSchema.TILESET.read(layer));
        TilesetDefinition definition = null;
        if (tilesets != null)
        {
            try
            {
                definition = tilesets.get(tileset);
            }
            catch (final IllegalArgumentException exception)
            {
                final DefinitionException error = layer.createError(tilesetName, exception.getMessage());
                error.initCause(exception);
                throw error;
            }
        }
        final boolean marked = LevelSchema.MARKS.isPresent(layer);
        if (marked)
        {
            // Read before the cells are decoded: a refused cell row then leaves no member unread
            LevelSchema.MARKS.read(layer);
        }
        final int[] cells = readRows(layer, LevelSchema.ROWS, width, height);
        if (definition != null)
        {
            checkTiles(layer, cells, width, height, tileset, definition);
        }
        int[] marks = null;
        if (marked)
        {
            marks = readRows(layer, LevelSchema.MARKS, width, height);
        }
        return new TileLayer(name, tileset, width, cells, marks);
    }

    /**
     * Checks the cells of a tile layer against its tileset.
     *
     * @param layer The configuration of the layer.
     * @param cells The cells of the layer, packed.
     * @param width The width of the level.
     * @param height The height of the level.
     * @param key The key of the tileset.
     * @param tileset The tileset.
     * @throws DefinitionException If a tile is outside the tileset, or a tile is flipped on its diagonal while the
     *             tiles are not square, located at its row.
     */
    private static void checkTiles(Configuration layer,
                                   int[] cells,
                                   int width,
                                   int height,
                                   ResourceKey key,
                                   TilesetDefinition tileset)
    {
        final String rowsName = LevelSchema.ROWS.getName();
        final JsonArray array = layer.getArray(rowsName);
        for (int ty = 0; ty < height; ty++)
        {
            try
            {
                LevelTilesets.checkRow(cells, ty * width, width, key, tileset);
            }
            catch (final IllegalArgumentException exception)
            {
                final DefinitionException error = LevelErrors.at(layer,
                                                                 rowsName,
                                                                 array.get(ty),
                                                                 exception.getMessage());
                error.initCause(exception);
                throw error;
            }
        }
    }

    /**
     * Reads the cells or the marks of a tile layer: the number of rows and the number of cells of each row are checked
     * before the cells are allocated, then the rows are decoded.
     *
     * @param layer The configuration of the layer.
     * @param member The rows of the cells ({@link LevelSchema#ROWS}) or of the marks ({@link LevelSchema#MARKS}).
     * @param width The width of the level.
     * @param height The height of the level.
     * @return The cells, row by row from the bottom, packed, or the marks.
     * @throws DefinitionException If the layer has another number of rows than the height of the level, or a row is
     *             refused, located at the row.
     */
    private static int[] readRows(Configuration layer, Parameter<List<String>> member, int width, int height)
    {
        final String rowsName = member.getName();
        final List<String> rows = member.read(layer);
        if (rows.size() != height)
        {
            throw layer.createError(rowsName,
                                    ERROR_ROWS + rows.size() + " rows, expected " + height
                                              + " (the height of the level)");
        }
        final JsonArray array = layer.getArray(rowsName);
        for (int ty = 0; ty < height; ty++)
        {
            checkRow(layer, member, rows, array, ty, width, null);
        }
        final int[] cells = new int[width * height];
        for (int ty = 0; ty < height; ty++)
        {
            checkRow(layer, member, rows, array, ty, width, cells);
        }
        return cells;
    }

    /**
     * Checks a row: its number of cells, or its cells or its marks while decoding them.
     *
     * @param layer The configuration of the layer.
     * @param member The rows of the cells ({@link LevelSchema#ROWS}) or of the marks ({@link LevelSchema#MARKS}).
     * @param rows The texts of the rows.
     * @param array The rows as read, for the location of the errors.
     * @param ty The row, from {@code 0} at the bottom.
     * @param width The width of the level.
     * @param cells The cells of the layer, where the row is decoded at its place; {@code null} to check only the
     *            number of cells, before the cells are allocated.
     * @throws DefinitionException If the row is refused, located at the row.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private static void checkRow(Configuration layer,
                                 Parameter<List<String>> member,
                                 List<String> rows,
                                 JsonArray array,
                                 int ty,
                                 int width,
                                 int[] cells)
    {
        try
        {
            if (cells == null)
            {
                TileRows.checkCount(rows.get(ty), width);
            }
            else if (member == LevelSchema.MARKS)
            {
                MarkRows.decode(rows.get(ty), width, cells, ty * width);
            }
            else
            {
                TileRows.decode(rows.get(ty), width, cells, ty * width);
            }
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = LevelErrors.at(layer,
                                                             member.getName(),
                                                             array.get(ty),
                                                             exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads an object layer, and checks the values of each object.
     *
     * @param layer The configuration of the layer.
     * @param name The name of the layer.
     * @param check The check of the values of the objects, {@code null} for none.
     * @param places The reading of the entries, the checkpoints and the exits of the level.
     * @return The layer.
     * @throws DefinitionException If a member is missing, of the wrong type or refused, a rule of the entries, the
     *             checkpoints or the exits is broken, or the check refuses values.
     */
    private static ObjectLayer readObjects(Configuration layer, String name, ValuesCheck check, LevelPlaces places)
    {
        final List<Configuration> objectRecords = LevelSchema.OBJECTS.read(layer);
        final JsonArray array = layer.getArray(LevelSchema.OBJECTS.getName());
        final int objectCount = objectRecords.size();
        final List<LevelObject> objects = new ArrayList<>(objectCount);
        for (int i = 0; i < objectCount; i++)
        {
            final LevelObject object = readObject(objectRecords.get(i));
            if (check != null)
            {
                check.check(object, array.get(i).asObject());
            }
            objects.add(object);
        }
        final List<Configuration> shapeRecords = LevelSchema.SHAPES.read(layer);
        final int shapeCount = shapeRecords.size();
        final List<LevelShape> shapes = new ArrayList<>(shapeCount);
        for (int i = 0; i < shapeCount; i++)
        {
            shapes.add(readShape(shapeRecords.get(i)));
        }
        return new ObjectLayer(name,
                               objects,
                               shapes,
                               places.readEntries(layer),
                               places.readCheckpoints(layer),
                               places.readExits(layer));
    }

    /**
     * Reads a rectangle, its size positive.
     *
     * @param shape The configuration of the shape.
     * @return The coordinates of the rectangle.
     * @throws DefinitionException If the rectangle is refused, or its size is not positive.
     */
    private static List<Double> readRectangle(Configuration shape)
    {
        final List<Double> rectangle = LevelSchema.RECTANGLE.read(shape);
        if (rectangle.get(WIDTH).doubleValue() <= 0.0 || rectangle.get(HEIGHT).doubleValue() <= 0.0)
        {
            throw shape.createError(LevelSchema.RECTANGLE.getName(), ERROR_RECTANGLE + rectangle);
        }
        return rectangle;
    }

    /**
     * Gives the coordinates of points in a row.
     *
     * @param points The points, each {@code [x, y]}.
     * @return The coordinates, {@code x0, y0, x1, y1, ...}.
     */
    private static List<Double> flatten(List<List<Double>> points)
    {
        final int count = points.size();
        final List<Double> coordinates = new ArrayList<>(count * 2);
        for (int i = 0; i < count; i++)
        {
            coordinates.addAll(points.get(i));
        }
        return coordinates;
    }

    /**
     * Private constructor.
     */
    private LayerFile()
    {
        throw new UnsupportedOperationException();
    }
}
