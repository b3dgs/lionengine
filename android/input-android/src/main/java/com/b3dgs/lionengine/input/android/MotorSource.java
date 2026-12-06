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
 * Where the gamepad slots and the built-in device find their motors (REQ-IN-007, ADR-0202): {@link AndroidMotorSource}
 * asks the system, the JVM tests give fakes.
 */
interface MotorSource
{
    /** Source of a system without motors. */
    MotorSource NONE = new MotorSource()
    {
        @Override
        public Motors getGamepad(int id)
        {
            return Motors.NONE;
        }

        @Override
        public Motors getPhone()
        {
            return Motors.NONE;
        }
    };

    /**
     * Returns the motors of a gamepad. Main thread.
     *
     * @param id The Android device id of the gamepad.
     * @return The motors, {@link Motors#NONE} if it has none or the game may not use them.
     */
    Motors getGamepad(int id);

    /**
     * Returns the vibrator of the phone. Main thread.
     *
     * @return The motors, {@link Motors#NONE} if it has none or the game may not use them.
     */
    Motors getPhone();
}
