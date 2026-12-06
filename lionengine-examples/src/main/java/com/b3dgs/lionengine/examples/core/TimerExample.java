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
package com.b3dgs.lionengine.examples.core;

import com.b3dgs.lionengine.Timer;

/**
 * Spawns on a repeating timer and gates an ability with a cooldown, in the update steps of a game (REQ-TWEEN-003,
 * ADR-0017, ADR-0194).
 *
 * <p>
 * A spawner fires every {@link #SPAWN_SECONDS} s over {@link #RUN_SECONDS} s, the game reading the count returned by
 * {@link Timer#update(double)} in its own update. An ability is used at the first step, then a one-shot timer of
 * {@link #COOLDOWN_SECONDS} s blocks it while {@link Timer#isRunning()}. Last, a hitch of {@link #HITCH_SECONDS} s in
 * one step fires the spawner three times and keeps its remainder, as the game loop does. The steps are a power of two
 * of a second so that the counts are exact. Nothing is called back and nothing reads a clock. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class TimerExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 64.0;
    /** Period of the spawner, in seconds. */
    public static final double SPAWN_SECONDS = 0.25;
    /** Duration of the run, in seconds. */
    public static final double RUN_SECONDS = 4.0;
    /** Cooldown of the ability, in seconds. */
    public static final double COOLDOWN_SECONDS = 1.0;
    /** Duration of the hitch, in seconds: three periods and a half of the spawner. */
    public static final double HITCH_SECONDS = 0.875;

    /**
     * Private constructor.
     */
    private TimerExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example: the spawner, the cooldown, then the hitch.
     *
     * @return The values of the run.
     */
    public static Result run()
    {
        final Timer spawner = new Timer();
        final Timer cooldown = new Timer();
        spawner.start(SPAWN_SECONDS, true);
        cooldown.start(COOLDOWN_SECONDS, false);

        int spawned = 0;
        int cooldownSteps = 0;
        final int steps = (int) (RUN_SECONDS / STEP_SECONDS);
        for (int step = 0; step < steps; step++)
        {
            spawned += spawner.update(STEP_SECONDS);
            cooldown.update(STEP_SECONDS);
            if (cooldown.isRunning())
            {
                cooldownSteps++;
            }
        }

        final int hitchSpawned = spawner.update(HITCH_SECONDS);
        return new Result(spawned, cooldownSteps, hitchSpawned, spawner.getRemaining());
    }

    /**
     * Result of the example.
     *
     * @param spawned The spawns of the run.
     * @param cooldownSteps The steps during which the ability stayed blocked.
     * @param hitchSpawned The spawns of the hitch step.
     * @param remaining The seconds left before the next spawn, after the hitch.
     * @since 11.0.0
     */
    public record Result(int spawned, int cooldownSteps, int hitchSpawned, double remaining)
    {
        // Value type of the example.
    }
}
