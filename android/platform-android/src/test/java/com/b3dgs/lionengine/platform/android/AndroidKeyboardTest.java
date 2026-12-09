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
package com.b3dgs.lionengine.platform.android;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

import android.content.res.Configuration;

/**
 * Test the hardware keyboard of the Android platform on the JVM, over configuration values given as the system would
 * give them (REQ-PLATFORM-005, ADR-0291, ADR-0293): the mapping of every value of {@code Configuration.keyboard} and
 * {@code Configuration.hardKeyboardHidden}, and the rules of the {@code HardwareKeyboardContract} suite of the
 * {@code platform-api} test JAR (the state of the creation, a change in both directions, a change seen by another
 * thread), run here because the Gradle build of the module does not take that test JAR. The registration on the
 * application context is checked by {@code AndroidPlatformTest} on the emulator.
 */
final class AndroidKeyboardTest
{
    /** Values of {@code Configuration.keyboard}, an unknown one last. */
    private static final int[] KEYBOARDS =
    {
        Configuration.KEYBOARD_UNDEFINED,
        Configuration.KEYBOARD_NOKEYS,
        Configuration.KEYBOARD_QWERTY,
        Configuration.KEYBOARD_12KEY,
        99
    };
    /** Values of {@code Configuration.hardKeyboardHidden}, an unknown one last. */
    private static final int[] HIDDEN =
    {
        Configuration.HARDKEYBOARDHIDDEN_UNDEFINED,
        Configuration.HARDKEYBOARDHIDDEN_NO,
        Configuration.HARDKEYBOARDHIDDEN_YES,
        99
    };
    /** Longest wait of the reading thread, in seconds. */
    private static final long TIMEOUT_SECONDS = 10L;

    /**
     * Creates a keyboard, not registered, in a state.
     *
     * @param attached {@code true} for a typing keyboard shown, {@code false} for no keys.
     * @return The keyboard.
     */
    private static AndroidKeyboard create(boolean attached)
    {
        final AndroidKeyboard keyboard = new AndroidKeyboard(null,
                                                             Configuration.KEYBOARD_NOKEYS,
                                                             Configuration.HARDKEYBOARDHIDDEN_YES);
        setAttached(keyboard, attached);
        return keyboard;
    }

    /**
     * Gives the configuration values of a keyboard plugged in or out.
     *
     * @param keyboard The keyboard.
     * @param attached {@code true} for a typing keyboard shown, {@code false} for no keys.
     */
    private static void setAttached(AndroidKeyboard keyboard, boolean attached)
    {
        if (attached)
        {
            keyboard.update(Configuration.KEYBOARD_QWERTY, Configuration.HARDKEYBOARDHIDDEN_NO);
        }
        else
        {
            keyboard.update(Configuration.KEYBOARD_NOKEYS, Configuration.HARDKEYBOARDHIDDEN_YES);
        }
    }

    /**
     * Creates the test.
     */
    AndroidKeyboardTest()
    {
        super();
    }

    /**
     * Only a typing keyboard that is not hidden is attached: a phone keypad, no keys, a hidden keyboard and the
     * undefined or unknown values are not; the values read at the creation and at a change give the same answer.
     */
    @Test
    void testMapping()
    {
        int attached = 0;
        for (final int keyboard : KEYBOARDS)
        {
            for (final int hidden : HIDDEN)
            {
                final boolean expected = keyboard == Configuration.KEYBOARD_QWERTY
                                         && hidden == Configuration.HARDKEYBOARDHIDDEN_NO;
                final String values = keyboard + ", " + hidden;
                assertEquals(expected, AndroidKeyboard.isAttached(keyboard, hidden), values);
                assertEquals(expected, new AndroidKeyboard(null, keyboard, hidden).isAttached(), values);
                final AndroidKeyboard changed = create(!expected);
                changed.update(keyboard, hidden);
                assertEquals(expected, changed.isAttached(), values);
                if (expected)
                {
                    attached++;
                }
            }
        }
        assertEquals(1, attached);
    }

    /**
     * A slide-out keyboard closed then opened: the same typing keyboard, hidden then shown.
     */
    @Test
    void testHiddenThenShown()
    {
        final AndroidKeyboard keyboard = new AndroidKeyboard(null,
                                                             Configuration.KEYBOARD_QWERTY,
                                                             Configuration.HARDKEYBOARDHIDDEN_YES);
        assertFalse(keyboard.isAttached());

        keyboard.update(Configuration.KEYBOARD_QWERTY, Configuration.HARDKEYBOARDHIDDEN_NO);
        assertTrue(keyboard.isAttached());

        keyboard.update(Configuration.KEYBOARD_QWERTY, Configuration.HARDKEYBOARDHIDDEN_YES);
        assertFalse(keyboard.isAttached());
    }

    /**
     * The state of the creation is read back (rule of the contract suite).
     */
    @Test
    void testInitial()
    {
        assertTrue(create(true).isAttached());
        assertFalse(create(false).isAttached());
    }

    /**
     * A change is read back in both directions, and the same state given again keeps it (rule of the contract suite).
     */
    @Test
    void testChange()
    {
        final AndroidKeyboard keyboard = create(false);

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
     * A change written on one thread is seen by another thread that reads in a loop, as the GL thread reads what the
     * main thread wrote (rule of the contract suite).
     *
     * @throws InterruptedException If the test is interrupted.
     */
    @Test
    void testOtherThread() throws InterruptedException
    {
        final AndroidKeyboard keyboard = create(false);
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
     * A keyboard created without an application context releases nothing.
     */
    @Test
    void testReleaseWithoutContext()
    {
        final AndroidKeyboard keyboard = create(true);

        keyboard.release();

        assertTrue(keyboard.isAttached());
    }
}
