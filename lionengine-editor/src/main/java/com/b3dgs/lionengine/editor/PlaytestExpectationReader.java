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

import java.util.Map;

import com.b3dgs.lionengine.Configuration;

/**
 * The reader of an expectation of a playtest script (playtest-bots.md, "lionengine.playtest, version 1", ADR-0420): its
 * probe, comparison and moment, checked against the steps of the script and the types of the probes.
 */
final class PlaytestExpectationReader
{
    /** Separator of a message and its value. */
    private static final String COLON = ": ";

    /** The entry of the expectation. */
    private final Configuration entry;
    /** The steps of the script. */
    private final int steps;
    /** The types of the probes, {@code null} not to check them. */
    private final Map<String, PlaytestProbe.Type> probes;

    /**
     * Creates the reader.
     *
     * @param entry The entry of the expectation.
     * @param steps The steps of the script.
     * @param probes The types of the probes, {@code null} not to check them.
     */
    PlaytestExpectationReader(Configuration entry, int steps, Map<String, PlaytestProbe.Type> probes)
    {
        this.entry = entry;
        this.steps = steps;
        this.probes = probes;
    }

    /**
     * Reads the expectation.
     *
     * @return The expectation.
     * @throws com.b3dgs.lionengine.DefinitionException If it is not valid.
     */
    PlaytestScript.Expectation read()
    {
        final String probe = PlaytestSchema.EXPECT_PROBE.read(entry);
        final PlaytestProbe.Type type = probes == null ? null : probes.get(probe);
        if (probes != null && type == null)
        {
            throw entry.createError(PlaytestSchema.EXPECT_PROBE.getName(), "Not a probe of the game" + COLON + probe);
        }
        final int comparison = PlaytestSchema.EXPECT_COMPARISON.read(entry);
        final Object expected;
        if (comparison == 0)
        {
            expected = PlaytestSchema.EXPECT_EQUALS.read(entry);
            checkType(PlaytestSchema.EQUALS_NAME, type == null || type == typeOf(expected));
        }
        else
        {
            final boolean least = comparison == 1;
            final String member = least ? PlaytestSchema.AT_LEAST_NAME : PlaytestSchema.AT_MOST_NAME;
            expected = Double.valueOf(least ? PlaytestSchema.EXPECT_AT_LEAST.readDouble(entry)
                    : PlaytestSchema.EXPECT_AT_MOST.readDouble(entry));
            checkType(member, type == null || type == PlaytestProbe.Type.NUMBER);
        }
        final PlaytestScript.Moment moment = PlaytestScript.Moment.values()[PlaytestSchema.EXPECT_MOMENT.read(entry)];
        final int step = readStep(moment);
        entry.checkAllRead();
        return new PlaytestScript.Expectation(probe,
                                              PlaytestScript.Comparison.values()[comparison],
                                              expected,
                                              moment,
                                              step);
    }

    /**
     * Reads the step of the moment.
     *
     * @param moment The moment.
     * @return The step, the steps of the script for {@link PlaytestScript.Moment#ALWAYS}.
     */
    private int readStep(PlaytestScript.Moment moment)
    {
        final int step;
        if (moment == PlaytestScript.Moment.ALWAYS)
        {
            if (!PlaytestSchema.EXPECT_ALWAYS.readBoolean(entry))
            {
                throw entry.createError(PlaytestSchema.ALWAYS_NAME,
                                        "Only true is allowed" + COLON + PlaytestSchema.ALWAYS_NAME);
            }
            step = steps;
        }
        else
        {
            final boolean at = moment == PlaytestScript.Moment.AT;
            step = at ? PlaytestSchema.EXPECT_AT.readInt(entry) : PlaytestSchema.EXPECT_BY.readInt(entry);
            if (step > steps)
            {
                throw entry.createError(moment.getMember(), "Step above the steps of the script" + COLON + step);
            }
        }
        return step;
    }

    /**
     * Checks that a comparison fits the type of the probe.
     *
     * @param member The member of the comparison.
     * @param fits {@code true} if it fits.
     */
    private void checkType(String member, boolean fits)
    {
        if (!fits)
        {
            throw entry.createError(member,
                                    "Comparison not of the type of the probe" + COLON
                                            + PlaytestSchema.EXPECT_PROBE.read(entry));
        }
    }

    /**
     * Returns the type of an expected value.
     *
     * @param value The value: a number, a boolean or a text.
     * @return Its type.
     */
    static PlaytestProbe.Type typeOf(Object value)
    {
        final PlaytestProbe.Type type;
        if (value instanceof Number)
        {
            type = PlaytestProbe.Type.NUMBER;
        }
        else if (value instanceof Boolean)
        {
            type = PlaytestProbe.Type.BOOLEAN;
        }
        else
        {
            type = PlaytestProbe.Type.TEXT;
        }
        return type;
    }
}
