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
package com.b3dgs.lionengine.platform;

/**
 * Fake {@link MulticastLock} for the tests of a game on the JVM (ADR-0110): set on the headless platform with
 * {@code setCapability(MulticastLock.class, lock)}, it records the hold, so that a test checks that the game holds the
 * lock while it hosts a server and releases it after. Published in the {@code platform-api} test JAR.
 *
 * @since 11.0.0
 */
public final class FakeMulticastLock implements MulticastLock
{
    /** {@code true} while held. */
    private boolean held;
    /** Times the lock went from released to held. */
    private int acquisitions;

    /**
     * Creates a released lock.
     */
    public FakeMulticastLock()
    {
        super();
    }

    @Override
    public void acquire()
    {
        if (!held)
        {
            held = true;
            acquisitions++;
        }
    }

    @Override
    public void release()
    {
        held = false;
    }

    @Override
    public boolean isHeld()
    {
        return held;
    }

    /**
     * Returns the times the lock went from released to held.
     *
     * @return The count since the creation.
     */
    public int getAcquisitions()
    {
        return acquisitions;
    }
}
