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
import com.b3dgs.lionengine.TweenSequence;
import com.b3dgs.lionengine.TweenSequenceBuilder;

/**
 * Shows a banner with one sequence of tweens, and a blinking prompt with another (REQ-TWEEN-004, ADR-0586).
 *
 * <p>
 * The banner has two tracks, its position and its opacity: it slides in while it appears, stays, then slides away while
 * it vanishes. The game reads both values each step, and {@link TweenSequence#update(double)} tells it when a step of
 * the sequence ends: the banner in place plays a sound here. The prompt dims and lights up again without end. Nothing
 * is called back and nothing reads a clock. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class TweenSequenceExample
{
    /** The constant step, in seconds: a power of two, so the times are exact. */
    public static final double STEP_SECONDS = 1.0 / 64.0;
    /** Position of the hidden banner, in pixels. */
    public static final double HIDDEN_Y = -40.0;
    /** Position of the shown banner, in pixels. */
    public static final double SHOWN_Y = 24.0;
    /** Duration of each slide, in seconds. */
    public static final double SLIDE_SECONDS = 0.5;
    /** Duration of the banner in place, in seconds. */
    public static final double HOLD_SECONDS = 1.0;
    /** Lowest opacity of the prompt. */
    public static final double DIM = 0.25;
    /** Duration of each half of a blink, in seconds. */
    public static final double BLINK_SECONDS = 0.25;

    /**
     * Private constructor.
     */
    private TweenSequenceExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example until the banner is gone.
     *
     * @return The values of the run.
     */
    public static Result run()
    {
        final TweenSequenceBuilder builder = new TweenSequenceBuilder(HIDDEN_Y);
        final int opacity = builder.track(0.0);
        builder.to(SHOWN_Y, SLIDE_SECONDS, Easing.QUAD_OUT).with(opacity, 1.0, SLIDE_SECONDS, Easing.LINEAR);
        builder.hold(HOLD_SECONDS);
        builder.to(HIDDEN_Y, SLIDE_SECONDS, Easing.QUAD_IN).with(opacity, 0.0, SLIDE_SECONDS, Easing.LINEAR);
        final TweenSequence banner = builder.build();

        final TweenSequence prompt = new TweenSequenceBuilder(1.0).to(DIM, BLINK_SECONDS, Easing.LINEAR)
                                                                  .to(1.0, BLINK_SECONDS, Easing.LINEAR)
                                                                  .loop()
                                                                  .build();
        int steps = 0;
        int soundStep = 0;
        double shownY = HIDDEN_Y;
        double shownOpacity = 0.0;
        while (!banner.isFinished())
        {
            steps++;
            prompt.update(STEP_SECONDS);
            if (banner.update(STEP_SECONDS) > 0 && banner.getStep() == 1)
            {
                soundStep = steps;
                shownY = banner.getValue();
                shownOpacity = banner.getValue(opacity);
            }
        }
        return new Result(steps, soundStep, shownY, shownOpacity, banner.getValue(), prompt.getRound());
    }

    /**
     * Result of the example.
     *
     * @param steps The update steps of the banner.
     * @param soundStep The update step that put the banner in place.
     * @param shownY The position of the banner in place, in pixels.
     * @param shownOpacity The opacity of the banner in place.
     * @param hiddenY The position of the banner at the end, in pixels.
     * @param blinks The blinks of the prompt meanwhile.
     * @since 11.0.0
     */
    public record Result(int steps, int soundStep, double shownY, double shownOpacity, double hiddenY, int blinks)
    {
        // Value type of the example.
    }
}
