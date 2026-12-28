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
package com.b3dgs.lionengine.input;

import com.b3dgs.lionengine.InboxEvent;

/**
 * One change of the text an input method composes, on its way to the attached states. One object per change: a player
 * makes a few per second, each with its own text (ADR-0550).
 */
final class ComposeEvent implements InboxEvent
{
    /** States of the device. */
    private final DeviceRoute route;
    /** Text composed. */
    private final String text;
    /** Caret in the text. */
    private final int caret;

    /**
     * Creates the event.
     *
     * @param route The states of the device.
     * @param text The text composed, empty if none.
     * @param caret The caret in the text.
     */
    ComposeEvent(DeviceRoute route, String text, int caret)
    {
        this.route = route;
        this.text = text;
        this.caret = caret;
    }

    @Override
    public void deliver()
    {
        route.applyComposed(text, caret);
    }
}
