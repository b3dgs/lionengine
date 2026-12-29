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
package com.b3dgs.lionengine.platform.lwjgl;

import org.lwjgl.glfw.GLFW;

import com.b3dgs.lionengine.platform.PlatformListeners;

/**
 * Input of the window of the LWJGL platform: the key, mouse button, cursor, scroll and focus callbacks of GLFW given to
 * the {@link LwjglInputListener}s (ADR-0124, ADR-0129, ADR-0351).
 *
 * <p>
 * A key repeat and a key without a GLFW key token are not given; a cursor position in screen coordinates is multiplied
 * by the scale of the window, device pixels per screen coordinate on each axis (ADR-0043); the cursor entering the
 * content is given by the position GLFW reports with it, its exit as such. The listeners are an array replaced at each
 * change, so that a listener added or removed during a delivery is concerned by the next events only. Thread of the
 * platform only; the GLFW constants used are compile-time values, so no native is needed.
 * </p>
 */
final class LwjglInput
{
    /** No input listener. */
    private static final LwjglInputListener[] NO_LISTENER = new LwjglInputListener[0];

    /** Capture of the pointer, given every cursor position. */
    private final LwjglPointerCapture capture;
    /** Input listeners; replaced, never modified. */
    private LwjglInputListener[] listeners = NO_LISTENER;
    /** Device pixels per screen coordinate, horizontally. */
    private double scaleX = 1.0;
    /** Device pixels per screen coordinate, vertically. */
    private double scaleY = 1.0;

    /**
     * Creates the input of a window, without listener, at the scale {@code 1}.
     *
     * @param capture The capture of the pointer of the window, given every cursor position in device pixels.
     */
    LwjglInput(LwjglPointerCapture capture)
    {
        super();
        this.capture = capture;
    }

    /**
     * Sets the scale of the window, measured when it opens.
     *
     * @param horizontal The device pixels per screen coordinate, horizontally.
     * @param vertical The device pixels per screen coordinate, vertically.
     */
    void setScale(double horizontal, double vertical)
    {
        scaleX = horizontal;
        scaleY = vertical;
    }

    /**
     * Adds a listener, after the others.
     *
     * @param listener The listener (never {@code null}).
     */
    void add(LwjglInputListener listener)
    {
        listeners = PlatformListeners.added(listeners, listener);
    }

    /**
     * Removes a listener; no effect if it was not added.
     *
     * @param listener The listener.
     */
    void remove(LwjglInputListener listener)
    {
        listeners = PlatformListeners.removed(listeners, listener);
    }

    /**
     * Gives a key event to the listeners, unless the key has no token.
     *
     * @param key The GLFW key token, {@code GLFW_KEY_UNKNOWN} if none.
     * @param action The GLFW action.
     */
    void key(int key, int action)
    {
        if (key != GLFW.GLFW_KEY_UNKNOWN)
        {
            final boolean pressed = action == GLFW.GLFW_PRESS;
            final LwjglInputListener[] current = listeners;
            for (int i = 0; i < current.length; i++)
            {
                if (action == GLFW.GLFW_REPEAT)
                {
                    current[i].onKeyRepeated(key);
                }
                else
                {
                    current[i].onKey(key, pressed);
                }
            }
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && action != GLFW.GLFW_RELEASE)
        {
            erase();
        }
    }

    /**
     * Gives a typed character to the listeners.
     *
     * @param codePoint The Unicode code point.
     */
    void character(int codePoint)
    {
        final LwjglInputListener[] current = listeners;
        for (int i = 0; i < current.length; i++)
        {
            current[i].onCharacter(codePoint);
        }
    }

    /**
     * Tells the listeners the text the input method composes.
     *
     * @param text The text, empty if none.
     * @param caret The index of the {@code char} the caret stands before.
     */
    void preedit(String text, int caret)
    {
        final LwjglInputListener[] current = listeners;
        for (int i = 0; i < current.length; i++)
        {
            current[i].onComposition(text, caret);
        }
    }

    /**
     * Tells the listeners that the player erases a character.
     */
    private void erase()
    {
        final LwjglInputListener[] current = listeners;
        for (int i = 0; i < current.length; i++)
        {
            current[i].onErase();
        }
    }

    /**
     * Gives a mouse button event to the listeners.
     *
     * @param button The GLFW mouse button number.
     * @param action The GLFW action.
     */
    void button(int button, int action)
    {
        final boolean pressed = action == GLFW.GLFW_PRESS;
        final LwjglInputListener[] current = listeners;
        for (int i = 0; i < current.length; i++)
        {
            current[i].onMouseButton(button, pressed);
        }
    }

    /**
     * Gives a cursor position to the listeners, in device pixels.
     *
     * @param x The horizontal position in screen coordinates.
     * @param y The vertical position in screen coordinates.
     */
    void cursor(double x, double y)
    {
        final double deviceX = x * scaleX;
        final double deviceY = y * scaleY;
        capture.move(deviceX, deviceY);
        final LwjglInputListener[] current = listeners;
        for (int i = 0; i < current.length; i++)
        {
            current[i].onCursorMoved(deviceX, deviceY);
        }
    }

    /**
     * Gives a scroll of the mouse wheel or a touchpad to the listeners, as GLFW reports it.
     *
     * @param xOffset The horizontal offset, in notches, positive to the right.
     * @param yOffset The vertical offset, in notches, positive away from the user.
     */
    void scroll(double xOffset, double yOffset)
    {
        final LwjglInputListener[] current = listeners;
        for (int i = 0; i < current.length; i++)
        {
            current[i].onScroll(xOffset, yOffset);
        }
    }

    /**
     * Gives the exit of the cursor to the listeners; its entry comes with the position GLFW reports.
     *
     * @param entered {@code true} if the cursor entered the content.
     */
    void enter(boolean entered)
    {
        if (!entered)
        {
            final LwjglInputListener[] current = listeners;
            for (int i = 0; i < current.length; i++)
            {
                current[i].onCursorExited();
            }
        }
    }

    /**
     * Gives a focus change to the listeners.
     *
     * @param focused {@code true} if the window gained the focus.
     */
    void focus(boolean focused)
    {
        final LwjglInputListener[] current = listeners;
        for (int i = 0; i < current.length; i++)
        {
            current[i].onFocusChanged(focused);
        }
    }
}
