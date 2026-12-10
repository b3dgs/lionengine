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
package com.b3dgs.lionengine.examples.ecs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EngineExtension;

/**
 * Tests of {@link BombEditor}: with the extension of the game, the command {@code validate} checks the object
 * definition and bindings files of the game; without it, the engine does not know their trait ids and actions.
 */
final class BombEditorTest
{
    /** The validate command. */
    private static final String VALIDATE = "validate";

    /**
     * Writes the data files of the game.
     *
     * @param folder The folder.
     * @param bomb The content of the object definition file.
     * @throws IOException If a file cannot be written.
     */
    private static void write(Path folder, String bomb) throws IOException
    {
        Files.createDirectories(folder.resolve("objects"));
        Files.writeString(folder.resolve("objects/bomb.json"), bomb, StandardCharsets.UTF_8);
        Files.writeString(folder.resolve("bindings.json"), BombEditor.BINDINGS, StandardCharsets.UTF_8);
    }

    /**
     * Runs a command of the editor over fake standard output and error.
     *
     * @param out The receiver of the standard output.
     * @param args The command and its arguments.
     * @param extensions The extensions.
     * @return The exit code.
     */
    private static int launch(ByteArrayOutputStream out, String[] args, EditorExtension... extensions)
    {
        try (PrintStream stream = new PrintStream(out, true, StandardCharsets.UTF_8))
        {
            return EditorLauncher.launch(args, stream, stream, extensions);
        }
    }

    /**
     * Test the files of the game with its launcher: both validated, exit code 0.
     *
     * @param folder The folder of the game files.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testValid(@TempDir Path folder) throws IOException
    {
        write(folder, ObjectDefinitionExample.BOMB);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        final int code = launch(out,
                                new String[]
                                {
                                    VALIDATE, folder.toString()
                                },
                                new EngineExtension(),
                                new BombEditor());

        assertEquals("Checked 2 files: 2 validated, 0 with errors, 0 skipped.",
                     out.toString(StandardCharsets.UTF_8).trim());
        assertEquals(0, code);
    }

    /**
     * Test a typo in a parameter of a trait of the game: reported with its file, id and parameter, exit code 1.
     *
     * @param folder The folder of the game files.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testTypo(@TempDir Path folder) throws IOException
    {
        write(folder, ObjectDefinitionExample.TYPO);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        final int code = launch(out,
                                new String[]
                                {
                                    VALIDATE, folder.toString()
                                },
                                new EngineExtension(),
                                new BombEditor());

        final String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("id example:fuse, parameter steps"), text);
        assertTrue(text.contains("1 with errors"), text);
        assertEquals(1, code);
    }

    /**
     * Test the files of the game without its launcher: the engine does not know the trait ids and the actions.
     *
     * @param folder The folder of the game files.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testWithoutGame(@TempDir Path folder) throws IOException
    {
        write(folder, ObjectDefinitionExample.BOMB);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        final int code = launch(out,
                                new String[]
                                {
                                    VALIDATE, folder.toString()
                                },
                                new EngineExtension());

        final String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Action not declared by the game"), text);
        assertTrue(text.contains("Unknown registry id"), text);
        assertTrue(text.contains("2 with errors"), text);
        assertEquals(1, code);
    }
}
