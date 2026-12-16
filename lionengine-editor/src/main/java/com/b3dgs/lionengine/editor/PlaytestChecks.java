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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The expectations of a run as it goes (playtest-bots.md, "The script", ADR-0420): {@code at} a step checked after
 * that step; {@code by} a step passed at the first step it holds, failed after that step if it never held;
 * {@code always} failed at the first step it does not hold, passed at the end of the run.
 */
final class PlaytestChecks
{
    /**
     * Tells whether a value holds for an expectation.
     *
     * @param expectation The expectation.
     * @param value The value of its probe.
     * @return {@code true} if it holds.
     */
    static boolean holds(PlaytestScript.Expectation expectation, Object value)
    {
        final boolean holds;
        if (value instanceof final Number number && expectation.expected() instanceof final Number expected)
        {
            final int compared = Double.compare(number.doubleValue(), expected.doubleValue());
            holds = switch (expectation.comparison())
            {
                case EQUALS -> compared == 0;
                case AT_LEAST -> compared >= 0;
                default -> compared <= 0;
            };
        }
        else
        {
            holds = expectation.expected().equals(value);
        }
        return holds;
    }

    /** The expectations, in the order of the script. */
    private final List<PlaytestScript.Expectation> expectations;
    /** The outcome of each expectation, {@code null} while undecided. */
    private final PlaytestResult.Outcome[] outcomes;
    /** The number of expectations decided. */
    private int decided;

    /**
     * Creates the checks.
     *
     * @param expectations The expectations of the script.
     */
    PlaytestChecks(List<PlaytestScript.Expectation> expectations)
    {
        this.expectations = expectations;
        outcomes = new PlaytestResult.Outcome[expectations.size()];
    }

    /**
     * Checks the expectations after a step.
     *
     * @param step The step.
     * @param values The values of the probes after that step, by name.
     */
    void check(int step, Map<String, Object> values)
    {
        final int count = expectations.size();
        for (int i = 0; i < count; i++)
        {
            if (outcomes[i] == null)
            {
                final PlaytestScript.Expectation expectation = expectations.get(i);
                final Object value = values.get(expectation.probe());
                final boolean holds = holds(expectation, value);
                final Boolean result = decide(expectation, step, holds);
                if (result != null)
                {
                    outcomes[i] = new PlaytestResult.Outcome(expectation, result.booleanValue(), step, value);
                    decided++;
                }
            }
        }
    }

    /**
     * Decides an expectation after a step.
     *
     * @param expectation The expectation.
     * @param step The step.
     * @param holds Whether its value holds.
     * @return {@link Boolean#TRUE} passed, {@link Boolean#FALSE} failed, {@code null} still undecided.
     */
    private static Boolean decide(PlaytestScript.Expectation expectation, int step, boolean holds)
    {
        Boolean result = null;
        switch (expectation.moment())
        {
            case AT ->
            {
                if (step == expectation.step())
                {
                    result = Boolean.valueOf(holds);
                }
            }
            case BY ->
            {
                if (holds || step >= expectation.step())
                {
                    result = Boolean.valueOf(holds);
                }
            }
            default ->
            {
                if (!holds)
                {
                    result = Boolean.FALSE;
                }
            }
        }
        return result;
    }

    /**
     * Tells whether every expectation is decided, an {@code always} only once failed.
     *
     * @return {@code true} if the script has expectations and every one is decided.
     */
    boolean isDecided()
    {
        return decided > 0 && decided == outcomes.length;
    }

    /**
     * Decides the expectations left at the end of the run: an {@code always} passed, any other failed.
     *
     * @param step The last step.
     * @param values The values of the probes after that step, by name.
     * @return The outcomes, in the order of the script.
     */
    List<PlaytestResult.Outcome> finish(int step, Map<String, Object> values)
    {
        final List<PlaytestResult.Outcome> finished = new ArrayList<>(outcomes.length);
        final int count = expectations.size();
        for (int i = 0; i < count; i++)
        {
            final PlaytestScript.Expectation expectation = expectations.get(i);
            if (outcomes[i] == null)
            {
                final boolean always = expectation.moment() == PlaytestScript.Moment.ALWAYS;
                outcomes[i] = new PlaytestResult.Outcome(expectation, always, step, values.get(expectation.probe()));
            }
            finished.add(outcomes[i]);
        }
        return finished;
    }
}
