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
package com.b3dgs.lionengine.editor.swing.ground;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.ImageIcon;

/**
 * Draws the pictures of the palettes.
 */
final class GroundPicture
{

    /**
     * Private constructor.
     */
    private GroundPicture()
    {
        super();
    }

    /**
     * Draw the rows of a map that hold something, from the highest.
     * 
     * @param pairs The pairs, which know the tiles and the value around the ground.
     * @param map The map.
     * @param most The most rows.
     * @return The picture, transparent around the ground.
     */
    static BufferedImage draw(GroundPairs pairs, GroundMap map, int most)
    {
        int top = 0;
        int bottom = map.getHeight();
        final List<GroundThing.Cell> cells = new ArrayList<>();
        for (int y = 0; y < map.getHeight(); y++)
        {
            for (int x = 0; x < map.getWidth(); x++)
            {
                if (map.get(x, y) != pairs.getOutside())
                {
                    cells.add(new GroundThing.Cell(x, y, map.get(x, y), 0));
                    top = y;
                    bottom = Math.min(bottom, y);
                }
            }
        }
        return draw(pairs, cells, map.getWidth(), new int[]
        {
            Math.max(bottom, top - most + 1), top
        });
    }

    /**
     * Draw a decoration.
     * 
     * @param pairs The pairs.
     * @param thing The decoration.
     * @return The picture, transparent around it.
     */
    static BufferedImage draw(GroundPairs pairs, GroundThing thing)
    {
        return draw(pairs, thing.cells(), thing.width(), new int[]
        {
            thing.low(), thing.high()
        });
    }

    /**
     * Get an icon of a picture.
     * 
     * @param picture The picture.
     * @param largest The most pixels of a side: a larger picture is reduced.
     * @return The icon.
     */
    static ImageIcon getIcon(BufferedImage picture, int largest)
    {
        final int reduce = Math.ceilDiv(Math.max(picture.getWidth(), picture.getHeight()), largest);
        return new ImageIcon(reduce == 1 ? picture
                                         : picture.getScaledInstance(Math.max(1, picture.getWidth() / reduce),
                                                                     Math.max(1, picture.getHeight() / reduce),
                                                                     Image.SCALE_SMOOTH));
    }

    /**
     * Draw cells.
     * 
     * @param pairs The pairs.
     * @param cells The cells.
     * @param width The columns.
     * @param rows The lowest row and the highest one.
     * @return The picture.
     */
    private static BufferedImage draw(GroundPairs pairs, List<GroundThing.Cell> cells, int width, int[] rows)
    {
        final GroundTiles tiles = pairs.getTiles();
        final int size = tiles.getTileset().getGrid().cellWidth();
        final BufferedImage picture = new BufferedImage(Math.max(1, width) * size,
                                                        Math.max(1, rows[1] - rows[0] + 1) * size,
                                                        BufferedImage.TYPE_INT_ARGB);
        for (final GroundThing.Cell cell : cells)
        {
            for (int i = 0; cell.y() >= rows[0] && cell.value() != tiles.getNone() && i < size * size; i++)
            {
                final boolean empty = pairs.isOutside(cell.value(), i % size, i / size);
                picture.setRGB(cell.x() * size + i % size,
                               (rows[1] - cell.y()) * size + i / size,
                               empty ? 0 : tiles.pixel(cell.value(), i % size, i / size));
            }
        }
        return picture;
    }
}
