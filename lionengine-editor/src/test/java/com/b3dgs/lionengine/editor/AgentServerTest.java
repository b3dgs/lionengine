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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Test of the agent server (editor-agents.md, "The protocol of serve" and "The tools", ADR-0415) over a fake standard
 * input and output: the handshake, the queries, the errors of the protocol, the notifications, the end of the input,
 * nothing but messages on the standard output.
 */
final class AgentServerTest
{
    /** The reader of the answers. */
    private static final JsonReader READER = new JsonReader();
    /** Error of wrong parameters. */
    private static final long INVALID_PARAMS = -32_602L;

    /**
     * Writes a request.
     *
     * @param id The id.
     * @param method The method.
     * @param params The parameters, JSON, {@code null} for none.
     * @return The line.
     */
    private static String request(int id, String method, String params)
    {
        final String start = "{\"jsonrpc\": \"2.0\", \"id\": " + id + ", \"method\": \"" + method + '"';
        return params == null ? start + "}" : start + ", \"params\": " + params + "}";
    }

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
        return request(id, "tools/call", "{\"name\": \"" + tool + "\", \"arguments\": " + arguments + "}");
    }

    /**
     * Serves lines on the project.
     *
     * @param folder The project.
     * @param lines The lines of the input.
     * @return The answers, by line; the launch checked.
     */
    private static List<JsonObject> serve(Path folder, String... lines)
    {
        final Launch launch = Launch.run(String.join("\n", lines) + "\n",
                                         new String[]
                                         {
                                             "serve", folder.toString()
                                         },
                                         AgentProject::register);
        assertEquals(CommandLine.SUCCESS, launch.code(), launch::toString);
        assertTrue(launch.err().startsWith("Serving 6 data files of 1 folders.\n"), launch::err);
        final List<JsonObject> answers = new ArrayList<>();
        for (final String line : launch.out().split("\n"))
        {
            if (!line.isEmpty())
            {
                final JsonObject answer = READER.read(line, "out").asObject();
                assertEquals("2.0", answer.get("jsonrpc").asString());
                answers.add(answer);
            }
        }
        return answers;
    }

    /**
     * Returns the text of a tool result.
     *
     * @param answer The answer.
     * @return The text.
     */
    private static String text(JsonObject answer)
    {
        return answer.get("result").asObject().get("content").asArray().get(0).asObject().get("text").asString();
    }

    /**
     * Tells whether a tool result is an error.
     *
     * @param answer The answer.
     * @return {@code true} if it is.
     */
    private static boolean isError(JsonObject answer)
    {
        return answer.get("result").asObject().get("isError").asBoolean();
    }

    /**
     * Returns the code of an error.
     *
     * @param answer The answer.
     * @return The code.
     */
    private static long code(JsonObject answer)
    {
        return answer.get("error").asObject().get("code").asLong();
    }

    /**
     * The handshake: {@code initialize}, the notification {@code initialized} not answered, {@code ping} and
     * {@code tools/list}, each answer with the id of its request.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testHandshake(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final List<JsonObject> answers = serve(folder,
                                               request(1,
                                                       "initialize",
                                                       "{\"protocolVersion\": \"2025-06-18\", \"capabilities\": {}, "
                                                                     + "\"clientInfo\": {\"name\": \"test\", "
                                                                     + "\"version\": \"1\"}}"),
                                               "{\"jsonrpc\": \"2.0\", \"method\": \"notifications/initialized\"}",
                                               "{\"jsonrpc\": \"2.0\", \"id\": \"two\", \"method\": \"ping\"}",
                                               request(3, "tools/list", null));
        assertEquals(3, answers.size());
        final JsonObject initialize = answers.get(0).get("result").asObject();
        assertEquals(1L, answers.get(0).get("id").asLong());
        assertEquals(AgentServer.PROTOCOL_VERSION, initialize.get("protocolVersion").asString());
        assertEquals(AgentServer.NAME, initialize.get("serverInfo").asObject().get("name").asString());
        assertEquals(AgentServer.DEVELOPMENT, initialize.get("serverInfo").asObject().get("version").asString());
        assertTrue(initialize.get("capabilities").asObject().has("tools"));
        assertEquals("two", answers.get(1).get("id").asString());
        assertEquals(0, answers.get(1).get("result").asObject().size());

        final JsonArray tools = answers.get(2).get("result").asObject().get("tools").asArray();
        assertEquals(AgentTools.getDefinitions().size(), tools.size());
        final JsonObject read = tools.get(1).asObject();
        assertEquals(AgentTools.READ_FILE, read.get("name").asString());
        final JsonObject schema = read.get("inputSchema").asObject();
        assertEquals("object", schema.get("type").asString());
        assertEquals("string", schema.get("properties").asObject().get("path").asObject().get("type").asString());
        assertEquals("path", schema.get("required").asArray().get(0).asString());
    }

    /**
     * The queries: the files, a file read, a schema of a format and of a trait, the problems, the objects of a level.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testQueries(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final List<JsonObject> answers = serve(folder,
                                               call(1, AgentTools.LIST_FILES, "{}"),
                                               call(2, AgentTools.READ_FILE, "{\"path\": \"" + AgentProject.CRATE + "\"}"),
                                               call(3, AgentTools.GET_SCHEMA, "{\"format\": \"lionengine.level\"}"),
                                               call(4, AgentTools.GET_SCHEMA, "{\"trait\": \"lionengine:movable\"}"),
                                               call(5, AgentTools.VALIDATE, "{}"),
                                               call(6, AgentTools.LEVEL_OBJECTS, "{\"path\": \"" + AgentProject.LEVEL + "\"}"),
                                               call(7, AgentTools.LIST_FILES, "{}"));
        final JsonArray files = READER.read(text(answers.get(0)), "files").asArray();
        assertEquals(AgentProject.DATA.size(), files.size());
        final List<String> paths = new ArrayList<>();
        for (int i = 0; i < files.size(); i++)
        {
            paths.add(files.get(i).asObject().get("path").asString());
            assertFalse(files.get(i).asObject().get("opened").asBoolean());
        }
        assertTrue(paths.containsAll(AgentProject.DATA), paths::toString);

        final JsonObject crate = READER.read(text(answers.get(1)), "crate").asObject();
        assertEquals("lionengine.object", crate.get("format").asString());
        assertFalse(isError(answers.get(1)));
        assertTrue(text(answers.get(2)).contains("\"$schema\""));
        assertTrue(text(answers.get(3)).contains("lionengine:movable"));

        final JsonObject validate = READER.read(text(answers.get(4)), "validate").asObject();
        assertEquals(AgentProject.DATA.size(), validate.get("checked").asInt());
        assertEquals(0, validate.get("problems").asArray().size());

        final JsonArray objects = READER.read(text(answers.get(5)), "objects").asArray();
        final JsonObject gate = objects.get(0).asObject();
        assertEquals("things", gate.get("layer").asString());
        assertEquals("/layers/1/objects/0", gate.get("pointer").asString());
        assertEquals(AgentProject.CRATE, gate.get("file").asString());
        assertEquals("gate-crate", gate.get("name").asString());
        assertEquals(6.5, gate.get("x").asDouble());
        assertTrue(gate.get("values").asObject().has("lionengine:collidable"));
        assertEquals(ExamplesGame.COIN, objects.get(1).asObject().get("id").asString());

        final JsonArray after = READER.read(text(answers.get(6)), "files").asArray();
        int opened = 0;
        for (int i = 0; i < after.size(); i++)
        {
            opened += after.get(i).asObject().get("opened").asBoolean() ? 1 : 0;
            assertFalse(after.get(i).asObject().get("changed").asBoolean());
        }
        assertEquals(2, opened);
    }

    /**
     * A tool that refuses answers a result marked as an error: a file outside the project, a level tool on an object,
     * a format without schema, a broken file validated.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testRefused(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        Files.writeString(folder.resolve(AgentProject.DUST), "{\"format\": \"lionengine.particles\"}", StandardCharsets.UTF_8);
        // The separators of Windows escaped in the JSON string.
        final String absolute = folder.resolve(AgentProject.LEVEL).toAbsolutePath().toString().replace("\\", "\\\\");
        final List<JsonObject> answers = serve(folder,
                                               call(1, AgentTools.READ_FILE, "{\"path\": \"missing.json\"}"),
                                               call(2, AgentTools.LEVEL_OBJECTS, "{\"path\": \"" + AgentProject.CRATE + "\"}"),
                                               call(3, AgentTools.GET_SCHEMA, "{\"format\": \"game.unknown\"}"),
                                               call(4, AgentTools.VALIDATE, "{\"path\": \"" + AgentProject.DUST + "\"}"),
                                               call(5, AgentTools.READ_FILE, "{\"path\": \"" + AgentProject.DUST + "\"}"),
                                               call(6,
                                                    AgentTools.READ_FILE,
                                                    "{\"path\": \"" + absolute + "\"}"));
        assertTrue(isError(answers.get(0)));
        assertEquals(AgentQueries.NOT_DATA + "missing.json", text(answers.get(0)));
        assertTrue(isError(answers.get(1)));
        assertTrue(isError(answers.get(2)));
        assertFalse(isError(answers.get(3)));
        final JsonObject validate = READER.read(text(answers.get(3)), "validate").asObject();
        assertTrue(validate.get("problems").asArray().get(0).asString().startsWith(AgentProject.DUST + ':'));
        assertFalse(isError(answers.get(4)));
        assertTrue(text(answers.get(4)).contains("lionengine.particles"));
        assertFalse(isError(answers.get(5)), () -> text(answers.get(5)));
    }

    /**
     * The errors of the protocol: a line that is not JSON, a message that is not a request, an unknown method, wrong
     * parameters; a notification of an unknown method is not answered; the end of the input ends the server.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testErrors(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final List<JsonObject> answers = serve(folder,
                                               "not json",
                                               "[1]",
                                               "{\"id\": 1, \"method\": \"ping\"}",
                                               "{\"jsonrpc\": \"2.0\", \"id\": 2, \"method\": 3}",
                                               request(3, "unknown", null),
                                               "{\"jsonrpc\": \"2.0\", \"method\": \"unknown\"}",
                                               "",
                                               request(4, "tools/call", null),
                                               request(5, "tools/call", "{\"arguments\": {}}"),
                                               call(6, "unknown", "{}"),
                                               call(7, AgentTools.READ_FILE, "{}"),
                                               call(8, AgentTools.READ_FILE, "{\"path\": 1}"),
                                               call(9, AgentTools.LIST_FILES, "{\"other\": 1}"),
                                               call(10, AgentTools.GET_SCHEMA, "{}"),
                                               call(11, AgentTools.READ_FILE, "[]"),
                                               "{\"jsonrpc\": \"2.0\", \"id\": {}, \"method\": \"ping\"}");
        assertEquals(14, answers.size());
        assertEquals(AgentMessage.PARSE_ERROR, code(answers.get(0)));
        assertTrue(answers.get(0).get("id").isNull());
        assertEquals(AgentMessage.INVALID_REQUEST, code(answers.get(1)));
        assertEquals(AgentMessage.INVALID_REQUEST, code(answers.get(2)));
        assertEquals(1L, answers.get(2).get("id").asLong());
        assertEquals(AgentMessage.INVALID_REQUEST, code(answers.get(3)));
        assertEquals(AgentMessage.METHOD_NOT_FOUND, code(answers.get(4)));
        for (int i = 5; i < 13; i++)
        {
            assertEquals(INVALID_PARAMS, code(answers.get(i)), answers.get(i)::toString);
        }
        assertEquals(AgentMessage.INVALID_REQUEST, code(answers.get(13)));
    }

    /**
     * A folder that does not exist is a usage error; nothing is answered.
     *
     * @param folder A folder.
     */
    @Test
    void testUsage(@TempDir Path folder)
    {
        final Launch launch = Launch.run(request(1, "ping", null),
                                         new String[]
                                         {
                                             "serve", folder.resolve("missing").toString()
                                         },
                                         AgentProject::register);
        assertEquals(CommandLine.USAGE, launch.code());
        assertEquals("", launch.out());
    }

    /**
     * The messages are put on one line, the strings kept with their escapes.
     */
    @Test
    void testCompact()
    {
        assertEquals("{\"jsonrpc\":\"2.0\",\"id\":7,\"result\":{\"a\":[1,\"b c\\\"\\n\"]}}",
                     AgentMessage.result(READER.read("7", "id"),
                                         writer -> writer.value(READER.read("{ \"a\": [1, \"b c\\\"\\n\"] }", "a"))));
        assertTrue(READER.read(AgentMessage.error(null, AgentMessage.INTERNAL_ERROR, "x"), "error")
                         .asObject()
                         .get("id")
                         .isNull());
        assertEquals(JsonValue.Kind.OBJECT, READER.read(AgentMessage.result(READER.read("1", "id"),
                                                                            writer -> writer.value(1)),
                                                        "result")
                                                  .getKind());
    }
}
