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
package com.b3dgs.lionengine.edit;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * JSON values made from a number, a boolean or a text, and compared by content (ADR-0468): the values of the
 * {@link Operation}s and of the changes of a {@link FieldPath}.
 *
 * <p>
 * A value of {@code core} comes from a document, so a value is made here by writing it and reading it back: it is
 * located at the line 1 of a source named {@code value}. An integer stays an integer and a real a real, even
 * {@code 1.0}, so that a parameter declared as an integer is never written as a real number.
 * </p>
 *
 * <p>
 * Stateless and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class JsonValues
{
    /** Source of the values made. */
    private static final String SOURCE = "value";
    /** Reader of the values made; immutable and thread-safe. */
    private static final JsonReader READER = new JsonReader();

    /**
     * Creates an integer.
     *
     * @param value The integer.
     * @return The value, of the kind {@link JsonValue.Kind#LONG}.
     */
    public static JsonValue of(long value)
    {
        return read(new JsonWriter().value(value));
    }

    /**
     * Creates a real number.
     *
     * @param value The real number, finite.
     * @return The value, of the kind {@link JsonValue.Kind#DOUBLE} even when integral.
     * @throws IllegalArgumentException If the value is not finite.
     */
    public static JsonValue of(double value)
    {
        return read(new JsonWriter().value(value));
    }

    /**
     * Creates a boolean.
     *
     * @param value The boolean.
     * @return The value, of the kind {@link JsonValue.Kind#BOOLEAN}.
     */
    public static JsonValue of(boolean value)
    {
        return read(new JsonWriter().value(value));
    }

    /**
     * Creates a text.
     *
     * @param value The text (never {@code null}).
     * @return The value, of the kind {@link JsonValue.Kind#STRING}.
     * @throws IllegalArgumentException If the text is {@code null} or refused by {@link JsonWriter#value(String)}.
     */
    public static JsonValue of(String value)
    {
        return read(new JsonWriter().value(value));
    }

    /**
     * Tells whether two values hold the same content, wherever they are in their documents: the same kind, the same
     * text, number or boolean, the same elements in the same order, the same members whatever their order. An integer
     * and a real are of different kinds; a {@code test} {@link Operation} compares them by value.
     *
     * @param first The first value (never {@code null}).
     * @param second The second value (never {@code null}).
     * @return {@code true} if they hold the same content.
     */
    public static boolean same(JsonValue first, JsonValue second)
    {
        if (first.getKind() != second.getKind())
        {
            return false;
        }
        return switch (first.getKind())
        {
            case OBJECT -> sameObject(first.asObject(), second.asObject());
            case ARRAY -> sameArray(first.asArray(), second.asArray());
            case STRING -> first.asString().equals(second.asString());
            case LONG -> first.asLong() == second.asLong();
            case DOUBLE -> Double.compare(first.asDouble(), second.asDouble()) == 0;
            case BOOLEAN -> first.asBoolean() == second.asBoolean();
            default -> true;
        };
    }

    /**
     * Reads back the one value written.
     *
     * @param writer The writer holding a complete document of one value.
     * @return The value read.
     */
    private static JsonValue read(JsonWriter writer)
    {
        return READER.read(writer.toBytes(), SOURCE);
    }

    /**
     * Compares two objects.
     *
     * @param first The first object.
     * @param second The second object.
     * @return {@code true} if they have the same members with the same contents.
     */
    private static boolean sameObject(JsonObject first, JsonObject second)
    {
        boolean same = first.size() == second.size();
        for (int i = 0; same && i < first.size(); i++)
        {
            final String key = first.getKey(i);
            same = second.has(key) && same(first.getValue(i), second.get(key));
        }
        return same;
    }

    /**
     * Compares two arrays.
     *
     * @param first The first array.
     * @param second The second array.
     * @return {@code true} if they have the same elements in the same order.
     */
    private static boolean sameArray(JsonArray first, JsonArray second)
    {
        boolean same = first.size() == second.size();
        for (int i = 0; same && i < first.size(); i++)
        {
            same = same(first.get(i), second.get(i));
        }
        return same;
    }

    /**
     * Private constructor.
     */
    private JsonValues()
    {
        throw new UnsupportedOperationException();
    }
}
