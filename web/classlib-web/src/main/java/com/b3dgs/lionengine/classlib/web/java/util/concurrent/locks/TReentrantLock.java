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
 * {@code java.util.concurrent.locks.ReentrantLock} in the browser, where the Java threads take turns on the one thread
 * of the page.
 *
 * @since 11.0.0
 */
public class TReentrantLock
{
    /** State. */
    private final LockState state = new LockState();

    /**
     * Creates the lock.
     */
    public TReentrantLock()
    {
        super();
    }

    /**
     * Creates the lock.
     *
     * @param fair Not used: the threads that wait are woken together.
     */
    public TReentrantLock(boolean fair)
    {
        this();
    }

    /**
     * Takes the lock, waiting while another thread holds it.
     */
    public void lock()
    {
        state.lock();
    }

    /**
     * Takes the lock if no other thread holds it.
     *
     * @return {@code true} if taken.
     */
    public boolean tryLock()
    {
        return state.tryLock();
    }

    /**
     * Gives the lock back, once for each time it was taken.
     *
     * @throws IllegalMonitorStateException If the thread does not hold it.
     */
    public void unlock()
    {
        state.unlock();
    }

    /**
     * Tells whether the calling thread holds the lock.
     *
     * @return {@code true} if it does.
     */
    public boolean isHeldByCurrentThread()
    {
        return state.isHeld();
    }

    /**
     * Creates a condition.
     *
     * @return The condition.
     */
    public TCondition newCondition()
    {
        return new TLockCondition(state);
    }
}
