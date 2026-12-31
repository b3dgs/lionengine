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

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;

import javax.swing.Icon;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

/**
 * The picture of a color: a framed square of it, over a checkerboard when it is not opaque.
 *
 * @param argb The color, packed {@code 0xAARRGGBB}.
 */
record ColorIcon(int argb) implements Icon
{
    /** The width, in pixels at scale 1. */
    private static final int WIDTH = 28;
    /** The height, in pixels at scale 1. */
    private static final int HEIGHT = 14;

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y)
    {
        final int width = getIconWidth();
        final int height = getIconHeight();
        final int half = height / 2;
        graphics.setColor(Color.WHITE);
        graphics.fillRect(x, y, width, height);
        graphics.setColor(Color.LIGHT_GRAY);
        for (int i = 0; i * half < width; i++)
        {
            graphics.fillRect(x + i * half, i % 2 == 0 ? y : y + half, Math.min(half, width - i * half), half);
        }
        graphics.setColor(new Color(argb, true));
        graphics.fillRect(x, y, width, height);
        graphics.setColor(UIManager.getColor("Component.borderColor"));
        graphics.drawRect(x, y, width - 1, height - 1);
    }

    @Override
    public int getIconWidth()
    {
        return UIScale.scale(WIDTH);
    }

    @Override
    public int getIconHeight()
    {
        return UIScale.scale(HEIGHT);
    }
}
