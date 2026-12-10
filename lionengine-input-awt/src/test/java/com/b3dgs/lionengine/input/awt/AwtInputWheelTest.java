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
package com.b3dgs.lionengine.input.awt;

import java.awt.Canvas;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.WheelDeviceContract;

/**
 * Binds the {@link WheelDeviceContract} to {@link AwtInput}: the platform wheel events are AWT mouse wheel events
 * sent to the wheel listeners of a canvas, headless, with their precise rotation (REQ-IN-009, ADR-0351).
 */
final class AwtInputWheelTest extends WheelDeviceContract
{
    /** Canvas of the device. */
    private final Canvas canvas = new Canvas();

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        return new AwtInput(AwtInputFixtures.platform(canvas), inbox);
    }

    @Override
    protected void wheel(InputDevice device, double notches)
    {
        AwtInputFixtures.wheel(canvas, notches);
    }
}
