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

import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.TextSource;

/**
 * Layout of the keyboard behind the shortcuts of a text (REQ-IN-021, ADR-0593). The browser gives by itself the text
 * the player pastes, never the clipboard.
 */
final class WebTextSource implements TextSource
{
    /** Device whose keys are named. */
    private final InputDevice device;

    /**
     * Creates the source.
     *
     * @param device The device whose keys are named.
     */
    WebTextSource(InputDevice device)
    {
        super();
        this.device = device;
    }

    @Override
    public String getKeyCharacter(int code)
    {
        return device.getKeyCharacter(code);
    }

    @Override
    public String getClipboardText()
    {
        return null;
    }
}
