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

import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;

/**
 * The title and the icon of the GLFW window (REQ-PLATFORM-003, ADR-0139).
 *
 * <p>
 * GLFW windows are used on the thread that runs the loop only, so the values given by another thread, or before the
 * window exists, are kept and applied by {@link #apply(Glfw, long)}, which the platform calls on the loop thread when
 * the window opens and at each frame boundary. Thread-safe. GLFW ignores the icon where the window system has no
 * per-window icon (macOS, Wayland): that is not an error (ADR-0139). The icon is the engine icon until the game sets
 * its own, applied when the window opens (ADR-0187).
 * </p>
 */
final class LwjglAppearance implements WindowAppearance
{
    /** Title. */
    private String title = "";
    /** Icon, the engine icon until one is set (ADR-0187). */
    private WindowIcon icon = WindowIcon.getEngineIcon();
    /** {@code true} if the title changed since it was applied. */
    private boolean titleChanged;
    /** {@code true} if the icon changed since it was applied. */
    private boolean iconChanged = true;

    /**
     * Creates an appearance with no title and the engine icon.
     */
    LwjglAppearance()
    {
        super();
    }

    /**
     * Applies what changed since the last call to a window; called on the thread that runs the loop.
     *
     * @param glfw The GLFW binding.
     * @param window The window.
     */
    synchronized void apply(Glfw glfw, long window)
    {
        if (titleChanged)
        {
            titleChanged = false;
            glfw.setTitle(window, title);
        }
        if (iconChanged)
        {
            iconChanged = false;
            glfw.setIcon(window, icon.getWidth(), icon.getHeight(), icon.getPixels());
        }
    }

    @Override
    public synchronized void setTitle(String title)
    {
        if (title == null)
        {
            throw new IllegalArgumentException("Title must not be null");
        }
        this.title = title;
        titleChanged = true;
    }

    @Override
    public synchronized String getTitle()
    {
        return title;
    }

    @Override
    public synchronized void setIcon(WindowIcon icon)
    {
        if (icon == null)
        {
            throw new IllegalArgumentException("Icon must not be null");
        }
        this.icon = icon;
        iconChanged = true;
    }

    @Override
    public synchronized WindowIcon getIcon()
    {
        return icon;
    }
}
