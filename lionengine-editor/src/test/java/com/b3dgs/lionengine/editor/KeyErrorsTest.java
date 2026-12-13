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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of {@link KeyErrors} (ADR-0384): a resource that cannot be read located at the first text of the file naming
 * it, in the order of the file and at any depth, else at the root.
 */
final class KeyErrorsTest
{
    /** A file naming {@code a.json} in a nested array, then at its member {@code last}. */
    private static final String FILE = """
        {
          "count": 1,
          "list": [{"other": "b.json"}, {"file": "a.json"}],
          "last": "a.json"
        }
        """;

    /**
     * Returns the error of a missing resource of the test file.
     *
     * @param key The path of the key of the resource.
     * @return The error.
     */
    private static DefinitionException error(String key)
    {
        final JsonValue root = new JsonReader().read(FILE.getBytes(StandardCharsets.UTF_8), "file.json");
        return KeyErrors.of(root,
                            new ResourceException(new ResourceKey(key), ResourceException.Reason.MISSING, null));
    }

    /**
     * Test a key named twice: located at its first text, in a nested array, its member the parameter.
     */
    @Test
    void testFound()
    {
        final DefinitionException error = error("a.json");

        assertEquals("file.json", error.getSource());
        assertEquals(3, error.getLine());
        assertEquals("$.list[1].file", error.getPath());
        assertEquals("file", error.getParameter());
        assertSame(ResourceException.class, error.getCause().getClass());
    }

    /**
     * Test a key named by no text of the file: located at its root, without parameter.
     */
    @Test
    void testNotFound()
    {
        final DefinitionException error = error("c.json");

        assertEquals(1, error.getLine());
        assertEquals("$", error.getPath());
        assertNull(error.getParameter());
    }
}
