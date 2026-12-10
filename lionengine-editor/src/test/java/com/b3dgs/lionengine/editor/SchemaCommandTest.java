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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;

/**
 * Tests of the command {@code schema} over fake standard output and error: a JSON Schema per trait id of the engine,
 * one per format that publishes its schema, the files named on the standard output, a folder that cannot be written
 * (REQ-EDIT-010, ADR-0331 decision 5, editor-command-line.md).
 */
final class SchemaCommandTest
{
    /** The schema command. */
    private static final String SCHEMA = "schema";
    /** Trait ids of the engine, as file names. */
    private static final String[] TRAITS =
    {
        "lionengine.transformable", "lionengine.movable", "lionengine.gravity", "lionengine.jumpable",
        "lionengine.collidable", "lionengine.lifetime", "lionengine.steerer", "lionengine.depth",
        "lionengine.track-rider", "lionengine.rigid-body"
    };

    /**
     * Reads a written schema.
     *
     * @param file The file.
     * @return The root of the document.
     * @throws IOException If the file cannot be read.
     */
    private static JsonObject read(File file) throws IOException
    {
        return new JsonReader().read(Files.readAllBytes(file.toPath()), file.getName()).asObject();
    }

    /**
     * Test the schemas of the engine: one per trait id, none for the formats that publish none, each file named.
     *
     * @param folder The output folder.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testEngine(@TempDir Path folder) throws IOException
    {
        final File output = folder.resolve("schemas").toFile();

        final Launch launch = Launch.engine(SCHEMA, output.getPath());

        final StringBuilder expected = new StringBuilder();
        for (final String trait : TRAITS)
        {
            expected.append(new File(new File(output, SchemaCommand.TRAITS), trait + SchemaCommand.SUFFIX).getPath())
                    .append('\n');
        }
        assertEquals(expected.toString(), launch.out());
        assertEquals("", launch.err());
        assertEquals(CommandLine.SUCCESS, launch.code());
        final JsonObject movable = read(new File(new File(output, SchemaCommand.TRAITS), TRAITS[1] + ".schema.json"));
        assertEquals("lionengine:movable", movable.get("title").asString());
        assertTrue(movable.get("properties").asObject().has("velocityX"));
        final JsonObject body = read(new File(new File(output, SchemaCommand.TRAITS), TRAITS[9] + ".schema.json"));
        assertEquals("shape", body.get("allOf").asArray().get(0).asObject().get("title").asString());
        assertFalse(new File(output, "lionengine.object.schema.json").exists());
    }

    /**
     * Test a format that publishes its schema: its file at the root of the folder, the trait without schema left out.
     *
     * @param folder The output folder.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testFormat(@TempDir Path folder) throws IOException
    {
        final Schema schema = new Schema();
        schema.choice(Configuration.FORMAT, "game.armory").description("Kind of the file.").required();
        final EditorExtension game = registry -> registry.addFormat("game.armory", schema, file ->
        {
            // Accepts every file.
        });

        final Launch launch = Launch.run(new String[]
        {
            SCHEMA, folder.toString()
        }, game);

        final File file = new File(folder.toFile(), "game.armory.schema.json");
        assertEquals(file.getPath() + "\n", launch.out());
        assertEquals("game.armory", read(file).get("title").asString());
        assertEquals(CommandLine.SUCCESS, launch.code());
    }

    /**
     * Test a folder that cannot be written: the error on the standard error, exit code 2.
     *
     * @param folder The output folder.
     * @throws IOException If the blocking file cannot be written.
     */
    @Test
    void testUnwritable(@TempDir Path folder) throws IOException
    {
        final File blocking = folder.resolve("file").toFile();
        Files.writeString(blocking.toPath(), "A file where the folder should be.");

        final Launch launch = Launch.engine(SCHEMA, blocking.getPath());

        assertEquals("", launch.out());
        assertTrue(launch.err().startsWith("Cannot write the schemas to " + blocking.getPath() + ": "), launch.err());
        assertEquals(CommandLine.USAGE, launch.code());
    }
}
