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
package com.b3dgs.lionengine.showcase.coast;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The engine and tyre loops of the roadster (ADR-0454).
 */
final class Motor
{
    /**
     * Creates the motor.
     *
     * @param resources The resources of the sound files.
     */
    Motor(Resources resources)
    {
        super();
    }

    /**
     * Attaches the audio system the loops play through.
     *
     * @param audio The audio system, {@code null} without an audio backend.
     */
    void attach(Audio audio)
    {
        // Filled in by the race batch.
    }

    /**
     * Releases the sounds.
     */
    void release()
    {
        // Filled in by the race batch.
    }
}
