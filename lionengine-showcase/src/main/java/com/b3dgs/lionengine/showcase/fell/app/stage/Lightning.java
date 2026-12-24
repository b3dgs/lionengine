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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.RandomSource;

/**
 * The lightnings of a storm, at times drawn from the seed, and the thunder of each, which comes later and weaker when
 * the lightning is far. A lightning flashes twice in a third of a second, and never more often than every
 * {@value #WAIT_MIN} seconds.
 */
final class Lightning
{
    /** Shortest time between two lightnings, in seconds. */
    static final double WAIT_MIN = 4.5;
    /** Longest time between two lightnings, in seconds. */
    static final double WAIT_MAX = 12.0;
    /** Time the thunder of the nearest lightning takes to come, in seconds. */
    static final double NEAREST = 0.35;
    /** Time the thunder of the farthest lightning takes to come, in seconds. */
    static final double FARTHEST = 2.0;

    /** Strength the thunder of the farthest lightning has lost. */
    private static final double LOSS = 0.65;
    /** End of the first flash, in seconds. */
    private static final double FIRST = 0.07;
    /** Start of the second flash, in seconds. */
    private static final double SECOND = 0.13;
    /** End of the second flash, in seconds. */
    private static final double END = 0.36;
    /** First column of a lightning. */
    private static final double LEFT = 70.0;
    /** Last column of a lightning. */
    private static final double RIGHT = 570.0;

    /** The source. */
    private final RandomSource random = new RandomSource(0L);
    /** Seconds before the next lightning. */
    private double wait;
    /** Seconds since the last lightning. */
    private double age = END;
    /** Seconds before the thunder, {@code 0} when none is due. */
    private double delay;
    /** Strength of the thunder that is due. */
    private double due;
    /** Strength of the thunder heard and not polled. */
    private double heard;
    /** Column of the last lightning. */
    private double column = LEFT;
    /** Shape of the last lightning. */
    private int shape;

    /**
     * Creates a quiet sky.
     */
    Lightning()
    {
        super();
    }

    /**
     * Quiets the sky.
     *
     * @param seed The seed of the lightnings to come.
     */
    void start(long seed)
    {
        random.reseed(seed);
        wait = random.nextDouble(0.0, WAIT_MIN);
        age = END;
        delay = 0.0;
        heard = 0.0;
    }

    /**
     * Advances the sky by a step.
     *
     * @param step The step, in seconds.
     * @param storm Whether the storm is there: no lightning comes without it, but the thunder of the last one does.
     */
    void update(double step, boolean storm)
    {
        age = Math.min(age + step, END);
        if (delay > 0.0)
        {
            delay -= step;
            if (delay <= 0.0)
            {
                delay = 0.0;
                heard = due;
            }
        }
        if (storm)
        {
            wait -= step;
            if (wait <= 0.0)
            {
                strike();
            }
        }
    }

    /**
     * Throws a lightning.
     */
    private void strike()
    {
        final double far = random.nextDouble();
        age = 0.0;
        delay = NEAREST + (FARTHEST - NEAREST) * far;
        due = 1.0 - LOSS * far;
        column = random.nextDouble(LEFT, RIGHT);
        shape = random.nextInt(Integer.MAX_VALUE);
        wait = random.nextDouble(WAIT_MIN, WAIT_MAX);
    }

    /**
     * Returns the light of the last lightning.
     *
     * @return The light, {@code 1} at its height, {@code 0} when it is over.
     */
    double getFlash()
    {
        final double flash;
        if (age < FIRST)
        {
            flash = 1.0;
        }
        else if (age < SECOND)
        {
            flash = 0.0;
        }
        else
        {
            flash = Math.max(0.0, (END - age) / (END - SECOND));
        }
        return flash;
    }

    /**
     * Returns the column of the last lightning.
     *
     * @return The column of the frame.
     */
    double getColumn()
    {
        return column;
    }

    /**
     * Returns the shape of the last lightning.
     *
     * @return A number of {@code 0} or more.
     */
    int getShape()
    {
        return shape;
    }

    /**
     * Returns the thunder heard since the last call, and forgets it.
     *
     * @return Its strength, in {@code (0, 1]}, or {@code 0} for none.
     */
    double pollThunder()
    {
        final double strength = heard;
        heard = 0.0;
        return strength;
    }
}
