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
package com.b3dgs.lionengine.graphics;

/**
 * The state of the particles of an emitter, in parallel arrays of primitives allocated once (REQ-PART-001, ADR-0211).
 *
 * <p>
 * The particles alive are the first {@link #count} of each array, the oldest first; {@link #age(double, double,
 * double, double)} removes those at the end of their life and keeps the order of the others. Read and written by
 * {@link ParticleEmitter} only; runtime thread only.
 * </p>
 */
final class ParticlePool
{
    /** Horizontal positions, in meters. */
    final double[] xs;
    /** Vertical positions, in meters. */
    final double[] ys;
    /** Horizontal positions before the last update. */
    final double[] previousXs;
    /** Vertical positions before the last update. */
    final double[] previousYs;
    /** Horizontal velocities, in meters per second. */
    final double[] velocityXs;
    /** Vertical velocities, in meters per second. */
    final double[] velocityYs;
    /** Ages, in seconds. */
    final double[] ages;
    /** Lives, in seconds. */
    final double[] lives;
    /** Start sizes, in meters. */
    final double[] sizeStarts;
    /** End sizes, in meters. */
    final double[] sizeEnds;
    /** Rotations, in degrees. */
    final double[] rotations;
    /** Rotations before the last update. */
    final double[] previousRotations;
    /** Spins, in degrees per second. */
    final double[] spins;
    /** Frames drawn at random, from the first frame. */
    final int[] frames;
    /** Particles alive. */
    int count;

    /**
     * Creates an empty pool.
     *
     * @param capacity The most particles alive, positive.
     */
    ParticlePool(int capacity)
    {
        super();

        xs = new double[capacity];
        ys = new double[capacity];
        previousXs = new double[capacity];
        previousYs = new double[capacity];
        velocityXs = new double[capacity];
        velocityYs = new double[capacity];
        ages = new double[capacity];
        lives = new double[capacity];
        sizeStarts = new double[capacity];
        sizeEnds = new double[capacity];
        rotations = new double[capacity];
        previousRotations = new double[capacity];
        spins = new double[capacity];
        frames = new int[capacity];
    }

    /**
     * Returns the room left.
     *
     * @return The particles that can still be added.
     */
    int getFree()
    {
        return xs.length - count;
    }

    /**
     * Advances every particle by a step: removes those whose age reaches their life, moves the others.
     *
     * @param seconds The seconds of the step.
     * @param gravityX The horizontal acceleration, in meters per second squared.
     * @param gravityY The vertical acceleration, in meters per second squared.
     * @param slow The factor of the drag: {@code 1 / (1 + drag * seconds)}.
     */
    void age(double seconds, double gravityX, double gravityY, double slow)
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            final double age = ages[i] + seconds;
            if (age < lives[i])
            {
                if (kept != i)
                {
                    move(i, kept);
                }
                ages[kept] = age;
                velocityXs[kept] = (velocityXs[kept] + gravityX * seconds) * slow;
                velocityYs[kept] = (velocityYs[kept] + gravityY * seconds) * slow;
                advance(kept, seconds);
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Moves a particle to a lower index, over a removed one.
     *
     * @param from The index of the particle.
     * @param to Its new index.
     */
    private void move(int from, int to)
    {
        xs[to] = xs[from];
        ys[to] = ys[from];
        velocityXs[to] = velocityXs[from];
        velocityYs[to] = velocityYs[from];
        lives[to] = lives[from];
        sizeStarts[to] = sizeStarts[from];
        sizeEnds[to] = sizeEnds[from];
        rotations[to] = rotations[from];
        spins[to] = spins[from];
        frames[to] = frames[from];
    }

    /**
     * Moves a particle by its velocity and turns it by its spin, keeping where it was.
     *
     * @param i The index of the particle.
     * @param seconds The seconds of the step.
     */
    private void advance(int i, double seconds)
    {
        previousXs[i] = xs[i];
        previousYs[i] = ys[i];
        previousRotations[i] = rotations[i];
        xs[i] += velocityXs[i] * seconds;
        ys[i] += velocityYs[i] * seconds;
        rotations[i] += spins[i] * seconds;
    }
}
