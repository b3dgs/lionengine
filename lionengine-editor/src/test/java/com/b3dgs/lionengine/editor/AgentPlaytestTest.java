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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Test of the playtest tools of the agent server (playtest-bots.md, "The agent server", ADR-0421) over a fake standard
 * output: the actions and probes of the game, a script run from a file and inline, a level changed and not saved run in
 * its edited state, the pictures as image contents, the refusals.
 */
final class AgentPlaytestTest
{
    /** The reader of the answers. */
    private static final JsonReader READER = new JsonReader();
    /** Error of wrong parameters. */
    private static final long INVALID_PARAMS = -32_602L;
    /** The path of the script in the project. */
    private static final String SCRIPT = "playtest/crate.json";
    /** A script expecting the crate where the level has it, its picture at step 0. */
    private static final String CRATE = "{\"format\": \"lionengine.playtest\", \"version\": 1, \"level\": \""
                                        + AgentProject.LEVEL
                                        + "\", \"steps\": 10, \"input\": [{\"step\": 0, \"action\": \"runRight\","
                                        + " \"down\": true}], \"expect\": [{\"probe\": \"crateX\", \"equals\": 6.5,"
                                        + " \"at\": 0}, {\"probe\": \"run\", \"atLeast\": 4, \"by\": 10}],"
                                        + " \"frames\": [0]}";
    /** The crate moved. */
    private static final String MOVE = "[{\"op\": \"replace\", \"path\": \"/layers/1/objects/0/x\", \"value\": 2.5}]";
    /** Member of the result. */
    private static final String RESULT = "result";
    /** Member of the content. */
    private static final String CONTENT = "content";
    /** A passed result. */
    private static final String PASSED = "passed";

    /**
     * Writes a call of a tool.
     *
     * @param tool The tool.
     * @param arguments The arguments, JSON.
     * @return The line.
     */
    private static String call(String tool, String arguments)
    {
        return "{\"jsonrpc\": \"2.0\", \"id\": 1, \"method\": \"tools/call\", \"params\": {\"name\": \""
               + tool
               + "\", \"arguments\": "
               + arguments
               + "}}";
    }

    /**
     * Writes the arguments of a path.
     *
     * @param path The path.
     * @return The arguments.
     */
    private static String path(String path)
    {
        return "{\"path\": \"" + path + "\"}";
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
     * Returns the contents of an answer.
     *
     * @param line The answer.
     * @return The contents.
     */
    private static JsonArray contents(String line)
    {
        return result(line).get(CONTENT).asArray();
    }

    /**
     * Returns the text of an answer.
     *
     * @param line The answer.
     * @return The text.
     */
    private static String text(String line)
    {
        return contents(line).get(0).asObject().get("text").asString();
    }

    /**
     * Returns the report of an answer.
     *
     * @param line The answer.
     * @return The report.
     */
    private static JsonObject report(String line)
    {
        assertFalse(isError(line), line);
        return READER.read(text(line), "report").asObject();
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
     * Creates a server of a project.
     *
     * @param folder The project.
     * @param hook {@code true} to give the playtest hook.
     * @return The server.
     */
    private static AgentServer server(Path folder, boolean hook)
    {
        final EditorRegistry registry = new EditorRegistry();
        AgentProject.register(registry);
        if (hook)
        {
            registry.setPlaytest(new CrateGame());
            CrateGame.ACTIONS.forEach(registry::addAction);
        }
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        return new AgentServer(workspace,
                               new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
                               new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
    }

    /**
     * Copies the project and writes the script.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    private static void project(Path folder) throws IOException
    {
        AgentProject.copy(folder);
        Files.createDirectories(folder.resolve("playtest"));
        Files.writeString(folder.resolve(SCRIPT), CRATE, StandardCharsets.UTF_8);
    }

    /**
     * The actions of the game with their kind, the probes with their type, the probe ended last; refused without
     * hook.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testProbes(@TempDir Path folder) throws IOException
    {
        project(folder);
        final JsonObject probes = READER.read(text(server(folder, true).answer(call(AgentTools.PLAYTEST_PROBES, "{}"))),
                                              "probes")
                                        .asObject();

        final JsonObject runRight = probes.get("actions").asArray().get(1).asObject();
        assertEquals("runRight", runRight.get("name").asString());
        assertEquals("digital", runRight.get("kind").asString());
        final JsonArray list = probes.get("probes").asArray();
        assertEquals(3, list.size());
        final JsonObject crate = list.get(0).asObject();
        assertEquals(CrateGame.CRATE_X, crate.get("name").asString());
        assertEquals("number", crate.get("type").asString());
        assertEquals("m", crate.get("unit").asString());
        assertFalse(crate.get("event").asBoolean());
        assertEquals(PlaytestProbe.ENDED, list.get(2).asObject().get("name").asString());
        assertEquals("boolean", list.get(2).asObject().get("type").asString());

        final String refused = server(folder, false).answer(call(AgentTools.PLAYTEST_PROBES, "{}"));
        assertTrue(isError(refused));
        assertEquals(AgentPlaytest.NO_HOOK, text(refused));
    }

    /**
     * A script of the project run with its picture; the level changed and not saved runs in its edited state and
     * fails, the file on the disk unchanged; undone, it passes again; the script itself changed and not saved runs
     * as edited.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testFile(@TempDir Path folder) throws IOException
    {
        project(folder);
        final Path level = folder.resolve(AgentProject.LEVEL);
        final byte[] disk = Files.readAllBytes(level);
        final AgentServer server = server(folder, true);

        final String passed = server.answer(call(AgentTools.PLAYTEST, path(SCRIPT)));
        final JsonObject report = report(passed);
        assertEquals(PASSED, report.get(RESULT).asString());
        assertEquals(SCRIPT, report.get("script").asString());
        assertEquals("decided", report.get("stop").asString());
        assertTrue(report.get("frames").asArray().get(0).asObject().get("file").isNull());
        assertEquals(2, contents(passed).size());
        final JsonObject image = contents(passed).get(1).asObject();
        assertEquals("image/png", image.get("mimeType").asString());
        final PixelBuffer picture = new PngDecoder().decode(new ByteArrayInputStream(Base64.getDecoder()
                                                                                       .decode(image.get("data")
                                                                                                    .asString())));
        assertTrue(picture.getWidth() > 0);

        assertFalse(isError(server.answer(call(AgentTools.APPLY,
                                               "{\"path\": \"" + AgentProject.LEVEL + "\", \"operations\": " + MOVE
                                                                 + "}"))));
        final JsonObject failed = report(server.answer(call(AgentTools.PLAYTEST, path(SCRIPT))));
        assertEquals("failed", failed.get(RESULT).asString());
        final JsonObject crate = failed.get("expectations").asArray().get(0).asObject();
        assertEquals("failed", crate.get(RESULT).asString());
        assertEquals(0, crate.get("step").asInt());
        assertEquals(2.5, crate.get("value").asDouble());
        assertArrayEquals(disk, Files.readAllBytes(level));

        server.answer(call(AgentTools.UNDO, path(AgentProject.LEVEL)));
        assertEquals(PASSED, report(server.answer(call(AgentTools.PLAYTEST, path(SCRIPT)))).get(RESULT).asString());

        assertFalse(isError(server.answer(call(AgentTools.APPLY,
                                               "{\"path\": \"" + SCRIPT + "\", \"operations\": [{\"op\": \"replace\","
                                                                 + " \"path\": \"/expect/1/atLeast\", \"value\": 20}]"
                                                                 + "}"))));
        final JsonObject script = report(server.answer(call(AgentTools.PLAYTEST, path(SCRIPT))));
        assertEquals("failed", script.get(RESULT).asString());
        assertEquals(10, script.get("steps").asInt());
    }

    /**
     * A script given inline: run on the level of its key in its edited state, its report without file; a level that
     * is not a data file and an invalid script refused.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testInline(@TempDir Path folder) throws IOException
    {
        project(folder);
        final AgentServer server = server(folder, true);

        final JsonObject report = report(server.answer(call(AgentTools.PLAYTEST, "{\"script\": " + CRATE + "}")));
        assertEquals(PASSED, report.get(RESULT).asString());
        assertTrue(report.get("script").isNull());

        server.answer(call(AgentTools.APPLY, "{\"path\": \"" + AgentProject.LEVEL + "\", \"operations\": " + MOVE + "}"));
        assertEquals("failed",
                     report(server.answer(call(AgentTools.PLAYTEST, "{\"script\": " + CRATE + "}"))).get(RESULT)
                                                                                                  .asString());

        final String missing = server.answer(call(AgentTools.PLAYTEST,
                                                  "{\"script\": " + CRATE.replace(AgentProject.LEVEL, "level/none.json")
                                                                        + "}"));
        assertTrue(isError(missing));
        assertTrue(text(missing).contains("Level not a data file of the project: level/none.json"), text(missing));

        final String invalid = server.answer(call(AgentTools.PLAYTEST,
                                                  "{\"script\": " + CRATE.replace("runRight", "fly") + "}"));
        assertTrue(isError(invalid));
        assertTrue(text(invalid).contains("Not an action of the game: fly"), text(invalid));
    }

    /**
     * The refusals: no hook, none or both of path and script, a script argument not an object, a path out of the
     * project, a file that is not a script, a script with a problem, a level the game refuses.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testRefused(@TempDir Path folder) throws IOException
    {
        project(folder);
        Files.writeString(folder.resolve("playtest/broken.json"),
                          CRATE.replace("\"steps\": 10", "\"steps\": 0"),
                          StandardCharsets.UTF_8);
        Files.writeString(folder.resolve("playtest/refused.json"),
                          CRATE.replace(AgentProject.LEVEL, CrateGame.REFUSED),
                          StandardCharsets.UTF_8);
        final AgentServer server = server(folder, true);

        final String noHook = server(folder, false).answer(call(AgentTools.PLAYTEST, path(SCRIPT)));
        assertTrue(isError(noHook));
        assertEquals(AgentPlaytest.NO_HOOK, text(noHook));
        assertEquals(INVALID_PARAMS, code(server.answer(call(AgentTools.PLAYTEST, "{}"))));
        assertEquals(INVALID_PARAMS,
                     code(server.answer(call(AgentTools.PLAYTEST,
                                             "{\"path\": \"" + SCRIPT + "\", \"script\": " + CRATE + "}"))));
        assertEquals(INVALID_PARAMS, code(server.answer(call(AgentTools.PLAYTEST, "{\"script\": 1}"))));

        final String outside = server.answer(call(AgentTools.PLAYTEST, path("playtest/none.json")));
        assertTrue(text(outside).startsWith(AgentQueries.NOT_DATA), text(outside));
        final String notScript = server.answer(call(AgentTools.PLAYTEST, path(AgentProject.LEVEL)));
        assertEquals("Not a playtest script: " + AgentProject.LEVEL, text(notScript));
        final String broken = server.answer(call(AgentTools.PLAYTEST, path("playtest/broken.json")));
        assertTrue(isError(broken));
        assertTrue(text(broken).startsWith("playtest/broken.json:"), text(broken));
        final String refused = server.answer(call(AgentTools.PLAYTEST, path("playtest/refused.json")));
        assertTrue(isError(refused));
        assertTrue(text(refused).contains("Level refused"), text(refused));
    }

    /**
     * Returns the code of an error answer.
     *
     * @param line The answer.
     * @return The code.
     */
    private static long code(String line)
    {
        return READER.read(line, "error").asObject().get("error").asObject().get("code").asLong();
    }
}
