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
 * A driver for the roadster: holds a lane, counters the bends, changes lane before a vehicle and brakes behind one it
 * cannot pass (ADR-0455).
 *
 * <p>
 * It drives the road behind the menu, and the tests use it to check that every difficulty can be won. It reads the run
 * and gives the inputs of a player; it holds no state but its lane, so the same run gives the same drive.
 * </p>
 *
 * @since 11.0.0
 */
public final class Pilot
{
    /** Distance ahead a vehicle is seen from, in meters. */
    private static final double LOOK = 120.0;
    /** Distance behind the roadster a vehicle still blocks a lane, in meters. */
    private static final double BEHIND = 9.0;
    /** Distance ahead a vehicle blocks a lane change, in meters. */
    private static final double BESIDE = 14.0;
    /** Clearance a lane must offer over the current one to be taken, in meters. */
    private static final double BETTER = 10.0;
    /** Steering per meter between the roadster and the middle of its lane. */
    private static final double GAIN = 0.8;
    /** Distance to a vehicle ahead from which the pilot brakes, in meters. */
    private static final double BRAKE_GAP = 18.0;
    /** Distance across the road within which a vehicle ahead is in the way, in meters. */
    private static final double IN_THE_WAY = 2.3;

    /** Clearance of each lane: the distance to its first vehicle, at most the distance looked at. */
    private final double[] clearance = new double[Traffic.LANES];
    /** Lane held. */
    private int lane = 1;
    /** Steering asked for. */
    private double steer;
    /** {@code true} while the brake is asked for. */
    private boolean brake;

    /**
     * Creates the pilot, in the middle lane.
     */
    public Pilot()
    {
        super();
    }

    /**
     * Reads the run and chooses the inputs of the next step.
     *
     * @param race The run.
     */
    public void update(Race race)
    {
        look(race);
        choose();
        final double speed = race.getSpeed();
        final Course course = race.getCourse();
        final double ratio = speed / Tuning.MAX_SPEED;
        final double grip = Math.clamp(speed / Tuning.STEER_FULL, 1.0 / Tuning.STEER_FULL, 1.0);
        final double drift = course.getBend(course.getSegment(race.getZ())) * Tuning.CENTRIFUGAL * ratio * ratio;
        final double error = Traffic.getLaneX(lane) - race.getX();
        steer = Math.clamp(error * GAIN + drift / (Tuning.STEER_SPEED * grip), -1.0, 1.0);
    }

    /**
     * Measures the clearance of each lane and tells whether a vehicle ahead is in the way.
     *
     * @param race The run.
     */
    private void look(Race race)
    {
        final Traffic traffic = race.getTraffic();
        for (int i = 0; i < Traffic.LANES; i++)
        {
            clearance[i] = LOOK;
        }
        brake = false;
        for (int i = 0; i < traffic.getCount(); i++)
        {
            final double ahead = traffic.getZ(i) - race.getZ();
            if (ahead > -BEHIND && ahead < LOOK)
            {
                final int other = traffic.getLane(i);
                clearance[other] = Math.clamp(ahead, 0.0, clearance[other]);
                final boolean close = ahead > 0.0 && ahead < BRAKE_GAP && race.getSpeed() > traffic.getSpeed(i);
                brake |= close && Math.abs(traffic.getX(i) - race.getX()) < IN_THE_WAY;
            }
        }
    }

    /**
     * Changes lane when a neighbor lane is clearer than the one held and free beside the roadster.
     */
    private void choose()
    {
        int best = lane;
        for (int other = lane - 1; other <= lane + 1; other += 2)
        {
            final boolean exists = other >= 0 && other < Traffic.LANES;
            if (exists && clearance[other] > BESIDE && clearance[other] > clearance[best] + BETTER)
            {
                best = other;
            }
        }
        if (clearance[lane] < LOOK)
        {
            lane = best;
        }
    }

    /**
     * Returns the steering asked for.
     *
     * @return The steering, in {@code [-1, 1]}, negative to the left.
     */
    public double getSteer()
    {
        return steer;
    }

    /**
     * Tells whether the brake is asked for.
     *
     * @return {@code true} while a vehicle ahead is in the way and slower.
     */
    public boolean isBrake()
    {
        return brake;
    }
}
