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
package com.b3dgs.lionengine.platform.awt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.GraphicsEnvironment;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Test of {@link AwtPlatform} without display: arguments, frame pacing and the Java2D pipeline on Windows (ADR-0165).
 */
final class AwtPlatformTest
{
    /** System property of the Direct3D pipeline of Java2D on Windows. */
    private static final String D3D = "sun.java2d.d3d";
    /** System property of the name of the operating system. */
    private static final String OS_NAME = "os.name";
    /** Seconds to wait for a thread, long enough for a busy machine. */
    private static final long TIMEOUT_SECONDS = 10L;
    /** Milliseconds given to a start to return too early. */
    private static final long WAIT_MILLIS = 200L;
    /** Windowed request. */
    private static final DisplayRequest REQUEST = new DisplayRequest(ScreenMode.WINDOWED,
                                                                     null,
                                                                     null,
                                                                     ScalingPolicy.FIT,
                                                                     Collections.emptyList());
    /** Sink writing nothing. */
    private static final LogSink SINK = (level, message, error) ->
    {
        // Nothing to write.
    };

    /**
     * Invalid creation arguments are rejected before the display is used.
     */
    @Test
    void testArguments()
    {
        assertThrows(IllegalArgumentException.class, () -> new AwtPlatform(0, 1, REQUEST, SINK));
        assertThrows(IllegalArgumentException.class, () -> new AwtPlatform(1, 0, REQUEST, SINK));
        assertThrows(IllegalArgumentException.class, () -> new AwtPlatform(1, 1, null, SINK));
        assertThrows(IllegalArgumentException.class, () -> new AwtPlatform(1, 1, REQUEST, null));
    }

    /**
     * Without display, the platform cannot be created.
     */
    @Test
    void testHeadless()
    {
        assumeTrue(GraphicsEnvironment.isHeadless());

        assertThrows(IllegalStateException.class, () -> new AwtPlatform(1, 1, REQUEST, SINK));
    }

    /**
     * Frames follow each other by one period; a frame late by more than one period starts a new schedule.
     */
    @Test
    void testNextDeadline()
    {
        assertEquals(110L, AwtPlatform.nextDeadline(100L, 10L, 105L));
        assertEquals(110L, AwtPlatform.nextDeadline(100L, 10L, 115L));
        assertEquals(110L, AwtPlatform.nextDeadline(100L, 10L, 120L));
        assertEquals(121L, AwtPlatform.nextDeadline(100L, 10L, 121L));
    }

    /**
     * A start interrupted while a step runs asks the loop to stop, and ends only once the runtime thread has ended,
     * with the interrupt flag set, an interruption that comes again included.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testInterruptedWaitsForRuntimeThread() throws InterruptedException
    {
        final CountDownLatch stepping = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final StopLatchDriver driver = new StopLatchDriver();
        final AtomicBoolean ended = new AtomicBoolean();
        final AtomicBoolean endedAtReturn = new AtomicBoolean();
        final AtomicBoolean interrupted = new AtomicBoolean();
        final Thread starter = new Thread(() ->
        {
            AwtPlatform.run(() ->
            {
                stepping.countDown();
                await(release);
                ended.set(true);
            }, driver);
            endedAtReturn.set(ended.get());
            interrupted.set(Thread.currentThread().isInterrupted());
        });
        starter.start();
        await(stepping);

        starter.interrupt();
        await(driver.stopped);
        starter.interrupt();
        starter.join(WAIT_MILLIS);
        assertTrue(starter.isAlive(), "The start returned while a step runs");
        release.countDown();
        starter.join();

        assertTrue(endedAtReturn.get());
        assertTrue(interrupted.get());
    }

    /**
     * An interrupted start throws the failure of the loop, with the interrupt flag set.
     */
    @Test
    void testInterruptedFailure()
    {
        final StopLatchDriver driver = new StopLatchDriver();
        final IllegalStateException failure = new IllegalStateException("loop");
        final Runnable loop = () ->
        {
            await(driver.stopped);
            throw failure;
        };

        Thread.currentThread().interrupt();
        final IllegalStateException thrown;
        final boolean interrupted;
        try
        {
            thrown = assertThrows(IllegalStateException.class, () -> AwtPlatform.run(loop, driver));
        }
        finally
        {
            interrupted = Thread.interrupted();
        }

        assertSame(failure, thrown);
        assertTrue(interrupted);
    }

    /**
     * Waits for a latch.
     *
     * @param latch The latch.
     */
    private static void await(CountDownLatch latch)
    {
        try
        {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "Not reached in time");
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Loop driver that tells when it is asked to stop, and does nothing else.
     */
    private static final class StopLatchDriver implements LoopDriver
    {
        /** Counted down when the loop is asked to stop. */
        private final CountDownLatch stopped = new CountDownLatch(1);

        @Override
        public void stop()
        {
            stopped.countDown();
        }

        @Override
        public void iterate()
        {
            // Nothing to run.
        }

        @Override
        public boolean isRunning()
        {
            return stopped.getCount() > 0L;
        }

        @Override
        public void pause()
        {
            // Never paused.
        }

        @Override
        public void resume()
        {
            // Never paused.
        }

        @Override
        public void dropLag()
        {
            // No time.
        }

        @Override
        public void setTimeScale(double scale)
        {
            // No time.
        }
    }

    /**
     * The Direct3D pipeline is turned off on Windows when the application set no value, and nowhere else (ADR-0165).
     *
     * @param osName The name of the operating system.
     * @param direct3d The value of {@code sun.java2d.d3d}, {@code null} if not set.
     * @param expected {@code true} if the platform sets {@code sun.java2d.d3d} to {@code false}.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "Windows 11, , true", "Windows Server 2022, , true", "Windows 11, true, false", "Windows 11, false, false",
        "Linux, , false", "Mac OS X, , false", "'', , false"
    })
    void testDirect3dTurnedOff(String osName, String direct3d, boolean expected)
    {
        assertEquals(expected, AwtPlatform.isDirect3dTurnedOff(osName, direct3d));
    }

    /**
     * Once the class is initialized, the rule has nothing left to set on the running system: on Windows the property
     * holds a value (the Windows job of the CI runs this test on a real Windows JVM), elsewhere it is untouched
     * (ADR-0165).
     */
    @Test
    void testDirect3dPropertyApplied()
    {
        final String osName = System.getProperty(OS_NAME, "");
        // This first call initializes the class, whose static initializer applies the rule to this JVM.
        assertEquals(osName.startsWith("Windows"), AwtPlatform.isDirect3dTurnedOff(osName, null));

        assertFalse(AwtPlatform.isDirect3dTurnedOff(osName, System.getProperty(D3D)));
    }
}
