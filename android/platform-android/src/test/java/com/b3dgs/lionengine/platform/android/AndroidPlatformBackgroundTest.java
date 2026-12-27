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
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * Test on the JVM the reason logged when the background event of an activity pause cannot be delivered (REQ-RT-008,
 * ADR-0146).
 */
final class AndroidPlatformBackgroundTest
{
    /** Reason without a loop. */
    private static final String NO_LOOP = "not delivered before the pause: no loop runs";

    /**
     * Creates the test.
     */
    AndroidPlatformBackgroundTest()
    {
        super();
    }

    /**
     * An event accepted while the loop runs is to be delivered, and is refused by a running loop only when its inbox
     * is full.
     */
    @Test
    void testRunning()
    {
        assertNull(AndroidPlatform.getUndeliverable(true, true));
        assertEquals("refused by the full inbox", AndroidPlatform.getUndeliverable(false, true));
    }

    /**
     * Without a loop the reason is its absence, also when the closed inbox of a stopped loop refused the event.
     */
    @Test
    void testStopped()
    {
        assertEquals(NO_LOOP, AndroidPlatform.getUndeliverable(true, false));
        assertEquals(NO_LOOP, AndroidPlatform.getUndeliverable(false, false));
    }
}
