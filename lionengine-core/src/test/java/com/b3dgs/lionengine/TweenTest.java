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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Test {@link Tween}: the end, the split of the time, a zero duration, restart, a finished tween and the refused
 * arguments (REQ-TWEEN-002, ADR-0194).
 */
final class TweenTest
{
    /** Tolerance of the split of the time. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Creates the test.
     */
    TweenTest()
    {
        super();
    }

    /**
     * The tween starts on {@code from}, follows its curve and ends exactly on {@code to}, with the overflow apart.
     */
    @Test
    void testRunToEnd()
    {
        final Tween tween = new Tween(10.0, 30.0, 2.0, Easing.LINEAR);

        assertEquals(10.0, tween.getValue());
        assertFalse(tween.isFinished());
        tween.update(0.5);
        assertEquals(15.0, tween.getValue(), TOLERANCE);
        assertFalse(tween.isFinished());
        assertEquals(0.0, tween.getOverflow());
        tween.update(1.75);
        assertEquals(30.0, tween.getValue());
        assertTrue(tween.isFinished());
        assertEquals(0.25, tween.getOverflow(), TOLERANCE);
    }

    /**
     * A step landing exactly on the duration finishes the tween on exactly {@code to}, for every curve, a decreasing
     * tween included.
     *
     * @param easing The curve.
     */
    @ParameterizedTest
    @EnumSource(Easing.class)
    void testExactTarget(Easing easing)
    {
        final Tween tween = new Tween(5.0, -3.0, 0.3, easing);

        tween.update(0.3);

        assertEquals(-3.0, tween.getValue());
        assertTrue(tween.isFinished());
        assertEquals(0.0, tween.getOverflow());
    }

    /**
     * One step of 1 s gives the same value as ten steps of 0.1 s, within {@code 1.0E-9}, at each curve.
     *
     * @param easing The curve.
     */
    @ParameterizedTest
    @EnumSource(Easing.class)
    void testSplitOfTime(Easing easing)
    {
        final Tween whole = new Tween(0.0, 100.0, 2.0, easing);
        final Tween split = new Tween(0.0, 100.0, 2.0, easing);

        whole.update(1.0);
        for (int i = 0; i < 10; i++)
        {
            split.update(0.1);
        }
        assertEquals(whole.getValue(), split.getValue(), TOLERANCE);
        whole.update(1.0);
        for (int i = 0; i < 10; i++)
        {
            split.update(0.1);
        }
        assertEquals(100.0, whole.getValue());
        assertEquals(100.0, split.getValue());
        assertTrue(split.isFinished());
    }

    /**
     * A zero duration holds {@code from} until the first update, then finishes on {@code to}, even for a step of zero.
     */
    @Test
    void testZeroDuration()
    {
        final Tween tween = new Tween(1.0, 2.0, 0.0, Easing.BOUNCE_OUT);

        assertEquals(1.0, tween.getValue());
        assertFalse(tween.isFinished());
        tween.update(0.0);
        assertEquals(2.0, tween.getValue());
        assertTrue(tween.isFinished());
        assertEquals(0.0, tween.getOverflow());
    }

    /**
     * An overshooting curve moves the value beyond {@code to} before the end.
     */
    @Test
    void testOvershoot()
    {
        final Tween tween = new Tween(0.0, 10.0, 1.0, Easing.BACK_OUT);

        tween.update(0.5);

        assertTrue(tween.getValue() > 10.0, () -> "Value: " + tween.getValue());
        tween.update(0.5);
        assertEquals(10.0, tween.getValue());
    }

    /**
     * A finished tween changes nothing, whatever the step.
     */
    @Test
    void testUpdateWhenFinished()
    {
        final Tween tween = new Tween(0.0, 1.0, 1.0, Easing.SMOOTHSTEP);
        tween.update(1.5);

        tween.update(10.0);

        assertEquals(1.0, tween.getValue());
        assertTrue(tween.isFinished());
        assertEquals(0.5, tween.getOverflow(), TOLERANCE);
    }

    /**
     * A restart reuses the tween from its first value, with the new values.
     */
    @Test
    void testRestart()
    {
        final Tween tween = new Tween(0.0, 1.0, 1.0, Easing.LINEAR);
        tween.update(2.0);

        tween.restart(4.0, 8.0, 4.0, Easing.QUAD_IN);

        assertEquals(4.0, tween.getValue());
        assertFalse(tween.isFinished());
        assertEquals(0.0, tween.getOverflow());
        tween.update(2.0);
        assertEquals(5.0, tween.getValue(), TOLERANCE);
        tween.restart(4.0, 8.0, 4.0, Easing.QUAD_IN);
        assertEquals(4.0, tween.getValue());
    }

    /**
     * A refused restart leaves the tween as it was.
     */
    @Test
    void testRefusedRestartKeepsState()
    {
        final Tween tween = new Tween(0.0, 10.0, 1.0, Easing.LINEAR);
        tween.update(0.5);

        assertThrows(IllegalArgumentException.class, () -> tween.restart(0.0, 1.0, -1.0, Easing.LINEAR));

        assertEquals(5.0, tween.getValue(), TOLERANCE);
        tween.update(0.5);
        assertEquals(10.0, tween.getValue());
    }

    /**
     * Not finite values, a negative or not finite duration and a {@code null} curve are refused.
     */
    @Test
    void testRefusedArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new Tween(Double.NaN, 1.0, 1.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class,
                     () -> new Tween(0.0, Double.POSITIVE_INFINITY, 1.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> new Tween(0.0, 1.0, -0.1, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> new Tween(0.0, 1.0, Double.NaN, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class,
                     () -> new Tween(0.0, 1.0, Double.POSITIVE_INFINITY, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> new Tween(0.0, 1.0, 1.0, null));
    }

    /**
     * A negative, {@code NaN} or infinite step is refused, even by a finished tween.
     */
    @Test
    void testRefusedSteps()
    {
        final Tween tween = new Tween(0.0, 1.0, 1.0, Easing.LINEAR);

        assertThrows(IllegalArgumentException.class, () -> tween.update(-0.1));
        assertThrows(IllegalArgumentException.class, () -> tween.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> tween.update(Double.POSITIVE_INFINITY));
        tween.update(1.0);
        assertThrows(IllegalArgumentException.class, () -> tween.update(-1.0));
    }
}
