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

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test the arguments of the commands: the paths, the options anywhere among them, the errors.
 */
final class CommandArgumentsTest
{
    /** The options of the command. */
    private static final List<String> OPTIONS = List.of("--size", "--steps");
    /** The error of a missing path. */
    private static final String MISSING = "Give a file";

    /**
     * Checks arguments that take one or two paths.
     *
     * @param args The arguments.
     * @return The error.
     */
    private static String check(String... args)
    {
        return CommandArguments.parse(List.of(args), OPTIONS).check(1, 2, MISSING);
    }

    /**
     * Test the paths in order and the values of the options, wherever they are.
     */
    @Test
    void testParse()
    {
        final CommandArguments arguments = CommandArguments.parse(List.of("a", "--size", "--b", "c"), OPTIONS);

        assertNull(arguments.check(1, 2, MISSING));
        assertEquals(List.of("a", "c"), arguments.getPaths());
        assertEquals("--b", arguments.get("--size"));
        assertNull(arguments.get("--steps"));
    }

    /**
     * Test the errors: an option without value, unknown or given twice, and the number of paths.
     */
    @Test
    void testErrors()
    {
        assertEquals("Missing value of --size", check("a", "--size"));
        assertEquals("Unknown or repeated option: --other", check("a", "--other", "1"));
        assertEquals("Unknown or repeated option: --size", check("--size", "1", "--size", "2"));
        assertEquals(MISSING, check());
        assertEquals(MISSING, check("a", "b", "c"));
    }
}
