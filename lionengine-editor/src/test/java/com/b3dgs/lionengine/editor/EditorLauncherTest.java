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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.editor.view.ViewPictures;
import com.b3dgs.lionengine.graphics.ParticleLoader;

/**
 * Tests of the launcher and its command line over fake standard output and error: the usage, the exit codes of a
 * usage error, the extensions given in order (REQ-EDIT-010, ADR-0337 decision 1, editor-command-line.md, "Commands and
 * exit codes").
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
        final EditorExtension second = registry -> calls.add(String.valueOf(registry.getFormats().contains("game.first")));

        final EditorRegistry registry = EditorLauncher.createRegistry(first, second);

        assertEquals(List.of("first", "true"), calls);
        assertTrue(registry.getFormats().contains(ParticleLoader.FORMAT));
    }

    /**
     * Test a command of a launcher without the window: the engine formats are there without the launcher giving them,
     * and the pictures given as an extension draw the command {@code render}, refused without them (ADR-0469).
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testLaunchDraws(@TempDir Path folder) throws IOException
    {
        final File dust = Projects.copyExamples(folder);
        final Path picture = folder.resolve("dust.png");
        final String[] args =
        {
            "render", dust.getPath(), picture.toString(), folder.toString()
        };
        final PrintStream stream = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);

        assertEquals(CommandLine.USAGE, EditorLauncher.launch(args, stream, stream));
        assertFalse(Files.exists(picture));

        assertEquals(CommandLine.SUCCESS, EditorLauncher.launch(args, stream, stream, new ViewPictures()));
        assertTrue(Files.isRegularFile(picture));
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
        final EngineExtension again = new EngineExtension();
        assertThrows(IllegalArgumentException.class, () -> EditorLauncher.createRegistry(again));
        assertTrue(CommandLine.HELP.startsWith("Usage: editor"));
    }
}
