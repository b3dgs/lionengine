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

import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Writes the model of a level as a level file, {@code lionengine.level} version {@value LevelReader#VERSION}
 * (ADR-0333, ADR-0380, REQ-EDIT-008).
 *
 * <p>
 * The file is written by the {@link JsonWriter} of {@code core}, in its one layout (two spaces of indentation, one
 * member or element per line, so one row of cells per line), the members in the order of the schema of the format
 * ({@link LevelReader#getSchema()}), with only the members that differ from their default: a {@code tileSize} of
 * {@link TileMap#DEFAULT_TILE_SIZE}, a square grid, a flat ground, an empty list of layers, of shapes, of entries, of
 * checkpoints, of exits, of emitters or of backgrounds, a transition {@link Transition#FADE}, no music, no name of an
 * object, empty values and empty properties are left out; the {@code objects} of an object layer are always written,
 * as they tell its kind. A model written then read again gives an equal model, and a file read then written gives the
 * same bytes when it was written by this writer.
 * </p>
 *
 * <p>
 * An object, as {@link TileBlocksWriter} and the writer of the tilesets (ADR-0475). Not thread-safe: one thread at a
 * time; the writer reuses its buffer from one file to the next.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelWriter
{
    /** The JSON writer, reset for each file. */
    private final JsonWriter writer = new JsonWriter();

    /**
     * Creates a writer.
     *
     * @since 11.0.0
     */
    public LevelWriter()
    {
        super();
    }

    /**
     * Writes a level.
     *
     * @param level The level (never {@code null}).
     * @return The level file, in UTF-8, a new array owned by the caller.
     * @throws IllegalArgumentException If the level is {@code null}.
     * @throws IllegalStateException If the file would be larger than the document limit of the {@code JsonWriter}.
     * @since 11.0.0
     */
    public byte[] write(Level level)
    {
        Checks.notNull(level, "Level");
        writer.reset();
        writer.beginObject();
        writer.name(Configuration.FORMAT).value(LevelReader.FORMAT);
        writer.name(Configuration.VERSION).value(LevelReader.VERSION);
        writer.name(LevelSchema.WIDTH.getName()).value(level.width());
        writer.name(LevelSchema.HEIGHT.getName()).value(level.height());
        if (Double.compare(level.tileSize(), TileMap.DEFAULT_TILE_SIZE) != 0)
        {
            writer.name(LevelSchema.TILE_SIZE.getName()).value(level.tileSize());
        }
        writeGrid(level.grid());
        HeightRows.write(writer, level.heights());
        final List<LevelLayer> layers = level.layers();
        if (!layers.isEmpty())
        {
            writer.name(LevelSchema.LAYERS.getName()).beginArray();
            final int count = layers.size();
            for (int i = 0; i < count; i++)
            {
                writeLayer(layers.get(i));
            }
            writer.endArray();
        }
        if (level.properties().size() > 0)
        {
            writer.name(LevelSchema.PROPERTIES.getName());
            writer.value(level.properties());
        }
        writeReferences(level.references());
        writer.endObject();
        return writer.toBytes();
    }

    /**
     * Writes the shape of the grid, nothing for square cells.
     *
     * @param grid The grid.
     */
    private void writeGrid(LevelGrid grid)
    {
        if (!grid.isSquare())
        {
            writer.name(LevelSchema.GRID_MEMBER.getName()).beginObject();
            writer.name(LevelSchema.GRID_SHAPE.getName()).value(grid.shape().name());
            writer.name(LevelSchema.GRID_CELL_WIDTH.getName()).value(grid.cellWidth());
            writer.name(LevelSchema.GRID_CELL_HEIGHT.getName()).value(grid.cellHeight());
            if (grid.sideLength() != 0)
            {
                writer.name(LevelSchema.GRID_SIDE_LENGTH.getName()).value(grid.sideLength());
            }
            if (grid.stagger() != null)
            {
                writer.name(LevelSchema.GRID_STAGGER.getName()).value(grid.stagger().name());
            }
            writer.endObject();
        }
    }

    /**
     * Writes a layer.
     *
     * @param layer The layer.
     */
    private void writeLayer(LevelLayer layer)
    {
        writer.beginObject();
        writer.name(LevelSchema.LAYER_NAME.getName()).value(layer.name());
        if (layer instanceof final TileLayer tiles)
        {
            writer.name(LevelSchema.TILESET.getName()).value(tiles.tileset().path());
            writer.name(LevelSchema.ROWS.getName()).beginArray();
            final int height = tiles.height();
            for (int ty = 0; ty < height; ty++)
            {
                writer.value(tiles.getRow(ty));
            }
            writer.endArray();
            if (tiles.hasMarks())
            {
                writer.name(LevelSchema.MARKS.getName()).beginArray();
                for (int ty = 0; ty < height; ty++)
                {
                    writer.value(tiles.getMarksRow(ty));
                }
                writer.endArray();
            }
        }
        else if (layer instanceof final ObjectLayer objects)
        {
            writeObjectLayer(objects);
        }
        writer.endObject();
    }

    /**
     * Writes the members of an object layer: its objects, always, its shapes, its entries, its checkpoints and its
     * exits.
     *
     * @param layer The layer.
     */
    private void writeObjectLayer(ObjectLayer layer)
    {
        writer.name(LevelSchema.OBJECTS.getName()).beginArray();
        final List<LevelObject> objects = layer.objects();
        final int objectCount = objects.size();
        for (int i = 0; i < objectCount; i++)
        {
            writeObject(objects.get(i));
        }
        writer.endArray();
        final List<LevelShape> shapes = layer.shapes();
        if (!shapes.isEmpty())
        {
            writer.name(LevelSchema.SHAPES.getName()).beginArray();
            final int shapeCount = shapes.size();
            for (int i = 0; i < shapeCount; i++)
            {
                writeShape(shapes.get(i));
            }
            writer.endArray();
        }
        PlacesWriter.write(writer, layer);
    }

    /**
     * Writes a placed object.
     *
     * @param object The object.
     */
    private void writeObject(LevelObject object)
    {
        writer.beginObject();
        if (object.file() != null)
        {
            writer.name(LevelSchema.OBJECT_FILE.getName()).value(object.file().path());
        }
        else
        {
            writer.name(LevelSchema.OBJECT_ID.getName()).value(object.id());
        }
        if (object.name() != null)
        {
            writer.name(LevelSchema.OBJECT_NAME.getName()).value(object.name());
        }
        writer.name(LevelSchema.OBJECT_X.getName()).value(object.x());
        writer.name(LevelSchema.OBJECT_Y.getName()).value(object.y());
        if (object.values().size() > 0)
        {
            writer.name(LevelSchema.VALUES.getName());
            writer.value(object.values());
        }
        writer.endObject();
    }

    /**
     * Writes a shape.
     *
     * @param shape The shape.
     */
    private void writeShape(LevelShape shape)
    {
        writer.beginObject();
        writer.name(LevelSchema.SHAPE_NAME.getName()).value(shape.name());
        final List<Double> coordinates = shape.coordinates();
        final int count = coordinates.size();
        final LevelShape.Kind kind = shape.kind();
        writer.name(LevelSchema.SHAPE_KIND.getMembers(kind.ordinal()).get(0).getName()).beginArray();
        if (kind == LevelShape.Kind.POINT || kind == LevelShape.Kind.RECTANGLE)
        {
            for (int i = 0; i < count; i++)
            {
                writer.value(coordinates.get(i).doubleValue());
            }
        }
        else
        {
            for (int i = 0; i < count; i += 2)
            {
                writer.beginArray();
                writer.value(coordinates.get(i).doubleValue());
                writer.value(coordinates.get(i + 1).doubleValue());
                writer.endArray();
            }
        }
        writer.endArray();
        writer.endObject();
    }

    /**
     * Writes the references of a level.
     *
     * @param references The references.
     */
    private void writeReferences(LevelReferences references)
    {
        final List<LevelEmitter> particles = references.particles();
        if (!particles.isEmpty())
        {
            writer.name(LevelSchema.PARTICLES.getName()).beginArray();
            final int count = particles.size();
            for (int i = 0; i < count; i++)
            {
                final LevelEmitter emitter = particles.get(i);
                writer.beginObject();
                writer.name(LevelSchema.EMITTER_FILE.getName()).value(emitter.file().path());
                writer.name(LevelSchema.EMITTER_X.getName()).value(emitter.x());
                writer.name(LevelSchema.EMITTER_Y.getName()).value(emitter.y());
                writer.endObject();
            }
            writer.endArray();
        }
        writeKeys(LevelSchema.BACKGROUNDS, references.backgrounds());
        if (references.music() != null)
        {
            writer.name(LevelSchema.MUSIC.getName()).value(references.music().path());
        }
    }

    /**
     * Writes a list of keys, if not empty.
     *
     * @param parameter The parameter of the list.
     * @param keys The keys.
     */
    private void writeKeys(Parameter<?> parameter, List<ResourceKey> keys)
    {
        if (!keys.isEmpty())
        {
            writer.name(parameter.getName()).beginArray();
            final int count = keys.size();
            for (int i = 0; i < count; i++)
            {
                writer.value(keys.get(i).path());
            }
            writer.endArray();
        }
    }
}
