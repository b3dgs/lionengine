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
package com.b3dgs.lionengine.input.android;

import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.TextSource;
import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.TextEntry;

/**
 * Layout of the keyboard and clipboard behind the shortcuts of a text (REQ-IN-021, ADR-0593): the clipboard is read
 * only while the text entry of the platform is started, so that a game bound to the same keys never reads it.
 */
final class AndroidTextSource implements TextSource
{
    /** Device whose keys are named. */
    private final InputDevice device;
    /** Platform of the clipboard. */
    private final Platform platform;

    /**
     * Creates the source.
     *
     * @param device The device whose keys are named.
     * @param platform The platform of the clipboard and of the text entry.
     */
    AndroidTextSource(InputDevice device, Platform platform)
    {
        this.device = device;
        this.platform = platform;
    }

    @Override
    public String getKeyCharacter(int code)
    {
        return device.getKeyCharacter(code);
    }

    @Override
    public String getClipboardText()
    {
        final TextEntry entry = platform.getCapability(TextEntry.class);
        final Clipboard clipboard = platform.getCapability(Clipboard.class);
        return entry == null || clipboard == null || !entry.isStarted() ? null : clipboard.getText();
    }
}
