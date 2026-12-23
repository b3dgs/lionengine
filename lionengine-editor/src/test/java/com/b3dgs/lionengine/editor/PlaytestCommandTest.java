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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;

/**
 * Test of the command {@code playtest} (playtest-bots.md, "The command playtest", REQ-EDIT-013, ADR-0420) over the game
 * of {@link CounterGame}: the run, the expectations and their moments, the stops, the input of the timeline, the
 * events, the pictures, the report the same twice, the refusals of a script and the exit codes.
 */
final class PlaytestCommandTest
{
    /** The name of the script. */
    private static final String SCRIPT = "script.json";
    /** The head of a script. */
    private static final String HEAD = "{\"format\": \"lionengine.playtest\", \"version\": 1, \"level\": \"levels/a.json\",";
    /** Holding go from step 0. */
    private static final String GO = "{\"step\": 0, \"action\": \"go\", \"down\": true}";

    /** The project folder. */
    @TempDir
    private Path folder;

    /**
     * Writes the script into the project.
     *
     * @param body The members after the level.
     * @return The path of the script.
     * @throws IOException If it cannot be written.
     */
    private String script(String body) throws IOException
    {
        final Path file = folder.resolve(SCRIPT);
        Files.writeString(file, HEAD + body + "}", StandardCharsets.UTF_8);
        return file.toString();
    }

    /**
     * Runs the command with a game.
     *
     * @param game The game.
     * @param args The arguments after the command, the folder appended.
     * @return The result.
     */
    private Launch run(CounterGame game, String... args)
    {
        final List<String> all = new ArrayList<>();
        all.add("playtest");
        all.addAll(List.of(args));
        all.add(folder.toString());
        return Launch.run(all.toArray(new String[0]), new EngineExtension(), game);
    }

    /**
     * Parses a report.
     *
     * @param text The report.
     * @return Its root.
     */
    private static JsonObject parse(String text)
    {
        return new JsonReader().read(text.getBytes(StandardCharsets.UTF_8), "report").asObject();
    }

    /**
     * Returns an expectation of a report.
     *
     * @param report The report.
     * @param index The index of the expectation.
     * @return The expectation.
     */
    private static JsonObject expectation(JsonObject report, int index)
    {
        return report.get("expectations").asArray().get(index).asObject();
    }

    /**
     * Test a run whose expectations pass: decided at the last of them, the report on the standard output, the same
     * twice.
     *
     * @throws IOException If the script cannot be written.
     */
    @Test
    void testPassed() throws IOException
    {
        final String script = script("\"steps\": 20, \"input\": [" + GO + "], \"expect\": ["
                                     + "{\"probe\": \"count\", \"atLeast\": 3, \"by\": 10},"
                                     + "{\"probe\": \"label\", \"equals\": \"high\", \"at\": 6},"
                                     + "{\"probe\": \"big\", \"equals\": false, \"at\": 0}]");
        final CounterGame game = new CounterGame(100);
        final Launch launch = run(game, script);

        assertEquals(CommandLine.SUCCESS, launch.code(), launch.out() + launch.err());
        assertEquals("", launch.err());
        final JsonObject report = parse(launch.out());
        assertEquals(PlaytestReport.FORMAT, report.get("format").asString());
        assertEquals("passed", report.get("result").asString());
        assertEquals("decided", report.get("stop").asString());
        assertEquals(6, report.get("steps").asInt());
        assertEquals(60, report.get("rate").asInt());
        assertTrue(report.get("seed").isNull());
        assertEquals(3, expectation(report, 0).get("step").asInt());
        assertEquals(3.0, expectation(report, 0).get("value").asDouble());
        assertEquals("high", expectation(report, 1).get("value").asString());
        assertEquals(0, expectation(report, 2).get("step").asInt());
        assertEquals(1, game.getClosed());
        assertEquals("levels/a.json", game.getContext().level().path());
        assertEquals(launch.out(), run(game, script).out());
    }

    /**
     * Test a run whose expectation fails: an {@code always} failed at the first step it does not hold.
     *
     * @throws IOException If the script cannot be written.
     */
    @Test
    void testFailed() throws IOException
    {
        final String script = script("\"steps\": 20, \"seed\": 7, \"input\": [" + GO + "], \"expect\": ["
                                     + "{\"probe\": \"count\", \"atMost\": 2, \"always\": true}]");
        final CounterGame game = new CounterGame(100);
        final Launch launch = run(game, script);

        assertEquals(CommandLine.INVALID, launch.code(), launch.out() + launch.err());
        final JsonObject report = parse(launch.out());
        assertEquals("failed", report.get("result").asString());
        assertEquals("decided", report.get("stop").asString());
        assertEquals(3, report.get("steps").asInt());
        assertEquals(7L, report.get("seed").asLong());
        assertEquals(Long.valueOf(7L), game.getContext().seed());
        final JsonObject failed = expectation(report, 0);
        assertEquals("failed", failed.get("result").asString());
        assertEquals(3, failed.get("step").asInt());
        assertTrue(failed.get("always").asBoolean());
    }

    /**
     * Test a run to its last step: an {@code always} that held passed at the end, an {@code at} after the end and a
     * {@code by} never held failed then.
     *
     * @throws IOException If the script cannot be written.
     */
    @Test
    void testSteps() throws IOException
    {
        final String script = script("\"steps\": 4, \"input\": [{\"step\": 0, \"action\": \"push\", \"value\": 0.25}],"
                                     + " \"expect\": ["
                                     + "{\"probe\": \"push\", \"atMost\": 0.5, \"always\": true},"
                                     + "{\"probe\": \"count\", \"equals\": 1, \"by\": 4}]");
        final Launch launch = run(new CounterGame(100), script);

        assertEquals(CommandLine.INVALID, launch.code(), launch.out() + launch.err());
        final JsonObject report = parse(launch.out());
        assertEquals("steps", report.get("stop").asString());
        assertEquals(4, report.get("steps").asInt());
        assertEquals("passed", expectation(report, 0).get("result").asString());
        assertEquals(4, expectation(report, 0).get("step").asInt());
        assertEquals("failed", expectation(report, 1).get("result").asString());
        assertEquals(0.25, report.get("values").asObject().get("push").asDouble());
    }

    /**
     * Test a run without expectation: it runs every step and passes.
     *
     * @throws IOException If the script cannot be written.
     */
    @Test
    void testNoExpectation() throws IOException
    {
        final Launch launch = run(new CounterGame(100), script("\"steps\": 3"));

        assertEquals(CommandLine.SUCCESS, launch.code(), launch.out() + launch.err());
        final JsonObject report = parse(launch.out());
        assertEquals("steps", report.get("stop").asString());
        assertEquals(3, report.get("steps").asInt());
        assertEquals(0, report.get("expectations").asArray().size());
        assertFalse(report.get("values").asObject().get("ended").asBoolean());
    }

    /**
     * Test a run stopped when the play ended, the probe {@value PlaytestProbe#ENDED} read by an expectation.
     *
     * @throws IOException If the script cannot be written.
     */
    @Test
    void testEnded() throws IOException
    {
        final String script = script("\"steps\": 20, \"input\": [" + GO + "], \"expect\": ["
                                     + "{\"probe\": \"ended\", \"equals\": true, \"by\": 20},"
                                     + "{\"probe\": \"count\", \"atLeast\": 10, \"by\": 20}]");
        final Launch launch = run(new CounterGame(3), script);

        assertEquals(CommandLine.INVALID, launch.code(), launch.out() + launch.err());
        final JsonObject report = parse(launch.out());
        assertEquals("ended", report.get("stop").asString());
        assertEquals(3, report.get("steps").asInt());
        assertEquals("passed", expectation(report, 0).get("result").asString());
        assertEquals("failed", expectation(report, 1).get("result").asString());
        assertEquals(3, expectation(report, 1).get("step").asInt());
    }

    /**
     * Test the input of the timeline: a tap pressed and released up, a hold, a release; the events with their steps.
     *
     * @throws IOException If the script cannot be written.
     */
    @Test
    void testInput() throws IOException
    {
        final String script = script("\"steps\": 8, \"input\": ["
                                     + "{\"step\": 2, \"action\": \"go\", \"tap\": true},"
                                     + "{\"step\": 4, \"action\": \"go\", \"down\": true},"
                                     + "{\"step\": 5, \"action\": \"go\", \"down\": true},"
                                     + "{\"step\": 6, \"action\": \"go\", \"down\": false},"
                                     + "{\"step\": 7, \"action\": \"go\", \"down\": false}]");
        final Launch launch = run(new CounterGame(100), script);

        assertEquals(CommandLine.SUCCESS, launch.code(), launch.out() + launch.err());
        final JsonObject report = parse(launch.out());
        assertEquals(2.0, report.get("values").asObject().get("count").asDouble());
        final JsonArray events = report.get("events").asArray();
        assertEquals(2, events.size());
        assertEquals(3, events.get(0).asObject().get("step").asInt());
        assertEquals(5, events.get(1).asObject().get("step").asInt());
        assertEquals(CounterGame.TICK, events.get(1).asObject().get("probe").asString());
    }

    /**
     * Test the pictures: written next to the report, or in the folder given; none drawn after the end of the run.
     *
     * @throws IOException If a file cannot be written or read.
     */
    @Test
    void testFrames() throws IOException
    {
        final String script = script("\"steps\": 4, \"input\": [" + GO + "], \"frames\": [0, 2, 4]");
        final Path report = folder.resolve("out/report.json");
        final Launch launch = run(new CounterGame(3), script, PlaytestCommand.OPTION_REPORT, report.toString());

        assertEquals(CommandLine.SUCCESS, launch.code(), launch.out() + launch.err());
        assertTrue(launch.out().startsWith("Playtest passed, wrote "), launch.out());
        assertTrue(Files.isRegularFile(folder.resolve("out/script-0.png")));
        assertTrue(Files.isRegularFile(folder.resolve("out/script-2.png")));
        assertFalse(Files.exists(folder.resolve("out/script-4.png")));
        final JsonObject root = parse(Files.readString(report));
        assertEquals(2, root.get("frames").asArray().size());

        final Path frames = folder.resolve("frames");
        final Launch other = run(new CounterGame(3),
                                 script,
                                 PlaytestCommand.OPTION_FRAMES,
                                 frames.toString(),
                                 PlaytestCommand.OPTION_REPORT,
                                 report.toString());
        assertEquals(CommandLine.SUCCESS, other.code(), other.out() + other.err());
        assertTrue(Files.isRegularFile(frames.resolve("script-2.png")));
    }

    /**
     * Test the refusals of a script: each printed with its field, nothing run.
     *
     * @param body The members of the script after its level.
     * @param message A part of the message.
     * @throws IOException If the script cannot be written.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "\"steps\": 5, \"input\": [{\"step\": 0, \"action\": \"fly\", \"down\": true}]|Not an action of the game: fly",
        "\"steps\": 5, \"input\": [{\"step\": 0, \"action\": \"go\", \"value\": 1}]|Not of the kind of the action: go",
        "\"steps\": 5, \"input\": [{\"step\": 0, \"action\": \"push\", \"down\": true}]|Not of the kind of the action",
        "\"steps\": 5, \"input\": [{\"step\": 0, \"action\": \"push\", \"tap\": true}]|Not of the kind of the action",
        "\"steps\": 5, \"input\": [{\"step\": 5, \"action\": \"go\", \"down\": true}]|Step not below the steps",
        "\"steps\": 5, \"input\": [{\"step\": 3, \"action\": \"go\", \"down\": true},"
                + " {\"step\": 2, \"action\": \"go\", \"down\": false}]|Step before the step of the event above",
        "\"steps\": 5, \"input\": [{\"step\": 3, \"action\": \"go\", \"down\": true},"
                + " {\"step\": 3, \"action\": \"go\", \"down\": false}]|Two events of one action in one step: go",
        "\"steps\": 5, \"input\": [{\"step\": 0, \"action\": \"go\", \"tap\": false}]|Only true is allowed: tap",
        "\"steps\": 5, \"input\": [{\"step\": 0, \"action\": \"go\", \"tap\": true, \"down\": true}]|tap",
        "\"steps\": 5, \"expect\": [{\"probe\": \"count\", \"equals\": 1, \"always\": false}]|Only true is allowed",
        "\"steps\": 5, \"expect\": [{\"probe\": \"speed\", \"equals\": 1, \"at\": 1}]|Not a probe of the game: speed",
        "\"steps\": 5, \"expect\": [{\"probe\": \"label\", \"atLeast\": 1, \"at\": 1}]|Comparison not of the type",
        "\"steps\": 5, \"expect\": [{\"probe\": \"count\", \"equals\": true, \"at\": 1}]|Comparison not of the type",
        "\"steps\": 5, \"expect\": [{\"probe\": \"count\", \"equals\": 1, \"at\": 6}]|Step above the steps",
        "\"steps\": 5, \"expect\": [{\"probe\": \"count\", \"equals\": 1, \"by\": 6}]|Step above the steps",
        "\"steps\": 5, \"frames\": [6]|Frame step above the steps of the script: 6",
        "\"steps\": 0|steps",
        "\"steps\": 5, \"other\": 1|other"
    })
    void testInvalid(String body, String message) throws IOException
    {
        final Launch launch = run(new CounterGame(100), script(body));

        assertEquals(CommandLine.INVALID, launch.code(), launch.out() + launch.err());
        assertTrue(launch.out().startsWith(folder.resolve(SCRIPT).toString()), launch.out());
        assertTrue(launch.out().contains(message), launch.out());
    }

    /**
     * Test a script validated without a playtest hook: only its form is checked, its actions and probes are not.
     *
     * @throws IOException If the script cannot be written.
     */
    @Test
    void testValidateWithoutHook() throws IOException
    {
        final String script = script("\"steps\": 5, \"input\": [{\"step\": 0, \"action\": \"fly\", \"value\": 1}],"
                                     + " \"expect\": [{\"probe\": \"speed\", \"atLeast\": 1, \"by\": 5}]");
        final Launch launch = Launch.engine("validate", script);

        assertEquals(CommandLine.SUCCESS, launch.code(), launch.out() + launch.err());
        assertTrue(launch.out().contains("1 validated"), launch.out());
    }

    /**
     * Test the usage errors: no hook, missing arguments, options unknown, repeated or without value, a file out of
     * the project or of another format, a value of a probe of another type, a level refused, a report not written.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testUsage() throws IOException
    {
        final String script = script("\"steps\": 3");
        final Launch noHook = Launch.run(new String[]
        {
            "playtest", script, folder.toString()
        }, new EngineExtension());
        assertEquals(CommandLine.USAGE, noHook.code());
        assertTrue(noHook.err().contains("no playtest hook"), noHook.err());

        final CounterGame game = new CounterGame(100);
        assertEquals(CommandLine.USAGE, Launch.run(new String[]
        {
            "playtest", script
        }, new EngineExtension(), game).code());
        assertEquals(CommandLine.USAGE, run(game, script, "--size", "1").code());
        assertEquals(CommandLine.USAGE, run(game, script, PlaytestCommand.OPTION_REPORT).code());
        assertEquals(CommandLine.USAGE,
                     run(game, script, PlaytestCommand.OPTION_FRAMES, "a", PlaytestCommand.OPTION_FRAMES, "b").code());
        assertEquals(CommandLine.USAGE, run(game, folder.resolve("missing.json").toString()).code());
        assertEquals(CommandLine.USAGE, Launch.run(new String[]
        {
            "playtest", script, folder.resolve("absent").toString()
        }, new EngineExtension(), game).code());

        final Path strings = folder.resolve("strings.json");
        Files.writeString(strings, "{\"format\": \"lionengine.strings\", \"version\": 1, \"language\": \"en\", \"strings\": {}}");
        final Launch other = run(game, strings.toString());
        assertEquals(CommandLine.USAGE, other.code(), other.out() + other.err());

        final Launch wrong = run(new CounterGame(100, true), script);
        assertEquals(CommandLine.USAGE, wrong.code());
        assertTrue(wrong.err().contains("Probe count declared as a NUMBER, given as a TEXT"), wrong.err());

        final Path refused = folder.resolve("refused.json");
        Files.writeString(refused,
                          "{\"format\": \"lionengine.playtest\", \"version\": 1, \"level\": \"refused.json\","
                                   + " \"steps\": 2}");
        final Launch level = run(game, refused.toString());
        assertEquals(CommandLine.USAGE, level.code());
        assertTrue(level.err().contains("Level refused"), level.err());

        final Path blocked = folder.resolve("blocked");
        Files.writeString(blocked, "");
        assertEquals(CommandLine.USAGE,
                     run(game, script, PlaytestCommand.OPTION_REPORT, blocked.resolve("r.json").toString()).code());
    }

    /**
     * Test a game at 50 steps per second: the rate written in the report, the same report twice, the limit of the
     * steps at one hour of the game (180,000) and a rate out of the range of the loop refused.
     *
     * @throws IOException If the script cannot be written.
     */
    @Test
    void testUpdateRate() throws IOException
    {
        final String script = script("\"steps\": 20, \"input\": [" + GO + "], \"expect\": ["
                                     + "{\"probe\": \"count\", \"atLeast\": 3, \"by\": 10}]");
        final CounterGame game = new CounterGame(100, false, 50);
        final Launch launch = run(game, script);

        assertEquals(CommandLine.SUCCESS, launch.code(), launch.out() + launch.err());
        final JsonObject report = parse(launch.out());
        assertEquals(50, report.get("rate").asInt());
        assertEquals(3, report.get("steps").asInt());
        assertEquals(launch.out(), run(game, script).out());

        final String atLimit = script("\"steps\": 180000");
        assertEquals(CommandLine.SUCCESS, run(new CounterGame(2, false, 50), atLimit).code());
        final String above = script("\"steps\": 180001");
        final Launch tooMany = run(new CounterGame(2, false, 50), above);
        assertEquals(CommandLine.INVALID, tooMany.code(), tooMany.out() + tooMany.err());
        assertTrue(tooMany.out().contains("Steps above one hour at 50 steps per second: 180001"), tooMany.out());
        assertEquals(CommandLine.SUCCESS, run(new CounterGame(2, false, 60), script("\"steps\": 180001")).code());

        for (final int rate : new int[]
        {
            0, -1, 1001
        })
        {
            final Launch refused = run(new CounterGame(2, false, rate), script);
            assertEquals(CommandLine.USAGE, refused.code(), refused.out());
            assertTrue(refused.err().contains("Update rate of the game out of range"), refused.err());
        }
    }
}
