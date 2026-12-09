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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Contract suite of {@link HardwareKeyboard} (REQ-PLATFORM-005, ADR-0020, ADR-0045, ADR-0293).
 *
 * <p>
 * Published in the {@code platform-api} test JAR: an implementation binds it by extending this class, creating a
 * keyboard in a given state and changing that state as its platform would (the fake by its setter, the Android one by
 * the values of a configuration). The Android implementation runs the same rules in its JVM test
 * {@code AndroidKeyboardTest}, whose Gradle build does not take this test JAR.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class HardwareKeyboardContract
{
    /** Bytes a read may allocate in a measure, below one object per read. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Reads per measured round. */
    private static final int READS = 10_000;
    /** Longest wait of the reading thread, in seconds. */
    private static final long TIMEOUT_SECONDS = 10L;

    /**
     * Creates the keyboard under test in a state.
     *
     * @param attached {@code true} for a keyboard attached at the creation, {@code false} for none.
     * @return The keyboard.
     */
    protected abstract HardwareKeyboard createKeyboard(boolean attached);

    /**
     * Changes the state of a keyboard created by {@link #createKeyboard(boolean)}, as the platform does when the player
     * plugs a keyboard in or out.
     *
     * @param keyboard The keyboard.
     * @param attached {@code true} for a keyboard attached, {@code false} for none.
     */
    protected abstract void setAttached(HardwareKeyboard keyboard, boolean attached);

    /**
     * The state of the creation is read back.
     */
    @Test
    void testInitial()
    {
        assertTrue(createKeyboard(true).isAttached());
        assertFalse(createKeyboard(false).isAttached());
    }

    /**
     * A change is read back in both directions, and the same state given again keeps it.
     */
    @Test
    void testChange()
    {
        final HardwareKeyboard keyboard = createKeyboard(false);

        setAttached(keyboard, true);
        assertTrue(keyboard.isAttached());
        setAttached(keyboard, true);
        assertTrue(keyboard.isAttached());
        setAttached(keyboard, false);
        assertFalse(keyboard.isAttached());
        setAttached(keyboard, false);
        assertFalse(keyboard.isAttached());
        setAttached(keyboard, true);
        assertTrue(keyboard.isAttached());
    }

    /**
     * A change written on one thread is seen by another thread that reads in a loop, as the runtime thread reads what
     * the user interface thread wrote.
     *
     * @throws InterruptedException If the test is interrupted.
     */
    @Test
    void testOtherThread() throws InterruptedException
    {
        final HardwareKeyboard keyboard = createKeyboard(false);
        final CountDownLatch reading = new CountDownLatch(1);
        final AtomicBoolean seen = new AtomicBoolean();
        final Thread reader = new Thread(() ->
        {
            final long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
            reading.countDown();
            boolean attached = keyboard.isAttached();
            while (!attached && System.nanoTime() < end)
            {
                attached = keyboard.isAttached();
            }
            seen.set(attached);
        }, "lionengine-keyboard-reader");
        reader.start();
        assertTrue(reading.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));

        setAttached(keyboard, true);
        reader.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS * 2));

        assertTrue(seen.get());
    }

    /**
     * A read allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final HardwareKeyboard keyboard = createKeyboard(true);
        final int[] count = new int[1];
        final Runnable round = () ->
        {
            int attached = 0;
            for (int i = 0; i < READS; i++)
            {
                if (keyboard.isAttached())
                {
                    attached++;
                }
            }
            count[0] = attached;
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(READS, count[0]);
    }
}
