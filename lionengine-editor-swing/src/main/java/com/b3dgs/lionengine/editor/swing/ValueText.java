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

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.graphics.Argb;

/**
 * The texts of the values of the inspector: a JSON value written as JSON, a text read as a JSON value, and the text of
 * a color.
 */
final class ValueText
{
    /** The source named by the errors of a value read. */
    static final String SOURCE = "value";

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
            text = new String(new JsonWriter().value(value).toBytes(), StandardCharsets.UTF_8);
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
        return Argb.isColor(text) ? Integer.valueOf(Argb.parse(text)) : null;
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
        return opaque ? Argb.toRgbText(argb) : Argb.toText(argb);
    }

    /**
     * Private constructor.
     */
    private ValueText()
    {
        throw new UnsupportedOperationException();
    }
}
