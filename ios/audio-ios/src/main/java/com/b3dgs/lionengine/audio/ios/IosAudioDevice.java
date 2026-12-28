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
package com.b3dgs.lionengine.audio.ios;

import com.b3dgs.lionengine.audio.mixer.MixOutput;

/**
 * Output of the system the backend writes to and holds: the audio queue, or a test double.
 */
interface IosAudioDevice extends MixOutput
{
    /**
     * Holds the output: a write waits.
     */
    void pause();

    /**
     * Starts the output, or starts it again after a hold.
     *
     * @return {@code true} if it plays, {@code false} if the system refuses it now.
     */
    boolean play();

    /**
     * Releases what the output holds, once the mixing thread ended.
     */
    void release();
}
