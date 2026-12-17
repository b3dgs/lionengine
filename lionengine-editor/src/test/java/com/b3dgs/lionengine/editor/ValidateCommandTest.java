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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests of the command {@code validate} over fake standard output and error: valid files of each engine format, a
 * broken file reported with its file, line, column, path, id and parameter, a file that is not JSON, the files skipped,
 * the folders walked and left out, a missing path (REQ-EDIT-010, REQ-EDIT-001, ADR-0337 decision 1,
 * editor-command-line.md).
 */
final class ValidateCommandTest
{
    /** The validate command. */
    private static final String VALIDATE = "validate";
    /** A valid object definition file of the standard traits. */
    private static final String OBJECT = """
        {
          "format": "lionengine.object",
          "version": 1,
          "comment": "A hero.",
          "traits": {
            "lionengine:transformable": {"x": 1.0, "y": 2.0},
            "lionengine:movable": {"velocityX": 0.5}
          }
        }
        """;
    /** An object definition file whose velocity is a text. */
    private static final String BROKEN_OBJECT = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {
            "lionengine:movable": {"velocityX": "fast"}
          }
        }
        """;
    /** A valid strings file. */
    private static final String STRINGS = """
        {"format": "lionengine.strings", "version": 1, "language": "en", "strings": {"menu.play": "PLAY"}}
        """;
    /** A valid panel layout file. */
    private static final String PANEL = """
        {
          "format": "lionengine.panel",
          "version": 1,
          "width": 24,
          "height": 24,
          "buttons": [{"id": "backpack", "x": 0, "y": 0, "width": 24, "height": 24}]
        }
        """;
    /** A particle file of a version the engine does not read. */
    private static final String PARTICLES_VERSION = """
        {"format": "lionengine.particles", "version": 9}
        """;

    /**
     * Writes a file.
     *
     * @param folder The folder.
     * @param name The file name, with its sub-folders.
     * @param text The content.
     * @return The file.
     * @throws IOException If the file cannot be written.
     */
    private static File write(Path folder, String name, String text) throws IOException
    {
        final Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file.toFile();
    }

    /**
     * Test valid files of the engine formats: nothing reported, exit code 0.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testValid(@TempDir Path folder) throws IOException
    {
        write(folder, "objects/hero.json", OBJECT);
        write(folder, "strings/en.json", STRINGS);
        write(folder, "panels/hud.json", PANEL);

        final Launch launch = Launch.engine(VALIDATE, folder.toString());

        assertEquals("", launch.err());
        assertEquals("Checked 3 files: 3 validated, 0 with errors, 0 skipped.\n", launch.out());
        assertEquals(CommandLine.SUCCESS, launch.code());
    }

    /**
     * Test a broken file: its file, line, column, JSON path, registry id and parameter, exit code 1.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testBroken(@TempDir Path folder) throws IOException
    {
        final File file = write(folder, "hero.json", BROKEN_OBJECT);
        final String line = BROKEN_OBJECT.lines().toList().get(4);
        final int column = line.indexOf("\"fast\"") + 1;

        final Launch launch = Launch.engine(VALIDATE, file.getPath());

        final String expected = file.getPath()
                                + ":5:"
                                + column
                                + ": "
                                + "Expected a number, found a string"
                                + " (path $.traits['lionengine:movable'].velocityX, id lionengine:movable,"
                                + " parameter velocityX)\n"
                                + "Checked 1 files: 1 validated, 1 with errors, 0 skipped.\n";
        assertEquals(expected, launch.out());
        assertEquals(CommandLine.INVALID, launch.code());
    }

    /**
     * Test a file that is not JSON, and a file read by a reader that opens it through the resources: both reported.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testSyntaxAndResourceReader(@TempDir Path folder) throws IOException
    {
        final File syntax = write(folder, "a.json", "{\"format\": }");
        final File particles = write(folder, "b.json", PARTICLES_VERSION);

        final Launch launch = Launch.engine(VALIDATE, folder.toString());

        final String[] lines = launch.out().split("\n");
        assertEquals(3, lines.length);
        assertTrue(lines[0].startsWith(syntax.getPath() + ":1:12: "), lines[0]);
        assertTrue(lines[1].startsWith(particles.getPath() + ":1:47: "), lines[1]);
        assertTrue(lines[1].endsWith("(path $.version, parameter version)"), lines[1]);
        assertEquals("Checked 2 files: 1 validated, 2 with errors, 0 skipped.", lines[2]);
        assertEquals(CommandLine.INVALID, launch.code());
    }

    /**
     * Test the links of the exits of levels (ADR-0436, a regression of the must-fix list): an exit to a level that does
     * not exist reported at its {@code level}, an exit to an entry its target lacks reported at its {@code entry},
     * both at their line; a valid link and a link to the level itself accepted.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testExitLinks(@TempDir Path folder) throws IOException
    {
        final String level = """
            {
              "format": "lionengine.level",
              "version": 1,
              "width": 2,
              "height": 2,
              "layers": [
                {
                  "name": "places",
                  "objects": [],
                  "entries": [{"name": "start", "point": [0.5, 0.5]}],
                  "exits": [
                    {"name": "out", "area": [1.0, 0.0, 1.0, 1.0],
                     "level": "TARGET", "entry": "ENTRY"},
                    {"name": "loop", "area": [0.0, 1.0, 1.0, 1.0], "level": "SELF", "entry": "start"}
                  ]
                }
              ]
            }
            """;
        write(folder, "a.json", level.replace("TARGET", "b.json").replace("ENTRY", "start").replace("SELF", "a.json"));
        write(folder, "b.json", level.replace("TARGET", "a.json").replace("ENTRY", "start").replace("SELF", "b.json"));
        final File missing = write(folder,
                                   "c.json",
                                   level.replace("TARGET", "none.json")
                                        .replace("ENTRY", "start")
                                        .replace("SELF", "c.json"));
        final File entry = write(folder,
                                 "d.json",
                                 level.replace("TARGET", "a.json").replace("ENTRY", "door").replace("SELF", "d.json"));

        final Launch launch = Launch.engine(VALIDATE, folder.toString());

        final String[] lines = launch.out().split("\n");
        assertEquals(3, lines.length, launch.out());
        assertTrue(lines[0].startsWith(missing.getPath() + ":13:"), lines[0]);
        assertTrue(lines[0].contains(ExitLinks.ERROR_TARGET + "none.json"), lines[0]);
        assertTrue(lines[0].contains("path $.layers[0].exits[0].level"), lines[0]);
        assertTrue(lines[1].startsWith(entry.getPath() + ":13:"), lines[1]);
        assertTrue(lines[1].contains(ExitLinks.ERROR_ENTRY + "door: a.json"), lines[1]);
        assertEquals("Checked 4 files: 4 validated, 2 with errors, 0 skipped.", lines[2]);
        assertEquals(CommandLine.INVALID, launch.code());
    }

    /**
     * Test the files skipped, counted by format, and the folders left out.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testSkipped(@TempDir Path folder) throws IOException
    {
        write(folder, "array.json", "[1, 2]");
        write(folder, "plain.json", "{\"name\": \"a\"}");
        write(folder, "number.json", "{\"format\": 1}");
        write(folder, "provenance.json", "{\"format\": \"lionengine.provenance\"}");
        write(folder, "notes.txt", "Not a data file.");
        write(folder, "target/hero.json", BROKEN_OBJECT);
        write(folder, "node_modules/hero.json", BROKEN_OBJECT);
        write(folder, ".git/hero.json", BROKEN_OBJECT);

        final Launch launch = Launch.engine(VALIDATE, folder.toString());

        assertEquals("Checked 4 files: 0 validated, 0 with errors, 4 skipped"
                     + " (1 lionengine.provenance, 3 without a format).\n",
                     launch.out());
        assertEquals(CommandLine.SUCCESS, launch.code());
    }

    /**
     * Test a file named on the command line whatever its extension, and several paths.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testNamedFiles(@TempDir Path folder) throws IOException
    {
        final File text = write(folder, "hero.txt", OBJECT);
        final File strings = write(folder, "en.json", STRINGS);

        final Launch launch = Launch.engine(VALIDATE, text.getPath(), strings.getPath());

        assertEquals("Checked 2 files: 2 validated, 0 with errors, 0 skipped.\n", launch.out());
        assertEquals(CommandLine.SUCCESS, launch.code());
    }

    /**
     * Test a missing path: named on the standard error, nothing checked, exit code 2.
     *
     * @param folder The project folder.
     */
    @Test
    void testMissing(@TempDir Path folder)
    {
        final String missing = folder.resolve("missing").toString();

        final Launch launch = Launch.engine(VALIDATE, folder.toString(), missing);

        assertEquals("", launch.out());
        assertEquals("No such file or folder: " + missing + "\n", launch.err());
        assertEquals(CommandLine.USAGE, launch.code());
    }
}
