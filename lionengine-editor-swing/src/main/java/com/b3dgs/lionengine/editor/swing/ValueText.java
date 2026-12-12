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
package com.b3dgs.lionengine.editor.swing;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * The texts of the values of the inspector: a JSON value written as JSON, a text read as a JSON value, and the text of
 * a color.
 */
final class ValueText
{
    /** The source named by the errors of a value read. */
    static final String SOURCE = "value";
    /** The prefix of the text of a color. */
    private static final char HASH = '#';
    /** The digits of a color without alpha. */
    private static final int RGB_DIGITS = 6;
    /** The digits of a color with alpha. */
    private static final int ARGB_DIGITS = 8;
    /** The radix of the digits of a color. */
    private static final int HEX = 16;
    /** The alpha of an opaque color. */
    private static final int OPAQUE = 0xFF00_0000;
    /** The mask of the red, green and blue of a color. */
    private static final int RGB = 0x00FF_FFFF;

    /**
     * Returns the JSON text of a value.
     *
     * @param value The value, {@code null} for none.
     * @return Its JSON text, compact; empty for {@code null}.
     */
    static String of(JsonValue value)
    {
        final String text;
        if (value == null)
        {
            text = "";
        }
        else
        {
            final JsonWriter writer = new JsonWriter();
            write(writer, value);
            text = new String(writer.toBytes(), StandardCharsets.UTF_8);
        }
        return text;
    }

    /**
     * Returns the text of a value shown in a label: a text as is, any other value as JSON.
     *
     * @param value The value, {@code null} for none.
     * @return The text.
     */
    static String label(JsonValue value)
    {
        return value != null && value.getKind() == JsonValue.Kind.STRING ? value.asString() : of(value);
    }

    /**
     * Reads a JSON value.
     *
     * @param text The JSON text.
     * @return The value.
     * @throws com.b3dgs.lionengine.DefinitionException If the text is not valid JSON, with its line.
     */
    static JsonValue read(String text)
    {
        return new JsonReader().read(text, SOURCE);
    }

    /**
     * Returns a JSON string.
     *
     * @param text The text (never {@code null}).
     * @return The string value.
     */
    static JsonValue string(String text)
    {
        return new JsonReader().read(new JsonWriter().value(text).toBytes(), SOURCE);
    }

    /**
     * Returns the color of a text {@code #RRGGBB} or {@code #AARRGGBB}.
     *
     * @param text The text.
     * @return The color packed {@code 0xAARRGGBB}, opaque without alpha; {@code null} if the text is not a color.
     */
    static Integer color(String text)
    {
        Integer color = null;
        final int digits = text.length() - 1;
        final boolean sized = digits == RGB_DIGITS || digits == ARGB_DIGITS;
        if (sized && text.charAt(0) == HASH && isHex(text))
        {
            final int value = Integer.parseUnsignedInt(text.substring(1), HEX);
            color = Integer.valueOf(digits == RGB_DIGITS ? OPAQUE | value : value);
        }
        return color;
    }

    /**
     * Returns the text of a color.
     *
     * @param argb The color packed {@code 0xAARRGGBB}.
     * @param opaque {@code true} for a color without alpha.
     * @return {@code #RRGGBB} when opaque or its alpha is full, {@code #AARRGGBB} otherwise, in upper case.
     */
    static String color(int argb, boolean opaque)
    {
        final String text;
        if (opaque || (argb & OPAQUE) == OPAQUE)
        {
            text = HASH + String.format(Locale.ROOT, "%06X", Integer.valueOf(argb & RGB));
        }
        else
        {
            text = HASH + String.format(Locale.ROOT, "%08X", Integer.valueOf(argb));
        }
        return text;
    }

    /**
     * Tells whether the characters of a text after its first one are hexadecimal digits.
     *
     * @param text The text.
     * @return {@code true} if every character after the first one is a hexadecimal digit.
     */
    private static boolean isHex(String text)
    {
        boolean hex = true;
        for (int i = 1; i < text.length() && hex; i++)
        {
            hex = Character.digit(text.charAt(i), HEX) >= 0;
        }
        return hex;
    }

    /**
     * Writes a value.
     *
     * @param writer The writer.
     * @param value The value.
     */
    private static void write(JsonWriter writer, JsonValue value)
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
     * Writes an object.
     *
     * @param writer The writer.
     * @param object The object.
     */
    private static void writeObject(JsonWriter writer, JsonObject object)
    {
        writer.beginObject();
        for (int i = 0; i < object.size(); i++)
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
        for (int i = 0; i < array.size(); i++)
        {
            write(writer, array.get(i));
        }
        writer.endArray();
    }

    /**
     * Private constructor.
     */
    private ValueText()
    {
        throw new UnsupportedOperationException();
    }
}
