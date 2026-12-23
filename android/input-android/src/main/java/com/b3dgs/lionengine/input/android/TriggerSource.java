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
 * Tells how a gamepad sends its triggers (REQ-IN-004, ADR-0472): {@link AndroidListener#hasTriggerAxes(int)} asks the
 * system, the JVM tests give fakes.
 */
@FunctionalInterface
interface TriggerSource
{
    /**
     * Tells whether a gamepad has an axis for its triggers. Main thread.
     *
     * @param id The Android device id of the gamepad.
     * @return {@code true} if it has one, {@code false} if it sends its triggers as keys only.
     */
    boolean hasAxes(int id);
}
