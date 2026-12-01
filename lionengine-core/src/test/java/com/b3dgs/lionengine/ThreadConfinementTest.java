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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

/**
 * Test {@link ThreadConfinement} (ADR-0018, ADR-0055, REQ-RT-003).
 */
final class ThreadConfinementTest
{
    /** Checks per allocation measurement. */
    private static final int ITERATIONS = 100_000;
    /** Bytes tolerated for the measurement itself: far below one allocation per call. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Threads racing for the first check. */
    private static final int RACERS = 8;
    /** Seconds to wait for a thread. */
    private static final long TIMEOUT_SECONDS = 10L;

    /**
     * Runs an action on a new thread and returns what it threw.
     *
     * @param name The name of the thread.
     * @param action The action.
     * @return The exception thrown by the action, {@code null} if none.
     * @throws InterruptedException If interrupted while waiting for the thread.
     */
    static RuntimeException runOn(String name, Runnable action) throws InterruptedException
    {
        final AtomicReference<RuntimeException> failure = new AtomicReference<>();
        final Thread thread = new Thread(() ->
        {
            try
            {
                action.run();
            }
            catch (final IllegalStateException exception)
            {
                failure.set(exception);
            }
        }, name);
        thread.start();
        thread.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        return failure.get();
    }

    /**
     * The thread of the first check owns the object: it passes every later check.
     */
    @Test
    void testFirstCheckOwns()
    {
        final ThreadConfinement confinement = new ThreadConfinement("Cache");

        assertDoesNotThrow(confinement::check);
        assertDoesNotThrow(confinement::check);
    }

    /**
     * Another thread is refused, with a message naming the object, both threads and the rule.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testOtherThreadRefused() throws InterruptedException
    {
        final ThreadConfinement confinement = new ThreadConfinement("Cache");
        confinement.check();

        final RuntimeException failure = runOn("worker", confinement::check);

        assertInstanceOf(IllegalStateException.class, failure);
        assertEquals("Cache used on the thread worker, but it belongs to the thread "
                     + Thread.currentThread().getName()
                     + " (runtime thread only, ADR-0018)",
                     failure.getMessage());
        assertDoesNotThrow(confinement::check);
    }

    /**
     * The owner is the thread of the first check, not the thread that created the object: a cache created while
     * wiring the game belongs to the runtime thread that uses it first, and is refused elsewhere while that thread
     * runs.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testOwnerIsFirstUser() throws InterruptedException
    {
        final ThreadConfinement confinement = new ThreadConfinement("Cache");
        final CountDownLatch checked = new CountDownLatch(1);
        final CountDownLatch end = new CountDownLatch(1);
        final Thread runtime = new Thread(() ->
        {
            confinement.check();
            checked.countDown();
            awaitQuietly(end);
        }, "lionengine-runtime");
        runtime.start();
        try
        {
            assertTrue(checked.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            final IllegalStateException failure = assertThrows(IllegalStateException.class, confinement::check);
            assertTrue(failure.getMessage().contains("belongs to the thread lionengine-runtime"));
        }
        finally
        {
            end.countDown();
            runtime.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }

    /**
     * Once the owner thread has ended, the next thread that checks becomes the owner (ADR-0119): the game clears its
     * scenes after the platform ended its runtime thread. The new owner then refuses the others.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testHandOffAfterOwnerEnded() throws InterruptedException
    {
        final ThreadConfinement confinement = new ThreadConfinement("Cache");

        assertNull(runOn("lionengine-runtime", confinement::check));
        assertDoesNotThrow(confinement::check);
        assertDoesNotThrow(confinement::check);
        final RuntimeException failure = runOn("worker", confinement::check);
        assertInstanceOf(IllegalStateException.class, failure);
        assertTrue(failure.getMessage().contains("belongs to the thread " + Thread.currentThread().getName()));
    }

    /**
     * A configuration call passes on any thread while the object has no owner, without binding it: the game configures
     * its caches while wiring it, and the runtime thread still becomes the owner at its first use; afterwards a
     * configuration call is checked as any other (ADR-0119).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testConfiguration() throws InterruptedException
    {
        final ThreadConfinement confinement = new ThreadConfinement("Cache");
        final CountDownLatch configured = new CountDownLatch(1);
        final CountDownLatch end = new CountDownLatch(1);
        final AtomicReference<RuntimeException> failure = new AtomicReference<>();
        final Thread wiring = new Thread(() ->
        {
            try
            {
                confinement.checkConfiguration();
            }
            catch (final IllegalStateException exception)
            {
                failure.set(exception);
            }
            configured.countDown();
            awaitQuietly(end);
        }, "main-wiring");
        wiring.start();
        try
        {
            assertTrue(configured.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            assertNull(failure.get());
            assertDoesNotThrow(confinement::check);
            assertDoesNotThrow(confinement::checkConfiguration);
            final RuntimeException refused = runOn("worker", confinement::checkConfiguration);
            assertInstanceOf(IllegalStateException.class, refused);
        }
        finally
        {
            end.countDown();
            wiring.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
        }
    }

    /**
     * Waits for a latch, keeping the interrupt flag if interrupted.
     *
     * @param latch The latch.
     */
    private static void awaitQuietly(CountDownLatch latch)
    {
        try
        {
            latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * When several threads race for the first check, exactly one becomes the owner.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testRaceHasOneOwner() throws InterruptedException
    {
        final ThreadConfinement confinement = new ThreadConfinement("Cache");
        final CountDownLatch start = new CountDownLatch(1);
        final CountDownLatch done = new CountDownLatch(RACERS);
        final CountDownLatch end = new CountDownLatch(1);
        final AtomicInteger accepted = new AtomicInteger();
        final AtomicInteger refused = new AtomicInteger();
        final Thread[] racers = new Thread[RACERS];
        for (int i = 0; i < RACERS; i++)
        {
            racers[i] = new Thread(() ->
            {
                try
                {
                    start.await();
                    confinement.check();
                    accepted.incrementAndGet();
                }
                catch (final InterruptedException exception)
                {
                    Thread.currentThread().interrupt();
                }
                catch (final IllegalStateException exception)
                {
                    refused.incrementAndGet();
                }
                finally
                {
                    done.countDown();
                }
                // Every racer stays alive until all have checked: the owner never ends during the race.
                awaitQuietly(end);
            }, "racer-" + i);
            racers[i].start();
        }
        start.countDown();
        try
        {
            assertTrue(done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            assertEquals(1, accepted.get());
            assertEquals(RACERS - 1, refused.get());
            assertThrows(IllegalStateException.class, confinement::check);
        }
        finally
        {
            end.countDown();
            for (final Thread racer : racers)
            {
                racer.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS));
            }
        }
    }

    /**
     * A check by the owner allocates nothing (REQ-RT-006, measured in steady state by {@link AllocationMeasure}).
     */
    @Test
    void testCheckAllocatesNothing()
    {
        final ThreadConfinement confinement = new ThreadConfinement("Cache");
        confinement.check();

        final long allocated = AllocationMeasure.steadyState(() -> checkMany(confinement), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, "Allocated " + allocated + " bytes");
    }

    /**
     * Checks the confinement many times from its owner.
     *
     * @param confinement The confinement checked.
     */
    private static void checkMany(ThreadConfinement confinement)
    {
        for (int i = 0; i < ITERATIONS; i++)
        {
            confinement.check();
        }
    }

    /**
     * A {@code null} name is refused.
     */
    @Test
    void testNullName()
    {
        assertThrows(IllegalArgumentException.class, () -> new ThreadConfinement(null));
    }
}
