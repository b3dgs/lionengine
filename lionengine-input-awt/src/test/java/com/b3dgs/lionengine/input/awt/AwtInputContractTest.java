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
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputDeviceContract;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * Binds the {@link InputDeviceContract} to {@link AwtInput}: the platform events are AWT key and mouse events sent to
 * the listeners of a canvas, headless, on a platform whose 320 by 240 frame is presented at the scale 1 on a surface of
 * the same size (REQ-IN-002, REQ-IN-003, REQ-IN-004, ADR-0045, ADR-0097, ADR-0098). It has no axis.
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

    @Override
    protected void focusLost(InputDevice device)
    {
        AwtInputFixtures.focus(canvas, FocusEvent.FOCUS_LOST, true);
    }

    @Override
    protected boolean hasPointer()
    {
        return true;
    }

    @Override
    protected void move(InputDevice device, double deviceX, double deviceY)
    {
        AwtInputFixtures.send(AwtInputFixtures.motion(canvas, MouseEvent.MOUSE_MOVED, (int) deviceX, (int) deviceY));
    }

    @Override
    protected void exit(InputDevice device)
    {
        AwtInputFixtures.send(AwtInputFixtures.motion(canvas, MouseEvent.MOUSE_EXITED, 0, 0));
    }

    @Override
    protected double[][] getPointerSamples()
    {
        return new double[][]
        {
            {
                10.0, 20.0, 10.0, 20.0, 1.0
            },
            {
                0.0, 0.0, 0.0, 0.0, 1.0
            },
            {
                319.0, 239.0, 319.0, 239.0, 1.0
            },
            {
                320.0, 100.0, 320.0, 100.0, 0.0
            },
            {
                -5.0, 7.0, -5.0, 7.0, 0.0
            }
        };
    }
}
