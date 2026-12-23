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
package com.b3dgs.lionengine.showcase.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The round trip of a data file as an edit document (REQ-EDIT-003, edit-documents.md, "Saving and the round trip"): the
 * file is opened, saved and opened again, and three conditions hold: the tree of the file and the tree of the saved
 * bytes are equal, the engine reader of the format reads the saved bytes, and saving the saved document again gives the
 * same bytes and the same hash. The file is only read, never rewritten.
 */
final class RoundTrip
{
    /**
     * Opens, saves and checks a file.
     *
     * @param file The data file.
     * @param format The edit format of the file.
     * @param resources The resources of the folder of the file or of its resource root.
     * @param key The key of the file in the resources.
     * @throws IOException If the file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If the engine reader refuses the file or the saved bytes.
     */
    static void check(File file, EditFormat format, Resources resources, ResourceKey key) throws IOException
    {
        final byte[] original = Files.readAllBytes(file.toPath());
        final long modified = file.lastModified();

        final EditDocument document = EditDocument.open(original, key, format, resources);
        final byte[] saved = document.toBytes();
        final String difference = difference(new JsonReader().read(original, "original"),
                                             new JsonReader().read(saved, "saved"));
        final EditDocument again = EditDocument.open(saved, key, format, resources);

        assertNull(difference, file.getPath());
        assertArrayEquals(saved, again.toBytes(), file.getPath());
        assertEquals(document.getHash(), again.getHash(), file.getPath());
        assertEquals(0, document.getRevision(), file.getPath());
        assertArrayEquals(original, Files.readAllBytes(file.toPath()), file.getPath());
        assertEquals(modified, file.lastModified(), file.getPath());
    }

    /**
     * Compares two trees member by member, in order, by kind and value, a real by its bits.
     *
     * @param expected The first tree.
     * @param actual The second tree.
     * @return The place and the cause of the first difference, {@code null} if the trees are equal.
     */
    static String difference(JsonValue expected, JsonValue actual)
    {
        final String result;
        if (expected.getKind() != actual.getKind())
        {
            result = expected.getPath() + ": kind " + expected.getKind() + " then " + actual.getKind();
        }
        else if (expected.getKind() == JsonValue.Kind.OBJECT)
        {
            result = differenceObject(expected.asObject(), actual.asObject());
        }
        else if (expected.getKind() == JsonValue.Kind.ARRAY)
        {
            result = differenceArray(expected.asArray(), actual.asArray());
        }
        else
        {
            result = differenceScalar(expected, actual);
        }
        return result;
    }

    /**
     * Compares two objects.
     *
     * @param expected The first object.
     * @param actual The second object.
     * @return The first difference, {@code null} if equal.
     */
    private static String differenceObject(JsonObject expected, JsonObject actual)
    {
        String result = null;
        if (expected.size() != actual.size())
        {
            result = expected.getPath() + ": " + expected.size() + " members then " + actual.size();
        }
        for (int i = 0; result == null && i < expected.size(); i++)
        {
            if (expected.getKey(i).equals(actual.getKey(i)))
            {
                result = difference(expected.getValue(i), actual.getValue(i));
            }
            else
            {
                result = expected.getPath() + ": member " + expected.getKey(i) + " then " + actual.getKey(i);
            }
        }
        return result;
    }

    /**
     * Compares two arrays.
     *
     * @param expected The first array.
     * @param actual The second array.
     * @return The first difference, {@code null} if equal.
     */
    private static String differenceArray(JsonArray expected, JsonArray actual)
    {
        String result = null;
        if (expected.size() != actual.size())
        {
            result = expected.getPath() + ": " + expected.size() + " elements then " + actual.size();
        }
        for (int i = 0; result == null && i < expected.size(); i++)
        {
            result = difference(expected.get(i), actual.get(i));
        }
        return result;
    }

    /**
     * Compares two values of the same scalar kind.
     *
     * @param expected The first value.
     * @param actual The second value.
     * @return The difference, {@code null} if equal.
     */
    private static String differenceScalar(JsonValue expected, JsonValue actual)
    {
        final boolean equal = switch (expected.getKind())
        {
            case STRING -> expected.asString().equals(actual.asString());
            case LONG -> expected.asLong() == actual.asLong();
            case DOUBLE -> Double.doubleToLongBits(expected.asDouble()) == Double.doubleToLongBits(actual.asDouble());
            case BOOLEAN -> expected.asBoolean() == actual.asBoolean();
            default -> true;
        };
        return equal ? null : expected.getPath() + ": value differs";
    }

    /**
     * Private constructor.
     */
    private RoundTrip()
    {
        throw new UnsupportedOperationException();
    }
}
