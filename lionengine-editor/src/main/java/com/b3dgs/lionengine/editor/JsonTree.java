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
package com.b3dgs.lionengine.editor;

import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * Writes a JSON value read by the {@link com.b3dgs.lionengine.JsonReader} back through a {@link JsonWriter}, member by
 * member in their order, so that a document written by the {@code JsonWriter} and read again is written to the same
 * bytes; a text of review can be added as the last member {@value Configuration#COMMENT} of chosen objects, which no
 * reader of the engine reads (level-format.md decision 16).
 */
final class JsonTree
{
    /**
     * Writes a value.
     *
     * @param writer The writer.
     * @param value The value.
     */
    static void write(JsonWriter writer, JsonValue value)
    {
        write(writer, value, Map.of());
    }

    /**
     * Writes a value, adding a comment to the objects of some paths.
     *
     * @param writer The writer.
     * @param value The value.
     * @param comments The text of the comment of each object to comment, by the JSON path of the object
     *            ({@link JsonValue#getPath()}); an object of no entry is written as it is.
     */
    static void write(JsonWriter writer, JsonValue value, Map<String, String> comments)
    {
        switch (value.getKind())
        {
            case OBJECT -> writeObject(writer, value.asObject(), comments);
            case ARRAY -> writeArray(writer, value.asArray(), comments);
            case STRING -> writer.value(value.asString());
            case LONG -> writer.value(value.asLong());
            case DOUBLE -> writer.value(value.asDouble());
            case BOOLEAN -> writer.value(value.asBoolean());
            default -> writer.nullValue();
        }
    }

    /**
     * Writes an object, then its comment if it has one.
     *
     * @param writer The writer.
     * @param object The object.
     * @param comments The comments, by path.
     */
    private static void writeObject(JsonWriter writer, JsonObject object, Map<String, String> comments)
    {
        writer.beginObject();
        final int count = object.size();
        for (int i = 0; i < count; i++)
        {
            writer.name(object.getKey(i));
            write(writer, object.getValue(i), comments);
        }
        final String comment = comments.get(object.getPath());
        if (comment != null)
        {
            writer.name(Configuration.COMMENT).value(comment);
        }
        writer.endObject();
    }

    /**
     * Writes an array.
     *
     * @param writer The writer.
     * @param array The array.
     * @param comments The comments, by path.
     */
    private static void writeArray(JsonWriter writer, JsonArray array, Map<String, String> comments)
    {
        writer.beginArray();
        final int count = array.size();
        for (int i = 0; i < count; i++)
        {
            write(writer, array.get(i), comments);
        }
        writer.endArray();
    }

    /**
     * Private constructor.
     */
    private JsonTree()
    {
        throw new UnsupportedOperationException();
    }
}
