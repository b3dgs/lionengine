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
import com.b3dgs.lionengine.edit.Operation;

/**
 * The operations of a value written through the rule of a field ({@link FieldPath}, ADR-0360, ADR-0362).
 *
 * <p>
 * A single value goes to {@link FieldPath#write(JsonObject, Object)} as a {@link Long}, a {@link Double}, a
 * {@link Boolean} or a {@link String}: a {@code replace} of its pointer when written, else the {@code add} of the
 * first level not written. A JSON object, an array or {@code null} (a free value, a form of a union, a structure
 * created) is written the same way at its pointer when the level above is written; otherwise the rule first adds the
 * levels above holding an empty text at its place, which a {@code replace} of its pointer then sets, in the same
 * group.
 * </p>
 */
final class Edits
{
    /** The value held at the place of a structure while the rule adds the levels above it. */
    private static final String PLACEHOLDER = "";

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
     * Returns the operations that write a value at a place.
     *
     * @param path The place.
     * @param root The root of the document.
     * @param value The value, see {@link #box(Object)}.
     * @return The operations, one or two.
     */
    static List<Operation> write(FieldPath path, JsonObject root, Object value)
    {
        final Object boxed = box(value);
        final List<Operation> operations = new ArrayList<>(2);
        if (boxed instanceof final JsonValue json)
        {
            final Operation operation = path.write(root, PLACEHOLDER);
            final String pointer = path.getPointer();
            if (!operation.getPath().getText().equals(pointer))
            {
                operations.add(operation);
                operations.add(Operation.replace(pointer, json));
            }
            else if (operation.getKind() == Operation.Kind.ADD)
            {
                operations.add(Operation.add(pointer, json));
            }
            else
            {
                operations.add(Operation.replace(pointer, json));
            }
        }
        else
        {
            operations.add(path.write(root, boxed));
        }
        return operations;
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
