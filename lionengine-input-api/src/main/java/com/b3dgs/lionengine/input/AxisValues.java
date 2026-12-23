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
package com.b3dgs.lionengine.input;

/**
 * Raw axis values of an {@link InputState}, one set per source, and the value a binding reads from them after its dead
 * zone (REQ-IN-004, ADR-0098, ADR-0465).
 *
 * <p>
 * A source is a device index, or one more for the values set without a device. The dead zone applies to each source
 * apart, a stick with both its axes, and the source of largest magnitude wins, the first on a tie: a gamepad at rest
 * never replaces the stick another one holds. Runtime thread only; allocates nothing after the creation.
 * </p>
 */
final class AxisValues
{
    /** Raw value of each axis, by source then by code minus {@link GamepadAxis#FIRST}. */
    private final double[][] values;

    /**
     * Creates the values, all {@code 0}.
     *
     * @param sources The number of sources.
     */
    AxisValues(int sources)
    {
        values = new double[sources][GamepadAxis.NAMES.length];
    }

    /**
     * Sets the raw value of an axis of a source, clamped to {@code [-1, 1]} for a stick axis and to {@code [0, 1]} for
     * a trigger.
     *
     * @param source The source, from {@code 0}.
     * @param axis The axis code.
     * @param value The raw value, before the dead zone.
     * @throws IllegalArgumentException If the code is not an axis, or the value is not a number.
     */
    void set(int source, int axis, double value)
    {
        InputCodes.checkAxis(axis);
        if (Double.isNaN(value))
        {
            throw new IllegalArgumentException("Axis value must be a number");
        }
        final double min = InputCodes.isStick(axis) ? -1.0 : 0.0;
        values[source][axis - GamepadAxis.FIRST] = Math.clamp(value, min, 1.0);
    }

    /**
     * Returns the value of an axis after a dead zone: of all the sources, the value of largest magnitude.
     *
     * @param axis The axis code.
     * @param deadZone The dead zone, in {@code [0, 1)}.
     * @return The value, in {@code [-1, 1]} for a stick axis and {@code [0, 1]} for a trigger.
     */
    double get(int axis, double deadZone)
    {
        double best = 0.0;
        for (int source = 0; source < values.length; source++)
        {
            final double value = compute(values[source], axis, deadZone);
            if (Math.abs(value) > Math.abs(best))
            {
                best = value;
            }
        }
        return best;
    }

    /**
     * Returns how far an axis is pushed to one of its halves: of all the sources, the largest raw value, without dead
     * zone.
     *
     * @param axis The axis code.
     * @param sign The half of the axis: {@code 1} for the positive one, {@code -1} for the negative one.
     * @return The raw value times the sign, in {@code [0, 1]}, {@code 0} when no source pushes it to this half.
     */
    double getPush(int axis, int sign)
    {
        double best = 0.0;
        for (int source = 0; source < values.length; source++)
        {
            best = Math.max(best, sign * values[source][axis - GamepadAxis.FIRST]);
        }
        return best;
    }

    /**
     * Returns the value of an axis of one source after a dead zone: radial over the stick for a stick axis, on the
     * value for a trigger, then rescaled to {@code [0, 1]} in magnitude.
     *
     * @param axes The raw values of the source.
     * @param axis The axis code.
     * @param deadZone The dead zone, in {@code [0, 1)}.
     * @return The value, in {@code [-1, 1]} for a stick axis and {@code [0, 1]} for a trigger.
     */
    private static double compute(double[] axes, int axis, double deadZone)
    {
        final double value = axes[axis - GamepadAxis.FIRST];
        final double result;
        if (InputCodes.isStick(axis))
        {
            final double other = axes[InputCodes.getStickPair(axis) - GamepadAxis.FIRST];
            final double magnitude = Math.sqrt(value * value + other * other);
            result = magnitude <= deadZone ? 0.0 : value * rescale(magnitude, deadZone) / magnitude;
        }
        else
        {
            result = value <= deadZone ? 0.0 : rescale(value, deadZone);
        }
        return result;
    }

    /**
     * Rescales a magnitude above a dead zone to {@code [0, 1]}.
     *
     * @param magnitude The magnitude, above the dead zone.
     * @param deadZone The dead zone, in {@code [0, 1)}.
     * @return The rescaled magnitude, capped at {@code 1}.
     */
    private static double rescale(double magnitude, double deadZone)
    {
        return Math.min(1.0, (magnitude - deadZone) / (1.0 - deadZone));
    }
}
