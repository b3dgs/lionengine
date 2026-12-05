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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Runs {@link TweenExample}: a panel sliding in along a quadratic curve, then out with an overshoot (REQ-DOC-001,
 * REQ-TWEEN-001, REQ-TWEEN-002).
 */
final class TweenExampleTest
{
    /** Tolerance of the positions, in pixels. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * The panel ends exactly on its positions, in the steps of the duration, and overshoots when it slides out.
     */
    @Test
    void testRun()
    {
        final TweenExample.Result result = TweenExample.run();

        // 0.5 s at 60 steps per second is 30 steps; the sum of thirty steps of 1 / 60 is just under 0.5, so the
        // thirty-first step finishes the tween.
        assertEquals(31, result.inSteps());
        assertEquals(31, result.outSteps());
        assertEquals(TweenExample.TO_X, result.shownX());
        assertEquals(TweenExample.FROM_X, result.hiddenX());
        // Half of the steps: QUAD_OUT of 0.5 is 0.75.
        final double half = TweenExample.FROM_X + 0.75 * (TweenExample.TO_X - TweenExample.FROM_X);
        assertEquals(half, result.inHalfX(), 1.0);
        assertTrue(result.lowestX() < TweenExample.FROM_X, () -> "Lowest: " + result.lowestX());
    }

    /**
     * The same run gives the same values.
     */
    @Test
    void testDeterministic()
    {
        assertEquals(TweenExample.run(), TweenExample.run());
        assertEquals(TweenExample.run().lowestX(), TweenExample.run().lowestX(), TOLERANCE);
    }
}
