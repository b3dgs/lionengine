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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Test the lock of the web, its condition and the parking of threads (ADR-0545).
 */
@Timeout(30)
final class TReentrantLockTest
{
    /** Lock under test. */
    private final TReentrantLock lock = new TReentrantLock(true);

    /**
     * Tells whether another thread can take the lock.
     *
     * @return Whether it can.
     * @throws InterruptedException Never.
     */
    private boolean isFree() throws InterruptedException
    {
        final AtomicBoolean taken = new AtomicBoolean();
        final Thread thread = new Thread(() ->
        {
            if (lock.tryLock())
            {
                taken.set(true);
                lock.unlock();
            }
        });
        thread.start();
        thread.join();
        return taken.get();
    }

    /**
     * The lock is held until it is released as many times as it was taken, by the thread that holds it only.
     *
     * @throws InterruptedException Never.
     */
    @Test
    void testHold() throws InterruptedException
    {
        assertThrows(IllegalMonitorStateException.class, lock::unlock);
        lock.lock();
        assertTrue(lock.tryLock());
        lock.unlock();
        assertTrue(lock.isHeldByCurrentThread());
        assertFalse(isFree());
        lock.unlock();
        assertFalse(lock.isHeldByCurrentThread());
        assertTrue(isFree());
    }

    /**
     * Two threads that add under the lock lose nothing.
     *
     * @throws InterruptedException Never.
     */
    @Test
    void testExclusion() throws InterruptedException
    {
        final int[] count = new int[1];
        final Thread[] threads = new Thread[2];
        for (int i = 0; i < threads.length; i++)
        {
            threads[i] = new Thread(() ->
            {
                for (int j = 0; j < 10_000; j++)
                {
                    lock.lock();
                    count[0]++;
                    lock.unlock();
                }
            });
            threads[i].start();
        }
        for (final Thread thread : threads)
        {
            thread.join();
        }
        assertEquals(20_000, count[0]);
    }

    /**
     * A thread that waits frees the lock, whatever its holds, and has them again once signalled; an interruption does
     * not wake it, and is kept.
     *
     * @throws InterruptedException Never.
     */
    @Test
    void testCondition() throws InterruptedException
    {
        final TCondition condition = lock.newCondition();
        assertThrows(IllegalMonitorStateException.class, condition::signalAll);
        final CountDownLatch locked = new CountDownLatch(1);
        final AtomicBoolean woken = new AtomicBoolean();
        final AtomicBoolean interrupted = new AtomicBoolean();
        final Thread thread = new Thread(() ->
        {
            lock.lock();
            lock.lock();
            locked.countDown();
            condition.awaitUninterruptibly();
            woken.set(true);
            interrupted.set(Thread.interrupted());
            lock.unlock();
            lock.unlock();
        });
        thread.start();
        locked.await();
        lock.lock();
        thread.interrupt();
        assertFalse(woken.get());
        condition.signalAll();
        assertFalse(woken.get());
        lock.unlock();
        thread.join();
        assertTrue(woken.get());
        assertTrue(interrupted.get());
        assertTrue(isFree());
    }

    /**
     * A permit given before lets the thread go at once, a parked thread is released by another, and an interruption
     * releases it too.
     *
     * @throws InterruptedException Never.
     */
    @Test
    void testPark() throws InterruptedException
    {
        TLockSupport.unpark(null);
        TLockSupport.unpark(Thread.currentThread());
        TLockSupport.park(this);

        final Thread thread = new Thread(() -> TLockSupport.park(this));
        thread.start();
        TLockSupport.unpark(thread);
        thread.join();

        final Thread stopped = new Thread(() -> TLockSupport.park(this));
        stopped.start();
        stopped.interrupt();
        stopped.join();

        final long start = System.nanoTime();
        TLockSupport.parkNanos(5_000_000L);
        assertTrue(System.nanoTime() - start >= 4_000_000L);
        TLockSupport.parkNanos(0L);
        TLockSupport.unpark(Thread.currentThread());
        TLockSupport.parkNanos(60_000_000_000L);
    }
}
