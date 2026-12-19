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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.GraphicsEnvironment;
import java.util.Collections;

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
     * The frame rate of the pacing: the refresh rate, at most the cap of the loop, at most 10 Hz in the background
     * (ADR-0448).
     */
    @Test
    void testFrameRate()
    {
        assertEquals(60, AwtPlatform.getFrameRate(60, LoopDriver.UNCAPPED, false));
        assertEquals(50, AwtPlatform.getFrameRate(60, 50, false));
        assertEquals(60, AwtPlatform.getFrameRate(60, 144, false));
        assertEquals(10, AwtPlatform.getFrameRate(60, 50, true));
        assertEquals(5, AwtPlatform.getFrameRate(5, 50, true));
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
