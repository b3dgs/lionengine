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

import static org.junit.jupiter.api.Assertions.fail;

import java.util.function.Predicate;

/**
 * Drives a {@link Race} without a scene until something happens, for the tests that need a run in a given state.
 */
public final class Drives
{
    /** An update step, in seconds. */
    public static final double STEP = 1.0 / 60.0;

    /** Steps after which a drive is given up: five minutes of play, longer than a whole run. */
    private static final int LIMIT = 5 * 60 * 60;
    /** Steering per meter from the place aimed at. */
    private static final double GAIN = 0.8;

    /**
     * Drives with the {@link Pilot}, full throttle, until the run is in a state.
     *
     * @param race The run.
     * @param until The state.
     */
    public static void pilot(Race race, Predicate<Race> until)
    {
        final Pilot pilot = new Pilot();
        for (int i = 0; i < LIMIT; i++)
        {
            pilot.update(race);
            race.update(pilot.getSteer(), !pilot.isBrake(), pilot.isBrake(), false, STEP);
            if (until.test(race))
            {
                return;
            }
        }
        fail("Not reached by the pilot at " + race.getZ());
    }

    /**
     * Holds the same inputs until the run is in a state.
     *
     * @param race The run.
     * @param steer The steering.
     * @param gas {@code true} to hold the throttle.
     * @param until The state.
     */
    public static void hold(Race race, double steer, boolean gas, Predicate<Race> until)
    {
        for (int i = 0; i < LIMIT; i++)
        {
            race.update(steer, gas, false, false, STEP);
            if (until.test(race))
            {
                return;
            }
        }
        fail("Not reached at " + race.getZ());
    }

    /**
     * Drives full throttle toward the next vehicle until the run is in a state.
     *
     * @param race The run.
     * @param offset The distance kept from the axis of the vehicle, on the side of the middle of the road.
     * @param until The state.
     */
    public static void chase(Race race, double offset, Predicate<Race> until)
    {
        for (int i = 0; i < LIMIT; i++)
        {
            race.update(aim(race, offset), true, false, false, STEP);
            if (until.test(race))
            {
                return;
            }
        }
        fail("Not reached by the chase at " + race.getZ());
    }

    /**
     * Returns the steering toward the next vehicle.
     *
     * @param race The run.
     * @param offset The distance kept from the axis of the vehicle, on the side of the middle of the road.
     * @return The steering, which counters the bend too.
     */
    public static double aim(Race race, double offset)
    {
        final Traffic traffic = race.getTraffic();
        double target = 0.0;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < traffic.getCount(); i++)
        {
            final double ahead = traffic.getZ(i) - race.getZ();
            if (ahead > -Tuning.CONTACT_LENGTH && ahead < nearest)
            {
                nearest = ahead;
                final double lane = traffic.getX(i);
                target = lane > 0.0 ? lane - offset : lane + offset;
            }
        }
        final double ratio = race.getSpeed() / Tuning.MAX_SPEED;
        final double bend = race.getCourse().getBend(race.getCourse().getSegment(race.getZ()));
        final double drift = bend * Tuning.CENTRIFUGAL * ratio * ratio / Tuning.STEER_SPEED;
        return Math.clamp((target - race.getX()) * GAIN + drift, -1.0, 1.0);
    }

    /**
     * Tells whether the last step of a run had an event.
     *
     * @param event The event.
     * @return The state of a run after a step with that event.
     */
    public static Predicate<Race> on(int event)
    {
        return race -> (race.getEvents() & event) != 0;
    }

    /**
     * Private constructor.
     */
    private Drives()
    {
        throw new UnsupportedOperationException();
    }
}
