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
package com.b3dgs.lionengine.showcase.coast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Course}: the lines and the stretches, the bends and the heights of the road.
 */
final class CourseTest
{
    /** Precision of the computed values. */
    private static final double DELTA = 1.0e-9;
    /** Largest change of bend between two neighbor segments. */
    private static final double BEND_JUMP = 0.02;
    /** Largest slope of the road, height for a distance of one. */
    private static final double SLOPE = 0.35;

    /** Road under test. */
    private final Course course = new Course();

    /**
     * Test that the lines follow each other, the start first, with road before the start and after the goal.
     */
    @Test
    void testLines()
    {
        assertTrue(course.getLineSegment(0) > 0);
        for (int line = 1; line < Course.LINES; line++)
        {
            assertTrue(course.getLineSegment(line) > course.getLineSegment(line - 1));
        }
        assertTrue(course.getSegmentCount() > course.getLineSegment(Course.STAGES));
    }

    /**
     * Test that a line is at the start of its segment.
     *
     * @param line The line.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2, 3
    })
    void testLineDistance(int line)
    {
        assertEquals(course.getLineSegment(line) * Tuning.SEGMENT, course.getLine(line), DELTA);
        assertEquals(course.getLineSegment(line), course.getSegment(course.getLine(line)));
    }

    /**
     * Test that the goal is the last line.
     */
    @Test
    void testGoal()
    {
        assertEquals(course.getLine(Course.LINES - 1), course.getGoal(), DELTA);
    }

    /**
     * Test that the stretch changes on each checkpoint, and is the last one after the goal.
     */
    @Test
    void testStage()
    {
        assertEquals(0, course.getStage(0.0));
        assertEquals(0, course.getStage(course.getLine(0)));
        for (int line = 1; line < Course.STAGES; line++)
        {
            assertEquals(line - 1, course.getStage(course.getLine(line) - DELTA));
            assertEquals(line, course.getStage(course.getLine(line)));
        }
        assertEquals(Course.STAGES - 1, course.getStage(course.getGoal() - DELTA));
        assertEquals(Course.STAGES - 1, course.getStage(course.getGoal()));
    }

    /**
     * Test that the segment of a distance is kept on the road.
     */
    @Test
    void testSegment()
    {
        final int last = course.getSegmentCount() - 1;

        assertEquals(0, course.getSegment(-Tuning.SEGMENT * 3.0));
        assertEquals(0, course.getSegment(Tuning.SEGMENT / 2.0));
        assertEquals(1, course.getSegment(Tuning.SEGMENT));
        assertEquals(last, course.getSegment(last * Tuning.SEGMENT));
        assertEquals(last, course.getSegment((last + 10.0) * Tuning.SEGMENT));
    }

    /**
     * Test that the road is straight outside its segments and on its lines.
     */
    @Test
    void testBendOutside()
    {
        assertEquals(0.0, course.getBend(-1), DELTA);
        assertEquals(0.0, course.getBend(course.getSegmentCount()), DELTA);
        assertEquals(0.0, course.getBend(course.getLineSegment(0)), DELTA);
        assertEquals(0.0, course.getBend(course.getSegmentCount() - 1), DELTA);
    }

    /**
     * Test that the bend never jumps from a segment to the next and that the road turns both ways.
     */
    @Test
    void testBendEased()
    {
        double jump = 0.0;
        double left = 0.0;
        double right = 0.0;
        for (int segment = 0; segment <= course.getSegmentCount(); segment++)
        {
            final double bend = course.getBend(segment);
            jump = Math.max(jump, Math.abs(bend - course.getBend(segment - 1)));
            left = Math.min(left, bend);
            right = Math.max(right, bend);
        }

        assertTrue(jump < BEND_JUMP, "jump " + jump);
        assertTrue(left < -BEND_JUMP, "left " + left);
        assertTrue(right > BEND_JUMP, "right " + right);
    }

    /**
     * Test that the road goes up and down without a step.
     */
    @Test
    void testHeightContinuous()
    {
        double steepest = 0.0;
        double low = course.getHeight(0);
        double high = low;
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            final double height = course.getHeight(segment + 1);
            steepest = Math.max(steepest, Math.abs(height - course.getHeight(segment)) / Tuning.SEGMENT);
            low = Math.min(low, height);
            high = Math.max(high, height);
        }

        assertTrue(steepest < SLOPE, "slope " + steepest);
        assertTrue(high - low > 1.0, "hills " + (high - low));
    }

    /**
     * Test that the height outside the road is the one of its nearest end.
     */
    @Test
    void testHeightOutside()
    {
        final int count = course.getSegmentCount();
        final double end = count * Tuning.SEGMENT;

        assertEquals(course.getHeight(0), course.getHeight(-5), DELTA);
        assertEquals(course.getHeight(count), course.getHeight(count + 5), DELTA);
        assertEquals(course.getHeight(0), course.getHeightAt(-Tuning.SEGMENT), DELTA);
        assertEquals(course.getHeight(count), course.getHeightAt(end + Tuning.SEGMENT), DELTA);
    }

    /**
     * Test that the height at a distance goes evenly from one end of its segment to the other.
     */
    @Test
    void testHeightAt()
    {
        double error = 0.0;
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            final double from = course.getHeight(segment);
            final double to = course.getHeight(segment + 1);
            final double z = segment * Tuning.SEGMENT;
            error = Math.max(error, Math.abs(from - course.getHeightAt(z)));
            error = Math.max(error, Math.abs((from + to) / 2.0 - course.getHeightAt(z + Tuning.SEGMENT / 2.0)));
        }

        assertEquals(0.0, error, DELTA);
    }

    /**
     * Test the distance into a line: from its edge, and negative before and after it.
     *
     * @param line The line.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2, 3
    })
    void testLineOffset(int line)
    {
        final double z = course.getLine(line);

        assertEquals(0.0, course.getLineOffset(z), DELTA);
        assertEquals(Course.LINE_LENGTH / 2.0, course.getLineOffset(z + Course.LINE_LENGTH / 2.0), DELTA);
        assertTrue(course.getLineOffset(z - 0.001) < 0.0);
        assertTrue(course.getLineOffset(z + Course.LINE_LENGTH) < 0.0);
    }
}
