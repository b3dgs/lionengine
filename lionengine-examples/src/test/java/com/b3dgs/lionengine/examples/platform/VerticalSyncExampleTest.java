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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.VerticalSync;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Runs {@link VerticalSyncExample} on a headless platform (REQ-DOC-001, REQ-DISPLAY-013).
 */
final class VerticalSyncExampleTest
{
    /**
     * The player turns the vertical synchronization off then on, each time from the next frame.
     */
    @Test
    void testSet()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(320, 240);
        platform.start(new ManualLoopDriver(), new InboxSpy());
        assertTrue(VerticalSyncExample.isOffered(platform));
        assertTrue(VerticalSyncExample.isOn(platform));

        VerticalSyncExample.set(platform, VerticalSync.OFF);
        assertTrue(VerticalSyncExample.isOn(platform));
        platform.iterate();
        assertFalse(VerticalSyncExample.isOn(platform));

        VerticalSyncExample.set(platform, VerticalSync.ON);
        platform.iterate();
        assertTrue(VerticalSyncExample.isOn(platform));
        assertEquals(VerticalSync.ON, platform.getDisplayRequest().verticalSync());
    }

    /**
     * The menu does not offer the setting on a platform without a choice.
     */
    @Test
    void testNotOffered()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(320, 240);
        platform.setFixedVerticalSync(VerticalSync.OFF);

        assertFalse(VerticalSyncExample.isOffered(platform));
    }
}
