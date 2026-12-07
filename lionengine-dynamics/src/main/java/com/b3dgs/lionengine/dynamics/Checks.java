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
package com.b3dgs.lionengine.dynamics;

/**
 * The checks of the arguments of the module: each returns the value or throws an {@link IllegalArgumentException}
 * naming it.
 */
final class Checks
{
    /**
     * Checks a finite value.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @return The value.
     * @throws IllegalArgumentException If the value is not finite.
     */
    static double finite(double value, String name)
    {
        if (!Double.isFinite(value))
        {
            throw new IllegalArgumentException(name + " is not finite: " + value);
        }
        return value;
    }

    /**
     * Checks a value positive or zero and finite.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @return The value.
     * @throws IllegalArgumentException If the value is negative or not finite.
     */
    static double positive(double value, String name)
    {
        if (!Double.isFinite(value) || value < 0.0)
        {
            throw new IllegalArgumentException(name + " is negative or not finite: " + value);
        }
        return value;
    }

    /**
     * Checks a value above zero and finite.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @return The value.
     * @throws IllegalArgumentException If the value is not above zero or not finite.
     */
    static double strictlyPositive(double value, String name)
    {
        if (!Double.isFinite(value) || value <= 0.0)
        {
            throw new IllegalArgumentException(name + " is not positive and finite: " + value);
        }
        return value;
    }

    /**
     * Checks that a dynamic body has a positive density.
     *
     * @param type The type.
     * @param density The density.
     * @throws IllegalArgumentException If the type is dynamic and the density {@code 0}.
     */
    static void dynamic(BodyType type, double density)
    {
        if (type == BodyType.DYNAMIC && density <= 0.0)
        {
            throw new IllegalArgumentException("Dynamic body of zero density");
        }
    }

    /**
     * No instance.
     */
    private Checks()
    {
        throw new UnsupportedOperationException();
    }
}
