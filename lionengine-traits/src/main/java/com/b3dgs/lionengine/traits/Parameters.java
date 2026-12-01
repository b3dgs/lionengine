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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.Configuration;

/**
 * Reads and checks the parameters of the standard trait factories (REQ-RT-007, REQ-DEF-002, ADR-0136).
 *
 * <p>
 * Every check reports a range error with {@link Configuration#createError(String, String)}, so that the definition
 * error names the registry id and the parameter. The JSON reader of {@code core} refuses a number that overflows a
 * {@code double} (it has no {@code NaN} or infinity), so every value read here is finite.
 * </p>
 */
final class Parameters
{
    /**
     * Reads a required number.
     *
     * @param parameters The parameter object.
     * @param name The parameter name.
     * @return The value.
     */
    static double finite(Configuration parameters, String name)
    {
        return parameters.getDouble(name);
    }

    /**
     * Reads an optional number.
     *
     * @param parameters The parameter object.
     * @param name The parameter name.
     * @param defaultValue The value when missing.
     * @return The value, or the default.
     */
    static double finite(Configuration parameters, String name, double defaultValue)
    {
        return parameters.getDouble(name, defaultValue);
    }

    /**
     * Reads a required number, positive or zero.
     *
     * @param parameters The parameter object.
     * @param name The parameter name.
     * @return The value.
     */
    static double positive(Configuration parameters, String name)
    {
        return checkPositive(parameters, name, parameters.getDouble(name));
    }

    /**
     * Reads an optional number, positive or zero.
     *
     * @param parameters The parameter object.
     * @param name The parameter name.
     * @param defaultValue The value when missing, positive or zero.
     * @return The value, or the default.
     */
    static double positive(Configuration parameters, String name, double defaultValue)
    {
        return checkPositive(parameters, name, parameters.getDouble(name, defaultValue));
    }

    /**
     * Reads an optional number, positive or zero, that may be unlimited.
     *
     * @param parameters The parameter object.
     * @param name The parameter name.
     * @return The value, {@link Double#POSITIVE_INFINITY} when missing.
     */
    static double limit(Configuration parameters, String name)
    {
        return checkPositive(parameters, name, parameters.getDouble(name, Double.POSITIVE_INFINITY));
    }

    /**
     * Reads an optional factor in [0, 1].
     *
     * @param parameters The parameter object.
     * @param name The parameter name.
     * @param defaultValue The value when missing.
     * @return The value, or the default.
     */
    static double factor(Configuration parameters, String name, double defaultValue)
    {
        final double value = parameters.getDouble(name, defaultValue);
        if (value < 0.0 || value > 1.0)
        {
            throw parameters.createError(name, "Outside [0, 1]: " + value);
        }
        return value;
    }

    /**
     * Checks a finite value, positive or zero.
     *
     * @param parameters The parameter object.
     * @param name The parameter name.
     * @param value The value.
     * @return The value.
     */
    private static double checkPositive(Configuration parameters, String name, double value)
    {
        if (value < 0.0)
        {
            throw parameters.createError(name, "Negative: " + value);
        }
        return value;
    }

    /**
     * Not instantiable.
     */
    private Parameters()
    {
        throw new UnsupportedOperationException();
    }
}
