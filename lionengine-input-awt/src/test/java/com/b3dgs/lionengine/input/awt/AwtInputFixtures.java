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
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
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
     * Sends a typed key event to the key listeners of a canvas.
     *
     * @param canvas The canvas.
     * @param typed The character typed (a UTF-16 unit).
     */
    static void type(Canvas canvas, char typed)
    {
        final KeyEvent event = new KeyEvent(canvas, KeyEvent.KEY_TYPED, 0L, 0, KeyEvent.VK_UNDEFINED, typed);
        final KeyListener[] listeners = canvas.getKeyListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].keyTyped(event);
        }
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
     * Creates a mouse event without button at a position of a canvas.
     *
     * @param canvas The canvas.
     * @param id {@link MouseEvent#MOUSE_MOVED}, {@link MouseEvent#MOUSE_DRAGGED}, {@link MouseEvent#MOUSE_ENTERED} or
     *            {@link MouseEvent#MOUSE_EXITED}.
     * @param x The horizontal position in AWT units of the canvas.
     * @param y The vertical position in AWT units of the canvas.
     * @return The event.
     */
    static MouseEvent motion(Canvas canvas, int id, int x, int y)
    {
        return new MouseEvent(canvas, id, 0L, 0, x, y, 0, false, MouseEvent.NOBUTTON);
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
     * Sends a mouse event to the mouse or mouse motion listeners of its canvas.
     *
     * @param event The event: pressed, released, entered, exited, moved or dragged.
     */
    static void send(MouseEvent event)
    {
        final MouseListener[] listeners = event.getComponent().getMouseListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            switch (event.getID())
            {
                case MouseEvent.MOUSE_PRESSED -> listeners[i].mousePressed(event);
                case MouseEvent.MOUSE_RELEASED -> listeners[i].mouseReleased(event);
                case MouseEvent.MOUSE_ENTERED -> listeners[i].mouseEntered(event);
                case MouseEvent.MOUSE_EXITED -> listeners[i].mouseExited(event);
                default -> sendMotion(event);
            }
        }
    }

    /**
     * Sends a wheel event to the mouse wheel listeners of a canvas: a unit scroll whose precise rotation is the notches
     * turned, its whole rotation the notches rounded toward zero.
     *
     * @param canvas The canvas.
     * @param notches The notches turned, positive toward the player.
     */
    static void wheel(Canvas canvas, double notches)
    {
        final MouseWheelEvent event = new MouseWheelEvent(canvas,
                                                          MouseEvent.MOUSE_WHEEL,
                                                          0L,
                                                          0,
                                                          1,
                                                          1,
                                                          1,
                                                          1,
                                                          0,
                                                          false,
                                                          MouseWheelEvent.WHEEL_UNIT_SCROLL,
                                                          3,
                                                          (int) notches,
                                                          notches);
        final MouseWheelListener[] listeners = canvas.getMouseWheelListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            listeners[i].mouseWheelMoved(event);
        }
    }

    /**
     * Sends a focus event to the focus listeners of a canvas.
     *
     * @param canvas The canvas.
     * @param id The event id: {@link FocusEvent#FOCUS_GAINED} or {@link FocusEvent#FOCUS_LOST}.
     * @param temporary {@code true} for a temporary change, such as the deactivation of the window.
     */
    static void focus(Canvas canvas, int id, boolean temporary)
    {
        final FocusEvent event = new FocusEvent(canvas, id, temporary);
        final FocusListener[] listeners = canvas.getFocusListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            if (id == FocusEvent.FOCUS_LOST)
            {
                listeners[i].focusLost(event);
            }
            else
            {
                listeners[i].focusGained(event);
            }
        }
    }

    /**
     * Sends a mouse motion event to the mouse motion listeners of its canvas.
     *
     * @param event The event: moved or dragged.
     */
    private static void sendMotion(MouseEvent event)
    {
        final MouseMotionListener[] listeners = event.getComponent().getMouseMotionListeners();
        for (int i = 0; i < listeners.length; i++)
        {
            if (event.getID() == MouseEvent.MOUSE_DRAGGED)
            {
                listeners[i].mouseDragged(event);
            }
            else
            {
                listeners[i].mouseMoved(event);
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
