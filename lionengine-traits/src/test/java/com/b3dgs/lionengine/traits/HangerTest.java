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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link Hanger} and {@link HangKind}: the defaults, the settings and their refusals, the state written by
 * the system, the reset; the values of a kind and their refusals (REQ-STD-024, ADR-0426, ADR-0517).
 */
final class HangerTest
{
    /** Tolerance of the checks of a {@code double}. */
    private static final double EPSILON = 1.0E-12;

    /**
     * A new hanger has the default settings and is free.
     */
    @Test
    void testDefaults()
    {
        final Hanger hanger = Hanger.TYPE.create();

        assertEquals(0.0, hanger.getHandsX());
        assertEquals(0.0, hanger.getHandsY());
        assertEquals(0.0, hanger.getCatchDistance());
        assertEquals(Hanger.DEFAULT_DELAY, hanger.getDelay());
        assertEquals(0.0, hanger.getClimbDuration());
        assertEquals(0.0, hanger.getGrip());
        assertEquals(Hanger.NO_END_MARGIN, hanger.getEndMargin());
        assertEquals(Hanger.ALL_KINDS, hanger.getKinds());
        assertEquals(HangState.FREE, hanger.getState());
        assertEquals(0.0, hanger.getLineGradient());
        assertFalse(hanger.isHanging());
        assertFalse(hanger.isDescending());
        assertEquals(Hanger.NO_KIND, hanger.getKind());
        assertEquals(0.0, hanger.getLineMinX());
        assertEquals(0.0, hanger.getLineMaxX());
        assertEquals(0.0, hanger.getLineY());
        assertEquals(0.0, hanger.getDelayLeft());
        assertEquals(0.0, hanger.getClimbLeft());
        assertTrue(hanger.catches(0));
        assertTrue(hanger.catches(31));
        assertNotSame(hanger, Hanger.TYPE.create());
    }

    /**
     * The settings are kept; the kinds caught follow the mask.
     */
    @Test
    void testSettings()
    {
        final Hanger hanger = new Hanger();
        hanger.setHands(0.35, -0.1);
        hanger.setCatchDistance(0.2);
        hanger.setDelay(0.5);
        hanger.setClimbDuration(0.3);
        hanger.setGrip(0.4);
        hanger.setEndMargin(0.6);
        hanger.setKinds(0b10);

        assertEquals(0.35, hanger.getHandsX());
        assertEquals(-0.1, hanger.getHandsY());
        assertEquals(0.2, hanger.getCatchDistance());
        assertEquals(0.5, hanger.getDelay());
        assertEquals(0.3, hanger.getClimbDuration());
        assertEquals(0.4, hanger.getGrip());
        assertEquals(0.6, hanger.getEndMargin());
        assertEquals(0b10, hanger.getKinds());
        assertFalse(hanger.catches(0));
        assertTrue(hanger.catches(1));
        assertFalse(hanger.catches(2));
    }

    /**
     * Hands that are not finite are refused, and the hands kept.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testHandsRefused(double value)
    {
        final Hanger hanger = new Hanger();
        hanger.setHands(1.0, 2.0);

        assertThrows(IllegalArgumentException.class, () -> hanger.setHands(value, 0.0));
        assertThrows(IllegalArgumentException.class, () -> hanger.setHands(0.0, value));
        assertEquals(1.0, hanger.getHandsX());
        assertEquals(2.0, hanger.getHandsY());
    }

    /**
     * A negative or not finite distance, delay or duration is refused, and the value kept.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testPositiveRefused(double value)
    {
        final Hanger hanger = new Hanger();

        assertThrows(IllegalArgumentException.class, () -> hanger.setCatchDistance(value));
        assertThrows(IllegalArgumentException.class, () -> hanger.setDelay(value));
        assertThrows(IllegalArgumentException.class, () -> hanger.setClimbDuration(value));
        assertThrows(IllegalArgumentException.class, () -> hanger.setGrip(value));
        assertEquals(0.0, hanger.getCatchDistance());
        assertEquals(Hanger.DEFAULT_DELAY, hanger.getDelay());
        assertEquals(0.0, hanger.getClimbDuration());
        assertEquals(0.0, hanger.getGrip());
    }

    /**
     * A negative end margin, or one that is not a number, is refused and the value kept; none brings back the stop at
     * the ends.
     *
     * @param value The value.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.1, Double.NaN, Double.NEGATIVE_INFINITY
    })
    void testEndMarginRefused(double value)
    {
        final Hanger hanger = new Hanger();
        hanger.setEndMargin(0.5);

        assertThrows(IllegalArgumentException.class, () -> hanger.setEndMargin(value));
        assertEquals(0.5, hanger.getEndMargin());

        hanger.setEndMargin(Hanger.NO_END_MARGIN);
        assertEquals(Hanger.NO_END_MARGIN, hanger.getEndMargin());
    }

    /**
     * The state written by the system: hanging, the span moved, climbing, released with its delay, counted down.
     */
    @Test
    void testState()
    {
        final Hanger hanger = new Hanger();
        hanger.setClimbDuration(0.5);
        hanger.hang(1, 5.5, 1.0, 5.0, 9.0, 6.0);

        assertTrue(hanger.isHanging());
        assertEquals(HangState.HANGING, hanger.getState());
        assertEquals(1, hanger.getKind());
        assertEquals(5.0, hanger.getLineMinX());
        assertEquals(9.0, hanger.getLineMaxX());
        assertEquals(6.0, hanger.getLineY());

        hanger.setSpan(4.0, 10.0);
        assertEquals(4.0, hanger.getLineMinX());
        assertEquals(10.0, hanger.getLineMaxX());

        hanger.climb();
        assertEquals(HangState.CLIMBING, hanger.getState());
        assertFalse(hanger.isHanging());
        assertEquals(0.5, hanger.getClimbLeft());
        assertFalse(hanger.tickClimb(0.25, HangSystem.TIME_EPSILON));
        assertEquals(0.25, hanger.getClimbLeft(), EPSILON);
        assertTrue(hanger.tickClimb(0.25, HangSystem.TIME_EPSILON));
        assertEquals(0.0, hanger.getClimbLeft());

        hanger.release();
        assertEquals(HangState.FREE, hanger.getState());
        assertEquals(Hanger.NO_KIND, hanger.getKind());
        assertEquals(0.0, hanger.getLineY());
        assertEquals(Hanger.DEFAULT_DELAY, hanger.getDelayLeft());
        assertFalse(hanger.tickDelay(0.2, HangSystem.TIME_EPSILON));
        assertTrue(hanger.tickDelay(0.2, HangSystem.TIME_EPSILON));
        assertEquals(0.0, hanger.getDelayLeft());
    }

    /**
     * The climb down: climbing, descending, the line and the X of the hands kept until it hangs; a climb up, a hang or
     * a release is not descending.
     */
    @Test
    void testDescend()
    {
        final Hanger hanger = new Hanger();
        hanger.setClimbDuration(0.5);
        hanger.descend(2, 5.5, 1.0, 5.0, 9.0, 6.0, 6.5);

        assertEquals(HangState.CLIMBING, hanger.getState());
        assertTrue(hanger.isDescending());
        assertFalse(hanger.isHanging());
        assertEquals(2, hanger.getKind());
        assertEquals(5.0, hanger.getLineMinX());
        assertEquals(9.0, hanger.getLineMaxX());
        assertEquals(6.0, hanger.getLineY());
        assertEquals(5.5, hanger.getCellY());
        assertEquals(1.0, hanger.getCellWidth());
        assertEquals(6.5, hanger.getDescentX());
        assertEquals(0.5, hanger.getClimbLeft());
        assertEquals(0.0, hanger.getDelayLeft());

        hanger.hang(2, 5.5, 1.0, 5.0, 9.0, 6.0);
        assertTrue(hanger.isHanging());
        assertFalse(hanger.isDescending());
        assertEquals(0.0, hanger.getDescentX());

        hanger.climb();
        assertFalse(hanger.isDescending());

        hanger.descend(2, 5.5, 1.0, 5.0, 9.0, 6.0, 6.5);
        hanger.release();
        assertFalse(hanger.isDescending());
        assertEquals(0.0, hanger.getDescentX());
    }

    /**
     * The reset brings back the defaults and frees the hanger.
     */
    @Test
    void testReset()
    {
        final Hanger hanger = new Hanger();
        hanger.setHands(1.0, 1.0);
        hanger.setCatchDistance(1.0);
        hanger.setDelay(1.0);
        hanger.setClimbDuration(1.0);
        hanger.setGrip(1.0);
        hanger.setEndMargin(1.0);
        hanger.setKinds(0);
        hanger.descend(0, 0.5, 1.0, 0.0, 1.0, 1.0, 0.5);
        hanger.setLine(1.0, -1.0);

        Hanger.TYPE.reset(hanger);

        assertEquals(0.0, hanger.getHandsX());
        assertEquals(0.0, hanger.getHandsY());
        assertEquals(0.0, hanger.getCatchDistance());
        assertEquals(Hanger.DEFAULT_DELAY, hanger.getDelay());
        assertEquals(0.0, hanger.getClimbDuration());
        assertEquals(0.0, hanger.getGrip());
        assertEquals(Hanger.NO_END_MARGIN, hanger.getEndMargin());
        assertEquals(Hanger.ALL_KINDS, hanger.getKinds());
        assertEquals(HangState.FREE, hanger.getState());
        assertEquals(0.0, hanger.getLineGradient());
        assertFalse(hanger.isDescending());
        assertEquals(0.0, hanger.getClimbLeft());
        assertEquals(0.0, hanger.getDelayLeft());
    }

    /**
     * A kind keeps its values; its line is at the top of its cells by default.
     */
    @Test
    void testKind()
    {
        final HangKind rope = new HangKind(1, true, false);
        final HangKind low = new HangKind(6, false, true, 0.25);

        assertEquals(1, rope.marks());
        assertTrue(rope.move());
        assertFalse(rope.climb());
        assertEquals(HangKind.TOP, rope.height());
        assertEquals(6, low.marks());
        assertFalse(low.move());
        assertTrue(low.climb());
        assertEquals(0.25, low.height());
        assertEquals(0.0, new HangKind(1, true, true, 0.0).height());
        assertFalse(rope.surface());
        assertFalse(low.surface());
    }

    /**
     * A kind that follows the surface of its cells keeps its moves, and differs from the flat one.
     */
    @Test
    void testKindSurface()
    {
        final HangKind rope = HangKind.surface(4, true, false);

        assertTrue(rope.surface());
        assertEquals(4, rope.marks());
        assertTrue(rope.move());
        assertFalse(rope.climb());
        assertEquals(new HangKind(4, true, false, HangKind.TOP, true), rope);
        assertNotEquals(HangKind.rope(4), rope);
        assertThrows(IllegalArgumentException.class, () -> HangKind.surface(0, true, false));
    }

    /**
     * A kind without marks is refused.
     */
    @Test
    void testKindWithoutMarks()
    {
        assertThrows(IllegalArgumentException.class, () -> new HangKind(0, true, false));
    }

    /**
     * A height outside {@code [0, 1]} or not a number is refused.
     *
     * @param height The height.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        -0.01, 1.01, Double.NaN, Double.POSITIVE_INFINITY
    })
    void testKindHeightRefused(double height)
    {
        assertThrows(IllegalArgumentException.class, () -> new HangKind(1, true, false, height));
    }
}
