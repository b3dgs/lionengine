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
 * State of a {@link TReentrantLock} and of its conditions: this object is the monitor its threads wait on. It is a
 * class of its own since a replaced class must not appear in what its nested classes take.
 */
final class LockState
{
    /** Thread that holds the lock, {@code null} if none. */
    private Thread owner;
    /** Number of times the owner took the lock. */
    private int holds;

    /**
     * Creates the state of a free lock.
     */
    LockState()
    {
        super();
    }

    /**
     * Takes the lock once more, waiting while another thread holds it.
     */
    synchronized void lock()
    {
        take(1);
    }

    /**
     * Takes the lock if no other thread holds it.
     *
     * @return {@code true} if taken.
     */
    synchronized boolean tryLock()
    {
        final boolean available = owner == null || isHeld();
        if (available)
        {
            take(1);
        }
        return available;
    }

    /**
     * Gives the lock back once.
     */
    synchronized void unlock()
    {
        checkOwner();
        holds--;
        if (holds == 0)
        {
            free();
        }
    }

    /**
     * Tells whether the calling thread holds the lock.
     *
     * @return {@code true} if it does.
     */
    synchronized boolean isHeld()
    {
        return owner == Thread.currentThread();
    }

    /**
     * Releases the lock, waits for a signal of a condition, and takes the lock again.
     *
     * @param signals The number of signals of the condition, in its only element.
     */
    synchronized void await(long[] signals)
    {
        checkOwner();
        final int held = holds;
        final long before = signals[0];
        free();
        boolean interrupted = false;
        while (signals[0] == before)
        {
            interrupted |= pause();
        }
        take(held);
        if (interrupted)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Wakes the threads that wait for a condition.
     *
     * @param signals The number of signals of the condition, in its only element.
     */
    synchronized void signalAll(long[] signals)
    {
        checkOwner();
        signals[0]++;
        notifyAll();
    }

    /**
     * Refuses a thread that does not hold the lock.
     */
    private void checkOwner()
    {
        if (!isHeld())
        {
            throw new IllegalMonitorStateException();
        }
    }

    /**
     * Waits for the lock and takes it.
     *
     * @param times The number of times.
     */
    private void take(int times)
    {
        boolean interrupted = false;
        while (owner != null && !isHeld())
        {
            interrupted |= pause();
        }
        owner = Thread.currentThread();
        holds += times;
        if (interrupted)
        {
            owner.interrupt();
        }
    }

    /**
     * Frees the lock and wakes the threads that wait.
     */
    private void free()
    {
        owner = null;
        holds = 0;
        notifyAll();
    }

    /**
     * Waits for a wake up of this monitor.
     *
     * @return {@code true} if the thread was interrupted.
     */
    private boolean pause()
    {
        boolean interrupted = false;
        try
        {
            wait();
        }
        catch (@SuppressWarnings("unused") final InterruptedException exception)
        {
            interrupted = true;
        }
        return interrupted;
    }
}
