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
package com.b3dgs.lionengine.platform.lwjgl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of {@link LwjglPacer} on a simulated time, without window nor wait (ADR-0524).
 */
final class LwjglPacerTest
{
    /** Nanoseconds per second. */
    private static final double SECOND = 1.0E9;
    /** Time simulated, in seconds. */
    private static final int DURATION = 100;
    /** Refresh rate the monitor reports, in Hz. */
    private static final int RATE = 120;
    /** Time a frame takes to be computed, in nanoseconds. */
    private static final long WORK = 2_000_000L;

    /**
     * Runs the frames of the platform on a simulated time.
     *
     * @param screenRate The real rate of the screen the swap waits for, in Hz, {@code 0} if the swap does not wait.
     * @param late The delay of the end of each wait, in nanoseconds.
     * @param synchro {@code true} if the platform asked the swap to wait for the screen.
     * @return The frames shown per second.
     */
    private static double run(double screenRate, long late, boolean synchro)
    {
        final long period = (long) SECOND / RATE;
        final long end = DURATION * (long) SECOND;
        long now = 0L;
        long deadline = 0L;
        int frames = 0;
        while (now < end)
        {
            now += WORK;
            if (screenRate > 0.0)
            {
                final double refresh = SECOND / screenRate;
                now = (long) (Math.ceil(now / refresh) * refresh);
            }
            frames++;
            deadline = LwjglPacer.nextDeadline(deadline, period, now, synchro);
            if (deadline > now)
            {
                now = deadline + late;
            }
        }
        return frames / (double) DURATION;
    }

    /**
     * Frames follow each other by one period, a late one followed by a shorter one; a frame late by more than one
     * period starts a new schedule.
     */
    @Test
    void testSchedule()
    {
        assertEquals(180L, LwjglPacer.nextDeadline(100L, 80L, 105L, false));
        assertEquals(180L, LwjglPacer.nextDeadline(100L, 80L, 175L, false));
        assertEquals(180L, LwjglPacer.nextDeadline(100L, 80L, 260L, false));
        assertEquals(261L, LwjglPacer.nextDeadline(100L, 80L, 261L, false));
    }

    /**
     * A synchronized frame ended by the screen a little early moves the schedule; one ended much earlier, by a swap
     * that did not wait, waits.
     */
    @Test
    void testScheduleFollowsScreen()
    {
        assertEquals(170L, LwjglPacer.nextDeadline(100L, 80L, 170L, true));
        assertEquals(180L, LwjglPacer.nextDeadline(100L, 80L, 169L, true));
        assertEquals(180L, LwjglPacer.nextDeadline(100L, 80L, 185L, true));
        assertEquals(261L, LwjglPacer.nextDeadline(100L, 80L, 261L, true));
    }

    /**
     * The rate asked is kept when the swap does not wait for the screen, however late the waits of the system end.
     *
     * @param late The delay of the end of each wait, in nanoseconds.
     * @param synchro {@code true} if the platform asked the swap to wait for the screen.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0, true", "60000, true", "930000, true", "2000000, true", "930000, false", "2000000, false"
    })
    void testRateWithoutScreen(long late, boolean synchro)
    {
        assertEquals(RATE, run(0.0, late, synchro), 0.1);
    }

    /**
     * No refresh is missed when the swap waits for a screen whose real rate is around the one it reports.
     *
     * @param screenRate The real rate of the screen, in Hz.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "119.88", "119.998", "120.0", "120.02", "120.9"
    })
    void testRateOfScreen(double screenRate)
    {
        assertEquals(screenRate, run(screenRate, 930_000L, true), 0.1);
    }
}
