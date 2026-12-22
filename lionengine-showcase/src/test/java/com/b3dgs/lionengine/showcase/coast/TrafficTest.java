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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Test {@link Traffic}: how the vehicles are spread, their lanes, and how they move.
 */
final class TrafficTest
{
    /** Step duration, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Precision of the computed values. */
    private static final double DELTA = 1.0e-9;
    /** Distance of the first vehicle. */
    private static final double FROM = 300.0;
    /** Distance no vehicle starts beyond. */
    private static final double UNTIL = 6000.0;
    /** Mean distance between two vehicles. */
    private static final double GAP = 100.0;
    /** Part of the mean distance two vehicles are never closer than. */
    private static final double SMALLEST = 0.4;
    /** First kind of the heavy vehicles. */
    private static final int HEAVY = 4;

    /** Traffic under test. */
    private final Traffic traffic = new Traffic();

    /**
     * Spreads the vehicles.
     */
    @BeforeEach
    void prepare()
    {
        traffic.reset(FROM, UNTIL, GAP);
    }

    /**
     * Test that there is no vehicle before a first run.
     */
    @Test
    void testEmpty()
    {
        assertEquals(0, new Traffic().getCount());
    }

    /**
     * Test that the vehicles are spread along the road, each after the previous one, within the bounds.
     */
    @Test
    void testSpread()
    {
        final int last = traffic.getCount() - 1;
        double nearest = Double.MAX_VALUE;
        for (int i = 1; i <= last; i++)
        {
            nearest = Math.min(nearest, traffic.getZ(i) - traffic.getZ(i - 1));
        }

        assertEquals(FROM, traffic.getZ(0), DELTA);
        assertTrue(nearest > GAP * SMALLEST, "nearest " + nearest);
        assertTrue(traffic.getZ(last) < UNTIL);
        assertEquals(GAP, (traffic.getZ(last) - FROM) / last, GAP * 0.25);
    }

    /**
     * Test that the traffic is denser for a smaller gap and never beyond its capacity.
     */
    @Test
    void testDensity()
    {
        final int count = traffic.getCount();
        traffic.reset(FROM, UNTIL, GAP / 2.0);
        final int denser = traffic.getCount();
        traffic.reset(FROM, UNTIL, 1.0);

        assertTrue(denser > count);
        assertEquals(Traffic.CAPACITY, traffic.getCount());
    }

    /**
     * Test that the traffic of each difficulty covers the road to the goal.
     *
     * @param difficulty The difficulty.
     */
    @ParameterizedTest
    @EnumSource
    void testCapacity(Difficulty difficulty)
    {
        final double goal = new Course().getGoal();
        traffic.reset(FROM, goal, difficulty.getTrafficGap());

        assertTrue(traffic.getCount() < Traffic.CAPACITY);
        assertTrue(goal - traffic.getZ(traffic.getCount() - 1) < difficulty.getTrafficGap() * 2.0);
    }

    /**
     * Test that every lane has vehicles, and that two consecutive ones of a lane keep the smallest gap while they
     * drive.
     */
    @Test
    void testLaneGap()
    {
        for (int step = 0; step < 600; step++)
        {
            traffic.update(STEP);
        }
        final int[] vehicles = new int[Traffic.LANES];
        final double[] last = new double[Traffic.LANES];
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < traffic.getCount(); i++)
        {
            final int lane = traffic.getLane(i);
            if (vehicles[lane] > 0)
            {
                nearest = Math.min(nearest, traffic.getZ(i) - last[lane]);
            }
            last[lane] = traffic.getZ(i);
            vehicles[lane]++;
        }

        assertTrue(nearest > GAP * SMALLEST, "nearest " + nearest);
        for (final int count : vehicles)
        {
            assertTrue(count > 1);
        }
    }

    /**
     * Test that the heavy vehicles keep out of the fast lane and that every kind is a cell of the sheet.
     */
    @Test
    void testKinds()
    {
        int heavy = 0;
        for (int i = 0; i < traffic.getCount(); i++)
        {
            final int kind = traffic.getKind(i);
            assertEquals(kind, Math.clamp(kind, 0, Traffic.KINDS - 1));
            if (kind >= HEAVY)
            {
                heavy++;
                assertTrue(traffic.getLane(i) > 0);
            }
        }
        assertTrue(heavy > 0);
    }

    /**
     * Test the lanes: from the left to the right, the left one the fastest.
     */
    @Test
    void testLanes()
    {
        assertEquals(-Tuning.LANE, Traffic.getLaneX(0), DELTA);
        assertEquals(0.0, Traffic.getLaneX(1), DELTA);
        assertEquals(Tuning.LANE, Traffic.getLaneX(2), DELTA);
        assertEquals(Tuning.TRAFFIC_SLOW, Traffic.getLaneSpeed(2), DELTA);
        assertEquals(Tuning.TRAFFIC_SLOW + Tuning.TRAFFIC_STEP, Traffic.getLaneSpeed(1), DELTA);
        assertTrue(Traffic.getLaneSpeed(0) > Traffic.getLaneSpeed(1));
        assertTrue(Traffic.getLaneSpeed(0) < Tuning.MAX_SPEED);
    }

    /**
     * Test that a vehicle has the place and the speed of its lane, moves by it and keeps where it was.
     */
    @Test
    void testUpdate()
    {
        final int count = traffic.getCount();
        final double[] before = new double[count];
        for (int i = 0; i < count; i++)
        {
            before[i] = traffic.getZ(i);
        }
        traffic.update(STEP);

        double error = 0.0;
        for (int i = 0; i < count; i++)
        {
            final int lane = traffic.getLane(i);
            error = Math.max(error, Math.abs(before[i] - traffic.getPreviousZ(i)));
            error = Math.max(error, Math.abs(before[i] + Traffic.getLaneSpeed(lane) * STEP - traffic.getZ(i)));
            error = Math.max(error, Math.abs(Traffic.getLaneX(lane) - traffic.getX(i)));
            error = Math.max(error, Math.abs(Traffic.getLaneSpeed(lane) - traffic.getSpeed(i)));
        }
        assertEquals(0.0, error, DELTA);
    }

    /**
     * Test that a vehicle held back goes on from where it is held.
     */
    @Test
    void testHold()
    {
        final double next = traffic.getZ(1);
        traffic.hold(0, FROM - 50.0);

        assertEquals(FROM - 50.0, traffic.getZ(0), DELTA);
        assertEquals(next, traffic.getZ(1), DELTA);

        traffic.update(STEP);

        assertEquals(FROM - 50.0, traffic.getPreviousZ(0), DELTA);
        assertEquals(FROM - 50.0 + traffic.getSpeed(0) * STEP, traffic.getZ(0), DELTA);
    }

    /**
     * Test that a vehicle stops at the smallest distance behind the one held ahead of it in its lane, the other lanes
     * free, and that it goes on with it.
     */
    @Test
    void testQueue()
    {
        final int follower = 0;
        int leader = 1;
        while (traffic.getLane(leader) != traffic.getLane(follower))
        {
            leader++;
        }
        final double held = traffic.getZ(follower) + Traffic.QUEUE * 3.0;
        final int other = traffic.getLane(1) == traffic.getLane(follower) ? 2 : 1;
        final double free = traffic.getZ(other);
        double nearest = Double.MAX_VALUE;
        final int steps = 300;
        for (int i = 0; i < steps; i++)
        {
            traffic.hold(leader, held);
            traffic.update(STEP);
            nearest = Math.min(nearest, traffic.getZ(leader) - traffic.getZ(follower));
        }

        assertEquals(Traffic.QUEUE, nearest, DELTA);
        assertEquals(Traffic.QUEUE, traffic.getZ(leader) - traffic.getZ(follower), DELTA);
        assertEquals(traffic.getPreviousZ(follower), traffic.getZ(follower), DELTA);
        assertEquals(free + traffic.getSpeed(other) * STEP * steps, traffic.getZ(other), 1.0e-6);

        final double before = traffic.getZ(follower);
        traffic.update(STEP);

        assertEquals(before + traffic.getSpeed(follower) * STEP, traffic.getZ(follower), DELTA);
        assertEquals(Traffic.QUEUE, traffic.getZ(leader) - traffic.getZ(follower), DELTA);
    }

    /**
     * Test that the same reset gives the same traffic, even after a run.
     */
    @Test
    void testDeterministic()
    {
        final Traffic other = new Traffic();
        other.reset(0.0, UNTIL, GAP / 3.0);
        other.update(STEP);
        other.reset(FROM, UNTIL, GAP);

        assertEquals(traffic.getCount(), other.getCount());
        int differences = 0;
        for (int i = 0; i < traffic.getCount(); i++)
        {
            if (Double.compare(traffic.getZ(i), other.getZ(i)) != 0
                || Double.compare(traffic.getPreviousZ(i), other.getPreviousZ(i)) != 0
                || traffic.getLane(i) != other.getLane(i)
                || traffic.getKind(i) != other.getKind(i))
            {
                differences++;
            }
        }
        assertEquals(0, differences);
    }
}
