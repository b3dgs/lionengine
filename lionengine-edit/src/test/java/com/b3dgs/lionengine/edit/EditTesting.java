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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;

/**
 * Helpers of the tests of the edit documents: JSON written with apostrophes for quotes, groups read from a JSON Patch
 * document, and the texts of documents and groups.
 */
final class EditTesting
{
    /**
     * Writes JSON with apostrophes for quotes, for readability.
     *
     * @param json The text, with apostrophes.
     * @return The text, with quotes.
     */
    static String quote(String json)
    {
        return json.replace('\'', '"');
    }

    /**
     * Reads a group from a JSON Patch document.
     *
     * @param patch The array of operations, with apostrophes for quotes.
     * @return The group.
     */
    static OperationGroup group(String patch)
    {
        final JsonArray array = new JsonReader().read(quote(patch), "patch.json").asArray();
        final List<Operation> operations = new ArrayList<>();
        for (int i = 0; i < array.size(); i++)
        {
            operations.add(Operation.read(array.get(i)));
        }
        return new OperationGroup(operations);
    }

    /**
     * Returns the canonical text of a document.
     *
     * @param document The document.
     * @return Its canonical bytes as text.
     */
    static String text(EditDocument document)
    {
        return new String(document.toBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Returns the text of a group, as the array of its operations written by the writer.
     *
     * @param group The group.
     * @return The text.
     */
    static String text(OperationGroup group)
    {
        final JsonWriter writer = new JsonWriter();
        writer.beginArray();
        for (int i = 0; i < group.size(); i++)
        {
            group.get(i).write(writer);
        }
        writer.endArray();
        return new String(writer.toBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Private constructor.
     */
    private EditTesting()
    {
        throw new UnsupportedOperationException();
    }
}
