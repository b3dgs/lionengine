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


/**
 * A playtest script as read (playtest-bots.md, "lionengine.playtest, version 1", ADR-0420): its level, seed, steps,
 * input timeline, expectations and pictures, checked against the actions and probes of the game. Immutable.
 *
 * @param level The key of the level, in the resources of the script.
 * @param seed The seed, {@code null} for the game's own.
 * @param steps The most steps of the run.
 * @param events The events of the input, in order of step.
 * @param expectations The expectations, in the order of the file.
 * @param frames The steps whose picture is drawn, in the order of the file.
 */
record PlaytestScript(String level,
                      Long seed,
                      int steps,
                      List<PlaytestScript.Event> events,
                      List<PlaytestScript.Expectation> expectations,
                      List<Integer> frames)
{
    /**
     * Creates a script.
     *
     * @param level The key of the level.
     * @param seed The seed, {@code null} for the game's own.
     * @param steps The most steps of the run.
     * @param events The events of the input; copied.
     * @param expectations The expectations; copied.
     * @param frames The steps whose picture is drawn; copied.
     */
    PlaytestScript
    {
        events = List.copyOf(events);
        expectations = List.copyOf(expectations);
        frames = List.copyOf(frames);
    }

    /**
     * What an event changes.
     */
    enum Change
    {
        /** A digital action held. */
        DOWN,
        /** A digital action released. */
        UP,
        /** A digital action pressed and released in the step. */
        TAP,
        /** The value of an analog action. */
        VALUE
    }

    /**
     * How a probe is compared.
     */
    enum Comparison
    {
        /** Equal to the expected value. */
        EQUALS(PlaytestSchema.EQUALS_NAME),
        /** At least the expected number. */
        AT_LEAST(PlaytestSchema.AT_LEAST_NAME),
        /** At most the expected number. */
        AT_MOST(PlaytestSchema.AT_MOST_NAME);

        /** The member name in a script. */
        private final String member;

        /**
         * Creates a comparison.
         *
         * @param member The member name in a script.
         */
        Comparison(String member)
        {
            this.member = member;
        }

        /**
         * Returns the member name in a script.
         *
         * @return The member name.
         */
        String getMember()
        {
            return member;
        }
    }

    /**
     * When a probe is compared.
     */
    enum Moment
    {
        /** After a step. */
        AT(PlaytestSchema.AT_NAME),
        /** At any step up to a step. */
        BY(PlaytestSchema.BY_NAME),
        /** After every step. */
        ALWAYS(PlaytestSchema.ALWAYS_NAME);

        /** The member name in a script. */
        private final String member;

        /**
         * Creates a moment.
         *
         * @param member The member name in a script.
         */
        Moment(String member)
        {
            this.member = member;
        }

        /**
         * Returns the member name in a script.
         *
         * @return The member name.
         */
        String getMember()
        {
            return member;
        }
    }

    /**
     * An event of the input timeline.
     *
     * @param step The step whose update it applies before.
     * @param action The id of the action of the game, as in the bindings files.
     * @param change What it changes.
     * @param value The analog value, {@code 0} for a digital action.
     */
    record Event(int step, String action, Change change, double value)
    {
        // Record
    }

    /**
     * An expectation.
     *
     * @param probe The name of the probe.
     * @param comparison How it is compared.
     * @param expected The value compared with: a {@link Double}, a {@link Boolean} or a {@link String}.
     * @param moment When it is compared.
     * @param step The step of {@link Moment#AT} and {@link Moment#BY}, the steps of the script for
     *            {@link Moment#ALWAYS}.
     */
    record Expectation(String probe, Comparison comparison, Object expected, Moment moment, int step)
    {
        // Record
    }
}
