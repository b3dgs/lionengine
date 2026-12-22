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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link Timer}: the catch-up of a repeating timer, the one-shot timer, a stopped, finished or paused timer, the
 * restart and the refused arguments (REQ-TWEEN-003, ADR-0194).
 */
final class TimerTest
{
    /**
     * Creates the test.
     */
    TimerTest()
    {
        super();
    }

    /**
     * A new timer is stopped and fires nothing.
     */
    @Test
    void testNewTimerIsStopped()
    {
        final Timer timer = new Timer();

        assertFalse(timer.isRunning());
        assertEquals(0.0, timer.getRemaining());
        assertEquals(0, timer.update(10.0));
    }

    /**
     * A repeating timer fed 3.5 periods in one step fires 3 times and keeps 0.5 period.
     */
    @Test
    void testRepeatingCatchUp()
    {
        final Timer timer = new Timer();
        timer.startRepeating(2.0);

        assertTrue(timer.isRunning());
        assertEquals(2.0, timer.getRemaining());
        assertEquals(3, timer.update(7.0));
        assertEquals(1.0, timer.getRemaining());
        assertTrue(timer.isRunning());
        assertEquals(0, timer.update(0.5));
        assertEquals(0.5, timer.getRemaining());
        assertEquals(1, timer.update(0.5));
        assertEquals(2.0, timer.getRemaining());
    }

    /**
     * A step of exact periods fires each of them and a step of zero fires nothing, as a paused game gives.
     */
    @Test
    void testExactPeriodsAndPause()
    {
        final Timer timer = new Timer();
        timer.startRepeating(0.25);

        assertEquals(0, timer.update(0.0));
        assertEquals(0.25, timer.getRemaining());
        assertEquals(4, timer.update(1.0));
        assertEquals(0.25, timer.getRemaining());
        assertTrue(timer.isRunning());
    }

    /**
     * The split of the time does not change the fires of a repeating timer.
     */
    @Test
    void testSplitOfTime()
    {
        final Timer timer = new Timer();
        timer.startRepeating(0.5);
        int fires = 0;
        for (int i = 0; i < 64; i++)
        {
            fires += timer.update(1.0 / 16.0);
        }

        assertEquals(8, fires);
    }

    /**
     * A one-shot timer fires once, then stops and fires nothing more.
     */
    @Test
    void testOneShot()
    {
        final Timer timer = new Timer();
        timer.start(1.0);

        assertEquals(0, timer.update(0.5));
        assertEquals(0.5, timer.getRemaining());
        assertEquals(1, timer.update(5.0));
        assertFalse(timer.isRunning());
        assertEquals(0.0, timer.getRemaining());
        assertEquals(0, timer.update(5.0));
    }

    /**
     * A stopped timer fires nothing until it is started again.
     */
    @Test
    void testStop()
    {
        final Timer timer = new Timer();
        timer.startRepeating(1.0);
        timer.stop();

        assertFalse(timer.isRunning());
        assertEquals(0.0, timer.getRemaining());
        assertEquals(0, timer.update(10.0));
        timer.startRepeating(1.0);
        assertEquals(2, timer.update(2.5));
    }

    /**
     * Starting a running timer restarts it with the new period and mode.
     */
    @Test
    void testRestart()
    {
        final Timer timer = new Timer();
        timer.startRepeating(1.0);
        timer.update(0.75);
        timer.start(4.0);

        assertEquals(4.0, timer.getRemaining());
        assertEquals(0, timer.update(3.0));
        assertEquals(1, timer.update(1.0));
        assertFalse(timer.isRunning());
    }

    /**
     * A step far above the period caps the count instead of overflowing.
     */
    @Test
    void testCountIsCapped()
    {
        final Timer timer = new Timer();
        timer.startRepeating(1.0E-9);

        assertEquals(Integer.MAX_VALUE, timer.update(1.0E9));
        assertTrue(timer.getRemaining() > 0.0);
    }

    /**
     * A refused start, of either kind, leaves the timer unchanged.
     */
    @Test
    void testRefusedStart()
    {
        final Timer timer = new Timer();
        timer.startRepeating(2.0);

        assertThrows(IllegalArgumentException.class, () -> timer.startRepeating(0.0));
        assertThrows(IllegalArgumentException.class, () -> timer.startRepeating(-1.0));
        assertThrows(IllegalArgumentException.class, () -> timer.start(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> timer.start(Double.POSITIVE_INFINITY));
        assertTrue(timer.isRunning());
        assertEquals(2.0, timer.getRemaining());
    }

    /**
     * A negative, {@code NaN} or infinite step is refused, also by a stopped timer, and changes nothing.
     */
    @Test
    void testRefusedStep()
    {
        final Timer timer = new Timer();
        timer.startRepeating(2.0);

        assertThrows(IllegalArgumentException.class, () -> timer.update(-0.1));
        assertThrows(IllegalArgumentException.class, () -> timer.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> timer.update(Double.POSITIVE_INFINITY));
        assertEquals(2.0, timer.getRemaining());
        timer.stop();
        assertThrows(IllegalArgumentException.class, () -> timer.update(-1.0));
    }
}
