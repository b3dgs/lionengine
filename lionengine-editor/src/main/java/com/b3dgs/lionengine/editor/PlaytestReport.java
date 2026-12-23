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

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.b3dgs.lionengine.JsonWriter;

/**
 * The report of a playtest run (playtest-bots.md, "lionengine.playtest-report, version 1", ADR-0420): a JSON object of
 * format {@value #FORMAT}, version {@value #VERSION}, written by the {@link JsonWriter} of {@code core} in a fixed
 * order, so that the same run gives the same bytes.
 */
final class PlaytestReport
{
    /** The format of a report. */
    static final String FORMAT = "lionengine.playtest-report";
    /** The version of the format. */
    static final int VERSION = 1;
    /** The result of a passed run or expectation. */
    static final String PASSED = "passed";
    /** The result of a failed run or expectation. */
    static final String FAILED = "failed";
    /** The member of a step. */
    private static final String STEP = "step";
    /** The member of a probe. */
    private static final String PROBE = "probe";
    /** The member of a result. */
    private static final String RESULT = "result";

    /**
     * Writes a report.
     *
     * @param writer The writer, empty.
     * @param source The name of the script, as given, {@code null} for a script given inline to the agent server.
     * @param script The script.
     * @param result The result of its run.
     * @param files The names of the pictures written, one per picture of the result, in its order; a name
     *            {@code null} for a picture given as an image content of the agent server.
     * @return The writer, the report finished.
     */
    static JsonWriter write(JsonWriter writer,
                            String source,
                            PlaytestScript script,
                            PlaytestResult result,
                            List<String> files)
    {
        writer.beginObject();
        writer.name("format").value(FORMAT);
        writer.name("version").value(VERSION);
        writeText(writer.name("script"), source);
        writer.name("level").value(script.level());
        writer.name("seed");
        if (script.seed() == null)
        {
            writer.nullValue();
        }
        else
        {
            writer.value(script.seed().longValue());
        }
        writer.name("rate").value(result.rate());
        writer.name("steps").value(result.steps());
        writer.name("stop").value(result.stop().name().toLowerCase(Locale.ROOT));
        writer.name(RESULT).value(result.isPassed() ? PASSED : FAILED);
        writeExpectations(writer, result.expectations());
        writer.name("events").beginArray();
        for (final PlaytestResult.Happened event : result.events())
        {
            writer.beginObject().name(STEP).value(event.step()).name(PROBE).value(event.probe()).endObject();
        }
        writer.endArray();
        writer.name("values").beginObject();
        for (final Map.Entry<String, Object> value : result.values().entrySet())
        {
            writeValue(writer.name(value.getKey()), value.getValue());
        }
        writer.endObject();
        writer.name("frames").beginArray();
        final int count = files.size();
        for (int i = 0; i < count; i++)
        {
            writer.beginObject().name(STEP).value(result.frames().get(i).step());
            writeText(writer.name("file"), files.get(i));
            writer.endObject();
        }
        writer.endArray();
        return writer.endObject();
    }

    /**
     * Writes a text or {@code null}.
     *
     * @param writer The writer, at a value.
     * @param text The text, {@code null} for none.
     */
    private static void writeText(JsonWriter writer, String text)
    {
        if (text == null)
        {
            writer.nullValue();
        }
        else
        {
            writer.value(text);
        }
    }

    /**
     * Writes the outcomes of the expectations.
     *
     * @param writer The writer.
     * @param outcomes The outcomes.
     */
    private static void writeExpectations(JsonWriter writer, List<PlaytestResult.Outcome> outcomes)
    {
        writer.name("expectations").beginArray();
        for (final PlaytestResult.Outcome outcome : outcomes)
        {
            final PlaytestScript.Expectation expectation = outcome.expectation();
            writer.beginObject().name(PROBE).value(expectation.probe());
            writeValue(writer.name(expectation.comparison().getMember()), expectation.expected());
            writer.name(expectation.moment().getMember());
            if (expectation.moment() == PlaytestScript.Moment.ALWAYS)
            {
                writer.value(true);
            }
            else
            {
                writer.value(expectation.step());
            }
            writer.name(RESULT).value(outcome.passed() ? PASSED : FAILED);
            writer.name(STEP).value(outcome.step());
            writeValue(writer.name("value"), outcome.value());
            writer.endObject();
        }
        writer.endArray();
    }

    /**
     * Writes a value of a probe.
     *
     * @param writer The writer, after a name.
     * @param value A {@link Number}, a {@link Boolean}, a {@link String} or {@code null}.
     */
    private static void writeValue(JsonWriter writer, Object value)
    {
        if (value instanceof final Number number)
        {
            writer.value(number.doubleValue());
        }
        else if (value instanceof final Boolean bool)
        {
            writer.value(bool.booleanValue());
        }
        else if (value == null)
        {
            writer.nullValue();
        }
        else
        {
            writer.value(value.toString());
        }
    }

    /**
     * Private constructor.
     */
    private PlaytestReport()
    {
        throw new UnsupportedOperationException();
    }
}
