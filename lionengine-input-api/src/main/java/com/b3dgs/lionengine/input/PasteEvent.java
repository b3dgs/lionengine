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
 * One text pasted by the player, on its way to the attached states. One object per paste (ADR-0593).
 */
final class PasteEvent implements InboxEvent
{
    /** States of the device. */
    private final DeviceRoute route;
    /** Text pasted. */
    private final String text;

    /**
     * Creates the event.
     *
     * @param route The states of the device.
     * @param text The text pasted.
     */
    PasteEvent(DeviceRoute route, String text)
    {
        this.route = route;
        this.text = text;
    }

    @Override
    public void deliver()
    {
        route.applyPasted(text);
    }
}
