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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.RandomSource;

/**
 * The waves of a flight: what comes from the right of the world, and when.
 *
 * <p>
 * A wave comes each time the wait is over; the wait shortens from the start to the end of the flight. The random
 * generator of the world draws each wave: a rock, three pebbles, a row of four drones weaving one after the other
 * around the same line (each starts where its weave is at its time, so the row is a wave), or, once a quarter of the
 * flight is done, a wasp. The same seed gives the same flight on every platform.
 * </p>
 */
final class Waves
{
    /** Percent. */
    private static final int PERCENT = 100;
    /** Chance of a wasp, in percent, once they come. */
    private static final int WASP_CHANCE = 22;
    /** Chance of a row of drones, in percent, the wasps included. */
    private static final int DRONE_CHANCE = 55;
    /** Chance of a rock, in percent, the wasps and the drones included; pebbles otherwise. */
    private static final int ROCK_CHANCE = 80;
    /** Part of the flight from which the wasps come. */
    private static final double WASP_FROM = 0.25;
    /** Drones of a row. */
    private static final int ROW = 4;
    /** Pebbles of a group. */
    private static final int GROUP = 3;
    /** Distance between two foes of a row, in meters. */
    private static final double ROW_GAP = 1.4;
    /** Time between the weaves of two drones of a row, in seconds. */
    private static final double ROW_DELAY = 0.3;
    /** Margin of a rock or a wasp to the top and the bottom of the world, in meters. */
    private static final double MARGIN = 1.5;
    /** Margin of the line of a row of drones to the top and the bottom of the world, in meters. */
    private static final double DRONE_MARGIN = 2.4;
    /** Range of the drift speed of a rock above its slowest, in meters per second. */
    private static final double ROCK_RANGE = 1.6;
    /** Range of the drift speed of a pebble above its slowest, in meters per second. */
    private static final double PEBBLE_RANGE = 2.0;
    /** Largest vertical speed of a pebble, in meters per second. */
    private static final double PEBBLE_RISE = 1.5;

    /** The objects. */
    private final Sky sky;
    /** The random generator. */
    private final RandomSource random;
    /** Time left before the next wave, in seconds. */
    private double wait = Tuning.WAVE_GAP_START / 2.0;

    /**
     * Creates the waves of a flight.
     *
     * @param sky The objects.
     */
    Waves(Sky sky)
    {
        this.sky = sky;
        random = sky.getRandom();
    }

    /**
     * Counts the wait down and sends the next wave when it is over.
     *
     * @param progress The part of the flight done, from {@code 0} to {@code 1}.
     * @param seconds The time of the step, in seconds.
     */
    void update(double progress, double seconds)
    {
        wait -= seconds;
        if (wait <= 0.0)
        {
            wait += Tuning.WAVE_GAP_START + (Tuning.WAVE_GAP_END - Tuning.WAVE_GAP_START) * progress;
            send(progress);
        }
    }

    /**
     * Sends a wave.
     *
     * @param progress The part of the flight done, from {@code 0} to {@code 1}.
     */
    private void send(double progress)
    {
        final int draw = random.nextInt(PERCENT);
        if (draw < WASP_CHANCE && progress >= WASP_FROM)
        {
            sky.addFoe(Kind.WASP, Tuning.SPAWN_X, between(MARGIN), -Tuning.WASP_SPEED, 0.0);
        }
        else if (draw < DRONE_CHANCE)
        {
            final double line = between(DRONE_MARGIN);
            for (int i = 0; i < ROW; i++)
            {
                final double age = -i * ROW_DELAY;
                final double y = line + Tuning.WEAVE * Math.sin(age * Tuning.WEAVE_PULSE);
                sky.addFoe(Kind.DRONE, Tuning.SPAWN_X + i * ROW_GAP, y, -Tuning.DRONE_SPEED, 0.0).setAge(age);
            }
        }
        else if (draw < ROCK_CHANCE)
        {
            addStone(Kind.ROCK, Tuning.SPAWN_X, between(MARGIN), Tuning.ROCK_SPEED + random.nextDouble() * ROCK_RANGE);
        }
        else
        {
            for (int i = 0; i < GROUP; i++)
            {
                final double speed = Tuning.PEBBLE_SPEED + random.nextDouble() * PEBBLE_RANGE;
                addStone(Kind.PEBBLE, Tuning.SPAWN_X + i * ROW_GAP, between(MARGIN), speed);
            }
        }
    }

    /**
     * Sends a stone drifting left, a little up or down, spinning one way or the other.
     *
     * @param kind The kind, a rock or a pebble.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param speed The speed to the left, in meters per second.
     */
    private void addStone(Kind kind, double x, double y, double speed)
    {
        final double rise = (random.nextDouble() * 2.0 - 1.0) * PEBBLE_RISE;
        final double spin = (random.nextDouble() * 2.0 - 1.0) * Tuning.SPIN;
        sky.addFoe(kind, x, y, -speed, kind == Kind.ROCK ? rise / 2.0 : rise).setSpin(spin);
    }

    /**
     * Draws a height inside the world.
     *
     * @param margin The distance kept to the top and the bottom, in meters.
     * @return The height, in meters.
     */
    private double between(double margin)
    {
        return margin + random.nextDouble() * (Tuning.HEIGHT - 2.0 * margin);
    }
}
