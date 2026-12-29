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
package com.b3dgs.lionengine.input.ios;

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.TypedText;
import com.b3dgs.lionengine.platform.ios.IosInputListener;

/**
 * Routing of what the platform gives to the events of the devices (REQ-IN-002, REQ-IN-004, REQ-IN-005, REQ-IN-008,
 * ADR-0543). Plain Java, main thread.
 */
final class IosRouter implements IosInputListener
{
    /** Events of the keys and touches. */
    private final DeviceEvents keys;
    /** Touches. */
    private final IosTouches touches;
    /** Gamepads. */
    private final IosGamepads gamepads;
    /** Whether the application has the focus. */
    private boolean focused = true;

    /**
     * Creates the routing.
     *
     * @param keys The events of the keys and touches.
     * @param gamepads The gamepads.
     */
    IosRouter(DeviceEvents keys, IosGamepads gamepads)
    {
        super();
        this.keys = keys;
        this.gamepads = gamepads;
        touches = new IosTouches(keys);
    }

    @Override
    public void onTouchDown(long id, double x, double y)
    {
        touches.down(id, x, y);
    }

    @Override
    public void onTouchMove(long id, double x, double y)
    {
        touches.move(id, x, y);
    }

    @Override
    public void onTouchUp(long id, double x, double y)
    {
        touches.up(id, x, y);
    }

    @Override
    public void onKey(int usage, boolean down, String characters)
    {
        final int code = IosKeys.code(usage);
        if (code != IosKeys.NONE)
        {
            if (down)
            {
                keys.press(code);
            }
            else
            {
                keys.release(code);
            }
        }
        // A key without character, such as an arrow, gives the name of its command: only one character is typed text.
        if (down && !characters.isEmpty() && characters.codePointCount(0, characters.length()) == 1)
        {
            final int codePoint = characters.codePointAt(0);
            if (TypedText.isTypable(codePoint))
            {
                keys.type(codePoint);
            }
        }
    }

    @Override
    public void onText(String text)
    {
        if (text.length() > 1)
        {
            // A word chosen, or what the player pastes in the field.
            keys.paste(text);
        }
        else
        {
            text.codePoints().filter(TypedText::isTypable).forEach(keys::type);
        }
    }

    @Override
    public void onErase(int characters)
    {
        keys.erase(characters);
    }

    @Override
    public void onComposition(String text, int caret)
    {
        keys.compose(text, caret);
    }

    @Override
    public void onFocusChanged(boolean gained)
    {
        focused = gained;
        if (!gained)
        {
            // The buttons are released; the system ends the touches themselves, as canceled, on its own.
            keys.releaseAll();
            gamepads.releaseAll();
        }
    }

    @Override
    public void onFrame()
    {
        if (focused)
        {
            gamepads.poll();
        }
    }
}
