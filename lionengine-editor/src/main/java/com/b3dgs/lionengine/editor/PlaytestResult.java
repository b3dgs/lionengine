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
import java.util.Map;

import com.b3dgs.lionengine.graphics.PixelBuffer;

/**
 * The result of a run of a playtest script (playtest-bots.md, "The run", ADR-0420), written as its report by
 * {@link PlaytestReport}. Immutable.
 *
 * @param rate The update rate of the game, in steps per second.
 * @param steps The steps run.
 * @param stop Why the run stopped.
 * @param expectations The result of each expectation, in the order of the script.
 * @param events The events of the game, in order of step.
 * @param values The value of every probe after the last step, by name, in the order of the probes.
 * @param frames The pictures drawn, in order of step.
 */
record PlaytestResult(int rate,
                      int steps,
                      PlaytestResult.Stop stop,
                      List<PlaytestResult.Outcome> expectations,
                      List<PlaytestResult.Happened> events,
                      Map<String, Object> values,
                      List<PlaytestResult.Frame> frames)
{
    /**
     * Tells whether every expectation passed.
     *
     * @return {@code true} if every expectation passed, or there is none.
     */
    boolean isPassed()
    {
        boolean passed = true;
        for (final Outcome outcome : expectations)
        {
            passed &= outcome.passed();
        }
        return passed;
    }

    /**
     * Why a run stopped.
     */
    enum Stop
    {
        /** The steps of the script were run. */
        STEPS,
        /** Every expectation was decided. */
        DECIDED,
        /** The play ended. */
        ENDED
    }

    /**
     * The result of an expectation.
     *
     * @param expectation The expectation.
     * @param passed {@code true} if it passed.
     * @param step The step it was decided at.
     * @param value The value of its probe then.
     */
    record Outcome(PlaytestScript.Expectation expectation, boolean passed, int step, Object value)
    {
        // Record
    }

    /**
     * An event of the game.
     *
     * @param step The step it happened in.
     * @param probe The name of its probe.
     */
    record Happened(int step, String probe)
    {
        // Record
    }

    /**
     * A picture of a step.
     *
     * @param step The step.
     * @param picture The logical frame of the game after that step.
     */
    record Frame(int step, PixelBuffer picture)
    {
        // Record
    }
}
