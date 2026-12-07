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
package com.b3dgs.lionengine.showcase;

import java.lang.management.ManagementFactory;

import com.b3dgs.lionengine.debug.AllocationCounter;
import com.sun.management.ThreadMXBean;

/**
 * Counts the bytes allocated by the calling thread with the thread management of the JDK, for the debug overlay of a
 * development build on the desktop (REQ-DEBUG-002, ADR-0215). Desktop only: {@code com.sun.management} is not on
 * Android, so this class is one of the desktop sources the Android build leaves out.
 *
 * <p>
 * The counter reads the thread that calls it: create it, and let the overlay call it, on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class JdkAllocationCounter implements AllocationCounter
{
    /** The thread management of the JVM. */
    private final ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    /**
     * Creates the counter.
     */
    public JdkAllocationCounter()
    {
        super();
    }

    @Override
    public long getAllocatedBytes()
    {
        return threads.getCurrentThreadAllocatedBytes();
    }
}
