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
package com.b3dgs.lionengine.showcase.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EngineExtension;

/**
 * Test the playtest scripts of Fox Hop's meadow run by its editor launcher (playtest-bots.md batch 3, ADR-0422,
 * REQ-EDIT-013): the den reached, the first gap within reach of the jump, the same gap one tile wider failing at the
 * step the fox falls, the report the same twice, the scripts checked by {@code validate}.
 */
final class FoxHopPlaytestTest
{
    /** The resources of Fox Hop, from the folder of this module. */
    private static final Path GAME = Path.of("../lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase"
                                             + "/meadow");
    /** The level of the meadow. */
    private static final String LEVEL = "levels/meadow.json";
    /** The script reaching the den. */
    private static final String DEN = "playtests/meadow-den.json";
    /** The script jumping over the first gap. */
    private static final String GAP = "playtests/meadow-gap.json";
    /** The column of the ground right of the first gap, made a pit in the wider gap. */
    private static final int RIGHT_EDGE = 38;
    /** The line opening the rows of the tiles in the level file, the lowest first. */
    private static final String ROWS = "      \"rows\": [";
    /** The rows of the ground under the first gap. */
    private static final int GROUND = 2;
    /** The lives at the start. */
    private static final int LIVES = 3;
    /** The result of a run whose expectations passed. */
    private static final String PASSED = "passed";
    /** The field of the result. */
    private static final String RESULT = "result";
    /** The field of a step. */
    private static final String STEP = "step";
    /** The field of the values of the probes. */
    private static final String VALUES = "values";

    /**
     * Copies the resources of the game.
     *
     * @param to The new folder.
     * @throws IOException If a file cannot be copied.
     */
    private static void copy(Path to) throws IOException
    {
        try (Stream<Path> walk = Files.walk(GAME))
        {
            for (final Path path : walk.toList())
            {
                final Path target = to.resolve(GAME.relativize(path).toString());
                if (Files.isDirectory(path))
                {
                    Files.createDirectories(target);
                }
                else
                {
                    Files.copy(path, target);
                }
            }
        }
    }

    /**
     * Runs a command of the launcher of the game.
     *
     * @param args The arguments.
     * @return The exit code, then the standard output and error.
     */
    private static String[] launch(String... args)
    {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        final int code;
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
        {
            code = EditorLauncher.launch(args, outStream, errStream, new EngineExtension(), new FoxHopEditor());
        }
        return new String[]
        {
            String.valueOf(code), out.toString(StandardCharsets.UTF_8) + err.toString(StandardCharsets.UTF_8)
        };
    }

    /**
     * Runs a script of the meadow with the command {@code playtest}.
     *
     * @param folder The folder of the game.
     * @param script The script, in the folder.
     * @param report The report.
     * @return The exit code, then the standard output and error.
     */
    private static String[] playtest(Path folder, String script, Path report)
    {
        return launch("playtest",
                      folder.resolve(script).toString(),
                      "--report",
                      report.toString(),
                      folder.toString());
    }

    /**
     * Reads a report.
     *
     * @param report The report.
     * @return Its root.
     * @throws IOException If it cannot be read.
     */
    private static JsonObject read(Path report) throws IOException
    {
        return new JsonReader().read(Files.readAllBytes(report), report.toString()).asObject();
    }

    /**
     * Returns the step of the first event of a probe.
     *
     * @param root The report.
     * @param probe The probe.
     * @return The step, {@code -1} if it never happened.
     */
    private static int first(JsonObject root, String probe)
    {
        final JsonArray events = root.get("events").asArray();
        for (int i = 0; i < events.size(); i++)
        {
            final JsonObject event = events.get(i).asObject();
            if (probe.equals(event.get("probe").asString()))
            {
                return event.get(STEP).asInt();
            }
        }
        return -1;
    }

    /**
     * Widens the first gap of the level by one tile: its right edge made a pit, the ground after it made the edge.
     *
     * @param level The level file.
     * @throws IOException If it cannot be read or written.
     */
    private static void widen(Path level) throws IOException
    {
        final List<String> lines = new ArrayList<>(Files.readAllLines(level, StandardCharsets.UTF_8));
        final int rows = lines.indexOf(ROWS);
        for (int row = rows + 1; row < rows + GROUND + 1; row++)
        {
            lines.set(row, widen(lines.get(row)));
        }
        Files.write(level, lines, StandardCharsets.UTF_8);
    }

    /**
     * Widens the first gap in a row of the level.
     *
     * @param line The line of the row, a JSON string of cells.
     * @return The new line.
     */
    private static String widen(String line)
    {
        final int start = line.indexOf('"') + 1;
        final int end = line.lastIndexOf('"');
        final String[] cells = line.substring(start, end).split(" ");
        cells[RIGHT_EDGE + 1] = cells[RIGHT_EDGE];
        cells[RIGHT_EDGE] = ".";
        return line.substring(0, start) + String.join(" ", Arrays.asList(cells)) + line.substring(end);
    }

    /**
     * Creates the test.
     */
    FoxHopPlaytestTest()
    {
        super();
    }

    /**
     * Test the script reaching the den: passed once the meadow is cleared, the report the same twice, byte for byte,
     * with the picture of its frame.
     *
     * @param temp The folder of the test.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testDen(@TempDir Path temp) throws IOException
    {
        final Path folder = temp.resolve("meadow");
        copy(folder);
        final Path report = temp.resolve("out/den.json");

        final String[] first = playtest(folder, DEN, report);
        assertEquals("0", first[0], first[1]);
        final byte[] bytes = Files.readAllBytes(report);
        final String[] second = playtest(folder, DEN, report);
        assertEquals("0", second[0], second[1]);
        assertArrayEquals(bytes, Files.readAllBytes(report));

        final JsonObject root = read(report);
        assertEquals(PASSED, root.get(RESULT).asString());
        assertEquals("ended", root.get("stop").asString());
        assertEquals("CLEARED", root.get(VALUES).asObject().get("state").asString());
        assertTrue(first(root, "clear") > 0, () -> new String(bytes, StandardCharsets.UTF_8));
        assertTrue(Files.isRegularFile(temp.resolve("out/meadow-den-2100.png")));
    }

    /**
     * Test the script of the first gap: the fox lands past it, its lives unchanged.
     *
     * @param temp The folder of the test.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testGap(@TempDir Path temp) throws IOException
    {
        final Path folder = temp.resolve("meadow");
        copy(folder);
        final Path report = temp.resolve("gap.json");

        final String[] result = playtest(folder, GAP, report);
        assertEquals("0", result[0], result[1]);

        final JsonObject root = read(report);
        assertEquals(PASSED, root.get(RESULT).asString());
        assertEquals(LIVES, (int) root.get(VALUES).asObject().get("lives").asDouble());
        assertEquals(-1, first(root, "die"));
    }

    /**
     * Test the script of the first gap on the meadow made with the gap one tile wider: failed at the step the fox
     * falls, a life lost.
     *
     * @param temp The folder of the test.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testWiderGap(@TempDir Path temp) throws IOException
    {
        final Path folder = temp.resolve("meadow");
        copy(folder);
        widen(folder.resolve(LEVEL));
        final Path report = temp.resolve("gap.json");

        final String[] result = playtest(folder, GAP, report);
        assertEquals("1", result[0], result[1]);

        final JsonObject root = read(report);
        assertEquals("failed", root.get(RESULT).asString());
        final JsonObject lives = root.get("expectations").asArray().get(0).asObject();
        assertEquals("lives", lives.get("probe").asString());
        assertEquals("failed", lives.get(RESULT).asString());
        final int die = first(root, "die");
        assertTrue(die > 0, () -> root.toString());
        assertEquals(die, lives.get(STEP).asInt());
        assertEquals(LIVES - 1, (int) lives.get("value").asDouble());
    }

    /**
     * Test the scripts checked by {@code validate} with the actions and the probes of the game.
     */
    @Test
    void testValidate()
    {
        final String[] result = launch("validate", GAME.resolve("playtests").toString());

        assertEquals("0", result[0], result[1]);
        assertTrue(result[1].contains(" 0 with errors, "), result[1]);
    }
}
