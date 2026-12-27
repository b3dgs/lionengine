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
 * The landings of the last update of a {@link ParticlePool}: where each particle landed and the size it had there, the
 * oldest particle first (REQ-PART-006, ADR-0508, ADR-0531).
 *
 * <p>
 * The room is allocated once. Written by the pool and read by {@link ParticleEmitter}; runtime thread only.
 * </p>
 */
final class ParticleLandings
{
    /** Values of a landing in {@link #places}. */
    private static final int STRIDE = 3;

    /** The horizontal position, the height then the size of each landing, in meters: {@link #STRIDE} values. */
    private final double[] places;
    /** Number of landings. */
    private int count;

    /**
     * Creates the room of the landings.
     *
     * @param capacity The most landings of an update, positive.
     */
    ParticleLandings(int capacity)
    {
        super();

        places = new double[capacity * STRIDE];
    }

    /**
     * Adds a landing; there is room for it.
     *
     * @param x The horizontal position, in meters.
     * @param y The height, in meters.
     * @param size The size of the particle there, in meters.
     */
    void add(double x, double y, double size)
    {
        final int place = count * STRIDE;
        places[place] = x;
        places[place + 1] = y;
        places[place + 2] = size;
        count++;
    }

    /**
     * Forgets the landings.
     */
    void clear()
    {
        count = 0;
    }

    /**
     * Returns the number of landings.
     *
     * @return The count, at least {@code 0}.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the horizontal position of a landing.
     *
     * @param index The index of the landing.
     * @return The position, in meters.
     * @throws IndexOutOfBoundsException If no landing has this index.
     */
    double getX(int index)
    {
        return get(index, 0);
    }

    /**
     * Returns the height of a landing.
     *
     * @param index The index of the landing.
     * @return The height, in meters.
     * @throws IndexOutOfBoundsException If no landing has this index.
     */
    double getY(int index)
    {
        return get(index, 1);
    }

    /**
     * Returns the size a particle had when it landed.
     *
     * @param index The index of the landing.
     * @return The size, in meters.
     * @throws IndexOutOfBoundsException If no landing has this index.
     */
    double getSize(int index)
    {
        return get(index, 2);
    }

    /**
     * Returns a value of a landing.
     *
     * @param index The index of the landing.
     * @param value The place of the value in the landing, below {@link #STRIDE}.
     * @return The value.
     * @throws IndexOutOfBoundsException If no landing has this index.
     */
    private double get(int index, int value)
    {
        ParticleLook.checkIndex("Landing", index, count);
        return places[index * STRIDE + value];
    }
}
