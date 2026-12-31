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

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import javax.swing.Icon;

import com.formdev.flatlaf.util.UIScale;

/**
 * A picture shown as a square icon (ADR-0630): its transparent border left out, then drawn as large as it fits, a
 * small one enlarged by a whole factor.
 *
 * @param picture The picture, without its transparent border.
 * @param size The side of the icon, in pixels at scale 1.
 */
record PictureIcon(BufferedImage picture, int size) implements Icon
{
    /** The shift of the alpha of a pixel. */
    private static final int ALPHA_SHIFT = 24;

    /**
     * Creates the icon of a picture.
     *
     * @param picture The picture.
     * @param size The side of the icon, in pixels at scale 1.
     * @return The icon, {@code null} for a picture that shows nothing.
     */
    static PictureIcon of(BufferedImage picture, int size)
    {
        int left = picture.getWidth();
        int top = picture.getHeight();
        int right = -1;
        int bottom = -1;
        for (int y = 0; y < picture.getHeight(); y++)
        {
            for (int x = 0; x < picture.getWidth(); x++)
            {
                if (picture.getRGB(x, y) >>> ALPHA_SHIFT != 0)
                {
                    left = Math.min(left, x);
                    top = Math.min(top, y);
                    right = Math.max(right, x);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        return right < 0 ? null
                         : new PictureIcon(picture.getSubimage(left, top, right - left + 1, bottom - top + 1), size);
    }

    /**
     * Returns the same picture at another size.
     *
     * @param side The side of the icon, in pixels at scale 1.
     * @return The icon.
     */
    PictureIcon resize(int side)
    {
        return new PictureIcon(picture, side);
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y)
    {
        final Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            final int side = getIconWidth();
            final double fit = side / (double) Math.max(picture.getWidth(), picture.getHeight());
            final double scale = fit >= 1.0 ? Math.floor(fit) : fit;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                               fit >= 1.0 ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                                          : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            final int width = Math.max(1, (int) Math.round(picture.getWidth() * scale));
            final int height = Math.max(1, (int) Math.round(picture.getHeight() * scale));
            g.drawImage(picture, x + (side - width) / 2, y + (side - height) / 2, width, height, null);
        }
        finally
        {
            g.dispose();
        }
    }

    @Override
    public int getIconWidth()
    {
        return UIScale.scale(size);
    }

    @Override
    public int getIconHeight()
    {
        return UIScale.scale(size);
    }
}
