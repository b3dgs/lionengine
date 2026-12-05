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
package com.b3dgs.lionengine.examples.core;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.Tween;

/**
 * Slides a panel with a tween, in the update steps of a game (REQ-TWEEN-001, REQ-TWEEN-002, ADR-0017, ADR-0194).
 *
 * <p>
 * A panel slides from {@link #FROM_X} to {@link #TO_X} pixels over {@link #SECONDS} s along {@link Easing#QUAD_OUT},
 * then slides back along {@link Easing#BACK_OUT} with the same tween object, restarted. The game gives the tween the
 * seconds of each update step (a constant {@code 1 / 60} here) and reads {@link Tween#getValue()}; nothing is called
 * back and nothing reads a clock, so the run is the same on every machine. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class TweenExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Duration of each slide, in seconds. */
    public static final double SECONDS = 0.5;
    /** Position of the hidden panel, in pixels. */
    public static final double FROM_X = -200.0;
    /** Position of the shown panel, in pixels. */
    public static final double TO_X = 16.0;

    /**
     * Private constructor.
     */
    private TweenExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example: the panel slides in, then out.
     *
     * @return The values of the run.
     */
    public static Result run()
    {
        final Tween tween = new Tween(FROM_X, TO_X, SECONDS, Easing.QUAD_OUT);
        int inSteps = 0;
        double inHalf = FROM_X;
        while (!tween.isFinished())
        {
            tween.update(STEP_SECONDS);
            inSteps++;
            if (inSteps == (int) (SECONDS / STEP_SECONDS) / 2)
            {
                inHalf = tween.getValue();
            }
        }
        final double shown = tween.getValue();

        tween.restart(TO_X, FROM_X, SECONDS, Easing.BACK_OUT);
        int outSteps = 0;
        double lowest = TO_X;
        while (!tween.isFinished())
        {
            tween.update(STEP_SECONDS);
            outSteps++;
            lowest = Math.min(lowest, tween.getValue());
        }
        return new Result(inSteps, inHalf, shown, outSteps, lowest, tween.getValue());
    }

    /**
     * Result of the example.
     *
     * @param inSteps The update steps of the slide in.
     * @param inHalfX The position at half of the steps of the slide in, in pixels.
     * @param shownX The position once shown, in pixels.
     * @param outSteps The update steps of the slide out.
     * @param lowestX The lowest position of the slide out, below the hidden position because of the overshoot.
     * @param hiddenX The position once hidden, in pixels.
     * @since 11.0.0
     */
    public record Result(int inSteps, double inHalfX, double shownX, int outSteps, double lowestX, double hiddenX)
    {
        // Value type of the example.
    }
}
