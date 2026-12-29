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
package com.b3dgs.lionengine.input.web;

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.TypedText;
import com.b3dgs.lionengine.platform.web.WebInputListener;

/**
 * Routing of what the platform gives to the events of the devices (REQ-IN-002, REQ-IN-004, REQ-IN-005, REQ-IN-008,
 * ADR-0545). Plain Java, thread of the page.
 */
final class WebRouter implements WebInputListener
{
    /** Engine code of each button of the mouse, by bit of the browser. */
    private static final int[] BUTTONS =
    {
        PointerButton.LEFT, PointerButton.RIGHT, PointerButton.MIDDLE
    };

    /** Events of the keys, the mouse and the touches. */
    private final DeviceEvents events;
    /** Touches. */
    private final WebTouches touches;
    /** Gamepads. */
    private final WebGamepads gamepads;
    /** Characters of the keys. */
    private final KeyLabels labels;
    /** Buttons of the mouse held. */
    private int held;
    /** Whether a key that changes what the others type is held. */
    private boolean shifted;

    /**
     * Creates the routing.
     *
     * @param events The events of the keys, the mouse and the touches.
     * @param gamepads The gamepads.
     * @param labels The characters of the keys.
     */
    WebRouter(DeviceEvents events, WebGamepads gamepads, KeyLabels labels)
    {
        super();
        this.events = events;
        this.gamepads = gamepads;
        this.labels = labels;
        touches = new WebTouches(events);
    }

    @Override
    public void onKey(String code, boolean down, String text)
    {
        final int key = WebKeys.code(code);
        if (key == Key.SHIFT_LEFT || key == Key.SHIFT_RIGHT || key == Key.ALT_RIGHT)
        {
            shifted = down;
        }
        if (key != WebKeys.NONE)
        {
            if (down)
            {
                events.press(key);
            }
            else
            {
                events.release(key);
            }
        }
        if (!text.isEmpty())
        {
            if (!shifted)
            {
                labels.learn(code, text);
            }
            final int codePoint = text.codePointAt(0);
            if (TypedText.isTypable(codePoint))
            {
                events.type(codePoint);
            }
        }
    }

    @Override
    public void onKeyLabel(String code, String text)
    {
        labels.learn(code, text);
    }

    @Override
    public void onPaste(String text)
    {
        events.paste(text);
    }

    @Override
    public void onText(String text)
    {
        text.codePoints().filter(TypedText::isTypable).forEach(events::type);
    }

    @Override
    public void onErase(int characters)
    {
        events.erase(characters);
    }

    @Override
    public void onComposition(String text, int caret)
    {
        events.compose(text, caret);
    }

    @Override
    public void onMouse(double x, double y, int buttons)
    {
        events.move(0, x, y);
        for (int i = 0; i < BUTTONS.length; i++)
        {
            final int bit = 1 << i;
            if ((buttons & ~held & bit) != 0)
            {
                events.press(BUTTONS[i]);
            }
            else if ((held & ~buttons & bit) != 0)
            {
                events.release(BUTTONS[i]);
            }
        }
        held = buttons;
    }

    @Override
    public void onMouseLeave()
    {
        events.exit(0);
    }

    @Override
    public void onWheel(double notches)
    {
        events.wheel(notches);
    }

    @Override
    public void onTouchDown(int id, double x, double y)
    {
        touches.down(id, x, y);
    }

    @Override
    public void onTouchMove(int id, double x, double y)
    {
        touches.move(id, x, y);
    }

    @Override
    public void onTouchUp(int id, double x, double y)
    {
        touches.up(id, x, y);
    }

    @Override
    public void onFocusChanged(boolean focused)
    {
        if (!focused)
        {
            events.releaseAll();
            held = 0;
            shifted = false;
        }
        gamepads.setFocused(focused);
    }

    @Override
    public void onFrame()
    {
        gamepads.poll();
    }
}
