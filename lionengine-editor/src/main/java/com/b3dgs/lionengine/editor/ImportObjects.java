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
package com.b3dgs.lionengine.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * Turns the objects of a Tiled map or the entities of an LDtk level into the object layer of an imported level
 * (level-format.md, "Import of Tiled and LDtk").
 *
 * <p>
 * An object takes the first entry of the import table of the game ({@link LevelData#getImports()}, in their
 * order) of its type whose property has the value of the entry; else the first entry of its type alone. It becomes an
 * object of the definition of the entry, named by its Tiled name if it has one, at its center in meters (its position
 * in cells times the tile size of the level), with the values {@link ImportValues} converts. An object of no entry
 * becomes a shape named after its type (after its name if it has no type): a rectangle when its width and height are
 * positive (a Tiled rectangle, ellipse or tile object, an LDtk entity of a size), else a point at its center; an
 * object with neither a type nor a name is left out. What an object leaves to review ({@link ImportNote}) is reported,
 * one line each with the file and the object, and kept in the {@code comment} of the object or the shape.
 * </p>
 */
final class ImportObjects
{
    /** The name of the object layer of an imported level, above its tile layers. */
    static final String LAYER = "objects";
    /** Reason of the properties of a shape. */
    static final String SHAPE = "no entry of the import table for its type: a shape holds no value";
    /** Reason of the name of a shape. */
    static final String SHAPE_NAME = "a shape is named after its type";
    /** Start of a comment. */
    private static final String TO_REVIEW = "To review: ";
    /** Separator of the parts of a line of review. */
    private static final String COLON = ": ";
    /** Separator of the notes of a comment. */
    private static final String SEPARATOR = "; ";
    /** Quote of a name. */
    private static final String QUOTE = "\"";
    /** The JSON path of the layers of a level file, up to the index of a layer. */
    private static final String LAYERS = "$.layers[";

    /**
     * Returns the entry of the import table an object matches.
     *
     * @param imports The import table, in its order.
     * @param object The object.
     * @return The first entry of its type whose property has the value of the entry, else the first entry of its type
     *         alone, {@code null} if none.
     */
    static LevelImport match(List<LevelImport> imports, SourceObject object)
    {
        LevelImport found = null;
        LevelImport alone = null;
        final int count = imports.size();
        for (int i = 0; found == null && i < count; i++)
        {
            final LevelImport entry = imports.get(i);
            if (entry.type().equals(object.type()))
            {
                if (entry.property() == null)
                {
                    alone = alone == null ? entry : alone;
                }
                else if (entry.value().equals(object.properties().get(entry.property())))
                {
                    found = entry;
                }
            }
        }
        return found == null ? alone : found;
    }

    /**
     * Describes an object in a line of review.
     *
     * @param index The index of the object, in the order the loader gives them.
     * @param object The object.
     * @return {@code object N type "name"}, the parts it has.
     */
    private static String describe(int index, SourceObject object)
    {
        final StringBuilder text = new StringBuilder("object ").append(index);
        if (!object.type().isEmpty())
        {
            text.append(' ').append(object.type());
        }
        if (!object.name().isEmpty())
        {
            text.append(' ').append(QUOTE).append(object.name()).append(QUOTE);
        }
        return text.toString();
    }

    /**
     * Returns the comment of the notes of an object.
     *
     * @param notes The notes.
     * @return The comment, {@code null} if there is no note.
     */
    private static String comment(List<ImportNote> notes)
    {
        String comment = null;
        if (!notes.isEmpty())
        {
            final StringBuilder text = new StringBuilder(TO_REVIEW);
            final int count = notes.size();
            for (int i = 0; i < count; i++)
            {
                if (i > 0)
                {
                    text.append(SEPARATOR);
                }
                text.append(notes.get(i).describe());
            }
            comment = text.toString();
        }
        return comment;
    }

    /** The import table of the game. */
    private final List<LevelImport> imports;
    /** The converter of the properties. */
    private final ImportValues values;
    /** The source file as given, for the lines of review. */
    private final String source;
    /** The side of a tile, in meters. */
    private final double tileSize;
    /** The objects, in the order of the source. */
    private final List<LevelObject> objects = new ArrayList<>();
    /** The comment of each object, {@code null} for none. */
    private final List<String> objectComments = new ArrayList<>();
    /** The shapes, in the order of the source. */
    private final List<LevelShape> shapes = new ArrayList<>();
    /** The comment of each shape, {@code null} for none. */
    private final List<String> shapeComments = new ArrayList<>();
    /** The lines of review. */
    private final List<String> review = new ArrayList<>();

    /**
     * Creates the builder of the object layer.
     *
     * @param registry The registry of the game, its import table.
     * @param values The converter of the properties.
     * @param source The source file as given, for the lines of review.
     * @param tileSize The side of a tile, in meters.
     */
    ImportObjects(EditorRegistry registry, ImportValues values, String source, double tileSize)
    {
        super();

        imports = registry.getLevels().getImports();
        this.values = values;
        this.source = source;
        this.tileSize = tileSize;
    }

    /**
     * Builds the object layer of the objects of the source.
     *
     * @param read The objects, in the order the loader gives them.
     * @return The layer {@value #LAYER}, {@code null} if it would be empty.
     * @throws com.b3dgs.lionengine.DefinitionException If an object file of the import table is not valid JSON.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an object file of the import table is missing.
     * @throws IllegalArgumentException If an entry of the import table names an id that is not {@code namespace:name}.
     */
    ObjectLayer build(List<SourceObject> read)
    {
        final int count = read.size();
        for (int i = 0; i < count; i++)
        {
            final SourceObject object = read.get(i);
            final List<ImportNote> notes = new ArrayList<>();
            final LevelImport entry = match(imports, object);
            if (entry != null)
            {
                final JsonObject converted = values.convert(entry, object, notes);
                final String name = object.name().isEmpty() ? null : object.name();
                objects.add(new LevelObject(entry.file(),
                                            entry.id(),
                                            name,
                                            object.centerX() * tileSize,
                                            object.centerY() * tileSize,
                                            converted));
                objectComments.add(comment(notes));
            }
            else if (object.type().isEmpty() && object.name().isEmpty())
            {
                review.add(line(i, object, "no type and no name, left out"));
            }
            else
            {
                shapes.add(shape(object, notes));
                shapeComments.add(comment(notes));
            }
            final int noteCount = notes.size();
            for (int j = 0; j < noteCount; j++)
            {
                review.add(line(i, object, notes.get(j).describe()));
            }
        }
        final ObjectLayer layer;
        if (objects.isEmpty() && shapes.isEmpty())
        {
            layer = null;
        }
        else
        {
            layer = new ObjectLayer(LAYER, objects, shapes);
        }
        return layer;
    }

    /**
     * Returns the comments of the objects and shapes of the layer, by their JSON path in the level file.
     *
     * @param layer The index of the object layer in the level.
     * @return The comments, by the path of their object or shape.
     */
    Map<String, String> getComments(int layer)
    {
        final Map<String, String> comments = new HashMap<>();
        put(comments, LAYERS + layer + "].objects[", objectComments);
        put(comments, LAYERS + layer + "].shapes[", shapeComments);
        return comments;
    }

    /**
     * Returns the lines of review of the objects.
     *
     * @return The lines, in the order of the objects; unmodifiable.
     */
    List<String> getReview()
    {
        return Collections.unmodifiableList(review);
    }

    /**
     * Returns a line of review of an object.
     *
     * @param index The index of the object, in the order the loader gives them.
     * @param object The object.
     * @param text What to review.
     * @return {@code source: object N type "name": text}.
     */
    private String line(int index, SourceObject object, String text)
    {
        return source + COLON + describe(index, object) + COLON + text;
    }

    /**
     * Adds the comments of a list to the comments by path.
     *
     * @param comments The comments by path.
     * @param prefix The path of the list, up to its opening bracket.
     * @param list The comment of each element, {@code null} for none.
     */
    private static void put(Map<String, String> comments, String prefix, List<String> list)
    {
        final int count = list.size();
        for (int i = 0; i < count; i++)
        {
            final String comment = list.get(i);
            if (comment != null)
            {
                comments.put(prefix + i + "]", comment);
            }
        }
    }

    /**
     * Creates the shape of an object of no entry, noting what it cannot hold.
     *
     * @param object The object, with a type or a name.
     * @param notes The list receiving the notes.
     * @return The shape: a rectangle for an object of an area, else a point at its center.
     */
    private LevelShape shape(SourceObject object, List<ImportNote> notes)
    {
        final String name;
        if (object.type().isEmpty())
        {
            name = object.name();
        }
        else
        {
            name = object.type();
            if (!object.name().isEmpty() && !object.name().equals(name))
            {
                notes.add(new ImportNote("name", object.name(), SHAPE_NAME));
            }
        }
        for (final Map.Entry<String, String> property : object.properties().entrySet())
        {
            notes.add(note(object, property.getKey(), property.getValue()));
        }
        for (final Map.Entry<String, List<String>> array : object.arrays().entrySet())
        {
            notes.add(note(object, array.getKey(), ImportValues.text(array.getValue())));
        }
        final List<Double> coordinates;
        if (object.hasArea())
        {
            coordinates = List.of(Double.valueOf(object.x() * tileSize),
                                  Double.valueOf(object.y() * tileSize),
                                  Double.valueOf(object.width() * tileSize),
                                  Double.valueOf(object.height() * tileSize));
        }
        else
        {
            coordinates = List.of(Double.valueOf(object.centerX() * tileSize),
                                  Double.valueOf(object.centerY() * tileSize));
        }
        return new LevelShape(name, object.hasArea() ? LevelShape.Kind.RECTANGLE : LevelShape.Kind.POINT, coordinates);
    }

    /**
     * Creates the note of a property of a shape.
     *
     * @param object The object.
     * @param name The name of the property.
     * @param text The text of its value.
     * @return The note: a reference to another entity, or a value a shape cannot hold.
     */
    private static ImportNote note(SourceObject object, String name, String text)
    {
        return new ImportNote(name, text, object.references().contains(name) ? ImportValues.REFERENCE : SHAPE);
    }
}
