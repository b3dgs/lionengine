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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * The entities of the {@code Entities} layers of an LDtk level, read and checked (REQ-MAP-015, ADR-0229, ADR-0267).
 *
 * <p>
 * Layer fields read: {@code __type}, {@code __gridSize} and {@code __cHei} (positive), {@code entityInstances}. Entity
 * fields read: {@code __identifier}, {@code iid}, {@code px} (two numbers, the position of the pivot in pixels from
 * the top-left corner of the layer, Y down), {@code __pivot} (two numbers in {@code [0, 1]}), {@code width} and
 * {@code height} (zero or positive integers, in pixels) and {@code fieldInstances}, each with its
 * {@code __identifier}, its {@code __type} and its {@code __value}. Other fields are ignored, the offsets of the layer
 * as for the tile layers.
 * </p>
 *
 * <p>
 * Conversions: the rectangle of an entity has its left edge at {@code px[0] - __pivot[0] * width} and its top edge at
 * {@code px[1] - __pivot[1] * height}; in cells of the grid of its layer from the bottom-left corner, Y up, its
 * {@code x} is the left edge over the grid, its {@code y} is {@code __cHei} less its bottom edge over the grid, its
 * size the size in pixels over the grid. The texts of the fields are those of {@link LdtkEntity}. Refused: a field of
 * an unknown type, an array of an unknown element type, a value of the wrong JSON kind, a point without its integers
 * {@code cx} and {@code cy}, a reference without its {@code entityIid}, a tile whose rectangle is not one cell of the
 * grid of its tileset.
 * </p>
 */
final class LdtkEntities
{
    /** Field of the type of a layer or a field. */
    private static final String TYPE = "__type";
    /** Field of the identifier of an entity or a field. */
    private static final String IDENTIFIER = "__identifier";
    /** Field of the size of a cell of a layer. */
    private static final String GRID = "__gridSize";
    /** Field of the height of a layer in cells. */
    private static final String ROWS = "__cHei";
    /** Field of the entities of a layer. */
    private static final String ENTITIES = "entityInstances";
    /** Type of an entities layer. */
    private static final String TYPE_ENTITIES = "Entities";
    /** Field of the instance identifier of an entity. */
    private static final String IID = "iid";
    /** Field of the position of the pivot of an entity. */
    private static final String POSITION = "px";
    /** Field of the pivot of an entity. */
    private static final String PIVOT = "__pivot";
    /** Field of the width of an entity. */
    private static final String WIDTH = "width";
    /** Field of the height of an entity. */
    private static final String HEIGHT = "height";
    /** Field of the fields of an entity. */
    private static final String FIELDS = "fieldInstances";
    /** Field of the value of a field. */
    private static final String VALUE = "__value";
    /** Type of an integer field. */
    private static final String INT = "Int";
    /** Type of a number field. */
    private static final String FLOAT = "Float";
    /** Type of a boolean field. */
    private static final String BOOL = "Bool";
    /** Type of a text field. */
    private static final String STRING = "String";
    /** Type of a text field of several lines. */
    private static final String MULTILINES = "Multilines";
    /** Type of a color field. */
    private static final String COLOR = "Color";
    /** Type of a file field. */
    private static final String FILE_PATH = "FilePath";
    /** Type of a point field. */
    private static final String POINT = "Point";
    /** Type of a reference field. */
    private static final String ENTITY_REF = "EntityRef";
    /** Type of a tile field. */
    private static final String TILE = "Tile";
    /** Prefix of the type of a value of an enum of the project. */
    private static final String LOCAL_ENUM = "LocalEnum.";
    /** Prefix of the type of a value of an external enum. */
    private static final String EXTERN_ENUM = "ExternEnum.";
    /** Prefix of the type of an array field. */
    private static final String ARRAY = "Array<";
    /** Suffix of the type of an array field. */
    private static final String ARRAY_END = ">";
    /** Field of the column of a point. */
    private static final String POINT_X = "cx";
    /** Field of the row of a point, from the top. */
    private static final String POINT_Y = "cy";
    /** Field of the entity of a reference. */
    private static final String ENTITY_IID = "entityIid";
    /** Text of an element of an array without value. */
    private static final String NO_VALUE = "";
    /** The center of a cell, from its edge, in cells. */
    private static final double CENTER = 0.5;

    /** The project, for the tilesets of the tile fields. */
    private final LdtkProject project;
    /** The size of a cell of the layer, in pixels. */
    private final int cellSize;
    /** The height of the layer, in cells. */
    private final int layerHeight;

    /**
     * Reads the grid of an entities layer.
     *
     * @param layer The layer instance.
     * @param project The project, for the tilesets of the tile fields.
     * @throws com.b3dgs.lionengine.DefinitionException If the grid or the height is missing or not positive.
     */
    private LdtkEntities(Configuration layer, LdtkProject project)
    {
        super();

        this.project = project;
        cellSize = TiledTileset.readPositive(layer, GRID);
        layerHeight = TiledTileset.readPositive(layer, ROWS);
    }

    /**
     * Reads the entities of the {@code Entities} layers of a level, from the bottom layer: LDtk lists them from the top
     * one; the entities of a layer in the order of the file.
     *
     * @param instances The layer instances of the level, whose types are known.
     * @param project The project, for the tilesets of the tile fields.
     * @return The entities; unmodifiable.
     * @throws com.b3dgs.lionengine.DefinitionException If a layer, an entity or a field is not valid.
     */
    static List<LdtkEntity> read(JsonArray instances, LdtkProject project)
    {
        final List<LdtkEntity> entities = new ArrayList<>();
        for (int i = instances.size() - 1; i >= 0; i--)
        {
            final Configuration layer = new Configuration(instances.get(i).asObject());
            if (TYPE_ENTITIES.equals(layer.getString(TYPE)))
            {
                new LdtkEntities(layer, project).readLayer(layer.getArray(ENTITIES), entities);
            }
        }
        return Collections.unmodifiableList(entities);
    }

    /**
     * Tells whether a type, not an array, is one of the types read.
     *
     * @param type The type.
     * @return {@code true} if the type is read.
     */
    private static boolean isKnown(String type)
    {
        return switch (type)
        {
            case INT, FLOAT, BOOL, STRING, MULTILINES, COLOR, FILE_PATH, POINT, ENTITY_REF, TILE -> true;
            default -> type.startsWith(LOCAL_ENUM) || type.startsWith(EXTERN_ENUM);
        };
    }

    /**
     * Returns the type of the elements of a field, checking that it is read.
     *
     * @param field The field, for the error.
     * @param type The type of the field.
     * @return The type of its elements for an array field, the type itself otherwise.
     * @throws com.b3dgs.lionengine.DefinitionException If the type, or the type of the elements, is not read.
     */
    private static String elementType(Configuration field, String type)
    {
        String element = type;
        if (type.startsWith(ARRAY) && type.endsWith(ARRAY_END))
        {
            element = type.substring(ARRAY.length(), type.length() - ARRAY_END.length());
        }
        if (!isKnown(element))
        {
            throw field.createError(TYPE, "Unknown field type: " + type);
        }
        return element;
    }

    /**
     * Reads an array member of two values.
     *
     * @param entity The entity.
     * @param name The member.
     * @param what The name of the member in the message.
     * @return The array, of two values.
     * @throws com.b3dgs.lionengine.DefinitionException If the member is missing, not an array, or not of two values.
     */
    private static JsonArray readPair(Configuration entity, String name, String what)
    {
        final JsonArray pair = entity.getArray(name);
        if (pair.size() != 2)
        {
            throw entity.createError(name, "Entity " + what + " not two numbers");
        }
        return pair;
    }

    /**
     * Reads a coordinate of the pivot of an entity.
     *
     * @param entity The entity, for the error.
     * @param value The coordinate.
     * @return The coordinate, in {@code [0, 1]}.
     * @throws com.b3dgs.lionengine.DefinitionException If the coordinate is not a number or outside {@code [0, 1]}.
     */
    private static double readPivot(Configuration entity, JsonValue value)
    {
        final double pivot = value.asDouble();
        if (pivot < 0.0 || pivot > 1.0)
        {
            throw entity.createError(PIVOT, "Entity pivot not in [0, 1]: " + pivot);
        }
        return pivot;
    }

    /**
     * Reads the entities of a layer.
     *
     * @param instances The entity instances of the layer.
     * @param entities The entities read, receiving those of the layer.
     * @throws com.b3dgs.lionengine.DefinitionException If an entity or a field is not valid.
     */
    private void readLayer(JsonArray instances, List<LdtkEntity> entities)
    {
        final int count = instances.size();
        for (int i = 0; i < count; i++)
        {
            entities.add(readEntity(new Configuration(instances.get(i).asObject())));
        }
    }

    /**
     * Reads an entity: its rectangle from its pivot, in cells from the bottom-left corner, Y up, and its fields.
     *
     * @param entity The entity instance.
     * @return The entity.
     * @throws com.b3dgs.lionengine.DefinitionException If a field of the entity, or one of its fields, is not valid.
     */
    private LdtkEntity readEntity(Configuration entity)
    {
        final String identifier = entity.getString(IDENTIFIER);
        final String iid = entity.getString(IID);
        final JsonArray position = readPair(entity, POSITION, "position");
        final JsonArray pivot = readPair(entity, PIVOT, "pivot");
        final double pivotX = readPivot(entity, pivot.get(0));
        final double pivotY = readPivot(entity, pivot.get(1));
        final int width = TiledTileset.readNotNegative(entity, WIDTH);
        final int height = TiledTileset.readNotNegative(entity, HEIGHT);
        final double left = position.get(0).asDouble() - pivotX * width;
        final double bottom = position.get(1).asDouble() - pivotY * height + height;
        final Map<String, String> fields = new LinkedHashMap<>();
        final Map<String, List<String>> arrays = new LinkedHashMap<>();
        readFields(entity.getArray(FIELDS), fields, arrays);
        final double size = cellSize;
        return new LdtkEntity(identifier,
                              iid,
                              left / size,
                              layerHeight - bottom / size,
                              width / size,
                              height / size,
                              Collections.unmodifiableMap(fields),
                              Collections.unmodifiableMap(arrays));
    }

    /**
     * Reads the fields of an entity; a field without value is left out, and the first of an identifier is kept.
     *
     * @param instances The field instances.
     * @param fields The fields that are not arrays, receiving their texts.
     * @param arrays The array fields, receiving the texts of their elements.
     * @throws com.b3dgs.lionengine.DefinitionException If a field is not valid.
     */
    private void readFields(JsonArray instances, Map<String, String> fields, Map<String, List<String>> arrays)
    {
        final int count = instances.size();
        for (int i = 0; i < count; i++)
        {
            final JsonObject raw = instances.get(i).asObject();
            final Configuration field = new Configuration(raw);
            final String name = field.getString(IDENTIFIER);
            final String type = field.getString(TYPE);
            final String element = elementType(field, type);
            if (LdtkProject.isSet(raw, VALUE))
            {
                final JsonValue value = raw.get(VALUE);
                if (element.equals(type))
                {
                    fields.putIfAbsent(name, text(value, type));
                }
                else
                {
                    arrays.putIfAbsent(name, texts(value.asArray(), element));
                }
            }
        }
    }

    /**
     * Returns the texts of the elements of an array field.
     *
     * @param values The elements.
     * @param type The type of the elements.
     * @return The text of each element, empty for an element without value; unmodifiable.
     * @throws com.b3dgs.lionengine.DefinitionException If an element is not valid.
     */
    private List<String> texts(JsonArray values, String type)
    {
        final int count = values.size();
        final List<String> texts = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final JsonValue value = values.get(i);
            if (value.isNull())
            {
                texts.add(NO_VALUE);
            }
            else
            {
                texts.add(text(value, type));
            }
        }
        return Collections.unmodifiableList(texts);
    }

    /**
     * Returns the text of a value of a field.
     *
     * @param value The value, not {@code null}.
     * @param type The type of the value, not an array.
     * @return The text.
     * @throws com.b3dgs.lionengine.DefinitionException If the value is of the wrong JSON kind or not valid.
     */
    private String text(JsonValue value, String type)
    {
        return switch (type)
        {
            case INT -> Long.toString(value.asLong());
            case FLOAT -> Double.toString(value.asDouble());
            case BOOL -> Boolean.toString(value.asBoolean());
            case POINT -> point(new Configuration(value.asObject()));
            case ENTITY_REF -> new Configuration(value.asObject()).getString(ENTITY_IID);
            case TILE -> Integer.toString(LdtkTileset.tileOf(project, new Configuration(value.asObject())));
            default -> value.asString();
        };
    }

    /**
     * Returns the text of a point: the center of its cell, in cells from the bottom-left corner, Y up.
     *
     * @param point The point, its cell {@code cx} and {@code cy} from the top-left corner.
     * @return The text {@code x,y}.
     * @throws com.b3dgs.lionengine.DefinitionException If a coordinate is missing or not an integer.
     */
    private String point(Configuration point)
    {
        final double x = point.getInt(POINT_X) + CENTER;
        final double y = layerHeight - CENTER - point.getInt(POINT_Y);
        return Double.toString(x) + ',' + Double.toString(y);
    }
}
