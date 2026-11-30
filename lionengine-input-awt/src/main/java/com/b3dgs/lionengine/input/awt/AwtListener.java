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

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;

import com.b3dgs.lionengine.input.DeviceEvents;

/**
 * Listener of the canvas: maps the AWT key and mouse button events to engine codes and posts them (REQ-IN-002,
 * ADR-0097).
 *
 * <p>
 * Called by AWT on its event thread, the one platform thread of the device. Events without an engine code are
 * dropped; key typing (text entry) and the other mouse events are not input codes.
 * </p>
 */
final class AwtListener implements KeyListener, MouseListener
{
    /** Events of the device. */
    private final DeviceEvents events;

    /**
     * Creates the listener.
     *
     * @param events The events of the device.
     */
    AwtListener(DeviceEvents events)
    {
        this.events = events;
    }

    @Override
    public void keyPressed(KeyEvent event)
    {
        final int code = AwtCodes.key(event.getKeyCode(), event.getKeyLocation());
        if (code != AwtCodes.NONE)
        {
            events.press(code);
        }
    }

    @Override
    public void keyReleased(KeyEvent event)
    {
        final int code = AwtCodes.key(event.getKeyCode(), event.getKeyLocation());
        if (code != AwtCodes.NONE)
        {
            events.release(code);
        }
    }

    @Override
    public void keyTyped(KeyEvent event)
    {
        // Text entry is a separate character stream, not an input code (ADR-0035).
    }

    @Override
    public void mousePressed(MouseEvent event)
    {
        final int code = AwtCodes.button(event.getButton());
        if (code != AwtCodes.NONE)
        {
            events.press(code);
        }
    }

    @Override
    public void mouseReleased(MouseEvent event)
    {
        final int code = AwtCodes.button(event.getButton());
        if (code != AwtCodes.NONE)
        {
            events.release(code);
        }
    }

    @Override
    public void mouseClicked(MouseEvent event)
    {
        // The press and the release are already posted.
    }

    @Override
    public void mouseEntered(MouseEvent event)
    {
        // No pointer position yet (ADR-0097).
    }

    @Override
    public void mouseExited(MouseEvent event)
    {
        // No pointer position yet (ADR-0097).
    }
}
