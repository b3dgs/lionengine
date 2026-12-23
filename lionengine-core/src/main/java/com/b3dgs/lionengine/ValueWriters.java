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
package com.b3dgs.lionengine;

import java.util.List;
import java.util.Map;

/**
 * Makes the JSON value of a value of a {@link Parameter}, the reverse of its read (ADR-0481). The value made is not
 * checked here: the parameter reads it back.
 */
final class ValueWriters
{
    /** Error start: a value of another type than its parameter, or {@code null}. */
    static final String ERROR_VALUE = "Not a value of the type ";

    /** Separator of the type and the value in an error. */
    private static final String SEPARATOR = ": ";
    /** Source of the values made. */
    private static final String MADE = "value";

    /**
     * Makes the JSON value of a value.
     *
     * @param parameter The parameter of the value: a member, an element, an entry of a map or a form of a union.
     * @param value The value.
     * @return The JSON value.
     * @throws IllegalArgumentException If the value is {@code null}, of another type, or a number that is not finite.
     */
    static JsonValue toJson(Parameter<?> parameter, Object value)
    {
        final Parameter.Type type = parameter.getType();
        if (!UnionForms.valueClass(type).isInstance(value))
        {
            throw createError(type, value);
        }
        return switch (type)
        {
            case OBJECT -> ((Configuration) value).getJson();
            case LIST -> toArray(parameter.getElement(), (List<?>) value);
            case RANGE -> toRange(parameter.getElement(), (List<?>) value);
            case MAP -> toObject(parameter, (Map<?, ?>) value);
            case UNION -> toForm(parameter, value);
            case VALUE -> (JsonValue) value;
            default -> toScalar(type, value);
        };
    }

    /**
     * Makes the JSON value of a number, a boolean, a color or a text.
     *
     * @param type The type of the value.
     * @param value The value, of the class of its type.
     * @return The JSON value.
     * @throws IllegalArgumentException If the value is a number that is not finite.
     */
    private static JsonValue toScalar(Parameter.Type type, Object value)
    {
        return switch (type)
        {
            case INTEGER, LONG -> JsonValue.of(((Number) value).longValue());
            case REAL -> JsonValue.of(((Double) value).doubleValue());
            case BOOLEAN -> JsonValue.of(((Boolean) value).booleanValue());
            case COLOR -> JsonValue.of(ColorText.toText(((Integer) value).intValue()));
            default -> JsonValue.of((String) value);
        };
    }

    /**
     * Creates the error of a value that is not of its type.
     *
     * @param type The type.
     * @param value The value.
     * @return The error, to throw.
     */
    private static IllegalArgumentException createError(Parameter.Type type, Object value)
    {
        return new IllegalArgumentException(ERROR_VALUE + type + SEPARATOR + value);
    }

    /**
     * Creates an empty JSON object.
     *
     * @return The object.
     */
    static JsonObject createObject()
    {
        return new JsonObject(MADE, 1, 1, null);
    }

    /**
     * Makes the JSON array of a list.
     *
     * @param item The element.
     * @param list The list.
     * @return The array.
     */
    private static JsonValue toArray(Parameter<?> item, List<?> list)
    {
        final JsonArray array = new JsonArray(MADE, 1, 1, null);
        final int count = list.size();
        for (int i = 0; i < count; i++)
        {
            array.add(toJson(item, list.get(i)));
        }
        return array;
    }

    /**
     * Makes the JSON value of a range: one number when its two numbers are the same.
     *
     * @param item The numbers of the range.
     * @param range The minimum and the maximum.
     * @return The number, or the array of the numbers.
     */
    private static JsonValue toRange(Parameter<?> item, List<?> range)
    {
        final JsonValue json;
        if (range.size() == 2 && range.get(0) != null && range.get(0).equals(range.get(1)))
        {
            json = toJson(item, range.get(0));
        }
        else
        {
            json = toArray(item, range);
        }
        return json;
    }

    /**
     * Makes the JSON object of a map.
     *
     * @param parameter The parameter of the map.
     * @param map The map, in the order to write.
     * @return The object.
     * @throws IllegalArgumentException If a key is {@code null}, or is the comment that the read skips.
     */
    private static JsonValue toObject(Parameter<?> parameter, Map<?, ?> map)
    {
        final JsonObject object = createObject();
        for (final Map.Entry<?, ?> entry : map.entrySet())
        {
            final Object key = entry.getKey();
            if (key == null || parameter.isCommentSkipped() && Configuration.COMMENT.equals(key))
            {
                throw createError(parameter.getType(), map);
            }
            object.add(key.toString(), toJson(parameter.getElement(), entry.getValue()));
        }
        return object;
    }

    /**
     * Makes the JSON value of a value of a union: the one of its form.
     *
     * @param union The union.
     * @param value The value.
     * @return The JSON value.
     * @throws IllegalArgumentException If the value has no form.
     */
    private static JsonValue toForm(Parameter<?> union, Object value)
    {
        final int form = union.formOf(value);
        if (form < 0)
        {
            throw createError(union.getType(), value);
        }
        return toJson(union.getForms().get(form), value);
    }

    /**
     * Private constructor.
     */
    private ValueWriters()
    {
        throw new UnsupportedOperationException();
    }
}
