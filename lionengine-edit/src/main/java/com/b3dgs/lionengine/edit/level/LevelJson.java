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
package com.b3dgs.lionengine.edit.level;

import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelGrid;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileHeights;

/**
 * The JSON of the parts of a level as the engine writes them (ADR-0382, ADR-0436): a layer, the rows and the marks of
 * a tile layer, the heights of the ground, a placed object, a shape, an entry, a checkpoint and an exit, each written
 * in a level of its own by {@link LevelWriter} and read back, so that a group of {@link LevelEdits} holds a part
 * exactly as a level file of the engine writes it, the cells of a row in the encoding of {@code level}; and the model
 * of a level document, read by {@link LevelReader}.
 */
final class LevelJson
{
    /** Member of the layers of a level. */
    static final String LAYERS = "layers";
    /** Member of the rows of a tile layer. */
    static final String ROWS = "rows";
    /** Member of the marks of a tile layer (REQ-MAP-023). */
    static final String MARKS = "marks";
    /** Member of the heights of the ground of a level (REQ-MAP-030). */
    static final String HEIGHTS = "heights";
    /** Member of the objects of an object layer. */
    static final String OBJECTS = "objects";
    /** Member of the shapes of an object layer. */
    static final String SHAPES = "shapes";
    /** Member of the properties of a level. */
    static final String PROPERTIES = "properties";
    /** Source of the values written. */
    static final String SOURCE = "level edits";
    /** The empty object. */
    static final JsonObject EMPTY = new JsonReader().read("{}", SOURCE).asObject();
    /** Name of the layer of a part written alone. */
    private static final String PART = "part";
    /** Side of a tile of a level written for a part, in meters. */
    private static final double TILE_SIZE = 1.0;

    /**
     * Reads the model of a level document, its properties left out: they are the game's, read through the schema it
     * gives, and no gesture of {@link LevelEdits} reads them.
     *
     * @param root The root of the level document (never {@code null}).
     * @return The level, without properties.
     * @throws com.b3dgs.lionengine.DefinitionException If the root is not a valid level.
     */
    static Level read(JsonObject root)
    {
        JsonObject level = root;
        if (root.has(PROPERTIES))
        {
            level = root.with(PROPERTIES, EMPTY);
        }
        return LevelReader.read(level, null, null);
    }

    /**
     * Returns the layers of a level of one layer, as written.
     *
     * @param layer The layer; a tile layer gives the size of the level.
     * @return The array of the one layer.
     */
    static JsonArray writtenLayers(LevelLayer layer)
    {
        int width = 1;
        int height = 1;
        if (layer instanceof final TileLayer tiles)
        {
            width = tiles.width();
            height = tiles.height();
        }
        final Level level = new Level(width, height, TILE_SIZE, List.of(layer), null, null);
        return new JsonReader().read(new LevelWriter().write(level), SOURCE).asObject().get(LAYERS).asArray();
    }

    /**
     * Returns a layer, as written.
     *
     * @param layer The layer.
     * @return The layer object.
     */
    static JsonObject layer(LevelLayer layer)
    {
        return writtenLayers(layer).get(0).asObject();
    }

    /**
     * Returns the rows of a tile layer, as written.
     *
     * @param layer The tile layer.
     * @return The texts of its rows, from the bottom.
     */
    static JsonArray writtenRows(TileLayer layer)
    {
        return layer(layer).get(ROWS).asArray();
    }

    /**
     * Returns the marks of a tile layer, as written.
     *
     * @param layer The tile layer.
     * @return The texts of its marks rows, from the bottom, {@code null} when no cell has a mark.
     */
    static JsonArray writtenMarks(TileLayer layer)
    {
        final JsonObject written = layer(layer);
        JsonArray marks = null;
        if (written.has(MARKS))
        {
            marks = written.get(MARKS).asArray();
        }
        return marks;
    }

    /**
     * Returns the heights of the ground of a level, as written.
     *
     * @param grid The grid of the level, not square.
     * @param heights The heights.
     * @return The object of the step and of the rows, from the bottom.
     */
    static JsonObject writtenHeights(LevelGrid grid, TileHeights heights)
    {
        final Level level = new Level(heights.getWidth(),
                                      heights.getHeight(),
                                      TILE_SIZE,
                                      List.of(),
                                      null,
                                      null,
                                      grid,
                                      heights);
        return new JsonReader().read(new LevelWriter().write(level), SOURCE).asObject().get(HEIGHTS).asObject();
    }

    /**
     * Returns a placed object, as written.
     *
     * @param object The object.
     * @return The object, as an element of {@code objects}.
     */
    static JsonObject object(LevelObject object)
    {
        return layer(new ObjectLayer(PART, List.of(object), List.of())).get(OBJECTS).asArray().get(0).asObject();
    }

    /**
     * Returns the shapes member of an object layer holding one shape, as written.
     *
     * @param shape The shape.
     * @return The array of the one shape.
     */
    static JsonArray writtenShapes(LevelShape shape)
    {
        return layer(new ObjectLayer(PART, List.of(), List.of(shape))).get(SHAPES).asArray();
    }

    /**
     * Returns the entries member of an object layer holding one entry, as written.
     *
     * @param entry The entry.
     * @return The array of the one entry.
     */
    static JsonArray writtenEntries(LevelEntry entry)
    {
        final ObjectLayer part = new ObjectLayer(PART, List.of(), List.of(), List.of(entry), List.of(), List.of());
        return layer(part).get(PlaceEdits.ENTRIES).asArray();
    }

    /**
     * Returns the checkpoints member of an object layer holding one checkpoint, as written.
     *
     * @param checkpoint The checkpoint.
     * @return The array of the one checkpoint.
     */
    static JsonArray writtenCheckpoints(LevelCheckpoint checkpoint)
    {
        final ObjectLayer part = new ObjectLayer(PART,
                                                 List.of(),
                                                 List.of(),
                                                 List.of(),
                                                 List.of(checkpoint),
                                                 List.of());
        return layer(part).get(PlaceEdits.CHECKPOINTS).asArray();
    }

    /**
     * Returns the exits member of an object layer holding one exit, as written.
     *
     * @param exit The exit.
     * @return The array of the one exit.
     */
    static JsonArray writtenExits(LevelExit exit)
    {
        final ObjectLayer part = new ObjectLayer(PART, List.of(), List.of(), List.of(), List.of(), List.of(exit));
        return layer(part).get(PlaceEdits.EXITS).asArray();
    }

    /**
     * Private constructor.
     */
    private LevelJson()
    {
        throw new UnsupportedOperationException();
    }
}
