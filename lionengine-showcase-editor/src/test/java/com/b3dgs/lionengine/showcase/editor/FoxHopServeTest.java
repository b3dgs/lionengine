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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.view.ViewPictures;

/**
 * An agent changes the meadow of Fox Hop through the agent server of its editor launcher (editor-agents.md batch 3,
 * REQ-EDIT-010, ADR-0416), over a fake standard input and output, on a copy of the data of the game: the objects of
 * the level listed, a hedgehog moved with the checks of the engine reader, the picture of the edited level drawn, the
 * level saved and read back by the command {@code validate}.
 */
final class FoxHopServeTest
{
    /** The resources of Fox Hop, from the folder of this module. */
    private static final Path GAME = Path.of("../lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase"
                                             + "/meadow");
    /** The level of the meadow. */
    private static final String LEVEL = "levels/meadow.json";
    /** The reader of the answers. */
    private static final JsonReader READER = new JsonReader();
    /** The extensions of the launcher of Fox Hop, with the pictures its window launcher gives. */
    private static final EditorExtension[] EXTENSIONS =
    {
        registry -> registry.setPictures(new ViewPictures()), new EngineExtension(), new FoxHopEditor()
    };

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
     * Writes a call of a tool.
     *
     * @param id The id.
     * @param tool The tool.
     * @param arguments The arguments, JSON, after the path of the level.
     * @return The line.
     */
    private static String call(int id, String tool, String arguments)
    {
        return "{\"jsonrpc\": \"2.0\", \"id\": "
               + id
               + ", \"method\": \"tools/call\", \"params\": {\"name\": \""
               + tool
               + "\", \"arguments\": {\"path\": \""
               + LEVEL
               + '"'
               + arguments
               + "}}}";
    }

    /**
     * Returns the first content of an answer.
     *
     * @param line The answer.
     * @return The content.
     */
    private static JsonObject content(String line)
    {
        final JsonObject result = READER.read(line, "out").asObject().get("result").asObject();
        assertFalse(result.get("isError").asBoolean(), line);
        return result.get("content").asArray().get(0).asObject();
    }

    /**
     * Runs a command of the launcher of the game.
     *
     * @param input The standard input.
     * @param out The standard output.
     * @param args The arguments.
     * @return The exit code.
     */
    private static int launch(String input, ByteArrayOutputStream out, String... args)
    {
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
        {
            return EditorLauncher.launch(args,
                                         new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                                         outStream,
                                         errStream,
                                         EXTENSIONS);
        }
    }

    /**
     * A hedgehog of the meadow moved by an agent, seen, saved and read back.
     *
     * @param temp The folder of the test.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testServe(@TempDir Path temp) throws IOException
    {
        final Path resources = temp.resolve("com/b3dgs/lionengine/showcase/meadow");
        copy(resources);
        final String input = String.join("\n",
                                          "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"initialize\", "
                                                + "\"params\": {\"protocolVersion\": \"2025-06-18\"}}",
                                          "{\"jsonrpc\": \"2.0\", \"method\": \"notifications/initialized\"}",
                                          call(2, "level_objects", ""),
                                          call(3,
                                               "apply",
                                               ", \"label\": \"Move the hedgehog\", \"operations\": [{\"op\": "
                                                        + "\"replace\", \"path\": \"/layers/1/objects/0/x\", "
                                                        + "\"value\": 26.5}]"),
                                          call(4, "render", ", \"width\": 320, \"height\": 180"),
                                          call(5, "save", ""))
                             + "\n";
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertEquals(0, launch(input, out, "serve", resources.toString()));

        final String[] answers = out.toString(StandardCharsets.UTF_8).split("\n");
        assertEquals(5, answers.length);
        final JsonObject hedgehog = READER.read(content(answers[1]).get("text").asString(), "objects")
                                          .asArray()
                                          .get(0)
                                          .asObject();
        assertEquals("foxhop:monster", hedgehog.get("id").asString());
        assertEquals("/layers/1/objects/0", hedgehog.get("pointer").asString());
        assertTrue(content(answers[2]).get("text").asString().contains("\"changed\":true"));
        assertEquals("image/png", content(answers[3]).get("mimeType").asString());
        assertTrue(content(answers[4]).get("text").asString().contains(LEVEL));

        final double x = READER.read(Files.readString(resources.resolve(LEVEL)), LEVEL)
                               .asObject()
                               .get("layers")
                               .asArray()
                               .get(1)
                               .asObject()
                               .get("objects")
                               .asArray()
                               .get(0)
                               .asObject()
                               .get("x")
                               .asDouble();
        assertEquals(26.5, x);
        final ByteArrayOutputStream validate = new ByteArrayOutputStream();
        assertEquals(0,
                     launch("", validate, "validate", resources.toString()),
                     () -> validate.toString(StandardCharsets.UTF_8));
    }
}
