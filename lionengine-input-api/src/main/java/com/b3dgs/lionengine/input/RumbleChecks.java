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

import com.b3dgs.lionengine.Checks;

/**
 * Checks of the arguments of a rumble, the same for a device and for a player (REQ-IN-007, ADR-0202, ADR-0472).
 */
final class RumbleChecks
{
    /**
     * Checks the arguments of a rumble.
     *
     * @param low The intensity of the heavy low-frequency motor.
     * @param high The intensity of the light high-frequency motor.
     * @param seconds The duration, in seconds.
     * @throws IllegalArgumentException If an intensity is outside {@code [0, 1]}, or the duration outside
     *             {@code (0, }{@link InputDevice#MAX_RUMBLE_SECONDS}{@code ]} (NaN included).
     */
    static void check(double low, double high, double seconds)
    {
        Checks.unit(low, "Low rumble intensity");
        Checks.unit(high, "High rumble intensity");
        if (!(seconds > 0.0 && seconds <= InputDevice.MAX_RUMBLE_SECONDS))
        {
            throw new IllegalArgumentException("Rumble seconds must be in (0, "
                                               + InputDevice.MAX_RUMBLE_SECONDS
                                               + "]: "
                                               + seconds);
        }
    }

    /**
     * Private constructor.
     */
    private RumbleChecks()
    {
        throw new UnsupportedOperationException();
    }
}
