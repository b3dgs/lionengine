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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;

/**
 * Test of the {@link LevelServerExample}: an agent's handshake, then the objects of the meadow.
 */
final class LevelServerExampleTest
{
    /** Folder of the resources of the examples. */
    private static final String EXAMPLES = "/com/b3dgs/lionengine/examples/";

    /**
     * Copies a resource of the examples.
     *
     * @param path The path under the examples.
     * @param target The target.
     * @throws IOException If the copy fails.
     */
    private static void copy(String path, Path target) throws IOException
    {
        Files.createDirectories(target.getParent());
        try (InputStream input = LevelServerExampleTest.class.getResourceAsStream(EXAMPLES + path))
        {
            Files.copy(input, target);
        }
    }

    /**
     * The handshake and a query.
     *
     * @param folder The project folder.
     * @throws IOException If a file fails.
     */
    @Test
    void testServe(@TempDir Path folder) throws IOException
    {
        copy(LevelPreviewExample.LEVEL, folder.resolve(LevelPreviewExample.LEVEL));
        copy("tilemap/tileset/meadow.json", folder.resolve("tilemap/tileset/meadow.json"));
        copy(LevelPreviewExample.CRATE, folder.resolve(LevelPreviewExample.CRATE));
        final String input = """
                {"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {"protocolVersion": "2025-06-18"}}
                {"jsonrpc": "2.0", "method": "notifications/initialized"}
                {"jsonrpc": "2.0", "id": 2, "method": "tools/call", "params": {"name": "level_objects", \
                "arguments": {"path": "%s"}}}
                """.formatted(LevelPreviewExample.LEVEL);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        final int code;
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
        {
            code = LevelServerExample.serve(folder.toFile(),
                                            new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                                            outStream,
                                            errStream);
        }
        assertEquals(0, code, () -> err.toString(StandardCharsets.UTF_8));
        final String[] lines = out.toString(StandardCharsets.UTF_8).split("\n");
        assertEquals(2, lines.length);
        final JsonReader reader = new JsonReader();
        final JsonObject initialize = reader.read(lines[0], "initialize").asObject();
        assertEquals("2025-06-18", initialize.get("result").asObject().get("protocolVersion").asString());
        final JsonObject objects = reader.read(lines[1], "objects").asObject();
        final String text = objects.get("result")
                                   .asObject()
                                   .get("content")
                                   .asArray()
                                   .get(0)
                                   .asObject()
                                   .get("text")
                                   .asString();
        assertTrue(text.contains("/layers/1/objects/0"), text);
    }
}
