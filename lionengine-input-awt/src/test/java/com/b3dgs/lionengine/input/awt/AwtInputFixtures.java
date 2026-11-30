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
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.Collections;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Fixtures of the AWT input tests: a headless platform carrying a canvas, and the AWT events a canvas receives,
 * sent straight to its listeners on the calling thread as the AWT event thread would.
 */
final class AwtInputFixtures
{
    /** Tag of the tests that need a display. */
    static final String PLATFORM = "platform";
    /** Logical frame width. */
    static final int WIDTH = 320;
    /** Logical frame height. */
    static final int HEIGHT = 240;
    /** Windowed request with {@code FIT} scaling and no filter. */
    static final DisplayRequest REQUEST = new DisplayRequest(ScreenMode.WINDOWED,
                                                             null,
                                                             ScalingPolicy.FIT,
                                                             Collections.emptyList());
    /** Log sink writing nothing. */
    static final LogSink SINK = (level, message, error) ->
    {
        // Nothing to write.
    };

    /**
     * Creates a headless platform whose AWT surface is a canvas.
     *
     * @param canvas The canvas.
     * @return The platform.
     */
    static HeadlessPlatform platform(Canvas canvas)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH, HEIGHT, REQUEST, SINK);
        platform.setCapability(AwtSurface.class, () -> canvas);
        return platform;
    }

    /**
     * Creates a key event of a canvas.
     *
     * @param canvas The canvas.
     * @param id {@link KeyEvent#KEY_PRESSED} or {@link KeyEvent#KEY_RELEASED}.
     * @param keyCode The AWT virtual key code.
     * @param location The AWT key location.
     * @return The event.
     */
    static KeyEvent key(Canvas canvas, int id, int keyCode, int location)
    {
        return new KeyEvent(canvas, id, 0L, 0, keyCode, KeyEvent.CHAR_UNDEFINED, location);
    }

    /**
     * Creates a mouse button event of a canvas.
     *
     * @param canvas The canvas.
     * @param id {@link MouseEvent#MOUSE_PRESSED} or {@link MouseEvent#MOUSE_RELEASED}.
     * @param button The AWT button.
     * @return The event.
     */
    static MouseEvent mouse(Canvas canvas, int id, int button)
    {
        return new MouseEvent(canvas, id, 0L, 0, 1, 1, 1, false, button);
    }

    /**
     * Sends a key event to the key listeners of its canvas.
     *
     * @param event The event.
     */
    static void send(KeyEvent event)
    {
        final KeyListener[] listeners = event.getComponent().getKeyListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            if (event.getID() == KeyEvent.KEY_PRESSED)
            {
                listeners[i].keyPressed(event);
            }
            else
            {
                listeners[i].keyReleased(event);
            }
        }
    }

    /**
     * Sends a mouse button event to the mouse listeners of its canvas.
     *
     * @param event The event.
     */
    static void send(MouseEvent event)
    {
        final MouseListener[] listeners = event.getComponent().getMouseListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            if (event.getID() == MouseEvent.MOUSE_PRESSED)
            {
                listeners[i].mousePressed(event);
            }
            else
            {
                listeners[i].mouseReleased(event);
            }
        }
    }

    /**
     * Private constructor.
     */
    private AwtInputFixtures()
    {
        throw new AssertionError();
    }
}
