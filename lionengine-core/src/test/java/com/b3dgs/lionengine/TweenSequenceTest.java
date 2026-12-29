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
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link TweenSequence} and {@link TweenSequenceBuilder}: the steps, the tracks moved together, the time
 * carried from a step to the next one, the rounds, the start values and the refusals (REQ-TWEEN-004, ADR-0586).
 */
final class TweenSequenceTest
{
    /** Tolerance of the values. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Creates the test.
     */
    TweenSequenceTest()
    {
        super();
    }

    /**
     * Returns the builder of a slide in of 1 s, a wait of 2 s and a slide out of 0.5 s.
     *
     * @return The builder.
     */
    private static TweenSequenceBuilder panel()
    {
        return new TweenSequenceBuilder(0.0).to(8.0, 1.0, Easing.LINEAR).hold(2.0).to(0.0, 0.5, Easing.QUAD_IN);
    }

    /**
     * Checks the value, the step and the end of a sequence.
     *
     * @param sequence The sequence.
     * @param value The expected value of the first track.
     * @param step The expected step.
     * @param finished The expected end.
     */
    private static void assertSequence(TweenSequence sequence, double value, int step, boolean finished)
    {
        assertEquals(value, sequence.getValue());
        assertEquals(step, sequence.getStep());
        assertEquals(Boolean.valueOf(finished), Boolean.valueOf(sequence.isFinished()));
    }

    /**
     * Each step starts from the value of the one before, a hold keeps it, and each target is exact at the end of its
     * step; the update tells the steps ended.
     */
    @Test
    void testSteps()
    {
        final TweenSequence sequence = panel().build();

        assertEquals(3, sequence.getStepCount());
        assertEquals(3.5, sequence.getRoundSeconds());
        assertSequence(sequence, 0.0, 0, false);
        assertEquals(0, sequence.update(0.5));
        assertSequence(sequence, 4.0, 0, false);
        assertEquals(1, sequence.update(0.5));
        assertSequence(sequence, 8.0, 1, false);
        assertEquals(0, sequence.update(1.0));
        assertSequence(sequence, 8.0, 1, false);
        assertEquals(1, sequence.update(1.25));
        assertSequence(sequence, 6.0, 2, false);
        assertEquals(0.0, sequence.getOverflow());
        assertEquals(1, sequence.update(0.5));
        assertSequence(sequence, 0.0, 3, true);
        assertEquals(0.25, sequence.getOverflow());
        assertEquals(0, sequence.update(1.0));
        assertSequence(sequence, 0.0, 3, true);
        assertEquals(0.25, sequence.getOverflow());
    }

    /**
     * One long update passes several steps and gives the time left over to the next one.
     */
    @Test
    void testTimeCarried()
    {
        final TweenSequence sequence = panel().build();

        assertEquals(2, sequence.update(3.25));
        assertSequence(sequence, 6.0, 2, false);

        sequence.restart();
        assertSequence(sequence, 0.0, 0, false);
        assertEquals(3, sequence.update(4.5));
        assertSequence(sequence, 0.0, 3, true);
        assertEquals(1.0, sequence.getOverflow());

        sequence.restart();
        assertEquals(0.0, sequence.getOverflow());
        assertSequence(sequence, 0.0, 0, false);
    }

    /**
     * The tracks of a step move together, the step lasting as long as the longest move; a track that a step does not
     * move keeps its value.
     */
    @Test
    void testTracks()
    {
        final TweenSequenceBuilder builder = new TweenSequenceBuilder(0.0);
        final int alpha = builder.track(1.0);
        final int scale = builder.track(5.0);
        final TweenSequence sequence = builder.to(4.0, 1.0, Easing.LINEAR)
                                              .with(alpha, 0.0, 2.0, Easing.LINEAR)
                                              .to(alpha, 1.0, 1.0, Easing.LINEAR)
                                              .hold(1.0)
                                              .with(scale, 6.0, 0.5, Easing.LINEAR)
                                              .build();

        assertEquals(1, alpha);
        assertEquals(2, scale);
        assertEquals(4.0, sequence.getRoundSeconds());
        assertEquals(1.0, sequence.getValue(alpha));
        assertEquals(5.0, sequence.getValue(scale));

        assertEquals(0, sequence.update(1.5));
        assertEquals(4.0, sequence.getValue(0));
        assertEquals(0.25, sequence.getValue(alpha));

        assertEquals(1, sequence.update(1.0));
        assertEquals(4.0, sequence.getValue(0));
        assertEquals(0.5, sequence.getValue(alpha));
        assertEquals(5.0, sequence.getValue(scale));

        assertEquals(1, sequence.update(0.75));
        assertEquals(1.0, sequence.getValue(alpha));
        assertEquals(5.5, sequence.getValue(scale));

        assertEquals(1, sequence.update(0.75));
        assertTrue(sequence.isFinished());
        assertEquals(6.0, sequence.getValue(scale));
    }

    /**
     * A sequence of several rounds starts each one from the start values and ends with the last one.
     */
    @Test
    void testRounds()
    {
        final TweenSequence sequence = new TweenSequenceBuilder(0.0).to(4.0, 1.0, Easing.LINEAR)
                                                                    .hold(1.0)
                                                                    .rounds(3)
                                                                    .build();

        assertEquals(2, sequence.update(2.25));
        assertEquals(1, sequence.getRound());
        assertSequence(sequence, 1.0, 0, false);
        assertEquals(3, sequence.update(3.0));
        assertEquals(2, sequence.getRound());
        assertSequence(sequence, 4.0, 1, false);
        assertEquals(1, sequence.update(1.0));
        assertEquals(2, sequence.getRound());
        assertSequence(sequence, 4.0, 2, true);
        assertEquals(0.25, sequence.getOverflow());

        sequence.restart();
        assertEquals(0, sequence.getRound());
        assertEquals(6, sequence.update(100.0));
        assertEquals(94.0, sequence.getOverflow());
    }

    /**
     * A sequence without end goes on, whatever the length of an update, its counts capped.
     */
    @Test
    void testLoop()
    {
        final TweenSequence sequence = new TweenSequenceBuilder(0.0).to(4.0, 1.0, Easing.LINEAR)
                                                                    .to(0.0, 1.0, Easing.LINEAR)
                                                                    .rounds(2)
                                                                    .loop()
                                                                    .build();

        assertEquals(4, sequence.update(4.0));
        assertEquals(2, sequence.getRound());
        assertSequence(sequence, 0.0, 0, false);
        assertEquals(7, sequence.update(7.5));
        assertSequence(sequence, 2.0, 1, false);
        assertEquals(Integer.MAX_VALUE, sequence.update(1.0E12));
        assertEquals(Integer.MAX_VALUE, sequence.getRound());
        assertFalse(sequence.isFinished());
        assertEquals(0.0, sequence.getOverflow());
    }

    /**
     * The same time split in other updates gives the same values and the same number of steps.
     *
     * @param step The length of the updates, in seconds.
     */
    @ParameterizedTest
    @ValueSource(doubles = {1.0 / 30.0, 1.0 / 60.0, 1.0 / 144.0, 0.7})
    void testSplit(double step)
    {
        final TweenSequence split = panel().loop().build();
        final TweenSequence whole = panel().loop().build();
        final int updates = (int) (9.7 / step);
        int ended = 0;
        for (int i = 0; i < updates; i++)
        {
            ended += split.update(step);
        }

        assertEquals(whole.update(updates * step), ended);
        assertEquals(whole.getValue(), split.getValue(), TOLERANCE);
        assertEquals(whole.getRound(), split.getRound());
    }

    /**
     * A move of no duration sets its value at once; a sequence of no duration ends at its first update.
     */
    @Test
    void testZeroDuration()
    {
        final TweenSequence jump = new TweenSequenceBuilder(0.0).to(5.0, 0.0, Easing.LINEAR)
                                                                .to(7.0, 1.0, Easing.LINEAR)
                                                                .build();
        assertSequence(jump, 0.0, 0, false);
        assertEquals(1, jump.update(0.0));
        assertSequence(jump, 5.0, 1, false);
        assertEquals(0, jump.update(0.5));
        assertSequence(jump, 6.0, 1, false);

        final TweenSequence none = new TweenSequenceBuilder(0.0).to(5.0, 0.0, Easing.LINEAR).rounds(4).build();
        assertEquals(4, none.update(0.5));
        assertSequence(none, 5.0, 1, true);
        assertEquals(3, none.getRound());
        assertEquals(0.5, none.getOverflow());
    }

    /**
     * A start value changed is used from the next start, and by this sequence only.
     */
    @Test
    void testSetStart()
    {
        final TweenSequenceBuilder builder = new TweenSequenceBuilder(0.0).to(4.0, 1.0, Easing.LINEAR);
        final TweenSequence sequence = builder.build();
        final TweenSequence other = builder.build();

        sequence.setStart(0, 2.0);
        assertEquals(0.0, sequence.getValue());
        sequence.restart();
        assertEquals(2.0, sequence.getValue());
        sequence.update(0.5);
        assertEquals(3.0, sequence.getValue());
        other.update(0.5);
        assertEquals(2.0, other.getValue());

        assertThrows(IllegalArgumentException.class, () -> sequence.setStart(1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> sequence.setStart(0, Double.NaN));
        sequence.restart();
        assertEquals(2.0, sequence.getValue());
    }

    /**
     * The builder goes on after a build without changing what it built.
     */
    @Test
    void testBuilderGoesOn()
    {
        final TweenSequenceBuilder builder = new TweenSequenceBuilder(0.0).to(4.0, 1.0, Easing.LINEAR);
        final TweenSequence before = builder.build();
        final TweenSequence after = builder.with(builder.track(0.0), 1.0, 2.0, Easing.LINEAR).hold(1.0).build();

        assertEquals(1, before.getStepCount());
        assertEquals(1.0, before.getRoundSeconds());
        assertThrows(IllegalArgumentException.class, () -> before.getValue(1));
        assertEquals(2, after.getStepCount());
        assertEquals(3.0, after.getRoundSeconds());
    }

    /**
     * Invalid arguments are refused and change nothing.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new TweenSequenceBuilder(Double.NaN));
        final TweenSequenceBuilder builder = new TweenSequenceBuilder(0.0);
        assertThrows(IllegalStateException.class, builder::build);
        assertThrows(IllegalStateException.class, () -> builder.with(0, 1.0, 1.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> builder.track(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> builder.to(1, 1.0, 1.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> builder.to(-1, 1.0, 1.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> builder.to(Double.NaN, 1.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> builder.to(1.0, -1.0, Easing.LINEAR));
        assertThrows(IllegalArgumentException.class, () -> builder.to(1.0, 1.0, null));
        assertThrows(IllegalArgumentException.class, () -> builder.hold(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> builder.rounds(0));

        builder.hold(0.0);
        assertThrows(IllegalStateException.class, () -> builder.loop().build());

        builder.rounds(1).to(1.0, 1.0, Easing.LINEAR);
        assertThrows(IllegalArgumentException.class, () -> builder.with(0, 1.0, 1.0, Easing.LINEAR));
        final int second = builder.track(0.0);
        builder.with(second, 1.0, 1.0, Easing.LINEAR);
        assertThrows(IllegalArgumentException.class, () -> builder.with(second, 1.0, 1.0, Easing.LINEAR));

        final TweenSequence sequence = builder.build();
        assertEquals(2, sequence.getStepCount());
        assertThrows(IllegalArgumentException.class, () -> sequence.update(-1.0));
        assertThrows(IllegalArgumentException.class, () -> sequence.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> sequence.getValue(2));
        assertThrows(IllegalArgumentException.class, () -> sequence.getValue(-1));
        assertSequence(sequence, 0.0, 0, false);
    }

    /**
     * A round that would last more than a number holds is refused, and the builder keeps its steps.
     */
    @Test
    void testTooLong()
    {
        final TweenSequenceBuilder builder = new TweenSequenceBuilder(0.0).hold(Double.MAX_VALUE);

        assertThrows(IllegalArgumentException.class, () -> builder.hold(Double.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> builder.to(1.0, Double.MAX_VALUE, Easing.LINEAR));
        assertEquals(1, builder.build().getStepCount());
    }
}
