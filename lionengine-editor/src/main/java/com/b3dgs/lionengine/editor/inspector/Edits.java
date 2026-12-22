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
package com.b3dgs.lionengine.editor.inspector;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.edit.JsonValues;
import com.b3dgs.lionengine.edit.Operation;

/**
 * The operations of a value written through the rule of a field ({@link FieldPath}, ADR-0360, ADR-0362).
 *
 * <p>
 * A value of any kind goes to {@link FieldPath#write(JsonObject, JsonValue)}: a {@code replace} of its pointer when
 * written, else the {@code add} of the first level not written, holding the levels below down to the value (a JSON
 * object, an array and {@code null} included).
 * </p>
 */
final class Edits
{
    /**
     * Returns a value as the rule of a field writes it.
     *
     * @param value A number, a boolean, a text or a {@link JsonValue}.
     * @return A {@link Long} for an integer, a {@link Double} for a real, the value of a single {@link JsonValue} boxed
     *         the same way, a {@link JsonValue} object, array or {@code null}, the value itself otherwise.
     */
    static Object box(Object value)
    {
        final Object boxed;
        if (value instanceof final JsonValue json)
        {
            boxed = switch (json.getKind())
            {
                case LONG -> Long.valueOf(json.asLong());
                case DOUBLE -> Double.valueOf(json.asDouble());
                case BOOLEAN -> Boolean.valueOf(json.asBoolean());
                case STRING -> json.asString();
                default -> json;
            };
        }
        else if (value instanceof Double || value instanceof Float || value instanceof BigDecimal)
        {
            boxed = Double.valueOf(((Number) value).doubleValue());
        }
        else if (value instanceof final Number number)
        {
            boxed = Long.valueOf(number.longValue());
        }
        else
        {
            boxed = value;
        }
        return boxed;
    }

    /**
     * Returns a value as a JSON value.
     *
     * @param value The value, see {@link #box(Object)}.
     * @return The JSON value, a value that is neither a number, a boolean nor a {@link JsonValue} as its text.
     */
    private static JsonValue toJson(Object value)
    {
        return switch (box(value))
        {
            case final JsonValue json -> json;
            case final Long integer -> JsonValues.of(integer.longValue());
            case final Double real -> JsonValues.of(real.doubleValue());
            case final Boolean bool -> JsonValues.of(bool.booleanValue());
            case final Object other -> JsonValues.of(other.toString());
        };
    }

    /**
     * Returns the operation that writes a value at a place.
     *
     * @param path The place.
     * @param root The root of the document.
     * @param value The value, see {@link #box(Object)}.
     * @return The one operation.
     */
    static List<Operation> write(FieldPath path, JsonObject root, Object value)
    {
        return List.of(path.write(root, toJson(value)));
    }

    /**
     * Returns the operations that write the members of one object, its first member through the rule (which adds the
     * object when it is not written), the others added at their pointer.
     *
     * @param paths The places of the members, absent, in one object.
     * @param root The root of the document.
     * @param values The values, in the order of the places.
     * @return The operations.
     */
    static List<Operation> writeAll(List<FieldPath> paths, JsonObject root, List<JsonValue> values)
    {
        final List<Operation> operations = new ArrayList<>();
        for (int i = 0; i < paths.size(); i++)
        {
            if (i == 0)
            {
                operations.addAll(write(paths.get(i), root, values.get(i)));
            }
            else
            {
                operations.add(Operation.add(paths.get(i).getPointer(), values.get(i)));
            }
        }
        return operations;
    }

    /**
     * Private constructor.
     */
    private Edits()
    {
        throw new UnsupportedOperationException();
    }
}
