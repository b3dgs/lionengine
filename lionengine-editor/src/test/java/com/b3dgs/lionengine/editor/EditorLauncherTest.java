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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the launcher and its command line over fake standard output and error: the usage, the exit codes of a
 * usage error, the extensions given in order (REQ-EDIT-010, ADR-0337 decision 1, editor-command-line.md, "Syntax").
 */
final class EditorLauncherTest
{
    /**
     * Test the help command: the usage on the standard output, exit code 0.
     */
    @Test
    void testHelp()
    {
        final Launch launch = Launch.engine("help");

        assertEquals(CommandLine.SUCCESS, launch.code());
        assertEquals(CommandLine.HELP + "\n", launch.out());
        assertEquals("", launch.err());
    }

    /**
     * Test the usage errors: the usage on the standard error, nothing on the standard output, exit code 2.
     *
     * @param line The command line, its arguments separated by spaces.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "unknown", "schema", "schema a b", "validate", "apply", "apply a", "help me"
    })
    void testUsage(String line)
    {
        final String[] args = line.isEmpty() ? new String[0] : line.split(" ");

        final Launch launch = Launch.engine(args);

        assertEquals(CommandLine.USAGE, launch.code());
        assertEquals("", launch.out());
        assertEquals(CommandLine.HELP + "\n", launch.err());
    }

    /**
     * Test the extensions: each registers in order before the command runs.
     */
    @Test
    void testExtensionsInOrder()
    {
        final List<String> calls = new ArrayList<>();
        final EditorExtension first = registry ->
        {
            calls.add("first");
            registry.addFormat("game.first", file -> calls.add(file.source()));
        };
        final EditorExtension second = registry -> calls.add(String.valueOf(registry.getFormats()));

        final Launch launch = Launch.run(new String[]
        {
            "help"
        }, first, second);

        assertEquals(CommandLine.SUCCESS, launch.code());
        assertEquals(List.of("first", "[game.first]"), calls);
    }

    /**
     * Test the arguments refused.
     */
    @Test
    void testNullRefused()
    {
        final PrintStream stream = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        final String[] args = new String[0];
        final EditorExtension[] none = null;
        final EditorExtension[] nullExtension =
        {
            null
        };

        assertThrows(IllegalArgumentException.class, () -> EditorLauncher.launch(null, stream, stream));
        assertThrows(IllegalArgumentException.class, () -> EditorLauncher.launch(args, null, stream));
        assertThrows(IllegalArgumentException.class, () -> EditorLauncher.launch(args, stream, null));
        assertThrows(IllegalArgumentException.class, () -> EditorLauncher.launch(args, stream, stream, none));
        assertThrows(IllegalArgumentException.class, () -> EditorLauncher.launch(args, stream, stream, nullExtension));
        assertTrue(CommandLine.HELP.startsWith("Usage: editor"));
    }
}
