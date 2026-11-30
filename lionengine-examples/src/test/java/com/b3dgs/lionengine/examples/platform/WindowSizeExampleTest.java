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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.EffectiveResult;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Runs {@link WindowSizeExample} on a headless platform whose screen shows at most 1600 by 900 pixels of window content
 * (REQ-DOC-001, REQ-DISPLAY-008, REQ-DISPLAY-011).
 */
final class WindowSizeExampleTest
{
    /**
     * The window opens at three times the logical frame, scaled by three; a larger window is reduced to the screen,
     * which the listener learns at the frame boundary, with the reason.
     */
    @Test
    void testResize()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(WindowSizeExample.WIDTH,
                                                               WindowSizeExample.HEIGHT,
                                                               WindowSizeExample.initialRequest(),
                                                               new Log().getSink());
        platform.setWindowBounds(1600, 900);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        assertEquals(960, platform.getSurfaceWidth());
        assertEquals(540, platform.getSurfaceHeight());
        assertEquals(new PresentationGeometry(0, 0, 960, 540, 3.0, 3.0), platform.getPresentationGeometry());
        assertFalse(platform.getEffectiveResult().degraded());

        final List<EffectiveResult> results = new ArrayList<>();
        WindowSizeExample.resize(platform, new WindowSize(1920, 1080), results::add);
        platform.iterate();
        inbox.deliverAll();

        final EffectiveResult result = results.get(0);
        assertEquals(new WindowSize(1600, 900), result.effective().windowSize());
        assertTrue(result.degraded());
        assertEquals("Window size 1920x1080 larger than the screen, 1600x900 used", result.reason());
        assertEquals(1600, platform.getSurfaceWidth());
        assertEquals(900, platform.getSurfaceHeight());
        assertEquals(new PresentationGeometry(0, 0, 1600, 900, 5.0, 5.0), platform.getPresentationGeometry());
    }
}
