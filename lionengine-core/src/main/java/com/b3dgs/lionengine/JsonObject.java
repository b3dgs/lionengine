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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON object: members with unique names, in document order (ADR-0032, REQ-DEF-001).
 *
 * <p>
 * Members are read by name ({@link #get(String)}) or by index in document order ({@link #getKey(int)},
 * {@link #getValue(int)}), so iterating allocates nothing. Immutable once read.
 * </p>
 *
 * <p>
 * <b>Combined objects</b> (ADR-0379). {@link #merge(JsonObject, JsonObject)} and {@link #with(String, JsonValue)}
 * return a new object whose members are the values of other objects, the same instances: each value keeps its own
 * source, line, column and path, so an error located at a member of a combined object names the document that holds
 * it, such as the values of a placed object written in a level over the parameters of its object definition file. The
 * combined object itself is located at the object it was made from. The objects given are not changed.
 * </p>
 *
 * @since 11.0.0
 */
public final class JsonObject extends JsonValue
{
    /** Member names in document order. */
    private final List<String> keys = new ArrayList<>();
    /** Member values in document order. */
    private final List<JsonValue> values = new ArrayList<>();
    /** Index of each member by name. */
    private final Map<String, Integer> indexes = new HashMap<>();

    /**
     * Creates an empty object, filled by the reader.
     *
     * @param source The source of the document.
     * @param line The line where the object starts, from 1.
     * @param column The column where the object starts, from 1.
     * @param parent The enclosing object or array, {@code null} for the root.
     */
    JsonObject(String source, int line, int column, JsonValue parent)
    {
        super(source, line, column, parent);
    }

    /**
     * Creates an empty object located at another object, filled by {@link #merge(JsonObject, JsonObject)} or
     * {@link #with(String, JsonValue)}.
     *
     * <p>
     * Its source, line and column are those of {@code located}, and {@code located} is its parent: since
     * {@code located} does not hold it, the path names no segment for it and is the path of {@code located}.
     * </p>
     *
     * @param located The object the new one is made from.
     */
    private JsonObject(JsonObject located)
    {
        super(located.getSource(), located.getLine(), located.getColumn(), located);
    }

    /**
     * Returns an object with the members of another object over those of a base object (ADR-0379).
     *
     * <p>
     * The members of {@code base}, in their order, each replaced by the member of the same name of {@code over} when
     * it has one; then the members of {@code over} that {@code base} does not have, in their order. When both values
     * of a name are objects, the member is their merge, built the same way, at any depth; any other value of
     * {@code over}, an array, a {@code null} literal or an object over a value that is not one included, replaces the
     * value of {@code base}.
     * </p>
     *
     * <p>
     * Every value is the instance of its own document, located there; the returned object, and each nested object
     * merged, is located at the object of {@code base} it was made from. Neither object is changed.
     * </p>
     *
     * @param base The base object (never {@code null}).
     * @param over The object whose members replace or complete those of {@code base} (never {@code null}).
     * @return The merged object, a new instance.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public static JsonObject merge(JsonObject base, JsonObject over)
    {
        if (base == null || over == null)
        {
            throw new IllegalArgumentException("Objects to merge must not be null");
        }
        final JsonObject merged = new JsonObject(base);
        final int count = base.size();
        for (int i = 0; i < count; i++)
        {
            final String key = base.getKey(i);
            final JsonValue value = base.getValue(i);
            final JsonValue replacement = over.get(key);
            if (replacement == null)
            {
                merged.add(key, value);
            }
            else
            {
                merged.add(key, mergeValue(value, replacement));
            }
        }
        final int added = over.size();
        for (int i = 0; i < added; i++)
        {
            final String key = over.getKey(i);
            if (!base.has(key))
            {
                merged.add(key, over.getValue(i));
            }
        }
        return merged;
    }

    /**
     * Returns the value of a member of a merge.
     *
     * @param value The value of the base.
     * @param replacement The value of the same name of the other object.
     * @return The merge of both when both are objects, {@code replacement} otherwise.
     */
    private static JsonValue mergeValue(JsonValue value, JsonValue replacement)
    {
        final JsonValue result;
        if (value.getKind() == Kind.OBJECT && replacement.getKind() == Kind.OBJECT)
        {
            result = merge(value.asObject(), replacement.asObject());
        }
        else
        {
            result = replacement;
        }
        return result;
    }

    /**
     * Returns an object with the members of this one, one of them given another value (ADR-0379).
     *
     * <p>
     * The members in their order, the member {@code key} having {@code value}; added last when this object does not
     * have it. The value is the given instance, located in its own document; the returned object is located at this
     * one. This object is not changed.
     * </p>
     *
     * @param key The member name (never {@code null}).
     * @param value The value of the member (never {@code null}; the JSON literal {@code null} is a value).
     * @return The new object.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public JsonObject with(String key, JsonValue value)
    {
        if (key == null || value == null)
        {
            throw new IllegalArgumentException("Member name and value must not be null");
        }
        final JsonObject result = new JsonObject(this);
        final int count = size();
        for (int i = 0; i < count; i++)
        {
            final String name = getKey(i);
            if (name.equals(key))
            {
                result.add(name, value);
            }
            else
            {
                result.add(name, getValue(i));
            }
        }
        if (!has(key))
        {
            result.add(key, value);
        }
        return result;
    }

    @Override
    public Kind getKind()
    {
        return Kind.OBJECT;
    }

    @Override
    public JsonObject asObject()
    {
        return this;
    }

    /**
     * Returns the number of members.
     *
     * @return The number of members.
     */
    public int size()
    {
        return keys.size();
    }

    /**
     * Returns the name of a member.
     *
     * @param index The member index, in document order, in {@code [0, size())}.
     * @return The member name (never {@code null}).
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, size())}.
     */
    public String getKey(int index)
    {
        return keys.get(index);
    }

    /**
     * Returns the value of a member.
     *
     * @param index The member index, in document order, in {@code [0, size())}.
     * @return The member value (never {@code null}; the JSON literal {@code null} is a value).
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, size())}.
     */
    public JsonValue getValue(int index)
    {
        return values.get(index);
    }

    /**
     * Tells whether a member exists.
     *
     * @param key The member name.
     * @return {@code true} if the object has this member, {@code false} otherwise.
     */
    public boolean has(String key)
    {
        return indexes.containsKey(key);
    }

    /**
     * Returns the value of a member.
     *
     * @param key The member name.
     * @return The member value, {@code null} if the object has no such member.
     */
    public JsonValue get(String key)
    {
        final int index = indexOf(key);
        JsonValue value = null;
        if (index >= 0)
        {
            value = values.get(index);
        }
        return value;
    }

    /**
     * Returns the index of a member.
     *
     * @param key The member name.
     * @return The member index in document order, {@code -1} if absent.
     */
    int indexOf(String key)
    {
        final Integer index = indexes.get(key);
        int result = -1;
        if (index != null)
        {
            result = index.intValue();
        }
        return result;
    }

    /**
     * Adds a member. The reader has checked that the name is new.
     *
     * @param key The member name.
     * @param value The member value.
     */
    void add(String key, JsonValue value)
    {
        indexes.put(key, Integer.valueOf(keys.size()));
        keys.add(key);
        values.add(value);
    }

    @Override
    void appendSegment(StringBuilder path, JsonValue child)
    {
        final int count = values.size();
        for (int i = 0; i < count; i++)
        {
            if (values.get(i) == child)
            {
                JsonPath.appendKey(path, keys.get(i));
            }
        }
    }
}
