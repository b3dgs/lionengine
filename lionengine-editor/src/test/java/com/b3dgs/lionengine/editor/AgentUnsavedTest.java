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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;

/**
 * Test of the agent server on a level painted with a tile that only the edited, unsaved tileset has (ADR-0495,
 * OQ-334): the tool {@code save} names the problem the level is left with and the files it comes from, the tool
 * {@code validate} reads every file as edited, the command {@code validate} the disk. And on a tileset that lost a tile
 * of the level (ADR-0496, OQ-335): the tool {@code save} names the level it breaks on the disk.
 */
final class AgentUnsavedTest
{
    /** The reader of the answers. */
    private static final JsonReader READER = new JsonReader();
    /** The part of the refusal of the level. */
    private static final String OUTSIDE = "Tile 24";
    /** The arguments naming the level. */
    private static final String LEVEL = "{\"path\": \"" + AgentProject.LEVEL + "\"}";
    /** The arguments naming the tileset. */
    private static final String TILESET = "{\"path\": \"" + AgentProject.TILESET + "\"}";
    /** The arguments naming every file. */
    private static final String ALL = "{}";
    /** Member of the problems. */
    private static final String PROBLEMS = "problems";

    /** The folder of the project. */
    @TempDir
    private Path folder;
    /** The tileset file. */
    private File tileset;
    /** The server. */
    private AgentServer server;

    /**
     * Opens a server on the project, the tileset of the level of 24 tiles.
     *
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void open() throws IOException
    {
        AgentProject.copy(folder);
        tileset = AgentProject.writeTileset(folder, 3L);
        final EditorRegistry registry = new EditorRegistry();
        AgentProject.register(registry);
        server = new AgentServer(new Workspace(registry, List.of(folder.toFile())),
                                 new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
                                 new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
    }

    /**
     * Calls a tool, which must not refuse.
     *
     * @param tool The name of the tool.
     * @param arguments The arguments, a JSON object.
     * @return The text of the result.
     */
    private String call(String tool, String arguments)
    {
        final String line = "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {\"name\": \""
                            + tool
                            + "\", \"arguments\": "
                            + arguments
                            + "}}";
        final String answer = server.answer(line);
        final JsonObject result = READER.read(answer, "out").asObject().get("result").asObject();
        assertFalse(result.get("isError").asBoolean(), answer);
        return result.get("content").asArray().get(0).asObject().get("text").asString();
    }

    /**
     * Replaces a value of a file through the tool {@code apply}.
     *
     * @param file The path of the file.
     * @param pointer The pointer of the value.
     * @param value The value, JSON.
     */
    private void replace(String file, String pointer, String value)
    {
        call(AgentTools.APPLY,
             "{\"path\": \"" + file + "\", \"operations\": [{\"op\": \"replace\", \"path\": \"" + pointer
                               + "\", \"value\": " + value + "}]}");
    }

    /**
     * Adds a row of tiles to the tileset, then paints the level with a tile of that row; nothing is saved.
     */
    private void paint()
    {
        replace(AgentProject.TILESET, "/rows", "4");
        replace(AgentProject.LEVEL, "/layers/0/rows/0", "\"0 0 1 1 24 . . 3\"");
    }

    /**
     * Validates files with the tool.
     *
     * @param arguments The arguments of the tool.
     * @return The problems.
     */
    private JsonArray validate(String arguments)
    {
        return READER.read(call(AgentTools.VALIDATE, arguments), AgentTools.VALIDATE)
                     .asObject()
                     .get(PROBLEMS)
                     .asArray();
    }

    /**
     * Test the save of the level before its tileset: the result names the problem and the tileset, which is not
     * written; the save of the tileset then answers as a save that leaves no problem.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testSaveNamesProblem() throws IOException
    {
        final byte[] before = Files.readAllBytes(tileset.toPath());
        paint();

        final JsonObject saved = READER.read(call(AgentTools.SAVE, LEVEL), AgentTools.SAVE).asObject();

        assertEquals(1, saved.get("saved").asArray().size());
        assertEquals(1, saved.get(PROBLEMS).asArray().size());
        final JsonObject problem = saved.get(PROBLEMS).asArray().get(0).asObject();
        assertEquals(AgentProject.LEVEL, problem.get("path").asString());
        final String line = problem.get("problem").asString();
        assertTrue(line.startsWith(AgentProject.LEVEL + ':') && line.contains(OUTSIDE), line);
        assertEquals(1, problem.get("unsaved").asArray().size());
        assertEquals(AgentProject.TILESET, problem.get("unsaved").asArray().get(0).asString());
        assertArrayEquals(before, Files.readAllBytes(tileset.toPath()));

        assertEquals("{\"saved\":[\"" + AgentProject.TILESET + "\"],\"journal\":null}",
                     call(AgentTools.SAVE, TILESET));
    }

    /**
     * Test the saves that leave no problem: every changed file, and the level while a file it does not need is changed.
     */
    @Test
    void testSaveWithoutProblem()
    {
        paint();
        assertEquals("{\"saved\":[\"" + AgentProject.TILESET + "\",\"" + AgentProject.LEVEL + "\"],\"journal\":null}",
                     call(AgentTools.SAVE, ALL));

        replace(AgentProject.DUST, "/drag", "6");
        replace(AgentProject.LEVEL, "/layers/1/objects/0/x", "2.5");
        assertEquals("{\"saved\":[\"" + AgentProject.LEVEL + "\"],\"journal\":null}", call(AgentTools.SAVE, LEVEL));
    }

    /**
     * Saves the level painted with a tile of the last row of its tileset, both files valid on the disk, then changes
     * the tileset to lose that row; nothing is saved since.
     */
    private void reduce()
    {
        paint();
        call(AgentTools.SAVE, ALL);
        replace(AgentProject.TILESET, "/rows", "3");
    }

    /**
     * Saves the tileset, which breaks the level on the disk.
     *
     * @return The problem of the level, the only one of the result.
     */
    private JsonObject breakLevel()
    {
        final JsonObject saved = READER.read(call(AgentTools.SAVE, TILESET), AgentTools.SAVE).asObject();
        assertEquals(1, saved.get("saved").asArray().size());
        assertEquals(AgentProject.TILESET, saved.get("saved").asArray().get(0).asString());
        assertTrue(saved.has(PROBLEMS), "the result names the level broken");
        assertEquals(1, saved.get(PROBLEMS).asArray().size());
        final JsonObject problem = saved.get(PROBLEMS).asArray().get(0).asObject();
        assertEquals(AgentProject.LEVEL, problem.get("path").asString());
        final String line = problem.get("problem").asString();
        assertTrue(line.startsWith(AgentProject.LEVEL + ':') && line.contains(OUTSIDE), line);
        return problem;
    }

    /**
     * Test the save of a tileset that lost a tile before the level changed to stop using it (OQ-335): the result names
     * the level, which is not written, as the file to save too; its save then leaves no problem.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testSaveNamesBroken() throws IOException
    {
        reduce();
        replace(AgentProject.LEVEL, "/layers/0/rows/0", "\"0 0 1 1 2 . . 3\"");
        final File level = folder.resolve(AgentProject.LEVEL).toFile();
        final byte[] before = Files.readAllBytes(level.toPath());

        final JsonArray unsaved = breakLevel().get("unsaved").asArray();

        assertEquals(1, unsaved.size());
        assertEquals(AgentProject.LEVEL, unsaved.get(0).asString());
        assertArrayEquals(before, Files.readAllBytes(level.toPath()));

        assertEquals("{\"saved\":[\"" + AgentProject.LEVEL + "\"],\"journal\":null}", call(AgentTools.SAVE, LEVEL));
    }

    /**
     * Test the save of a tileset that lost a tile the level still uses in its changes: the level is named, with no file
     * to save since none would repair it.
     */
    @Test
    void testSaveNamesNotRepaired()
    {
        paint();
        call(AgentTools.SAVE, ALL);
        replace(AgentProject.LEVEL, "/layers/1/objects/0/x", "2.5");
        replace(AgentProject.TILESET, "/rows", "3");

        assertEquals(0, breakLevel().get("unsaved").asArray().size());
    }

    /**
     * Test the saves that break nothing: the level saved before its tileset, and a level without unsaved changes, which
     * no save can repair.
     */
    @Test
    void testSaveBreaksNothing()
    {
        final String expected = "{\"saved\":[\"" + AgentProject.TILESET + "\"],\"journal\":null}";
        reduce();
        assertEquals(expected, call(AgentTools.SAVE, TILESET));

        replace(AgentProject.TILESET, "/rows", "4");
        call(AgentTools.SAVE, TILESET);
        replace(AgentProject.LEVEL, "/layers/0/rows/0", "\"0 0 1 1 2 . . 3\"");
        call(AgentTools.SAVE, LEVEL);
        replace(AgentProject.TILESET, "/rows", "3");
        assertEquals(expected, call(AgentTools.SAVE, TILESET));
    }

    /**
     * Test the tool {@code validate} on the level before and after its save: accepted as {@code apply} accepted it,
     * while the command {@code validate} refuses the file of the disk until the tileset is saved.
     */
    @Test
    void testValidateAsEdited()
    {
        paint();
        assertEquals(0, validate(LEVEL).size());
        call(AgentTools.SAVE, LEVEL);

        assertEquals(0, validate(LEVEL).size());
        assertEquals(0, validate(ALL).size());
        final String[] command =
        {
            AgentTools.VALIDATE, folder.toString()
        };
        final EditorExtension root = registry -> registry.addRoot(folder.getFileName().toString());
        final Launch refused = Launch.run(command, AgentProject::register, root);
        assertEquals(CommandLine.INVALID, refused.code(), refused.out());
        assertTrue(refused.out().contains(OUTSIDE), refused.out());

        call(AgentTools.SAVE, TILESET);
        assertEquals(CommandLine.SUCCESS, Launch.run(command, AgentProject::register, root).code());
    }

    /**
     * Test the tool {@code validate} on a file that is not opened, which another file as edited refuses: the level, its
     * tileset reduced to one column and not saved.
     */
    @Test
    void testValidateNotOpened()
    {
        assertEquals(0, validate(LEVEL).size());

        replace(AgentProject.TILESET, "/columns", "1");

        assertEquals(1, validate(LEVEL).size());
        assertTrue(validate(ALL).get(0).asString().startsWith(AgentProject.LEVEL + ':'));
    }

    /**
     * Test the texts of the two checks: each tells the state it reads.
     */
    @Test
    void testStateTold()
    {
        final String tool = AgentTools.getDefinitions()
                                      .stream()
                                      .filter(definition -> AgentTools.VALIDATE.equals(definition.name()))
                                      .findFirst()
                                      .orElseThrow()
                                      .description();
        assertTrue(tool.contains("every file read as edited"), tool);
        assertTrue(CommandLine.HELP.contains("read from the disk"), CommandLine.HELP);
    }
}
