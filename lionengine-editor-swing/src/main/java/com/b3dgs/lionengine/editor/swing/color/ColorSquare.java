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
package com.b3dgs.lionengine.editor.swing.color;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;

import javax.swing.Icon;
import javax.swing.UIManager;

/**
 * The icon of a color.
 * 
 * @param side Its side.
 * @param color The color, {@code 0xRRGGBB}.
 * @param list {@code true} if the color changes with the height: marked by a second square, lighter.
 * @since 11.0.0
 */
public record ColorSquare(int side, int color, boolean list) implements Icon
{
    /** How much darker each line of the mark is. */
    private static final int DARKER = 0x141414;
    /** The first line of the mark. */
    private static final int WHITE = 0xFFFFFF;
    /** The width of the mark, in parts of the side. */
    private static final int MARK = 3;

    @Override
    public void paintIcon(Component component, Graphics g, int x, int y)
    {
        g.setColor(new Color(color));
        g.fillRect(x, y, side, side);
        if (list)
        {
            for (int i = 0; i < side / 2; i++)
            {
                g.setColor(new Color(WHITE - i * DARKER));
                g.drawLine(x + side - side / MARK, y + i + side / 2, x + side, y + i + side / 2);
            }
        }
        g.setColor(UIManager.getColor("Component.borderColor"));
        g.drawRect(x, y, side - 1, side - 1);
    }

    @Override
    public int getIconWidth()
    {
        return side;
    }

    @Override
    public int getIconHeight()
    {
        return side;
    }
}
