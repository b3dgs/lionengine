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

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.LoopDriver;

/**
 * Test {@link FramePacer}: the frame period and the wait of the platforms that run their loop (ADR-0052, ADR-0448,
 * ADR-0459).
 */
final class FramePacerTest
{
    /** Nanoseconds per second. */
    private static final long SECOND = 1_000_000_000L;
    /** Display mode at 144 Hz. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 144, 32);

    /**
     * A frame lasts one refresh period, 60 Hz when unknown, at most the cap of the loop, at most 10 Hz in the
     * background.
     */
    @Test
    void testPeriod()
    {
        final DisplayMode unknown = new DisplayMode(1920, 1080, DisplayMode.UNKNOWN, 32);
        final DisplayMode slow = new DisplayMode(1920, 1080, 5, 32);

        assertEquals(SECOND / 144, FramePacer.getPeriod(MODE, LoopDriver.UNCAPPED, false));
        assertEquals(SECOND / 60, FramePacer.getPeriod(unknown, LoopDriver.UNCAPPED, false));
        assertEquals(SECOND / 50, FramePacer.getPeriod(MODE, 50, false), "capped below the refresh rate");
        assertEquals(SECOND / 144, FramePacer.getPeriod(MODE, 200, false), "a cap above the refresh rate");
        assertEquals(SECOND / 10, FramePacer.getPeriod(MODE, LoopDriver.UNCAPPED, true));
        assertEquals(SECOND / 10, FramePacer.getPeriod(MODE, 50, true));
        assertEquals(SECOND / 5, FramePacer.getPeriod(slow, 50, true));
    }

    /**
     * The cap paces the frames when it is below the refresh rate.
     */
    @Test
    void testCapped()
    {
        assertTrue(FramePacer.isCapped(MODE, 50));
        assertFalse(FramePacer.isCapped(MODE, 144));
        assertFalse(FramePacer.isCapped(MODE, LoopDriver.UNCAPPED));
    }

    /**
     * The wait lasts until its deadline, and ends at once on an interrupted thread, whose flag stays set.
     */
    @Test
    void testWait()
    {
        final long start = System.nanoTime();
        FramePacer.waitUntil(start + 5_000_000L);
        assertTrue(System.nanoTime() - start >= 5_000_000L);

        Thread.currentThread().interrupt();
        final long interrupted = System.nanoTime();
        FramePacer.waitUntil(interrupted + TimeUnit.SECONDS.toNanos(10L));
        assertTrue(Thread.interrupted());
        assertTrue(System.nanoTime() - interrupted < TimeUnit.SECONDS.toNanos(1L));
    }
}
