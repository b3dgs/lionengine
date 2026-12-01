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
package com.b3dgs.lionengine.audio.android;

import com.b3dgs.lionengine.audio.mixer.MixLoop;

/**
 * Body of the mixing thread of the {@link AndroidAudioBackend}: raises the priority of the thread, then runs the
 * mixing loop until the mixer or the device is closed (ADR-0126).
 */
final class AndroidMixing implements Runnable
{
    /** The device. */
    private final AndroidAudioDevice device;
    /** The mixing loop. */
    private final MixLoop loop;

    /**
     * Creates the body.
     *
     * @param device The device.
     * @param loop The mixing loop, writing to the device.
     */
    AndroidMixing(AndroidAudioDevice device, MixLoop loop)
    {
        this.device = device;
        this.loop = loop;
    }

    @Override
    public void run()
    {
        device.raisePriority();
        loop.run();
    }
}
