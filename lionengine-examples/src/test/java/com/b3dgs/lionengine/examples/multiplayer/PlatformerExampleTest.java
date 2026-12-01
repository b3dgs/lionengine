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
package com.b3dgs.lionengine.examples.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakeMulticastLock;
import com.b3dgs.lionengine.platform.MulticastLock;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Test {@link PlatformerExample}: a host and a distant guest each see their own jumper respond at once, the server
 * later; both clients end with both jumpers at the server's positions; the host held the multicast lock of its
 * platform while it served (REQ-MP-011, REQ-MP-013, REQ-MP-014, ADR-0117, ADR-0130).
 */
final class PlatformerExampleTest
{
    /**
     * Creates a headless platform providing a multicast lock, as an Android device does.
     *
     * @return The platform.
     */
    private static HeadlessPlatform platform()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(320,
                                                               240,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        platform.setCapability(MulticastLock.class, new FakeMulticastLock());
        return platform;
    }

    /**
     * Over the conditions of a distant guest.
     */
    @Test
    void testDistant()
    {
        final PlatformerResult result = PlatformerExample.run(PlatformerExample.DISTANT, platform());

        assertEquals(new PlatformerResult(0, 11, 1, 1, 1.1666666666666674, true, true), result);
    }

    /**
     * A run gives the same result each time.
     */
    @Test
    void testSame()
    {
        assertEquals(PlatformerExample.run(PlatformerExample.DISTANT, platform()),
                     PlatformerExample.run(PlatformerExample.DISTANT, platform()));
    }
}
