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
package com.b3dgs.lionengine.audio.web;

/**
 * Sound output of the page: what {@link WebOutput} needs of the browser. The times are in seconds.
 */
interface AudioLine
{
    /**
     * Returns the number of frames per second.
     *
     * @return The rate.
     */
    int getSampleRate();

    /**
     * Tells whether the browser plays what it is given.
     *
     * @return {@code false} before the first action of the player, and while the output is held.
     */
    boolean isRunning();

    /**
     * Returns the time of the output, which stops with it.
     *
     * @return The time.
     */
    double getTime();

    /**
     * Returns the time of the page, which never stops.
     *
     * @return The time.
     */
    double getClock();

    /**
     * Plays samples at a time.
     *
     * @param data The samples: 16-bit signed little-endian, interleaved stereo.
     * @param length The number of bytes.
     * @param time The time of the output at which the first one plays.
     */
    void play(byte[] data, int length, double time);

    /**
     * Makes the calling Java thread wait.
     *
     * @param seconds The duration.
     */
    void await(double seconds);

    /**
     * Holds the output, or lets it play.
     *
     * @param held {@code true} to hold it.
     */
    void setHeld(boolean held);

    /**
     * Closes the output.
     */
    void close();
}
