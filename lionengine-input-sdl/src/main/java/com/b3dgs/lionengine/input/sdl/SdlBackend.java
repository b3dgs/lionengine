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
package com.b3dgs.lionengine.input.sdl;

/**
 * The SDL calls of the adapter, the seam between the gamepad thread and the native library (ADR-0121): {@link LwjglSdl}
 * calls SDL3 through LWJGL, the tests use a fake one, so that the slots, the mapping and the thread are tested without
 * natives.
 *
 * <p>
 * Thread: every method is called on the gamepad thread, the one that called {@link #init()}.
 * </p>
 */
interface SdlBackend
{
    /**
     * Initializes the gamepad subsystem of SDL, and nothing else (no video).
     *
     * @throws IllegalStateException If SDL cannot initialize its gamepads, or they are already initialized in this
     *             process.
     */
    void init();

    /**
     * Waits for the next SDL event, at most a given time, and reads it.
     *
     * @param event The event to fill.
     * @param timeoutMillis The longest wait, in milliseconds.
     * @return {@code true} if an event was read into {@code event}, {@code false} if none came in time.
     */
    boolean poll(SdlEvent event, int timeoutMillis);

    /**
     * Opens a gamepad, so that SDL reports its buttons and axes.
     *
     * @param id The SDL instance id of the gamepad.
     * @return The handle of the opened gamepad, {@code 0} if it could not be opened.
     */
    long open(int id);

    /**
     * Tells whether an opened gamepad has rumble motors.
     *
     * @param handle The handle returned by {@link #open(int)}.
     * @return {@code true} if SDL can rumble it.
     */
    boolean canRumble(long handle);

    /**
     * Starts the rumble of an opened gamepad, replacing the one running; both intensities at {@code 0} stop it. SDL
     * stops the rumble at the end of the duration, while its events are pumped, and when the gamepad is closed.
     *
     * @param handle The handle returned by {@link #open(int)}.
     * @param low The intensity of the heavy low-frequency motor, in {@code [0, 65535]}.
     * @param high The intensity of the light high-frequency motor, in {@code [0, 65535]}.
     * @param millis The duration, in milliseconds.
     */
    void rumble(long handle, int low, int high, int millis);

    /**
     * Closes an opened gamepad.
     *
     * @param handle The handle returned by {@link #open(int)}.
     */
    void close(long handle);

    /**
     * Quits SDL, after the gamepads are closed.
     */
    void quit();
}
