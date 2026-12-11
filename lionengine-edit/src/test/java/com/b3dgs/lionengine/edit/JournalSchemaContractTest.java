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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the journal format: a format read by a reader is not a registry, so the binding
 * names the file ({@code journal}) and creates it as the reader does (REQ-EDIT-002, REQ-EDIT-007, ADR-0331,
 * ADR-0345, ADR-0346).
 *
 * <p>
 * The pointers of the operations are valid pointers only if given, so the binding gives the groups: one group of an
 * operation whose value is of each JSON kind (a number, a boolean, a text, an object, an array, {@code null}), the
 * value being a free JSON value (ADR-0346), and of a {@code move}.
 * </p>
 */
final class JournalSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String JOURNAL = "journal";

    /**
     * Creates the test.
     */
    JournalSchemaContractTest()
    {
        super();
    }

    @Override
    protected List<String> getIds()
    {
        return List.of(JOURNAL);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return Journal.getSchema();
    }

    @Override
    protected String getValues(String id)
    {
        return "{\"groups\": [{\"document\": \"contract/resource.json\", \"revision\": 0, \"base\": \"sha-256:00\","
               + " \"label\": \"text\", \"operations\": [{\"op\": \"test\", \"path\": \"/a\", \"value\": 1},"
               + " {\"op\": \"replace\", \"path\": \"/a\", \"value\": true},"
               + " {\"op\": \"add\", \"path\": \"/b\", \"value\": \"text\"},"
               + " {\"op\": \"add\", \"path\": \"/d\", \"value\": {\"k\": [1, null]}},"
               + " {\"op\": \"test\", \"path\": \"/d/k\", \"value\": [1, null]},"
               + " {\"op\": \"replace\", \"path\": \"/d/k\", \"value\": null},"
               + " {\"op\": \"move\", \"from\": \"/b\", \"path\": \"/c\"}]}]}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        JournalFile.read(parameters);
    }
}
