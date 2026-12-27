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
 * The values of the particles alive of a {@link ParticleEmitter}, read by index, the oldest first
 * ({@link ParticleEmitter#getParticles()}): what a {@link ParticlePainter} needs to draw a particle (REQ-PART-013,
 * ADR-0541).
 *
 * <p>
 * It is a view, not a copy: it follows the emitter for its whole life, and reading it allocates nothing. The index of a
 * particle is in {@code [0, emitter.getCount())} and changes when an older one is removed. Once the emitter is closed,
 * no particle is left, so that every index is refused.
 * </p>
 *
 * <p>
 * Runtime thread only, as the emitter (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleValues
{
    /** State of the particles, owned by the emitter. */
    private final ParticlePool pool;

    /**
     * Creates the view of the particles of an emitter.
     *
     * @param pool The state of the particles, owned by the emitter.
     */
    ParticleValues(ParticlePool pool)
    {
        super();

        this.pool = pool;
    }

    /**
     * Returns the horizontal velocity of a particle after the last update.
     *
     * @param index The index of the particle, the oldest first.
     * @return The velocity, in meters per second.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, emitter.getCount())}.
     */
    public double getVelocityX(int index)
    {
        pool.checkParticle(index);
        return pool.velocityXs[index];
    }

    /**
     * Returns the vertical velocity of a particle after the last update.
     *
     * @param index The index of the particle, the oldest first.
     * @return The velocity, in meters per second, Y up.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, emitter.getCount())}.
     */
    public double getVelocityY(int index)
    {
        pool.checkParticle(index);
        return pool.velocityYs[index];
    }

    /**
     * Returns the start size a particle drew at its birth, whatever its age.
     *
     * @param index The index of the particle, the oldest first.
     * @return The size, in meters, at least {@code 0}.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, emitter.getCount())}.
     */
    public double getSize(int index)
    {
        pool.checkParticle(index);
        return pool.sizeStarts[index];
    }

    /**
     * Returns the share of its life a particle has lived: its age divided by its life.
     *
     * @param index The index of the particle, the oldest first.
     * @return The share, in {@code [0, 1)}.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, emitter.getCount())}.
     */
    public double getShare(int index)
    {
        pool.checkParticle(index);
        return pool.ages[index] / pool.lives[index];
    }

    /**
     * Returns the way a particle has travelled since it was shown again under a floor
     * ({@link ParticleEmitter#setFloorGap(ParticleRange)}), for an opacity that grows from there.
     *
     * @param index The index of the particle, the oldest first.
     * @return The way, in meters along the path of the particle: {@link Double#POSITIVE_INFINITY} if it was never
     *         hidden, and negative while it is hidden, the way left before it is shown.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, emitter.getCount())}.
     */
    public double getWay(int index)
    {
        pool.checkParticle(index);
        return pool.ways[index];
    }
}
