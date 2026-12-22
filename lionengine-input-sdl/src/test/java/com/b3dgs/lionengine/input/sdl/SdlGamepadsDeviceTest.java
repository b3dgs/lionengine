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
package com.b3dgs.lionengine.input.sdl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Bindings;

/**
 * Test {@link SdlGamepads} with a physical gamepad, plugged in before the test (tag {@code gamepad-device}: a desktop
 * with a gamepad, never the CI; profile {@code gamepad-device-tests}, ADR-0121).
 */
@Tag("gamepad-device")
final class SdlGamepadsDeviceTest
{
    /**
     * A gamepad plugged in before the start takes slot 1 at the start, at rest: no button held, the left stick and the
     * right trigger within the default dead zone; closing the adapter disconnects it.
     */
    @Test
    void testPhysicalGamepad()
    {
        final GamepadRig rig = new GamepadRig();
        try (SdlGamepads gamepads = new SdlGamepads(rig.getPlatform(), rig.getInbox()))
        {
            rig.attach(gamepads);
            assertTrue(rig.await(() -> gamepads.getGamepad(0).isConnected()), "Plug a gamepad in before the test");
            rig.frame();
            assertFalse(rig.getState().isDown(GamepadRig.JUMP), "Release the south button");
            assertTrue(Math.abs(rig.getState().getValue(GamepadRig.MOVE)) < Bindings.DEFAULT_DEAD_ZONE,
                       "Left stick not at rest");
            assertTrue(rig.getState().getValue(GamepadRig.THROTTLE) < Bindings.DEFAULT_DEAD_ZONE,
                       "Right trigger not at rest");
        }
        assertTrue(rig.await(() -> rig.getDisconnected(1) == 1));
    }
}
