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
package com.b3dgs.lionengine.editor.swing;

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.InputEvent;

import com.b3dgs.lionengine.editor.view.level.LevelPress;

/**
 * The menu shortcut key of the system held with the pointer (Ctrl, Command on macOS): a click on a sheet then removes a
 * frame, a gesture on a level is free ({@link LevelPress#free()}).
 */
final class ShortcutKey
{
    /**
     * Tells whether the key is held.
     *
     * @param modifiers The extended modifiers of the pointer event ({@link InputEvent#getModifiersEx()}).
     * @return {@code true} with the menu shortcut key of the toolkit ({@link InputEvent#CTRL_DOWN_MASK} without a
     *         display).
     */
    static boolean isHeld(int modifiers)
    {
        final int mask;
        if (GraphicsEnvironment.isHeadless())
        {
            mask = InputEvent.CTRL_DOWN_MASK;
        }
        else
        {
            mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        }
        return (modifiers & mask) != 0;
    }

    /**
     * Private constructor.
     */
    private ShortcutKey()
    {
        throw new UnsupportedOperationException();
    }
}
