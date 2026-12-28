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
package com.b3dgs.lionengine.classlib.web.java.util.concurrent.locks;

/**
 * {@code java.util.concurrent.locks.Condition} in the browser: a wait inside a {@link TReentrantLock}.
 *
 * @since 11.0.0
 */
public interface TCondition
{
    /**
     * Releases the lock, waits for a signal, and takes the lock again.
     *
     * @throws IllegalMonitorStateException If the thread does not hold the lock.
     */
    void awaitUninterruptibly();

    /**
     * Wakes every thread that waits.
     *
     * @throws IllegalMonitorStateException If the thread does not hold the lock.
     */
    void signalAll();
}
