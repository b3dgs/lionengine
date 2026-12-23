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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Tests of the report line of an error: each kind of {@link DefinitionException}, its location moved out of its
 * message (editor-command-line.md, "validate").
 */
final class DiagnosticsTest
{
    /** The file as given on the command line. */
    private static final String FILE = "data/hero.json";
    /** The description of the test errors. */
    private static final String MESSAGE = "Bad value";

    /**
     * Test an error located in a document, with a path.
     */
    @Test
    void testDocument()
    {
        final DefinitionException error = new DefinitionException(MESSAGE, "hero.json", 3, 7, "$.speed");

        assertEquals(MESSAGE, Diagnostics.description(error));
        assertEquals("data/hero.json:3:7: Bad value (path $.speed)", Diagnostics.line(FILE, error));
    }

    /**
     * Test an error at a value, with a registry id and a parameter.
     */
    @Test
    void testValue()
    {
        final JsonValue value = new JsonReader().read("{\"speed\": true}", "hero.json").asObject().get("speed");
        final DefinitionException error = new DefinitionException(MESSAGE, value, "game:hero", "speed");

        assertEquals("data/hero.json:1:11: Bad value (path $.speed, id game:hero, parameter speed)",
                     Diagnostics.line(FILE, error));
    }

    /**
     * Test a registry error, without location.
     */
    @Test
    void testRegistry()
    {
        final DefinitionException error = new DefinitionException(MESSAGE, "game:hero", "speed");

        assertEquals("data/hero.json:0:0: Bad value (id game:hero, parameter speed)", Diagnostics.line(FILE, error));
        assertEquals(MESSAGE, Diagnostics.description(new DefinitionException(MESSAGE, "game:hero", null)));
    }

    /**
     * Test an error without source: the whole message kept, as it does not end with the location of the report.
     */
    @Test
    void testNoPart()
    {
        final DefinitionException error = new DefinitionException(MESSAGE, null, 0, 0, null);

        assertEquals("data/hero.json:0:0: Bad value (null:0:0)", Diagnostics.line(FILE, error));
    }
}
