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
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.Journal;

/**
 * Test that the agent server loses no work (ADR-0469): an unexpected exception of the code of a game answers an
 * internal error and keeps the session, the journal is written inside the project and over a journal only, and a save
 * never writes over a file changed on the disk that the agent was not told about.
 */
final class AgentSafetyTest
{
    /** The reader of the answers. */
    private static final JsonReader READER = new JsonReader();
    /** The name of the particle file of the project. */
    private static final String DUST = "dust.json";
    /** The arguments naming the particle file. */
    private static final String DUST_PATH = "{\"path\": \"" + DUST + "\"}";
    /** The message of the exception of the game. */
    private static final String CRASH = "broken game";

    /**
     * Returns a tool call of a server.
     *
     * @param server The server.
     * @param tool The name of the tool.
     * @param arguments The arguments, a JSON object.
     * @return The answer.
     */
    private static JsonObject call(AgentServer server, String tool, String arguments)
    {
        final String line = "{\"jsonrpc\": \"2.0\", \"id\": 7, \"method\": \"tools/call\", \"params\": {\"name\": \""
                            + tool
                            + "\", \"arguments\": "
                            + arguments
                            + "}}";
        return READER.read(server.answer(line), "out").asObject();
    }

    /**
     * Returns the texts of the result of an answer, one per line.
     *
     * @param answer The answer.
     * @return The texts.
     */
    private static String text(JsonObject answer)
    {
        final StringBuilder text = new StringBuilder();
        final JsonArray contents = answer.get("result").asObject().get("content").asArray();
        for (int i = 0; i < contents.size(); i++)
        {
            text.append(contents.get(i).asObject().get("text").asString()).append('\n');
        }
        return text.toString();
    }

    /**
     * Tells whether the result of an answer is marked as an error.
     *
     * @param answer The answer.
     * @return {@code true} for an error.
     */
    private static boolean isError(JsonObject answer)
    {
        return answer.get("result").asObject().get("isError").asBoolean();
    }

    /**
     * Applies a drag to the particle file through the server.
     *
     * @param server The server.
     * @param drag The drag.
     */
    private static void drag(AgentServer server, int drag)
    {
        final JsonObject answer = call(server,
                                       AgentTools.APPLY,
                                       "{\"path\": \"dust.json\", \"operations\": [{\"op\": \"replace\", \"path\": "
                                                         + "\"/drag\", \"value\": "
                                                         + drag
                                                         + "}]}");
        assertFalse(isError(answer), () -> text(answer));
    }

    /**
     * Writes a drag in the particle file on the disk, as another program does.
     *
     * @param folder The folder of the project.
     * @param drag The drag.
     * @throws IOException If the file cannot be written.
     */
    private static void write(Path folder, int drag) throws IOException
    {
        Projects.write(folder, DUST, Projects.DRAG_TWO.replace("\"drag\": 2", "\"drag\": " + drag));
    }

    /**
     * Reads the drag of the particle file on the disk.
     *
     * @param folder The folder of the project.
     * @return The drag.
     * @throws IOException If the file cannot be read.
     */
    private static long read(Path folder) throws IOException
    {
        return READER.read(Files.readString(folder.resolve(DUST)), DUST).asObject().get("drag").asLong();
    }

    /** The error stream of the server. */
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    /**
     * Opens a server on a project, with a playtest hook that throws.
     *
     * @param folder The folder of the project.
     * @return The server.
     * @throws IOException If a file cannot be written.
     */
    private AgentServer server(Path folder) throws IOException
    {
        write(folder, 2);
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.setPlaytest(new PlaytestGame()
        {
            @Override
            public List<PlaytestProbe> getProbes()
            {
                return List.of();
            }

            @Override
            public PlaytestRun start(PlaytestContext context)
            {
                throw new NullPointerException(CRASH);
            }
        });
        return new AgentServer(new Workspace(registry, List.of(folder.toFile())),
                               new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
                               new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    /**
     * Test the code of a game that throws an exception no tool expects: the request gets an internal error with its
     * id, the trace is on the error stream, and the edits made before are still there to save.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testUnexpectedException(@TempDir Path folder) throws IOException
    {
        final AgentServer server = server(folder);
        drag(server, 6);

        final JsonObject crash = call(server,
                                      AgentTools.PLAYTEST,
                                      "{\"script\": {\"format\": \"lionengine.playtest\", \"version\": 1, "
                                                           + "\"level\": \"dust.json\", \"steps\": 1, \"expect\": "
                                                           + "[{\"probe\": \"ended\", \"equals\": false, \"at\": 1}]}}");

        assertEquals(AgentMessage.INTERNAL_ERROR, crash.get("error").asObject().get("code").asInt());
        assertEquals(7, crash.get("id").asInt());
        assertTrue(crash.get("error").asObject().get("message").asString().contains(CRASH));
        assertTrue(err.toString(StandardCharsets.UTF_8).contains("NullPointerException"));
        assertFalse(isError(call(server, AgentTools.SAVE, DUST_PATH)));
        assertEquals(6, read(folder));
    }

    /**
     * Test the paths refused for the journal: outside the project by a relative or an absolute path, another
     * extension, a missing folder, a folder, and an existing file that is not a journal. Nothing is written, the
     * changed file included.
     *
     * @param path The path given, {@code ABSOLUTE} replaced by the folder that holds the project.
     * @param temp The folder that holds the project.
     * @throws IOException If a file cannot be read or written.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "../x.json", "sub/../../x.json", "ABSOLUTE/x.json", "journal.txt", "none/x.json", "sub.json", DUST,
        "notes.json", "broken.json", "."
    })
    void testJournalRefused(String path, @TempDir Path temp) throws IOException
    {
        final Path folder = Files.createDirectory(temp.resolve("project"));
        Files.createDirectory(folder.resolve("sub"));
        Files.createDirectory(folder.resolve("sub.json"));
        Files.writeString(folder.resolve("notes.json"), "{\"a\": 1}");
        Files.writeString(folder.resolve("broken.json"), "{");
        Files.writeString(folder.resolve("journal.txt"), "text");
        final AgentServer server = server(folder);
        drag(server, 6);

        final JsonObject refused = call(server,
                                        AgentTools.SAVE,
                                        "{\"journal\": \""
                                                         + path.replace("ABSOLUTE",
                                                                        temp.toString().replace("\\", "\\\\"))
                                                         + "\"}");

        assertTrue(isError(refused), refused::toString);
        assertTrue(text(refused).startsWith("Journal refused, "), () -> text(refused));
        assertFalse(Files.exists(temp.resolve("x.json")));
        assertEquals(2, read(folder));
        assertEquals("{\"a\": 1}", Files.readString(folder.resolve("notes.json")));
        assertEquals("text", Files.readString(folder.resolve("journal.txt")));
    }

    /**
     * Test the journal written in a folder of the project by an absolute path, then written again over itself.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testJournalReplaced(@TempDir Path folder) throws IOException
    {
        final AgentServer server = server(folder);
        final Path journal = folder.resolve("edits.json");
        final String arguments = "{\"journal\": \"" + journal.toString().replace("\\", "\\\\") + "\"}";
        drag(server, 6);
        assertFalse(isError(call(server, AgentTools.SAVE, arguments)));
        assertEquals(1, Journal.read(Files.readAllBytes(journal), "journal").size());

        drag(server, 5);
        assertFalse(isError(call(server, AgentTools.SAVE, "{\"journal\": \"sub/../edits.json\"}")));

        assertEquals(2, Journal.read(Files.readAllBytes(journal), "journal").size());
    }

    /**
     * Test a changed file edited on the disk between two calls: the save that finds it writes nothing and names the
     * file, the next one writes over it.
     *
     * @param arguments The arguments of the save: the file, or every changed file.
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        DUST_PATH, "{}"
    })
    void testConflictRefusedOnce(String arguments, @TempDir Path folder) throws IOException
    {
        final AgentServer server = server(folder);
        drag(server, 6);
        write(folder, 3);
        final byte[] disk = Files.readAllBytes(folder.resolve(DUST));

        final JsonObject refused = call(server, AgentTools.SAVE, arguments);

        assertTrue(isError(refused), refused::toString);
        assertTrue(text(refused).contains(DUST), () -> text(refused));
        assertArrayEquals(disk, Files.readAllBytes(folder.resolve(DUST)));
        assertTrue(text(call(server, AgentTools.LIST_FILES, "{}")).contains("\"conflict\":true"));

        assertFalse(isError(call(server, AgentTools.SAVE, arguments)));
        assertEquals(6, read(folder));
        assertFalse(text(call(server, AgentTools.LIST_FILES, "{}")).contains("\"conflict\":true"));
    }

    /**
     * Test the conflict found by another call: its result names the file, and the tool {@code reload} takes the
     * version of the disk.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testReload(@TempDir Path folder) throws IOException
    {
        final AgentServer server = server(folder);
        assertTrue(isError(call(server, AgentTools.RELOAD, DUST_PATH)));
        drag(server, 6);
        write(folder, 3);

        final String read = text(call(server, AgentTools.READ_FILE, DUST_PATH));

        assertTrue(read.contains("6"), read);
        assertTrue(read.contains(AgentTools.CONFLICT + DUST), read);
        final String reloaded = text(call(server, AgentTools.RELOAD, DUST_PATH));
        assertEquals("{\"path\":\"dust.json\",\"opened\":true,\"problem\":null}\n", reloaded);
        final String files = text(call(server, AgentTools.LIST_FILES, "{}"));
        assertTrue(files.contains("\"changed\":false,\"conflict\":false"), files);
        assertTrue(text(call(server, AgentTools.READ_FILE, DUST_PATH)).contains("3"));
        assertEquals(3, read(folder));
    }

    /**
     * Test the version of the disk taken when the engine reader refuses it: the document is closed and the problem
     * given.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testReloadInvalid(@TempDir Path folder) throws IOException
    {
        final AgentServer server = server(folder);
        drag(server, 6);
        write(folder, -1);

        final String reloaded = text(call(server, AgentTools.RELOAD, DUST_PATH));

        assertTrue(reloaded.startsWith("{\"path\":\"dust.json\",\"opened\":false,\"problem\":\"dust.json:"), reloaded);
    }

    /**
     * Test a file created while the server runs: the next list gives it, and the other tools take it.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testCreatedFile(@TempDir Path folder) throws IOException
    {
        final AgentServer server = server(folder);
        Projects.write(folder, "new/smoke.json", Projects.DRAG_TWO);

        assertTrue(text(call(server, AgentTools.LIST_FILES, "{}")).contains("new/smoke.json"));

        assertFalse(isError(call(server, AgentTools.READ_FILE, "{\"path\": \"new/smoke.json\"}")));
    }
}
