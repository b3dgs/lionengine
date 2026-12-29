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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.platform.Clipboard;

/**
 * Clipboard of the system through GLFW (REQ-PLATFORM-011, ADR-0593). It holds nothing while the window is not open.
 * Window thread only.
 */
final class LwjglClipboard implements Clipboard
{
    /** GLFW. */
    private final Glfw glfw;
    /** Window, {@link LwjglWindow#NONE} while not open. */
    private long window;

    /**
     * Creates the clipboard.
     *
     * @param glfw The GLFW functions.
     */
    LwjglClipboard(Glfw glfw)
    {
        this.glfw = glfw;
    }

    /**
     * Sets the window.
     *
     * @param window The window, {@link LwjglWindow#NONE} once closed.
     */
    void setWindow(long window)
    {
        this.window = window;
    }

    @Override
    public void setText(String text)
    {
        Checks.notNull(text, "Text");
        if (window != LwjglWindow.NONE)
        {
            glfw.setClipboard(window, text);
        }
    }

    @Override
    public String getText()
    {
        return window == LwjglWindow.NONE ? null : glfw.getClipboard(window);
    }
}
