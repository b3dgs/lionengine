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
 * The velocity the particles of a {@link ParticlePool} have by their start size: that of the largest ones, its opposite
 * for the smallest, and the part of each particle between them (REQ-PART-010, ADR-0531).
 *
 * <p>
 * The parts are allocated once, one by particle, at the index the particle has in the pool. Written by the pool and by
 * {@link ParticleEmitter}; runtime thread only.
 * </p>
 */
final class ParticleSizeVelocity
{
    /** Half, of a range. */
    private static final double HALF = 0.5;

    /**
     * Returns the part of the velocity by size of a particle.
     *
     * @param sizes The range of the start size.
     * @param size The start size of the particle, in meters.
     * @return The place in the range, from {@code -1} for the smallest to {@code 1} for the largest; {@code 0} for a
     *         range of one size.
     */
    private static double partOf(ParticleRange sizes, double size)
    {
        final double middle = (sizes.min() + sizes.max()) * HALF;
        final double reach = sizes.max() - middle;
        return reach > 0.0 ? (size - middle) / reach : 0.0;
    }

    /** Parts of the particles: {@code -1} for the smallest start size, {@code 1} for the largest. */
    final double[] parts;
    /** Horizontal velocity of the largest particles, in meters per second. */
    double x;
    /** Vertical velocity of the largest particles, in meters per second. */
    double y;

    /**
     * Creates a velocity of zero.
     *
     * @param capacity The most particles alive, positive.
     */
    ParticleSizeVelocity(int capacity)
    {
        super();

        parts = new double[capacity];
    }

    /**
     * Sets the velocity of the largest particles.
     *
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    void set(double velocityX, double velocityY)
    {
        x = velocityX;
        y = velocityY;
    }

    /**
     * Gives its part to a new particle.
     *
     * @param i The index of the particle.
     * @param sizes The range of the start size.
     * @param size The start size of the particle, in meters.
     */
    void give(int i, ParticleRange sizes, double size)
    {
        parts[i] = partOf(sizes, size);
    }

    /**
     * Moves the part of a particle to a lower index, over a removed one.
     *
     * @param from The index of the particle.
     * @param to Its new index.
     */
    void move(int from, int to)
    {
        parts[to] = parts[from];
    }

    /**
     * Returns the horizontal velocity a particle has by its size.
     *
     * @param i The index of the particle.
     * @return The velocity, in meters per second.
     */
    double getX(int i)
    {
        return parts[i] * x;
    }

    /**
     * Returns the vertical velocity a particle has by its size.
     *
     * @param i The index of the particle.
     * @return The velocity, in meters per second.
     */
    double getY(int i)
    {
        return parts[i] * y;
    }
}
