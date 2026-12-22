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

/**
 * The traffic: vehicles going the same way as the roadster, each in its lane at the speed of that lane, the left lane
 * the fastest (ADR-0454).
 *
 * <p>
 * The vehicles are spread along the road at the start of a run from a fixed sequence of numbers and the difficulty,
 * in the order of their distance, never two in one lane closer than the smallest gap. They keep their lane and its
 * speed, and a vehicle held back by the roadster holds back the one that follows it in its lane, about
 * {@value #QUEUE} m behind (a step of the lane less, the leader being held after the follower moved): two of one lane
 * never meet. Their state is kept in arrays, nothing is allocated after the creation.
 * </p>
 */
final class Traffic
{
    /** Number of kinds of vehicles, the cells of their sheet. */
    static final int KINDS = 8;
    /** Number of lanes. */
    static final int LANES = 3;
    /** Most vehicles on the road. */
    static final int CAPACITY = 160;
    /** Smallest distance between two vehicles of one lane, middle to middle, in meters. */
    static final double QUEUE = 6.0;

    /** First kind of the heavy vehicles, which keep out of the fast lane. */
    private static final int HEAVY = 4;
    /** Smallest part of the mean gap between two vehicles. */
    private static final double GAP_MIN = 0.45;
    /** Part of the mean gap drawn from the sequence. */
    private static final double GAP_SPREAD = 1.1;
    /** Values of a draw of the sequence. */
    private static final int DRAW = 1000;
    /** Multiplier of the sequence of numbers. */
    private static final long MULTIPLIER = 6364136223846793005L;
    /** Increment of the sequence of numbers. */
    private static final long INCREMENT = 1442695040888963407L;
    /** Bits dropped from a number of the sequence. */
    private static final int SHIFT = 33;
    /** First number of the sequence. */
    private static final long SEED = 454L;

    /** Distances of the vehicles along the road. */
    private final double[] distances = new double[CAPACITY];
    /** Distances of the vehicles before the last step. */
    private final double[] previous = new double[CAPACITY];
    /** Lanes of the vehicles, {@code 0} the left one. */
    private final int[] vehicleLanes = new int[CAPACITY];
    /** Kinds of the vehicles. */
    private final int[] vehicleKinds = new int[CAPACITY];
    /** Vehicle ahead of each vehicle in its lane, {@code -1} for none. */
    private final int[] leaders = new int[CAPACITY];
    /** Last vehicle placed in each lane, {@code -1} for none. */
    private final int[] last = new int[LANES];
    /** Number of vehicles. */
    private int count;
    /** Last number of the sequence. */
    private long sequence;

    /**
     * Creates the traffic, empty.
     */
    Traffic()
    {
        super();
    }

    /**
     * Returns the distance of a lane from the axis.
     *
     * @param lane The lane, {@code 0} the left one.
     * @return The distance of its middle, in meters, negative to the left.
     */
    static double getLaneX(int lane)
    {
        return (lane - 1) * Tuning.LANE;
    }

    /**
     * Returns the speed of a lane.
     *
     * @param lane The lane, {@code 0} the left one.
     * @return The speed of its vehicles, in meters per second.
     */
    static double getLaneSpeed(int lane)
    {
        return Tuning.TRAFFIC_SLOW + (LANES - 1 - lane) * Tuning.TRAFFIC_STEP;
    }

    /**
     * Spreads the vehicles along the road for a run.
     *
     * @param from The distance of the first vehicle.
     * @param until The distance no vehicle starts beyond.
     * @param gap The mean distance between two vehicles, in meters.
     */
    void reset(double from, double until, double gap)
    {
        sequence = SEED;
        count = 0;
        for (int i = 0; i < LANES; i++)
        {
            last[i] = -1;
        }
        double z = from;
        int lane = 1;
        while (z < until && count < CAPACITY)
        {
            final int kind = next(KINDS);
            final int free = (lane + 1 + next(LANES - 1)) % LANES;
            lane = kind >= HEAVY && free == 0 ? 1 + next(LANES - 1) : free;
            distances[count] = z;
            previous[count] = z;
            vehicleLanes[count] = lane;
            vehicleKinds[count] = kind;
            leaders[count] = -1;
            if (last[lane] >= 0)
            {
                leaders[last[lane]] = count;
            }
            last[lane] = count;
            count++;
            z += gap * (GAP_MIN + GAP_SPREAD * next(DRAW) / DRAW);
        }
    }

    /**
     * Returns the next number of the sequence.
     *
     * @param bound The number of values.
     * @return A number in {@code [0, bound)}.
     */
    private int next(int bound)
    {
        sequence = sequence * MULTIPLIER + INCREMENT;
        return (int) ((sequence >>> SHIFT) % bound);
    }

    /**
     * Moves the vehicles by one update step, the farthest first: each one goes at the speed of its lane, and no
     * nearer to the vehicle ahead of it in its lane than the smallest distance.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        for (int i = count - 1; i >= 0; i--)
        {
            previous[i] = distances[i];
            final double moved = distances[i] + getLaneSpeed(vehicleLanes[i]) * stepSeconds;
            distances[i] = leaders[i] < 0 ? moved : Math.min(moved, distances[leaders[i]] - QUEUE);
        }
    }

    /**
     * Holds a vehicle back, behind something slower.
     *
     * @param index The vehicle.
     * @param z The distance it is held at.
     */
    void hold(int index, double z)
    {
        distances[index] = z;
    }

    /**
     * Returns the number of vehicles.
     *
     * @return The number of vehicles of the run.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the distance of a vehicle along the road.
     *
     * @param index The vehicle, in {@code [0, getCount())}.
     * @return The distance of its middle from the first meter of the road.
     */
    double getZ(int index)
    {
        return distances[index];
    }

    /**
     * Returns the distance of a vehicle before the last step.
     *
     * @param index The vehicle, in {@code [0, getCount())}.
     * @return The distance of its middle from the first meter of the road, a step ago.
     */
    double getPreviousZ(int index)
    {
        return previous[index];
    }

    /**
     * Returns the place of a vehicle across the road.
     *
     * @param index The vehicle, in {@code [0, getCount())}.
     * @return Its distance from the axis, in meters, negative to the left.
     */
    double getX(int index)
    {
        return getLaneX(vehicleLanes[index]);
    }

    /**
     * Returns the lane of a vehicle.
     *
     * @param index The vehicle, in {@code [0, getCount())}.
     * @return Its lane, {@code 0} the left one.
     */
    int getLane(int index)
    {
        return vehicleLanes[index];
    }

    /**
     * Returns the speed of a vehicle.
     *
     * @param index The vehicle, in {@code [0, getCount())}.
     * @return Its speed, in meters per second.
     */
    double getSpeed(int index)
    {
        return getLaneSpeed(vehicleLanes[index]);
    }

    /**
     * Returns the kind of a vehicle.
     *
     * @param index The vehicle, in {@code [0, getCount())}.
     * @return Its kind, the cell of its picture, in {@code [0, KINDS)}.
     */
    int getKind(int index)
    {
        return vehicleKinds[index];
    }
}
