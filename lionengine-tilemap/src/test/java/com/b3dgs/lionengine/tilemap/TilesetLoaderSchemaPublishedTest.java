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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;

/**
 * Tests of {@link TilesetLoader#getSchema()}: the schema published for the tools is the one the reader reads through
 * (REQ-MAP-020, REQ-EDIT-002, ADR-0331, ADR-0388).
 */
final class TilesetLoaderSchemaPublishedTest
{
    /**
     * Creates the test.
     */
    TilesetLoaderSchemaPublishedTest()
    {
        super();
    }

    /**
     * The published schema is the schema of the root of the reader, the same at every call, with the header of the
     * file.
     */
    @Test
    void testGetSchema()
    {
        final Schema schema = TilesetLoader.getSchema();

        assertSame(TilesetSchema.SCHEMA, schema);
        assertSame(schema, TilesetLoader.getSchema());
        assertTrue(schema.getCount() > 0);
        assertEquals(Configuration.FORMAT, schema.get(0).getName());
        assertEquals(Configuration.VERSION, schema.get(1).getName());
    }
}
