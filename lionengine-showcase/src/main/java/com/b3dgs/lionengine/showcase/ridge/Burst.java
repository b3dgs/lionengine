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
package com.b3dgs.lionengine.showcase.ridge;

/**
 * The strength of a blast.
 *
 * @param radius The radius of the ground it digs, in meters; it hurts up to {@value Tuning#BLAST_REACH} times further.
 * @param damage The damage at its center, in points of health.
 * @param push The speed it gives a cart at its center, in meters per second.
 */
record Burst(double radius, double damage, double push)
{
    /** The blast of a cart that bursts. */
    static final Burst WRECK = new Burst(Tuning.WRECK_RADIUS, Tuning.WRECK_DAMAGE, Tuning.WRECK_PUSH);

    /**
     * Returns the part of the strength left at a distance.
     *
     * @param distance The distance from the center, in meters.
     * @return {@code 1} at the center down to {@code 0} at the reach and beyond.
     */
    double getPart(double distance)
    {
        return radius > 0.0 ? Math.max(0.0, 1.0 - distance / (Tuning.BLAST_REACH * radius)) : 0.0;
    }

    /**
     * Returns the damage at a distance.
     *
     * @param distance The distance from the center, in meters, below the reach.
     * @return The damage, at least {@code 1}.
     */
    int getDamage(double distance)
    {
        return Math.max(1, (int) Math.round(damage * getPart(distance)));
    }
}
