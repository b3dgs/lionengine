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
package com.b3dgs.lionengine.input.android;

/**
 * Motors of a device without any (REQ-IN-007, ADR-0202).
 */
final class NoMotors implements Motors
{
    /**
     * Creates the motors.
     */
    NoMotors()
    {
        super();
    }

    @Override
    public boolean isAvailable()
    {
        return false;
    }

    @Override
    public void start(double low, double high, long millis)
    {
        // No motor.
    }

    @Override
    public void stop()
    {
        // No motor.
    }
}
