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

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * The content of the JSON values a level keeps as read, its properties and the values of its objects: their equality
 * and hash by content, and their writing.
 *
 * <p>
 * Two values are equal when they are of the same kind with the same content: the same members in the same order, the
 * same elements, the same text, the same integer, the same real number ({@link Double#compare(double, double)}), the
 * same boolean. An integer and a real number are of two kinds ({@code 3} and {@code 3.0} differ), as the writer writes
 * them. Their location in their document is not compared.
 * </p>
 */
final class JsonContent
{
    /** An object without member, shared: the properties and the values of a level that has none. */
    static final JsonObject EMPTY = new JsonReader().read("{}", "lionengine.level").asObject();

    /** Multiplier of the hash of the elements of a composite value. */
    private static final int HASH = 31;

    /**
     * Tells whether two values have the same content.
     *
     * @param first The first value (never {@code null}).
     * @param second The second value (never {@code null}).
     * @return {@code true} if both are of the same kind with the same content.
     */
    static boolean same(JsonValue first, JsonValue second)
    {
        final JsonValue.Kind kind = first.getKind();
        if (kind != second.getKind())
        {
            return false;
        }
        return switch (kind)
        {
            case OBJECT -> equalObjects(first.asObject(), second.asObject());
            case ARRAY -> equalArrays(first.asArray(), second.asArray());
            case STRING -> first.asString().equals(second.asString());
            case LONG -> first.asLong() == second.asLong();
            case DOUBLE -> Double.compare(first.asDouble(), second.asDouble()) == 0;
            case BOOLEAN -> first.asBoolean() == second.asBoolean();
            case NULL -> true;
        };
    }

    /**
     * Returns the hash of the content of a value, consistent with {@link #same(JsonValue, JsonValue)}.
     *
     * @param value The value (never {@code null}).
     * @return The hash.
     */
    static int hash(JsonValue value)
    {
        return switch (value.getKind())
        {
            case OBJECT -> hashObject(value.asObject());
            case ARRAY -> hashArray(value.asArray());
            case STRING -> value.asString().hashCode();
            case LONG -> Long.hashCode(value.asLong());
            case DOUBLE -> Double.hashCode(value.asDouble());
            case BOOLEAN -> Boolean.hashCode(value.asBoolean());
            case NULL -> 0;
        };
    }

    /**
     * Writes a value: its members in their order, its elements, its text, its number or its literal.
     *
     * @param writer The writer, where a value may be written (never {@code null}).
     * @param value The value (never {@code null}).
     */
    static void write(JsonWriter writer, JsonValue value)
    {
        switch (value.getKind())
        {
            case OBJECT -> writeObject(writer, value.asObject());
            case ARRAY -> writeArray(writer, value.asArray());
            case STRING -> writer.value(value.asString());
            case LONG -> writer.value(value.asLong());
            case DOUBLE -> writer.value(value.asDouble());
            case BOOLEAN -> writer.value(value.asBoolean());
            default -> writer.nullValue();
        }
    }

    /**
     * Tells whether two objects have the same members in the same order.
     *
     * @param first The first object.
     * @param second The second object.
     * @return {@code true} if equal.
     */
    private static boolean equalObjects(JsonObject first, JsonObject second)
    {
        final int count = first.size();
        boolean equal = count == second.size();
        for (int i = 0; equal && i < count; i++)
        {
            equal = first.getKey(i).equals(second.getKey(i)) && same(first.getValue(i), second.getValue(i));
        }
        return equal;
    }

    /**
     * Tells whether two arrays have the same elements.
     *
     * @param first The first array.
     * @param second The second array.
     * @return {@code true} if equal.
     */
    private static boolean equalArrays(JsonArray first, JsonArray second)
    {
        final int count = first.size();
        boolean equal = count == second.size();
        for (int i = 0; equal && i < count; i++)
        {
            equal = same(first.get(i), second.get(i));
        }
        return equal;
    }

    /**
     * Returns the hash of an object.
     *
     * @param object The object.
     * @return The hash of its members.
     */
    private static int hashObject(JsonObject object)
    {
        int hash = 1;
        final int count = object.size();
        for (int i = 0; i < count; i++)
        {
            hash = HASH * hash + object.getKey(i).hashCode();
            hash = HASH * hash + hash(object.getValue(i));
        }
        return hash;
    }

    /**
     * Returns the hash of an array.
     *
     * @param array The array.
     * @return The hash of its elements.
     */
    private static int hashArray(JsonArray array)
    {
        int hash = 1;
        final int count = array.size();
        for (int i = 0; i < count; i++)
        {
            hash = HASH * hash + hash(array.get(i));
        }
        return hash;
    }

    /**
     * Writes an object.
     *
     * @param writer The writer.
     * @param object The object.
     */
    private static void writeObject(JsonWriter writer, JsonObject object)
    {
        writer.beginObject();
        final int count = object.size();
        for (int i = 0; i < count; i++)
        {
            writer.name(object.getKey(i));
            write(writer, object.getValue(i));
        }
        writer.endObject();
    }

    /**
     * Writes an array.
     *
     * @param writer The writer.
     * @param array The array.
     */
    private static void writeArray(JsonWriter writer, JsonArray array)
    {
        writer.beginArray();
        final int count = array.size();
        for (int i = 0; i < count; i++)
        {
            write(writer, array.get(i));
        }
        writer.endArray();
    }

    /**
     * Private constructor.
     */
    private JsonContent()
    {
        throw new UnsupportedOperationException();
    }
}
