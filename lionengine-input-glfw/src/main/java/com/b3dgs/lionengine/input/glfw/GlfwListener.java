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
package com.b3dgs.lionengine.input.glfw;

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.TypedText;
import com.b3dgs.lionengine.platform.lwjgl.LwjglInputListener;

/**
 * Input listener of the window: maps the GLFW keys and mouse buttons to engine codes and posts them, posts the cursor
 * as pointer {@code 0} in device pixels, the vertical scroll as wheel notches, and the loss of the focus (REQ-IN-002,
 * REQ-IN-004, REQ-IN-005, REQ-IN-008, REQ-IN-009, ADR-0097, ADR-0098, ADR-0099, ADR-0129, ADR-0205, ADR-0351).
 *
 * <p>
 * Called by the LWJGL platform on its loop thread, the one platform thread of the device, while it handles the window
 * events. Keys and buttons without an engine code are dropped; the repeats of a key only edit a text. A typed character
 * is posted as typed text ({@link DeviceEvents#type(int)}), repeats included, unless it is not typable (REQ-IN-008,
 * ADR-0205). When the window loses the focus, everything held is released ({@link DeviceEvents#releaseAll()}); gaining
 * it changes nothing, a key still held counting from its next press.
 * </p>
 */
final class GlfwListener implements LwjglInputListener
{
    /** Index of the mouse pointer. */
    static final int MOUSE = 0;

    /** Events of the device. */
    private final DeviceEvents events;

    /**
     * Creates the listener.
     *
     * @param events The events of the device.
     */
    GlfwListener(DeviceEvents events)
    {
        this.events = events;
    }

    /**
     * Posts the press or the release of an engine code.
     *
     * @param code The engine code, {@link GlfwCodes#NONE} to drop it.
     * @param pressed {@code true} for a press.
     */
    private void post(int code, boolean pressed)
    {
        if (code != GlfwCodes.NONE)
        {
            if (pressed)
            {
                events.press(code);
            }
            else
            {
                events.release(code);
            }
        }
    }

    @Override
    public void onKey(int key, boolean pressed)
    {
        post(GlfwCodes.key(key), pressed);
    }

    @Override
    public void onKeyRepeated(int key)
    {
        final int code = GlfwCodes.key(key);
        if (code != GlfwCodes.NONE)
        {
            events.repeat(code);
        }
    }

    @Override
    public void onCharacter(int codePoint)
    {
        if (TypedText.isTypable(codePoint))
        {
            events.type(codePoint);
        }
    }

    @Override
    public void onErase()
    {
        events.erase(1);
    }

    @Override
    public void onComposition(String text, int caret)
    {
        events.compose(text, caret);
    }

    @Override
    public void onMouseButton(int button, boolean pressed)
    {
        post(GlfwCodes.button(button), pressed);
    }

    @Override
    public void onCursorMoved(double x, double y)
    {
        events.move(MOUSE, x, y);
    }

    @Override
    public void onCursorExited()
    {
        events.exit(MOUSE);
    }

    @Override
    public void onScroll(double xOffset, double yOffset)
    {
        // GLFW gives a positive offset for a wheel turned away from the user, the engine toward the player.
        events.wheel(-yOffset);
    }

    @Override
    public void onFocusChanged(boolean focused)
    {
        if (!focused)
        {
            events.releaseAll();
        }
    }
}
