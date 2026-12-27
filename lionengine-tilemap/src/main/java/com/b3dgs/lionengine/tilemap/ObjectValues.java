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

import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;

/**
 * The typed reads of the custom values of a map object, kept as texts by its loader: a value that is not of the type
 * asked for is an error naming the object, the property and the value (REQ-MAP-010, REQ-MAP-015, ADR-0462).
 */
final class ObjectValues
{
    /** What a number is called in an error. */
    private static final String NUMBER = "a number";
    /** The text of {@code true}. */
    private static final String TRUE = "true";
    /** The text of {@code false}. */
    private static final String FALSE = "false";

    /**
     * Private constructor.
     */
    private ObjectValues()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Reads an integer.
     *
     * @param values The values of the object, by name.
     * @param object The description of the object, for the error.
     * @param key The name of the value.
     * @param defaultValue The value without it.
     * @return The integer, or the default value.
     * @throws DefinitionException If the value is not an integer of an {@code int}.
     */
    static int getInt(Map<String, String> values, String object, String key, int defaultValue)
    {
        final String text = values.get(key);
        if (text == null)
        {
            return defaultValue;
        }
        try
        {
            return Integer.parseInt(text);
        }
        catch (final NumberFormatException exception)
        {
            throw error("an integer", text, object, key, exception);
        }
    }

    /**
     * Reads a number.
     *
     * @param values The values of the object, by name.
     * @param object The description of the object, for the error.
     * @param key The name of the value.
     * @param defaultValue The value without it.
     * @return The number, or the default value.
     * @throws DefinitionException If the value is not a number, or is not finite.
     */
    static double getDouble(Map<String, String> values, String object, String key, double defaultValue)
    {
        final String text = values.get(key);
        if (text == null)
        {
            return defaultValue;
        }
        final double value;
        try
        {
            value = Double.parseDouble(text);
        }
        catch (final NumberFormatException exception)
        {
            throw error(NUMBER, text, object, key, exception);
        }
        if (!Double.isFinite(value))
        {
            throw error(NUMBER, text, object, key, null);
        }
        return value;
    }

    /**
     * Reads a boolean.
     *
     * @param values The values of the object, by name.
     * @param object The description of the object, for the error.
     * @param key The name of the value.
     * @param defaultValue The value without it.
     * @return The boolean, or the default value.
     * @throws DefinitionException If the value is neither {@code true} nor {@code false}.
     */
    static boolean getBoolean(Map<String, String> values, String object, String key, boolean defaultValue)
    {
        final String text = values.get(key);
        if (text != null && !TRUE.equals(text) && !FALSE.equals(text))
        {
            throw error("true or false", text, object, key, null);
        }
        return text == null ? defaultValue : TRUE.equals(text);
    }

    /**
     * Creates the error of a value of another type.
     *
     * @param expected The type expected.
     * @param text The value.
     * @param object The description of the object.
     * @param key The name of the value.
     * @param cause The cause, {@code null} for none.
     * @return The error, to throw.
     */
    private static DefinitionException error(String expected, String text, String object, String key, Throwable cause)
    {
        final DefinitionException error = new DefinitionException("Property not " + expected + ": " + text,
                                                                  object,
                                                                  key);
        if (cause != null)
        {
            error.initCause(cause);
        }
        return error;
    }
}
