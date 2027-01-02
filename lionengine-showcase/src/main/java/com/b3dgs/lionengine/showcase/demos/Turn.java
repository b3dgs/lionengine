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
package com.b3dgs.lionengine.showcase.demos;

import com.b3dgs.lionengine.Angles;

/**
 * The sine and the cosine of an angle in radians that allocate nothing, by {@link Angles}: those of the JDK may
 * allocate an array at each call, depending on what ran before (ADR-0292).
 *
 * @since 11.0.0
 */
public final class Turn
{
    /**
     * Returns the sine of an angle.
     *
     * @param radians The angle, in radians.
     * @return The sine.
     */
    public static double sin(double radians)
    {
        return Angles.sin(Math.toDegrees(radians));
    }

    /**
     * Returns the cosine of an angle.
     *
     * @param radians The angle, in radians.
     * @return The cosine.
     */
    public static double cos(double radians)
    {
        return Angles.cos(Math.toDegrees(radians));
    }

    /**
     * Private constructor.
     */
    private Turn()
    {
        throw new UnsupportedOperationException();
    }
}
