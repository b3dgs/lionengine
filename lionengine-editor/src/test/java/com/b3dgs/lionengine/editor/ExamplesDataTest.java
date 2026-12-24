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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.junit.jupiter.api.Test;

/**
 * Runs the command {@code validate} over every data file of the module {@code lionengine-examples}, as the CI will
 * (REQ-EDIT-001, REQ-EDIT-010, ADR-0337 decision 1, editor-command-line.md, "validate"): no file has an error.
 *
 * <p>
 * The test runs in the folder of this module, beside the one of the examples in the repository. The levels and the
 * tilesets of the examples name their files from the resource root of the examples and their levels name the object
 * kinds and the level properties of the examples, so the command runs with the game data of the examples
 * ({@link ExamplesGame}, ADR-0384); the engine alone refuses them.
 * </p>
 */
final class ExamplesDataTest
{
    /** The sources of the examples, from the folder of this module. */
    private static final File EXAMPLES = new File("../lionengine-examples/src");

    /**
     * Test the data files of the examples: every engine file validated, none with an error.
     */
    @Test
    void testExamplesValid()
    {
        assertTrue(EXAMPLES.isDirectory(), EXAMPLES.getAbsolutePath());

        final Launch launch = Launch.run(new String[]
        {
            "validate", EXAMPLES.getPath()
        }, new EngineExtension(), new ExamplesGame());

        assertEquals("", launch.err());
        assertTrue(launch.out().startsWith("Checked "), launch.out());
        assertTrue(launch.out().contains(" 0 with errors"), launch.out());
        assertTrue(launch.out().contains(": 38 validated"), launch.out());
        assertEquals(CommandLine.SUCCESS, launch.code(), launch.out());
    }
}
