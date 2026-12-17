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

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import javax.swing.Icon;
import javax.swing.ImageIcon;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The pictures of the palettes of the brush and of the blocks of the level tab (REQ-EDIT-015, ADR-0437): a tile of a
 * tileset, a block of tiles, drawn from the image of the tileset without orientation, in cells of
 * {@value #CELL} pixels. Thread: the Swing event thread.
 */
final class TileIcons
{
    /** The side of a cell of a picture, in pixels. */
    static final int CELL = 16;

    /**
     * Returns the image of a tileset as an AWT image.
     *
     * @param tileset The tileset.
     * @return A copy of its image.
     */
    static BufferedImage image(Tileset tileset)
    {
        final PixelBuffer pixels = tileset.getSheet().getImage().copyToBuffer();
        final BufferedImage copy = new BufferedImage(pixels.getWidth(),
                                                     pixels.getHeight(),
                                                     BufferedImage.TYPE_INT_ARGB);
        copy.setRGB(0, 0, pixels.getWidth(), pixels.getHeight(), pixels.copyPixels(), 0, pixels.getWidth());
        return copy;
    }

    /**
     * Returns the picture of a value of a tileset.
     *
     * @param image The image of the tileset.
     * @param tileset The tileset.
     * @param value The value, {@link TileClasses#EMPTY_VALUE} for an empty cell.
     * @return The picture of its tile, empty for an empty cell.
     */
    static Icon value(BufferedImage image, Tileset tileset, int value)
    {
        final BufferedImage picture = new BufferedImage(CELL, CELL, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = picture.createGraphics();
        try
        {
            draw(g, image, tileset.getSheet(), TileClasses.tileOf(value), 0, 0);
        }
        finally
        {
            g.dispose();
        }
        return new ImageIcon(picture);
    }

    /**
     * Returns the picture of a block.
     *
     * @param image The image of the tileset of the block.
     * @param tileset The tileset.
     * @param block The block.
     * @return The picture of its cells, its bottom row at the bottom.
     */
    static Icon block(BufferedImage image, Tileset tileset, TileBlock block)
    {
        final BufferedImage picture = new BufferedImage(block.getWidth() * CELL,
                                                        block.getHeight() * CELL,
                                                        BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = picture.createGraphics();
        try
        {
            for (int by = 0; by < block.getHeight(); by++)
            {
                for (int bx = 0; bx < block.getWidth(); bx++)
                {
                    final int tile = TileClasses.tileOf(block.getValue(bx, by));
                    draw(g, image, tileset.getSheet(), tile, bx * CELL, (block.getHeight() - 1 - by) * CELL);
                }
            }
        }
        finally
        {
            g.dispose();
        }
        return new ImageIcon(picture);
    }

    /**
     * Draws a tile into a cell of a picture.
     *
     * @param g The graphics of the picture.
     * @param image The image of the tileset.
     * @param sheet The sheet of the tileset.
     * @param tile The tile, {@link TileMap#EMPTY} for none.
     * @param x The left of the cell.
     * @param y The top of the cell.
     */
    private static void draw(Graphics2D g, BufferedImage image, SpriteSheet sheet, int tile, int x, int y)
    {
        if (tile != TileMap.EMPTY && tile < sheet.getCellCount())
        {
            final int left = sheet.getCellX(tile);
            final int top = sheet.getCellY(tile);
            g.drawImage(image,
                        x,
                        y,
                        x + CELL,
                        y + CELL,
                        left,
                        top,
                        left + sheet.getCellWidth(tile),
                        top + sheet.getCellHeight(tile),
                        null);
        }
    }

    /**
     * Private constructor.
     */
    private TileIcons()
    {
        throw new UnsupportedOperationException();
    }
}
