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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Roadside}: the objects on each side of the road, the warnings of the bends and the gantries of the lines.
 */
final class RoadsideTest
{
    /** Precision of the computed values. */
    private static final double DELTA = 1.0e-9;
    /** Distance from the axis every object is beyond: past the kerb. */
    private static final double KERB = 6.4;
    /** Warnings of the bends. */
    private static final Set<Prop> SIGNS = EnumSet.of(Prop.SIGN_LEFT, Prop.SIGN_RIGHT);

    /** Road. */
    private final Course course = new Course();
    /** Objects under test. */
    private final Roadside roadside = new Roadside(course);

    /**
     * Returns the objects of a stretch, its warnings apart.
     *
     * @param stage The stretch.
     * @return The kinds of its objects.
     */
    private Set<Prop> getKinds(int stage)
    {
        final Set<Prop> kinds = EnumSet.noneOf(Prop.class);
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            if (course.getStage(segment * Tuning.SEGMENT) == stage)
            {
                add(kinds, roadside.getProp(segment, Roadside.LEFT));
                add(kinds, roadside.getProp(segment, Roadside.RIGHT));
            }
        }
        kinds.removeAll(SIGNS);
        return kinds;
    }

    /**
     * Adds an object to a set.
     *
     * @param kinds The set.
     * @param prop The object, {@code null} for none.
     */
    private static void add(Set<Prop> kinds, Prop prop)
    {
        if (prop != null)
        {
            kinds.add(prop);
        }
    }

    /**
     * Returns the smallest bend with a warning.
     *
     * @return The bend, without its sign.
     */
    private double getMarkedBend()
    {
        double marked = Double.MAX_VALUE;
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            if (SIGNS.contains(roadside.getProp(segment, Roadside.LEFT))
                || SIGNS.contains(roadside.getProp(segment, Roadside.RIGHT)))
            {
                marked = Math.min(marked, Math.abs(course.getBend(segment)));
            }
        }
        return marked;
    }

    /**
     * Test that every run meets the same objects.
     *
     * @param side The side of the road.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Roadside.LEFT, Roadside.RIGHT
    })
    void testDeterministic(int side)
    {
        final Roadside other = new Roadside(new Course());
        int differences = 0;
        int objects = 0;
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            final Prop prop = roadside.getProp(segment, side);
            if (prop != other.getProp(segment, side)
                || Double.compare(roadside.getX(segment, side), other.getX(segment, side)) != 0)
            {
                differences++;
            }
            if (prop != null)
            {
                objects++;
            }
        }

        assertEquals(0, differences);
        assertTrue(objects > 0);
    }

    /**
     * Test that the ends of the road and what is outside it are clear.
     *
     * @param side The side of the road.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Roadside.LEFT, Roadside.RIGHT
    })
    void testClearEnds(int side)
    {
        final int count = course.getSegmentCount();

        assertNull(roadside.getProp(0, side));
        assertNull(roadside.getProp(count - 1, side));
        assertNull(roadside.getProp(-1, side));
        assertNull(roadside.getProp(count, side));
    }

    /**
     * Test that each line has its gantry, that no other segment has one, and that nothing stands beside a gantry.
     */
    @Test
    void testGantries()
    {
        int gantries = 0;
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            if (roadside.getGantry(segment) != null)
            {
                gantries++;
                assertNull(roadside.getProp(segment, Roadside.LEFT));
                assertNull(roadside.getProp(segment, Roadside.RIGHT));
            }
        }

        assertEquals(Course.LINES, gantries);
        assertEquals(Prop.GANTRY_START, roadside.getGantry(course.getLineSegment(0)));
        for (int line = 1; line < Course.STAGES; line++)
        {
            assertEquals(Prop.GANTRY_CHECK, roadside.getGantry(course.getLineSegment(line)));
        }
        assertEquals(Prop.GANTRY_GOAL, roadside.getGantry(course.getLineSegment(Course.STAGES)));
    }

    /**
     * Test that the objects stand on their side, beyond the kerb.
     */
    @Test
    void testSides()
    {
        double left = -Double.MAX_VALUE;
        double right = Double.MAX_VALUE;
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            if (roadside.getProp(segment, Roadside.LEFT) != null)
            {
                left = Math.max(left, roadside.getX(segment, Roadside.LEFT));
            }
            if (roadside.getProp(segment, Roadside.RIGHT) != null)
            {
                right = Math.min(right, roadside.getX(segment, Roadside.RIGHT));
            }
        }

        assertTrue(left < -KERB, "left " + left);
        assertTrue(right > KERB, "right " + right);
    }

    /**
     * Test that a warning is on the outer side of its bend and points the way the bend turns.
     */
    @Test
    void testWarnings()
    {
        int toLeft = 0;
        int toRight = 0;
        int wrong = 0;
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            final Prop left = roadside.getProp(segment, Roadside.LEFT);
            final Prop right = roadside.getProp(segment, Roadside.RIGHT);
            final double bend = course.getBend(segment);
            if (left == Prop.SIGN_RIGHT && bend > 0.0)
            {
                toRight++;
            }
            else if (right == Prop.SIGN_LEFT && bend < 0.0)
            {
                toLeft++;
            }
            else if (SIGNS.contains(left) || SIGNS.contains(right))
            {
                wrong++;
            }
        }

        assertEquals(0, wrong);
        assertTrue(toLeft > 0);
        assertTrue(toRight > 0);
    }

    /**
     * Test that a bend as sharp as the marked ones has nothing but warnings beside it.
     */
    @Test
    void testMarkedBend()
    {
        final double marked = getMarkedBend();
        final Set<Prop> kinds = EnumSet.noneOf(Prop.class);
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            if (Math.abs(course.getBend(segment)) >= marked)
            {
                add(kinds, roadside.getProp(segment, Roadside.LEFT));
                add(kinds, roadside.getProp(segment, Roadside.RIGHT));
            }
        }

        assertTrue(marked > DELTA);
        assertEquals(SIGNS, kinds);
    }

    /**
     * Test that each stretch has its own kinds of objects.
     */
    @Test
    void testKinds()
    {
        final Set<Prop> sea = getKinds(0);
        final Set<Prop> canyon = getKinds(1);
        final Set<Prop> harbor = getKinds(2);

        assertTrue(sea.contains(Prop.PALM));
        assertTrue(canyon.contains(Prop.CACTUS));
        assertTrue(harbor.containsAll(EnumSet.of(Prop.LAMP_LEFT, Prop.LAMP_RIGHT)));
        assertFalse(sea.removeAll(canyon));
        assertFalse(sea.removeAll(harbor));
        assertFalse(canyon.removeAll(harbor));
    }

    /**
     * Test that a lamp hangs over the road from its own side.
     */
    @Test
    void testLamps()
    {
        for (int segment = 0; segment < course.getSegmentCount(); segment++)
        {
            assertFalse(roadside.getProp(segment, Roadside.LEFT) == Prop.LAMP_RIGHT
                        || roadside.getProp(segment, Roadside.RIGHT) == Prop.LAMP_LEFT);
        }
    }
}
