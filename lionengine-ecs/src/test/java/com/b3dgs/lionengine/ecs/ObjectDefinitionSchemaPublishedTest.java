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
package com.b3dgs.lionengine.ecs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;

/**
 * Tests that {@link ObjectDefinition#getSchema()} publishes the schema of the root of an object definition file, the one its reader reads
 * through (REQ-EDIT-010, ADR-0341 decision 7).
 */
final class ObjectDefinitionSchemaPublishedTest
{
    /**
     * The published schema is the schema of the root of the reader, the same at every call.
     */
    @Test
    void testGetSchema()
    {
        final Schema schema = ObjectDefinition.getSchema();

        assertSame(schema, ObjectDefinition.getSchema());
        assertTrue(schema.getCount() > 0);
    }

    /**
     * The published schema declares the {@code format} and {@code version} members of the header of the file.
     */
    @Test
    void testHeader()
    {
        final Schema schema = ObjectDefinition.getSchema();

        assertEquals(1, count(schema, Configuration.FORMAT));
        assertEquals(1, count(schema, Configuration.VERSION));
    }

    /**
     * The published schema declares the {@code traits} member that holds the registered objects.
     */
    @Test
    void testTraits()
    {
        assertEquals(1, count(ObjectDefinition.getSchema(), ObjectDefinition.TRAITS));
    }

    /**
     * Counts the parameters of a schema with a name.
     *
     * @param schema The schema.
     * @param name The name.
     * @return The number of parameters with the name.
     */
    private static int count(Schema schema, String name)
    {
        int count = 0;
        for (int i = 0; i < schema.getCount(); i++)
        {
            if (name.equals(schema.get(i).getName()))
            {
                count++;
            }
        }
        return count;
    }
}
