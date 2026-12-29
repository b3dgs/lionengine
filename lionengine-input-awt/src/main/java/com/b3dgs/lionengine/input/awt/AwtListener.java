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
import java.awt.GraphicsConfiguration;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.awt.geom.AffineTransform;

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.TypedText;

/**
 * Listener of the canvas: maps the AWT key and mouse button events to engine codes and posts them, and posts the mouse
 * position as pointer {@code 0} in device pixels, the turns of the mouse wheel, and the loss of the focus (REQ-IN-002,
 * REQ-IN-004, REQ-IN-005, REQ-IN-008, REQ-IN-009, ADR-0097, ADR-0098, ADR-0099, ADR-0205, ADR-0351).
 *
 * <p>
 * Called by AWT on its event thread, the one platform thread of the device. Events without an engine code are
 * dropped; clicks are not input codes. A typed key ({@link KeyEvent#KEY_TYPED}) posts its character as typed text
 * ({@link DeviceEvents#type(int)}), repeats included, unless a Command key is held, whose
 * shortcuts AWT also types on a Mac; a character outside the Basic Multilingual Plane arrives as two
 * typed events, a high then a low surrogate, and is posted as one code point; control characters are not typed. A
 * mouse position, in AWT units of the canvas, is multiplied by the scale of the canvas's graphics configuration
 * (device pixels, as the platform reports the surface size), read again only when the configuration changes; a moved,
 * dragged or entered mouse posts its position, an exited mouse posts the exit of the pointer. A turn of the wheel posts
 * its precise rotation in notches ({@link DeviceEvents#wheel(double)}). When the canvas loses the keyboard focus,
 * permanently or because its window is deactivated, everything held is released ({@link DeviceEvents#releaseAll()}).
 * </p>
 */
final class AwtListener implements KeyListener, MouseListener, MouseMotionListener, MouseWheelListener, FocusListener
{
    /** Index of the mouse pointer. */
    static final int MOUSE = 0;

    /** Value of no pending high surrogate, which is no typable code point either. */
    private static final char NO_SURROGATE = 0;

    /** Canvas listened to. */
    private final Canvas canvas;
    /** Events of the device. */
    private final DeviceEvents events;
    /** Graphics configuration of the last scale read, {@code null} when the canvas is not displayed. */
    private GraphicsConfiguration configuration;
    /** High surrogate typed and waiting for its low half, {@link #NO_SURROGATE} if none. */
    private char highSurrogate;
    /** Horizontal scale from AWT units to device pixels. */
    private double scaleX = 1.0;
    /** Vertical scale from AWT units to device pixels. */
    private double scaleY = 1.0;

    /**
     * Creates the listener.
     *
     * @param canvas The canvas listened to.
     * @param events The events of the device.
     */
    AwtListener(Canvas canvas, DeviceEvents events)
    {
        this.canvas = canvas;
        this.events = events;
    }

    /**
     * Posts the position of a mouse event in device pixels.
     *
     * @param event The event.
     */
    private void move(MouseEvent event)
    {
        final GraphicsConfiguration current = canvas.getGraphicsConfiguration();
        if (current != configuration)
        {
            configuration = current;
            if (current == null)
            {
                scaleX = 1.0;
                scaleY = 1.0;
            }
            else
            {
                final AffineTransform transform = current.getDefaultTransform();
                scaleX = transform.getScaleX();
                scaleY = transform.getScaleY();
            }
        }
        events.move(MOUSE, event.getX() * scaleX, event.getY() * scaleY);
    }

    @Override
    public void keyPressed(KeyEvent event)
    {
        final int code = AwtCodes.key(event.getKeyCode(), event.getKeyLocation());
        if (code != AwtCodes.NONE)
        {
            events.press(code);
        }
        if (code == Key.BACKSPACE)
        {
            // Repeats included, unlike the press.
            events.erase(1);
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
        final char typed = event.getKeyChar();
        if (Character.isHighSurrogate(typed))
        {
            highSurrogate = typed;
        }
        else
        {
            int codePoint = typed;
            if (Character.isLowSurrogate(typed))
            {
                codePoint = highSurrogate == NO_SURROGATE ? NO_SURROGATE : Character.toCodePoint(highSurrogate, typed);
            }
            highSurrogate = NO_SURROGATE;
            if (TypedText.isTypable(codePoint) && !event.isMetaDown())
            {
                events.type(codePoint);
            }
        }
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
        move(event);
    }

    @Override
    public void mouseExited(MouseEvent event)
    {
        events.exit(MOUSE);
    }

    @Override
    public void mouseMoved(MouseEvent event)
    {
        move(event);
    }

    @Override
    public void mouseDragged(MouseEvent event)
    {
        move(event);
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent event)
    {
        events.wheel(event.getPreciseWheelRotation());
    }

    @Override
    public void focusGained(FocusEvent event)
    {
        // Keys held while the focus was away count from their next press.
    }

    @Override
    public void focusLost(FocusEvent event)
    {
        events.releaseAll();
    }
}
