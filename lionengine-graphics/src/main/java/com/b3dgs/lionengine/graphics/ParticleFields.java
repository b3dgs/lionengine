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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * The members of one JSON object of a particle definition file, read by name with their kind checked, every member
 * read being remembered so that the unknown ones are reported at the end (ADR-0032, ADR-0213).
 *
 * <p>
 * Every error is a {@link DefinitionException} located at the faulty value (file, line, column and JSON path) that
 * names the field, written with the dotted names of the groups that hold it ({@code size.start}).
 * </p>
 *
 * @since 11.0.0
 */
final class ParticleFields
{
    /** Member that documents the file, ignored. */
    private static final String COMMENT = "comment";
    /** Error start: a member the loader does not read. */
    private static final String ERROR_UNKNOWN = "Unknown field";
    /** Error start: a value of the wrong kind. */
    private static final String ERROR_KIND = "Expected ";
    /** Length of a color, {@code #RRGGBB}. */
    private static final int COLOR_LENGTH = 7;
    /** Radix of the color digits. */
    private static final int HEXADECIMAL = 16;
    /** First character of a color. */
    private static final char HASH = '#';
    /** Elements of a range written as an array. */
    private static final int RANGE_SIZE = 2;

    /** The object read. */
    private final JsonObject object;
    /** Whether each member, by index, was read. */
    private final boolean[] read;
    /** Prefix of the names of the members in errors: empty, or a group name and a dot. */
    private final String prefix;

    /**
     * Creates the fields of an object.
     *
     * @param object The object (never {@code null}).
     * @param prefix The prefix of the names of the members in errors, empty for the root.
     */
    ParticleFields(JsonObject object, String prefix)
    {
        super();

        this.object = object;
        this.prefix = prefix;
        read = new boolean[object.size()];
    }

    /**
     * Finds a member and marks it as read.
     *
     * @param name The member name.
     * @return The value, {@code null} if the member is missing.
     */
    JsonValue find(String name)
    {
        JsonValue value = null;
        final int count = object.size();
        for (int i = 0; value == null && i < count; i++)
        {
            if (name.equals(object.getKey(i)))
            {
                read[i] = true;
                value = object.getValue(i);
            }
        }
        return value;
    }

    /**
     * Creates the error of a value.
     *
     * @param value The faulty value.
     * @param message The description.
     * @param name The member name.
     * @return The error, to throw.
     */
    DefinitionException error(JsonValue value, String message, String name)
    {
        return new DefinitionException(message, value, null, prefix + name);
    }

    /**
     * Creates the error of a value refused by the definition builder, keeping the refusal as its cause.
     *
     * @param value The faulty value.
     * @param refusal The refusal of the builder.
     * @param name The member name.
     * @return The error, to throw.
     */
    DefinitionException error(JsonValue value, IllegalArgumentException refusal, String name)
    {
        final DefinitionException error = error(value, refusal.getMessage(), name);
        error.initCause(refusal);
        return error;
    }

    /**
     * Opens a member that must be an object, as the fields of a group.
     *
     * @param value The value of the member.
     * @param name The member name.
     * @return The fields of the group.
     * @throws DefinitionException If the value is not an object.
     */
    ParticleFields group(JsonValue value, String name)
    {
        if (value.getKind() != JsonValue.Kind.OBJECT)
        {
            throw error(value, kind(JsonValue.Kind.OBJECT, value), name);
        }
        return new ParticleFields(value.asObject(), prefix + name + '.');
    }

    /**
     * Reads a number.
     *
     * @param name The member name.
     * @param fallback The value when the member is missing.
     * @return The number.
     * @throws DefinitionException If the member is not a number.
     */
    double number(String name, double fallback)
    {
        final JsonValue value = find(name);
        double result = fallback;
        if (value != null)
        {
            result = toNumber(value, name);
        }
        return result;
    }

    /**
     * Reads a number or a range.
     *
     * @param name The member name.
     * @param fallback The value when the member is missing.
     * @return The range, a number being a range of one value.
     * @throws DefinitionException If the member is not a number nor an array of two numbers in order.
     */
    ParticleRange range(String name, ParticleRange fallback)
    {
        final JsonValue value = find(name);
        ParticleRange result = fallback;
        if (value != null)
        {
            result = toRange(value, name);
        }
        return result;
    }

    /**
     * Reads a whole number.
     *
     * @param name The member name.
     * @param fallback The value when the member is missing.
     * @return The number.
     * @throws DefinitionException If the member is not an integer that fits an {@code int}.
     */
    int integer(String name, int fallback)
    {
        final JsonValue value = find(name);
        int result = fallback;
        if (value != null)
        {
            if (value.getKind() != JsonValue.Kind.LONG)
            {
                throw error(value, kind(JsonValue.Kind.LONG, value), name);
            }
            result = value.asInt();
        }
        return result;
    }

    /**
     * Reads a color written {@code #RRGGBB}.
     *
     * @param name The member name.
     * @param fallback The value when the member is missing.
     * @return The color, packed {@code 0xRRGGBB}.
     * @throws DefinitionException If the member is not a color.
     */
    int color(String name, int fallback)
    {
        final JsonValue value = find(name);
        int result = fallback;
        if (value != null)
        {
            result = toColor(value, name);
        }
        return result;
    }

    /**
     * Reads a value of an enumeration, by its name.
     *
     * @param <T> The enumeration type.
     * @param name The member name.
     * @param fallback The value when the member is missing.
     * @param type The enumeration type.
     * @return The value.
     * @throws DefinitionException If the member is not the name of a value of the enumeration.
     */
    <T extends Enum<T>> T choice(String name, T fallback, Class<T> type)
    {
        final JsonValue value = find(name);
        T result = fallback;
        if (value != null)
        {
            result = toChoice(value, name, type);
        }
        return result;
    }

    /**
     * Reads a pair of numbers.
     *
     * @param value The value.
     * @param name The member name.
     * @return The two numbers.
     * @throws DefinitionException If the value is not an array of two numbers.
     */
    double[] pair(JsonValue value, String name)
    {
        final JsonArray array = toPair(value, name);
        return new double[]
        {
            toNumber(array.get(0), name), toNumber(array.get(1), name)
        };
    }

    /**
     * Checks that every member was read, but the comment, here only.
     *
     * @throws DefinitionException On the first member not read, in document order.
     */
    void checkAllRead()
    {
        final int count = object.size();
        for (int i = 0; i < count; i++)
        {
            final String name = object.getKey(i);
            if (!read[i] && !COMMENT.equals(name))
            {
                throw error(object.getValue(i), ERROR_UNKNOWN, name);
            }
        }
    }

    /**
     * Converts a value to a number.
     *
     * @param value The value.
     * @param name The member name.
     * @return The number.
     * @throws DefinitionException If the value is not a number.
     */
    double toNumber(JsonValue value, String name)
    {
        final JsonValue.Kind kind = value.getKind();
        if (kind != JsonValue.Kind.LONG && kind != JsonValue.Kind.DOUBLE)
        {
            throw error(value, kind("a number", value), name);
        }
        return value.asDouble();
    }

    /**
     * Converts a value to a range.
     *
     * @param value The value.
     * @param name The member name.
     * @return The range.
     * @throws DefinitionException If the value is not a number nor an array of two numbers in order.
     */
    ParticleRange toRange(JsonValue value, String name)
    {
        final ParticleRange range;
        if (value.getKind() == JsonValue.Kind.ARRAY)
        {
            final JsonArray array = toPair(value, name);
            try
            {
                range = new ParticleRange(toNumber(array.get(0), name), toNumber(array.get(1), name));
            }
            catch (final IllegalArgumentException exception)
            {
                throw error(value, exception, name);
            }
        }
        else
        {
            range = ParticleRange.of(toNumber(value, name));
        }
        return range;
    }

    /**
     * Converts a value to an array of two elements.
     *
     * @param value The value.
     * @param name The member name.
     * @return The array.
     * @throws DefinitionException If the value is not an array of two elements.
     */
    private JsonArray toPair(JsonValue value, String name)
    {
        if (value.getKind() != JsonValue.Kind.ARRAY)
        {
            throw error(value, kind("a number or an array of two numbers", value), name);
        }
        final JsonArray array = value.asArray();
        if (array.size() != RANGE_SIZE)
        {
            throw error(value, "Expected two numbers, found " + array.size(), name);
        }
        return array;
    }

    /**
     * Converts a value to a color.
     *
     * @param value The value.
     * @param name The member name.
     * @return The color.
     * @throws DefinitionException If the value is not a string written {@code #RRGGBB}.
     */
    private int toColor(JsonValue value, String name)
    {
        if (value.getKind() != JsonValue.Kind.STRING)
        {
            throw error(value, kind(JsonValue.Kind.STRING, value), name);
        }
        final String text = value.asString();
        boolean valid = text.length() == COLOR_LENGTH && text.charAt(0) == HASH;
        for (int i = 1; valid && i < COLOR_LENGTH; i++)
        {
            valid = Character.digit(text.charAt(i), HEXADECIMAL) >= 0;
        }
        if (!valid)
        {
            throw error(value, "Invalid color, expected #RRGGBB: " + text, name);
        }
        return Integer.parseInt(text.substring(1), HEXADECIMAL);
    }

    /**
     * Converts a value to a value of an enumeration.
     *
     * @param <T> The enumeration type.
     * @param value The value.
     * @param name The member name.
     * @param type The enumeration type.
     * @return The value.
     * @throws DefinitionException If the value is not the name of a value of the enumeration.
     */
    private <T extends Enum<T>> T toChoice(JsonValue value, String name, Class<T> type)
    {
        if (value.getKind() != JsonValue.Kind.STRING)
        {
            throw error(value, kind(JsonValue.Kind.STRING, value), name);
        }
        final String text = value.asString();
        final T[] constants = type.getEnumConstants();
        for (int i = 0; i < constants.length; i++)
        {
            if (constants[i].name().equals(text))
            {
                return constants[i];
            }
        }
        final StringBuilder expected = new StringBuilder();
        for (int i = 0; i < constants.length; i++)
        {
            if (i > 0)
            {
                expected.append(", ");
            }
            expected.append(constants[i].name());
        }
        throw error(value, "Unknown value " + text + ", expected one of " + expected, name);
    }

    /**
     * Describes a value of the wrong kind.
     *
     * @param expected The expected kind.
     * @param value The value.
     * @return The message.
     */
    private static String kind(JsonValue.Kind expected, JsonValue value)
    {
        return kind(describe(expected), value);
    }

    /**
     * Describes a kind of value.
     *
     * @param kind The kind.
     * @return The description.
     */
    private static String describe(JsonValue.Kind kind)
    {
        return switch (kind)
        {
            case OBJECT -> "an object";
            case ARRAY -> "an array";
            case STRING -> "a string";
            case LONG -> "an integer";
            case DOUBLE -> "a real number";
            case BOOLEAN -> "a boolean";
            default -> "null";
        };
    }

    /**
     * Describes a value of the wrong kind.
     *
     * @param expected What was expected.
     * @param value The value.
     * @return The message.
     */
    private static String kind(String expected, JsonValue value)
    {
        return ERROR_KIND + expected + ", found " + describe(value.getKind());
    }
}
