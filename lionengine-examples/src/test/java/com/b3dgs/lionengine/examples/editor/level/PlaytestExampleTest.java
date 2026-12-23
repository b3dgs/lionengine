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
package com.b3dgs.lionengine.examples.editor.level;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Test of {@link PlaytestExample}: the meadow of the examples run headless by the command {@code playtest} with its
 * two scripts, one reaching the exit, one forgetting to jump over the gap (playtest-bots.md, "The command playtest",
 * REQ-EDIT-013, ADR-0420).
 */
final class PlaytestExampleTest
{
    /** The resource root of the examples. */
    private static final String EXAMPLES = "/com/b3dgs/lionengine/examples/";
    /** The step of the exit at 50 steps per second. */
    private static final int STEPS_50 = 82;
    /** The files of the project. */
    private static final List<String> FILES = List.of(LevelPreviewExample.LEVEL,
                                                      "tilemap/tileset/meadow.json",
                                                      "tutorial/platformer/images/tiles.png",
                                                      LevelPreviewExample.CRATE,
                                                      PlaytestExample.EXIT_SCRIPT,
                                                      PlaytestExample.GAP_SCRIPT,
                                                      PlaytestExample.EXIT_SCRIPT_50);

    /**
     * Copies a file of the examples into the project.
     *
     * @param path The path of the file.
     * @param target The file of the project.
     * @throws IOException If it cannot be copied.
     */
    private static void copy(String path, Path target) throws IOException
    {
        Files.createDirectories(target.getParent());
        try (InputStream input = PlaytestExampleTest.class.getResourceAsStream(EXAMPLES + path))
        {
            Files.copy(input, target);
        }
    }

    /**
     * Copies the project into a folder.
     *
     * @param folder The folder.
     * @throws IOException If a file cannot be copied.
     */
    private static void project(Path folder) throws IOException
    {
        for (final String path : FILES)
        {
            copy(path, folder.resolve(path));
        }
    }

    /**
     * Reads a report for a message.
     *
     * @param report The report file.
     * @return Its text, empty if it cannot be read.
     */
    private static String read(Path report)
    {
        try
        {
            return Files.readString(report);
        }
        catch (final IOException exception)
        {
            return "";
        }
    }

    /**
     * Runs a script.
     *
     * @param folder The project folder.
     * @param script The path of the script.
     * @param report The report file.
     * @return The exit code, the output and the error output.
     */
    private static String[] run(Path folder, String script, Path report)
    {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        final int code;
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
        {
            code = PlaytestExample.run(folder.resolve(script).toFile(),
                                       report.toFile(),
                                       folder.toFile(),
                                       outStream,
                                       errStream);
        }
        return new String[]
        {
            String.valueOf(code), out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8)
        };
    }

    /**
     * Test the script reaching the exit: every expectation passed, the same report twice, the pictures written.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testExit(@TempDir Path folder) throws IOException
    {
        project(folder);
        final Path report = folder.resolve("out/exit.json");
        final String[] first = run(folder, PlaytestExample.EXIT_SCRIPT, report);
        assertEquals("0", first[0], () -> first[1] + first[2] + read(report));
        final byte[] bytes = Files.readAllBytes(report);
        final String[] second = run(folder, PlaytestExample.EXIT_SCRIPT, report);
        assertEquals("0", second[0], second[2]);
        assertArrayEquals(bytes, Files.readAllBytes(report));

        final JsonObject root = new JsonReader().read(bytes, "exit.json").asObject();
        assertEquals("passed", root.get("result").asString());
        assertEquals("ended", root.get("stop").asString());
        assertEquals("EXITED", root.get("values").asObject().get("state").asString());
        assertEquals(1, root.get("events").asArray().size());
        assertEquals(2, root.get("frames").asArray().size());
        final PixelBuffer start;
        try (InputStream input = Files.newInputStream(folder.resolve("out/meadow-exit-0.png")))
        {
            start = new PngDecoder().decode(input);
        }
        assertEquals(PlaytestExample.WIDTH, start.getWidth());
        assertEquals(PlaytestExample.HEIGHT, start.getHeight());
        assertNotEquals(start.getPixel(0, 0), start.getPixel(0, PlaytestExample.HEIGHT - 1));
        assertTrue(Files.isRegularFile(folder.resolve("out/meadow-exit-75.png")));
    }

    /**
     * Test the second game at 50 steps per second: the rate in the report, the same report twice, the exit reached
     * at the step the game reaches it at that rate (playtest-bots.md, "The hook of the game", REQ-EDIT-013, ADR-0433).
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testRate50(@TempDir Path folder) throws IOException
    {
        project(folder);
        final Path report = folder.resolve("out/exit-50.json");
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        final byte[][] reports = new byte[2][];
        for (int i = 0; i < reports.length; i++)
        {
            final int code;
            try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
                 PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
            {
                code = PlaytestExample.runAt50(folder.resolve(PlaytestExample.EXIT_SCRIPT_50).toFile(),
                                               report.toFile(),
                                               folder.toFile(),
                                               outStream,
                                               errStream);
            }
            assertEquals(0, code, () -> out.toString(StandardCharsets.UTF_8) + err.toString(StandardCharsets.UTF_8)
                                        + read(report));
            reports[i] = Files.readAllBytes(report);
        }
        assertArrayEquals(reports[0], reports[1]);

        final JsonObject root = new JsonReader().read(reports[0], "exit-50.json").asObject();
        assertEquals(PlaytestExample.RATE_50, root.get("rate").asInt());
        assertEquals("passed", root.get("result").asString());
        assertEquals("ended", root.get("stop").asString());
        assertEquals("EXITED", root.get("values").asObject().get("state").asString());
        assertEquals(STEPS_50, root.get("steps").asInt());
    }

    /**
     * Test the script forgetting to jump: the runner falls in the gap, the expectation fails at that step.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testGap(@TempDir Path folder) throws IOException
    {
        project(folder);
        final Path report = folder.resolve("gap.json");
        final String[] result = run(folder, PlaytestExample.GAP_SCRIPT, report);
        assertEquals("1", result[0], () -> result[1] + result[2] + read(report));
        final byte[] bytes = Files.readAllBytes(report);
        final JsonObject root = new JsonReader().read(bytes, "gap.json").asObject();
        assertEquals("failed", root.get("result").asString());
        assertEquals("ended", root.get("stop").asString());
        assertEquals("FELL", root.get("values").asObject().get("state").asString());
        final JsonObject expectation = root.get("expectations").asArray().get(0).asObject();
        assertEquals("failed", expectation.get("result").asString());
        assertEquals(root.get("steps").asInt(), expectation.get("step").asInt());
        assertEquals("FELL", expectation.get("value").asString());
    }

    /**
     * Returns the report of an answer of the agent server.
     *
     * @param line The answer.
     * @return The report.
     */
    private static JsonObject report(String line)
    {
        final JsonReader reader = new JsonReader();
        final JsonObject result = reader.read(line, "answer").asObject().get("result").asObject();
        assertFalse(result.get("isError").asBoolean(), line);
        final String text = result.get("content").asArray().get(0).asObject().get("text").asString();
        return reader.read(text, "report").asObject();
    }

    /**
     * Test the agent server: the script reaching the exit passes; the agent widens the gap of the level without
     * saving it, the same script fails, the runner fallen; the level on the disk unchanged.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testServe(@TempDir Path folder) throws IOException
    {
        project(folder);
        final byte[] level = Files.readAllBytes(folder.resolve(LevelPreviewExample.LEVEL));
        final String input = """
                {"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {"protocolVersion": "2025-06-18"}}
                {"jsonrpc": "2.0", "method": "notifications/initialized"}
                {"jsonrpc": "2.0", "id": 2, "method": "tools/call", "params": {"name": "playtest", \
                "arguments": {"path": "%1$s"}}}
                {"jsonrpc": "2.0", "id": 3, "method": "tools/call", "params": {"name": "apply", \
                "arguments": {"path": "%2$s", "operations": [{"op": "replace", "path": "/layers/0/rows/0", \
                "value": "0 0 1 . . . . 3"}], "label": "Widen the gap"}}}
                {"jsonrpc": "2.0", "id": 4, "method": "tools/call", "params": {"name": "playtest", \
                "arguments": {"path": "%1$s"}}}
                """.formatted(PlaytestExample.EXIT_SCRIPT, LevelPreviewExample.LEVEL);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        final int code;
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
        {
            code = PlaytestExample.serve(folder.toFile(),
                                         new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                                         outStream,
                                         errStream);
        }
        assertEquals(0, code, () -> err.toString(StandardCharsets.UTF_8));
        final String[] lines = out.toString(StandardCharsets.UTF_8).split("\n");
        assertEquals(4, lines.length, () -> out.toString(StandardCharsets.UTF_8));

        final JsonObject passed = report(lines[1]);
        assertEquals("passed", passed.get("result").asString());
        assertEquals("EXITED", passed.get("values").asObject().get("state").asString());
        final JsonObject failed = report(lines[3]);
        assertEquals("failed", failed.get("result").asString());
        assertEquals("FELL", failed.get("values").asObject().get("state").asString());
        assertArrayEquals(level, Files.readAllBytes(folder.resolve(LevelPreviewExample.LEVEL)));
    }
}
