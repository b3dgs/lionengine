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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Test of the changes of the agent server (editor-agents.md decision 4, ADR-0416): a group applied, refused, undone,
 * redone, drawn and saved, the files changed on the disk seen as by the window.
 */
final class AgentChangesTest
{
    /** The reader of the answers. */
    private static final JsonReader READER = new JsonReader();
    /** Error of wrong parameters. */
    private static final long INVALID_PARAMS = -32_602L;
    /** Pointer of the x of the crate of the meadow. */
    private static final String CRATE_X = "/layers/1/objects/0/x";
    /** The crate moved. */
    private static final String MOVE = "[{\"op\": \"replace\", \"path\": \"" + CRATE_X + "\", \"value\": 2.5}]";
    /** Member of the result. */
    private static final String RESULT = "result";
    /** Member of whether changed. */
    private static final String CHANGED = "changed";
    /** Member of the content. */
    private static final String CONTENT = "content";

    /**
     * Writes a call of a tool.
     *
     * @param id The id.
     * @param tool The tool.
     * @param arguments The arguments, JSON.
     * @return The line.
     */
    private static String call(int id, String tool, String arguments)
    {
        return "{\"jsonrpc\": \"2.0\", \"id\": "
               + id
               + ", \"method\": \"tools/call\", \"params\": {\"name\": \""
               + tool
               + "\", \"arguments\": "
               + arguments
               + "}}";
    }

    /**
     * Writes the arguments of a level.
     *
     * @param more More members, written after the path, empty for none.
     * @return The arguments.
     */
    private static String level(String more)
    {
        return "{\"path\": \"" + AgentProject.LEVEL + '"' + more + '}';
    }

    /**
     * Returns the result of an answer.
     *
     * @param line The answer.
     * @return The result.
     */
    private static JsonObject result(String line)
    {
        return READER.read(line, "out").asObject().get(RESULT).asObject();
    }

    /**
     * Returns the text of an answer.
     *
     * @param line The answer.
     * @return The text, parsed when JSON.
     */
    private static String text(String line)
    {
        return result(line).get(CONTENT).asArray().get(0).asObject().get("text").asString();
    }

    /**
     * Tells whether an answer is a refusal.
     *
     * @param line The answer.
     * @return {@code true} if marked as an error.
     */
    private static boolean isError(String line)
    {
        return result(line).get("isError").asBoolean();
    }

    /**
     * Returns the x of the crate of a level text.
     *
     * @param level The text.
     * @return The x.
     */
    private static double crateX(String level)
    {
        return READER.read(level, "level")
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
    }

    /**
     * Creates a server of a project.
     *
     * @param folder The project.
     * @param out The output.
     * @return The server.
     */
    private static AgentServer server(Path folder, ByteArrayOutputStream out)
    {
        final EditorRegistry registry = new EditorRegistry();
        AgentProject.register(registry);
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        return new AgentServer(workspace,
                               new PrintStream(out, true, StandardCharsets.UTF_8),
                               new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
    }

    /**
     * A group applied, read in its edited state, refused, undone, redone; nothing written until saved.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testApplyUndoRedo(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final Path file = folder.resolve(AgentProject.LEVEL);
        final byte[] disk = Files.readAllBytes(file);
        final AgentServer server = server(folder, new ByteArrayOutputStream());

        final String applied = server.answer(call(1, AgentTools.APPLY, level(", \"operations\": " + MOVE
                                                                             + ", \"label\": \"Move the crate\"")));
        assertFalse(isError(applied), () -> text(applied));
        final JsonObject group = READER.read(text(applied), "group").asObject();
        assertEquals("Move the crate", group.get("label").asString());
        assertEquals(1, group.get("operations").asInt());
        assertTrue(group.get(CHANGED).asBoolean());
        assertEquals(2.5, crateX(text(server.answer(call(2, AgentTools.READ_FILE, level(""))))));
        assertTrue(text(server.answer(call(3, AgentTools.LIST_FILES, "{}"))).contains("\"changed\":true"));
        assertArrayEquals(disk, Files.readAllBytes(file));

        final String refused = server.answer(call(4,
                                                  AgentTools.APPLY,
                                                  level(", \"operations\": [{\"op\": \"replace\", \"path\": "
                                                        + "\"/layers/0/tileset\", \"value\": \"missing.json\"}]")));
        assertTrue(isError(refused), refused);
        assertTrue(isError(server.answer(call(5, AgentTools.APPLY, level(", \"operations\": [{\"op\": \"bad\"}]")))));
        assertTrue(isError(server.answer(call(6, AgentTools.APPLY, level(", \"operations\": []")))));
        assertEquals(2.5, crateX(text(server.answer(call(7, AgentTools.READ_FILE, level(""))))));

        final String undone = server.answer(call(8, AgentTools.UNDO, level("")));
        assertFalse(READER.read(text(undone), "undo").asObject().get(CHANGED).asBoolean());
        assertEquals(6.5, crateX(text(server.answer(call(9, AgentTools.READ_FILE, level(""))))));
        assertTrue(isError(server.answer(call(10, AgentTools.UNDO, level("")))));
        assertTrue(READER.read(text(server.answer(call(11, AgentTools.REDO, level("")))), "redo")
                         .asObject()
                         .get(CHANGED)
                         .asBoolean());
        assertTrue(isError(server.answer(call(12, AgentTools.REDO, level("")))));
        assertTrue(isError(server.answer(call(13, AgentTools.UNDO, "{\"path\": \"" + AgentProject.CRATE + "\"}"))));
        assertEquals(INVALID_PARAMS,
                     READER.read(server.answer(call(14, AgentTools.APPLY, level(", \"operations\": 1"))), "error")
                           .asObject()
                           .get("error")
                           .asObject()
                           .get("code")
                           .asLong());
    }

    /**
     * The picture of the edited state, at the size of the level or the size given; the formats without picture refused.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testRender(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final AgentServer server = server(folder, new ByteArrayOutputStream());
        final PixelBuffer before = picture(server.answer(call(1, AgentTools.RENDER, level(""))));
        assertEquals(256, before.getWidth());
        assertEquals(96, before.getHeight());
        server.answer(call(2, AgentTools.APPLY, level(", \"operations\": " + MOVE)));
        final PixelBuffer after = picture(server.answer(call(3, AgentTools.RENDER, level(""))));
        boolean differs = false;
        for (int y = 0; y < before.getHeight(); y++)
        {
            for (int x = 0; x < before.getWidth(); x++)
            {
                differs = differs || before.getPixel(x, y) != after.getPixel(x, y);
            }
        }
        assertTrue(differs);
        final PixelBuffer sized = picture(server.answer(call(4,
                                                             AgentTools.RENDER,
                                                             "{\"path\": \"" + AgentProject.DUST
                                                                                + "\", \"width\": 64, \"height\": 48, "
                                                                                + "\"steps\": 10}")));
        assertEquals(64, sized.getWidth());
        assertEquals(48, sized.getHeight());
        assertTrue(isError(server.answer(call(5, AgentTools.RENDER, "{\"path\": \"tilemap/tileset/meadow.json\"}"))));
        assertTrue(server.answer(call(6, AgentTools.RENDER, level(", \"width\": 0"))).contains("-32602"));
    }

    /**
     * Test the picture of a level whose tileset has an edit not saved: the tileset is read as edited, its picture and
     * its size (OQ-315, ADR-0480).
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testRenderEditedTileset(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final AgentServer server = server(folder, new ByteArrayOutputStream());
        final PixelBuffer before = picture(server.answer(call(1, AgentTools.RENDER, level(""))));
        final String animation = "{\"frames\": [5, 6], \"frameDuration\": 0.5, \"loop\": \"ping-pong\"}";
        final String edit = "{\"path\": \"" + AgentProject.TILESET + "\", \"operations\": [{\"op\": \"add\", "
                            + "\"path\": \"/tiles/0/animation\", \"value\": " + animation + "}]}";
        final String applied = server.answer(call(2, AgentTools.APPLY, edit));
        assertFalse(isError(applied), applied);

        final PixelBuffer after = picture(server.answer(call(3, AgentTools.RENDER, level(""))));

        boolean differs = false;
        for (int x = 0; x < before.getWidth(); x++)
        {
            for (int y = 0; y < before.getHeight(); y++)
            {
                differs = differs || before.getPixel(x, y) != after.getPixel(x, y);
            }
        }
        assertTrue(differs, "the tile 0 of the ground shows its first frame, the tile 5");
    }

    /**
     * Test the objects of a level painted with a tile that only the edited tileset has: listed, its tilesets read as
     * edited; its text read as edited once it is saved before the tileset (OQ-330, ADR-0491).
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testLevelObjectsEditedTileset(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        AgentProject.writeTileset(folder, 3L);
        final AgentServer server = server(folder, new ByteArrayOutputStream());
        final String tiles = "{\"path\": \"" + AgentProject.TILESET + "\", \"operations\": [{\"op\": \"replace\", "
                             + "\"path\": \"/rows\", \"value\": 4}]}";
        final String paint = "[{\"op\": \"replace\", \"path\": \"/layers/0/rows/0\", "
                             + "\"value\": \"0 0 1 1 24 . . 3\"}]";
        final String enlarged = server.answer(call(1, AgentTools.APPLY, tiles));
        assertFalse(isError(enlarged), enlarged);
        final String painted = server.answer(call(2, AgentTools.APPLY, level(", \"operations\": " + paint)));
        assertFalse(isError(painted), painted);

        final String objects = server.answer(call(3, AgentTools.LEVEL_OBJECTS, level("")));

        assertFalse(isError(objects), objects);
        assertTrue(text(objects).contains("\"pointer\":\"/layers/1/objects/0\""), objects);

        final String saved = server.answer(call(4, AgentTools.SAVE, level("")));
        assertFalse(isError(saved), saved);
        server.answer(call(5, AgentTools.APPLY, level(", \"operations\": " + MOVE)));
        assertEquals(2.5, crateX(text(server.answer(call(6, AgentTools.READ_FILE, level(""))))));
    }

    /**
     * Test a picture whose width or height is given alone: the other side keeps its default, the whole level or the
     * size of the other formats; more steps than an hour are out of range (ADR-0469).
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testRenderSides(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final AgentServer server = server(folder, new ByteArrayOutputStream());
        final String dust = "{\"path\": \"" + AgentProject.DUST + '"';

        final PixelBuffer wide = picture(server.answer(call(1, AgentTools.RENDER, level(", \"width\": 64"))));
        final PixelBuffer high = picture(server.answer(call(2, AgentTools.RENDER, dust + ", \"height\": 48}")));

        assertEquals(64, wide.getWidth());
        assertEquals(96, wide.getHeight());
        assertEquals(DocumentPicture.DEFAULT_WIDTH, high.getWidth());
        assertEquals(48, high.getHeight());
        final String endless = server.answer(call(3,
                                                  AgentTools.RENDER,
                                                  dust + ", \"steps\": " + Integer.MAX_VALUE + "}"));
        assertTrue(endless.contains("-32602"), endless);
    }

    /**
     * Decodes the image of an answer.
     *
     * @param line The answer.
     * @return The pixels.
     * @throws IOException If the image cannot be decoded.
     */
    private static PixelBuffer picture(String line) throws IOException
    {
        final JsonObject image = result(line).get(CONTENT).asArray().get(0).asObject();
        assertEquals("image/png", image.get("mimeType").asString(), line);
        final byte[] png = Base64.getDecoder().decode(image.get("data").asString());
        return new PngDecoder().decode(new ByteArrayInputStream(png));
    }

    /**
     * The save writes the changed files and the journal, read back by the engine; a file changed on the disk is
     * reloaded when its document is not changed, marked as a conflict when it is.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testSaveAndDisk(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final Path level = folder.resolve(AgentProject.LEVEL);
        final Path crate = folder.resolve(AgentProject.CRATE);
        final AgentServer server = server(folder, new ByteArrayOutputStream());
        server.answer(call(1, AgentTools.APPLY, level(", \"operations\": " + MOVE)));
        final JsonObject saved = READER.read(text(server.answer(call(2,
                                                                     AgentTools.SAVE,
                                                                     "{\"journal\": \"edits.json\"}"))),
                                             "save")
                                       .asObject();
        assertEquals(AgentProject.LEVEL, saved.get("saved").asArray().get(0).asString());
        assertEquals(2.5, crateX(Files.readString(level)));
        assertEquals(1, Journal.read(Files.readAllBytes(folder.resolve("edits.json")), "edits.json").size());
        final String validate = text(server.answer(call(3, AgentTools.VALIDATE, level(""))));
        assertEquals(0, READER.read(validate, "validate").asObject().get("problems").asArray().size());
        assertEquals(0,
                     READER.read(text(server.answer(call(4, AgentTools.SAVE, "{}"))), "save")
                           .asObject()
                           .get("saved")
                           .asArray()
                           .size());

        server.answer(call(5, AgentTools.READ_FILE, "{\"path\": \"" + AgentProject.CRATE + "\"}"));
        Files.writeString(crate, Files.readString(crate).replace("\"x\": -3.0", "\"x\": -2.0"));
        Files.writeString(level, Files.readString(level).replace("gate-crate", "other-crate"));
        server.answer(call(6, AgentTools.APPLY, level(", \"operations\": " + MOVE.replace("2.5", "1.5"))));
        Files.writeString(level, Files.readString(level).replace("other-crate", "third-crate"));
        final String files = text(server.answer(call(7, AgentTools.LIST_FILES, "{}")));
        assertTrue(files.contains("{\"path\":\"" + AgentProject.LEVEL + "\",\"format\":\"lionengine.level\","
                                  + "\"opened\":true,\"changed\":true,\"conflict\":true"),
                   files);
        assertTrue(text(server.answer(call(8, AgentTools.READ_FILE, "{\"path\": \"" + AgentProject.CRATE + "\"}")))
                         .contains("-2.0"));
        server.answer(call(9, AgentTools.SAVE, level("")));
        assertFalse(text(server.answer(call(10, AgentTools.LIST_FILES, "{}"))).contains("\"conflict\":true"));
        assertEquals(1.5, crateX(Files.readString(level)));
        assertTrue(READER.read(text(server.answer(call(11, AgentTools.SAVE, "{}"))), "save")
                         .asObject()
                         .get("journal")
                         .isNull());
    }

    /**
     * Test the size of the picture of a file that is not opened: refused, naming the file.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testSizeNotOpened(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final EditorRegistry registry = new EditorRegistry();
        AgentProject.register(registry);
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        final File file = folder.resolve(AgentProject.LEVEL).toFile();

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> DocumentPicture.getSize(workspace, file, 0, 0));
        assertTrue(error.getMessage().contains(file.getName()));
    }
}
