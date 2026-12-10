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
package com.b3dgs.lionengine.examples.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakePointerCapture;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Runs {@link PointerCaptureExample} on a headless platform with and without the capture capability (REQ-DOC-001,
 * REQ-PLATFORM-004, ADR-0306).
 */
final class PointerCaptureExampleTest
{
    /**
     * Creates a started headless platform.
     *
     * @param capture The capture capability, {@code null} for none.
     * @return The platform.
     */
    private static HeadlessPlatform create(PointerCapture capture)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(PointerCaptureExample.WIDTH,
                                                               PointerCaptureExample.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.INTEGER,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        if (capture != null)
        {
            platform.setCapability(PointerCapture.class, capture);
        }
        platform.start(new ManualLoopDriver(), new InboxSpy());
        return platform;
    }

    /**
     * Captured, the ship follows the motion converted to logical-frame pixels and stays in the frame; paused, the
     * mouse is released and the ship stays.
     */
    @Test
    void testCaptured()
    {
        final FakePointerCapture capture = new FakePointerCapture();
        final HeadlessPlatform platform = create(capture);
        final double scale = platform.getPresentationGeometry().scaleX();
        final PointerCaptureExample example = new PointerCaptureExample(platform);
        assertTrue(example.canCapture());

        example.setPlaying(true);
        capture.move(10.0 * scale, -4.0 * scale);
        example.step();
        assertEquals(90.0, example.getX(), 1.0e-9);
        assertEquals(56.0, example.getY(), 1.0e-9);

        capture.move(1000.0 * scale, 0.0);
        example.step();
        assertEquals(PointerCaptureExample.WIDTH - 1.0, example.getX(), 1.0e-9);

        example.setPlaying(false);
        capture.move(-50.0, 0.0);
        example.step();
        assertEquals(PointerCaptureExample.WIDTH - 1.0, example.getX(), 1.0e-9);
        assertEquals(List.of(Boolean.TRUE, Boolean.FALSE), capture.getRequests());
    }

    /**
     * Without the capability nothing is captured and the ship does not move.
     */
    @Test
    void testWithoutCapture()
    {
        final PointerCaptureExample example = new PointerCaptureExample(create(null));
        assertFalse(example.canCapture());

        example.setPlaying(true);
        example.step();

        assertEquals(PointerCaptureExample.WIDTH / 2.0, example.getX(), 1.0e-9);
        assertEquals(PointerCaptureExample.HEIGHT / 2.0, example.getY(), 1.0e-9);
    }
}
