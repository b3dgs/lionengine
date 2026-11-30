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
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputDeviceContract;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Binds the {@link InputDeviceContract} to {@link AwtInput}: the platform events are AWT key and mouse events sent to
 * the listeners of a canvas, headless (REQ-IN-002, REQ-IN-003, ADR-0045, ADR-0097).
 */
final class AwtInputContractTest extends InputDeviceContract
{
    /** Canvas of the device. */
    private final Canvas canvas = new Canvas();

    @Override
    protected InputDevice createDevice(Inbox inbox)
    {
        return new AwtInput(AwtInputFixtures.platform(canvas), inbox);
    }

    @Override
    protected void press(InputDevice device, int code)
    {
        if (code == Key.SPACE)
        {
            AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                       KeyEvent.KEY_PRESSED,
                                                       KeyEvent.VK_SPACE,
                                                       KeyEvent.KEY_LOCATION_STANDARD));
        }
        else
        {
            AwtInputFixtures.send(AwtInputFixtures.mouse(canvas, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1));
        }
    }

    @Override
    protected void release(InputDevice device, int code)
    {
        if (code == Key.SPACE)
        {
            AwtInputFixtures.send(AwtInputFixtures.key(canvas,
                                                       KeyEvent.KEY_RELEASED,
                                                       KeyEvent.VK_SPACE,
                                                       KeyEvent.KEY_LOCATION_STANDARD));
        }
        else
        {
            AwtInputFixtures.send(AwtInputFixtures.mouse(canvas, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1));
        }
    }

    @Override
    protected int[] getCodes()
    {
        return new int[]
        {
            Key.SPACE, PointerButton.LEFT
        };
    }
}
