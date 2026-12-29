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
 * one per engine format that publishes its schema (the object format with the trait ids in its definitions), the files named on the standard output, a folder that cannot be written
 * (REQ-EDIT-010, ADR-0331 decision 5, editor-command-line.md).
 */
final class SchemaCommandTest
{
    /** The schema command. */
    private static final String SCHEMA = "schema";
    /** Engine formats that publish their schema, in registration order (the strings files have none). */
    private static final String[] FORMATS =
    {
        "lionengine.object",
        "lionengine.particles",
        "lionengine.particle-effect",
        "lionengine.items",
        "lionengine.panel",
        "lionengine.pages",
        "lionengine.sheet",
        "lionengine.skeleton",
        "lionengine.background",
        "lionengine.water",
        "lionengine.theme",
        "lionengine.bindings",
        "lionengine.autotile",
        "lionengine.tileset",
        "lionengine.blocks",
        "lionengine.level",
        "lionengine.journal",
        "lionengine.atlas",
        "lionengine.packing",
        "lionengine.playtest"
    };
    /** Trait ids of the engine, as file names. */
    private static final String[] TRAITS =
    {
        "lionengine.transformable", "lionengine.movable", "lionengine.gravity", "lionengine.jumpable",
        "lionengine.collidable", "lionengine.lifetime", "lionengine.steerer", "lionengine.depth",
        "lionengine.track-rider", "lionengine.hanger", "lionengine.projectile", "lionengine.rigid-body"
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
     * Test the schemas of the engine: one per format that publishes its schema then one per trait id, each file named.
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
        for (final String format : FORMATS)
        {
            expected.append(new File(output, format + SchemaCommand.SUFFIX).getPath()).append('\n');
        }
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
        final JsonObject body = read(new File(new File(output, SchemaCommand.TRAITS), TRAITS[TRAITS.length - 1] + ".schema.json"));
        assertEquals("shape", body.get("allOf").asArray().get(0).asObject().get("title").asString());
        assertFalse(new File(output, "lionengine.strings.schema.json").exists());
    }

    /**
     * Test the engine formats: one file each at the root of the folder, titled by the format, its {@code format} member
     * restricted to the format.
     *
     * @param folder The output folder.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testEngineFormats(@TempDir Path folder) throws IOException
    {
        Launch.engine(SCHEMA, folder.toString());

        for (final String format : FORMATS)
        {
            final JsonObject document = read(new File(folder.toFile(), format + SchemaCommand.SUFFIX));
            assertEquals(format, document.get("title").asString());
            final JsonObject kind = document.get("properties").asObject().get("format").asObject();
            assertEquals(format, kind.get("enum").asArray().get(0).asString());
        }
    }

    /**
     * Test the background format: the drift of a plane, an element of its {@code perspective} list, is exported in
     * pixels per second (ADR-0355).
     *
     * @param folder The output folder.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testBackground(@TempDir Path folder) throws IOException
    {
        Launch.engine(SCHEMA, folder.toString());

        final JsonObject document = read(new File(folder.toFile(), "lionengine.background" + SchemaCommand.SUFFIX));
        final JsonObject list = document.get("properties").asObject().get("perspective").asObject();
        final JsonObject plane = list.get("items").asObject().get("properties").asObject();
        assertEquals("pixels-per-second", plane.get("drift").asObject().get("x-lionengine-unit").asString());
        assertEquals("pixels", plane.get("width").asObject().get("x-lionengine-unit").asString());
    }

    /**
     * Test the water format: the period of its tide is exported in seconds, its rest line in pixels and basic, the
     * speed of its ripple without unit (ADR-0357).
     *
     * @param folder The output folder.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testWater(@TempDir Path folder) throws IOException
    {
        Launch.engine(SCHEMA, folder.toString());

        final JsonObject document = read(new File(folder.toFile(), "lionengine.water" + SchemaCommand.SUFFIX));
        final JsonObject properties = document.get("properties").asObject();
        final JsonObject tide = properties.get("tide").asObject().get("properties").asObject();
        final JsonObject ripple = properties.get("ripple").asObject().get("properties").asObject();
        assertEquals("seconds", tide.get("seconds").asObject().get("x-lionengine-unit").asString());
        assertEquals("pixels", properties.get("line").asObject().get("x-lionengine-unit").asString());
        assertTrue(properties.get("line").asObject().get("x-lionengine-basic").asBoolean());
        assertFalse(ripple.get("speed").asObject().has("x-lionengine-unit"));
    }

    /**
     * Test the tileset and level formats (level-format.md, "Files and formats", ADR-0384): the grid of a tileset and
     * its tiles; the size of a level, its layers with the members of a tile layer and of an object layer, the values of
     * an object a free JSON value (ADR-0346), its level properties.
     *
     * @param folder The output folder.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testLevelAndTileset(@TempDir Path folder) throws IOException
    {
        Launch.engine(SCHEMA, folder.toString());

        final JsonObject tileset = read(new File(folder.toFile(), "lionengine.tileset" + SchemaCommand.SUFFIX));
        final JsonObject tilesetMembers = tileset.get("properties").asObject();
        final JsonObject level = read(new File(folder.toFile(), "lionengine.level" + SchemaCommand.SUFFIX));
        final JsonObject levelMembers = level.get("properties").asObject();
        final JsonObject layer = levelMembers.get("layers").asObject().get("items").asObject();
        final JsonObject layerMembers = layer.get("properties").asObject();
        final JsonObject object = layerMembers.get("objects").asObject().get("items").asObject();

        assertEquals("pixels", tilesetMembers.get("cellWidth").asObject().get("x-lionengine-unit").asString());
        assertTrue(tilesetMembers.has("tiles"), tilesetMembers.toString());
        assertTrue(tilesetMembers.has("autoTileRules"), tilesetMembers.toString());
        assertEquals("integer", levelMembers.get("width").asObject().get("type").asString());
        assertTrue(levelMembers.has("properties"), levelMembers.toString());
        assertTrue(layerMembers.has("rows"), layerMembers.toString());
        assertTrue(layerMembers.has("shapes"), layerMembers.toString());
        assertEquals("registry-id",
                     object.get("properties").asObject().get("id").asObject().get("x-lionengine-type").asString());
        assertFalse(object.get("properties").asObject().get("values").asObject().has("type"));
    }

    /**
     * Test the object format: its {@code traits} map holds one reference per trait id of the registry, to the schema
     * of the id in the definitions of the root.
     *
     * @param folder The output folder.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testObjectDefinitions(@TempDir Path folder) throws IOException
    {
        Launch.engine(SCHEMA, folder.toString());

        final JsonObject document = read(new File(folder.toFile(), "lionengine.object" + SchemaCommand.SUFFIX));
        final JsonObject traits = document.get("properties").asObject().get("traits").asObject();
        final JsonObject references = traits.get("properties").asObject();
        final JsonObject definitions = document.get("$defs").asObject();
        for (final String trait : TRAITS)
        {
            final String id = trait.replaceFirst("\\.", ":");
            assertEquals("#/$defs/" + id, references.get(id).asObject().get("$ref").asString());
            assertTrue(definitions.has(id), id);
        }
        assertTrue(definitions.get("lionengine:movable").asObject().get("properties").asObject().has("velocityX"));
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
