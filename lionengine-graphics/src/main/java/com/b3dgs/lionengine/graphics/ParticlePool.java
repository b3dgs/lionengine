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
 * The state of the particles of an emitter, in parallel arrays of primitives allocated once (REQ-PART-001,
 * REQ-PART-006, REQ-PART-007, REQ-PART-010, REQ-PART-011, ADR-0211, ADR-0508, ADR-0509, ADR-0512).
 *
 * <p>
 * The particles alive are the first {@link #count} of each array, the oldest first;
 * {@link #update(double, ParticleDefinition, double, double)} removes those at the end of their life, or that die on
 * the ground, {@link #keepInside(double, double, double, double)} those outside a rectangle, {@link #keepAboveGround()}
 * those under their ground, and all three keep the order of the others. Read and written by {@link ParticleEmitter}
 * only; runtime thread only.
 * </p>
 */
final class ParticlePool
{
    /** Bounces of a particle that landed. */
    private static final int LANDED = -1;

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
    /** Bounces made on the ground, {@link #LANDED} once a particle landed. */
    final int[] bounces;
    /** Places of the grounds of the particles between the two heights, {@code 0} at the lowest, below {@code 1}. */
    final double[] depths;
    /** Horizontal positions where particles landed in the last update, in meters: the first {@link #landings}. */
    final double[] landingXs;
    /** Heights where they landed, in meters. */
    final double[] landingYs;
    /** Lowest height of the ground, in meters; {@link ParticleEmitter#NO_GROUND} for none. */
    double groundLow = ParticleEmitter.NO_GROUND;
    /** Highest height of the ground, in meters, at least the lowest one; the same for one height and for no ground. */
    double groundHigh = ParticleEmitter.NO_GROUND;
    /** Particles alive. */
    int count;
    /** Particles that landed in the last update. */
    int landings;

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
        bounces = new int[capacity];
        depths = new double[capacity];
        landingXs = new double[capacity];
        landingYs = new double[capacity];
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
     * Advances every particle by a step: removes those whose age reaches their life, moves the others, and makes those
     * that reach the ground bounce or land.
     *
     * @param seconds The seconds of the step.
     * @param definition The definition of the particles.
     * @param windX The horizontal velocity of the air, in meters per second.
     * @param windY The vertical velocity of the air, in meters per second.
     */
    void update(double seconds, ParticleDefinition definition, double windX, double windY)
    {
        final double drag = definition.getDrag();
        final double slow = 1.0 / (1.0 + drag * seconds);
        final double gainX = (definition.getGravityX() + drag * windX) * seconds;
        final double gainY = (definition.getGravityY() + drag * windY) * seconds;
        landings = 0;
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
                accelerate(kept, gainX, gainY, slow);
                if (advance(kept, seconds, definition, groundOf(kept)))
                {
                    kept++;
                }
            }
        }
        count = kept;
    }

    /**
     * Removes the particles outside a rectangle, its edges inside.
     *
     * @param left The left edge, in meters.
     * @param bottom The bottom edge, in meters.
     * @param right The right edge, in meters.
     * @param top The top edge, in meters.
     */
    void keepInside(double left, double bottom, double right, double top)
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            final boolean inWidth = xs[i] >= left && xs[i] <= right;
            if (inWidth && ys[i] >= bottom && ys[i] <= top)
            {
                if (kept != i)
                {
                    move(i, kept);
                }
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Tells whether the ground has a depth: a height by particle, between two.
     *
     * @return {@code false} for a ground of one height and for no ground.
     */
    boolean hasDepth()
    {
        return groundHigh > groundLow;
    }

    /**
     * Removes the particles in flight that are under the ground they are to land on.
     */
    void keepAboveGround()
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            if (bounces[i] == LANDED || ys[i] >= groundOf(i))
            {
                if (kept != i)
                {
                    move(i, kept);
                }
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Returns the height of the ground of a particle.
     *
     * @param i The index of the particle.
     * @return The height, in meters; {@link ParticleEmitter#NO_GROUND} for none.
     */
    private double groundOf(int i)
    {
        return hasDepth() ? groundLow + (groundHigh - groundLow) * depths[i] : groundLow;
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
        previousXs[to] = previousXs[from];
        previousYs[to] = previousYs[from];
        previousRotations[to] = previousRotations[from];
        ages[to] = ages[from];
        velocityXs[to] = velocityXs[from];
        velocityYs[to] = velocityYs[from];
        lives[to] = lives[from];
        sizeStarts[to] = sizeStarts[from];
        sizeEnds[to] = sizeEnds[from];
        rotations[to] = rotations[from];
        spins[to] = spins[from];
        frames[to] = frames[from];
        bounces[to] = bounces[from];
        depths[to] = depths[from];
    }

    /**
     * Accelerates a particle that did not land.
     *
     * @param i The index of the particle.
     * @param gainX The horizontal velocity the gravity and the air give it in the step, in meters per second.
     * @param gainY The vertical velocity the gravity and the air give it in the step, in meters per second.
     * @param slow The factor of the drag: {@code 1 / (1 + drag * seconds)}.
     */
    private void accelerate(int i, double gainX, double gainY, double slow)
    {
        if (bounces[i] != LANDED)
        {
            velocityXs[i] = (velocityXs[i] + gainX) * slow;
            velocityYs[i] = (velocityYs[i] + gainY) * slow;
        }
    }

    /**
     * Moves a particle by its velocity and turns it by its spin, up to the ground if it reaches it, keeping where it
     * was. A particle that landed stays.
     *
     * @param i The index of the particle.
     * @param seconds The seconds of the step.
     * @param definition The definition of the particles.
     * @param ground The height of the ground of the particle, in meters.
     * @return {@code true} if the particle lives on, {@code false} if it died on the ground.
     */
    private boolean advance(int i, double seconds, ParticleDefinition definition, double ground)
    {
        previousXs[i] = xs[i];
        previousYs[i] = ys[i];
        previousRotations[i] = rotations[i];
        boolean alive = true;
        if (bounces[i] != LANDED)
        {
            final double rise = velocityYs[i] * seconds;
            if (rise < 0.0 && ys[i] + rise <= ground)
            {
                // A particle already under the ground is put on it at once.
                final double before = seconds * Math.clamp((ground - ys[i]) / rise, 0.0, 1.0);
                xs[i] += velocityXs[i] * before;
                ys[i] = ground;
                rotations[i] += spins[i] * before;
                alive = meetGround(i, definition);
            }
            else
            {
                xs[i] += velocityXs[i] * seconds;
                ys[i] += rise;
                rotations[i] += spins[i] * seconds;
            }
        }
        return alive;
    }

    /**
     * Makes a particle that reached the ground bounce, or land once its bounces are used.
     *
     * @param i The index of the particle.
     * @param definition The definition of the particles.
     * @return {@code true} if the particle lives on, {@code false} if it dies.
     */
    private boolean meetGround(int i, ParticleDefinition definition)
    {
        final boolean bounced = bounces[i] < definition.getBounces();
        if (bounced)
        {
            final double kept = 1.0 - definition.getFriction();
            bounces[i]++;
            velocityXs[i] *= kept;
            velocityYs[i] *= -definition.getRestitution();
            spins[i] *= kept;
        }
        else
        {
            bounces[i] = LANDED;
            landingXs[landings] = xs[i];
            landingYs[landings] = ys[i];
            landings++;
        }
        return bounced || definition.getContact() == ParticleContact.STAY;
    }
}
