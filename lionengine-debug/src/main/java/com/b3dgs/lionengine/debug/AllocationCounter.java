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
package com.b3dgs.lionengine.debug;

/**
 * Counter of the bytes allocated by the runtime thread, read once per frame by the {@link DebugOverlay} to show the
 * bytes allocated per frame (ADR-0215, REQ-DEBUG-002).
 *
 * <p>
 * The engine has no counter that works on every platform: the game gives one where its platform has it, for example
 * the per-thread counter of the JDK on the desktop ({@code com.sun.management.ThreadMXBean}, which Android does not
 * have). Without a counter, the overlay shows the heap in use only.
 * </p>
 *
 * <p>
 * Thread: called by the overlay on the runtime thread, the thread whose allocations are counted.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface AllocationCounter
{
    /**
     * Returns the bytes allocated by the calling thread since it started, a value that never decreases.
     *
     * @return The bytes allocated so far.
     */
    long getAllocatedBytes();
}
