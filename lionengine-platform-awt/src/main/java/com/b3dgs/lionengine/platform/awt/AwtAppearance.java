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
package com.b3dgs.lionengine.platform.awt;

import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.image.BufferedImage;

import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;

/**
 * The title and the icon of the AWT window (REQ-PLATFORM-003, ADR-0139).
 *
 * <p>
 * The values are kept as given and applied to the window: when the window opens (attached on the AWT event thread), and
 * afterwards by a task posted to the AWT event thread, so that the caller never waits for the window system. The icon
 * is the engine icon until the game sets its own (ADR-0187). Thread-safe.
 * </p>
 */
final class AwtAppearance implements WindowAppearance
{
    /**
     * Converts an icon to an AWT image.
     *
     * @param icon The icon.
     * @return The image, {@code TYPE_INT_ARGB}.
     */
    private static BufferedImage toImage(WindowIcon icon)
    {
        final BufferedImage image = new BufferedImage(icon.getWidth(), icon.getHeight(), BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, icon.getWidth(), icon.getHeight(), icon.getPixels(), 0, icon.getWidth());
        return image;
    }

    /** Title. */
    private String title = "";
    /** Icon, the engine icon until one is set (ADR-0187). */
    private WindowIcon icon = WindowIcon.getEngineIcon();
    /** Image of the icon. */
    private BufferedImage image = toImage(icon);
    /** Window, {@code null} until opened. */
    private Frame frame;

    /**
     * Creates an appearance with no title and the engine icon, for a window not opened yet.
     */
    AwtAppearance()
    {
        super();
    }

    /**
     * Attaches the window that opens, and gives it the title and the icon set so far; called on the AWT event thread.
     *
     * @param opened The window.
     */
    synchronized void attach(Frame opened)
    {
        frame = opened;
        opened.setTitle(title);
        opened.setIconImage(image);
    }

    @Override
    public synchronized void setTitle(String title)
    {
        if (title == null)
        {
            throw new IllegalArgumentException("Title must not be null");
        }
        this.title = title;
        final Frame target = frame;
        if (target != null)
        {
            EventQueue.invokeLater(() -> target.setTitle(title));
        }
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
        final BufferedImage converted = toImage(icon);
        image = converted;
        final Frame target = frame;
        if (target != null)
        {
            EventQueue.invokeLater(() -> target.setIconImage(converted));
        }
    }

    @Override
    public synchronized WindowIcon getIcon()
    {
        return icon;
    }
}
