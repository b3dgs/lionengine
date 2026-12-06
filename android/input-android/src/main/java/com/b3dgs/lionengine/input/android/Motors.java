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
 * The rumble motors of one device, a gamepad or the phone, as the gamepad slots and the built-in device drive them
 * (REQ-IN-007, ADR-0202): {@link AndroidMotorSource} gives those of the system, the JVM tests a fake.
 *
 * <p>
 * Any thread: the runtime thread starts and stops them, the main thread stops them on focus loss and disconnection.
 * </p>
 */
interface Motors
{
    /** Motors of a device without any: never available, starting and stopping do nothing. */
    Motors NONE = new NoMotors();

    /**
     * Tells whether the device has motors the game may drive.
     *
     * @return {@code true} if {@link #start(double, double, long)} moves a motor.
     */
    boolean isAvailable();

    /**
     * Starts a rumble, replacing the one running: the first vibrator of the device takes the heavy intensity, the
     * second one the light intensity, a single vibrator the larger of the two.
     *
     * @param low The intensity of the heavy low-frequency motor, in {@code [0, 1]}.
     * @param high The intensity of the light high-frequency motor, in {@code [0, 1]}, not both {@code 0}.
     * @param millis The duration, in milliseconds, at least {@code 1}.
     */
    void start(double low, double high, long millis);

    /**
     * Stops the rumble running, if any.
     */
    void stop();
}
