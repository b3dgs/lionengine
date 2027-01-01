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

import com.b3dgs.lionengine.editor.EditorImages;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The tiles of a tileset the pen of the drawings of the game draws (ADR-0631): the grid of the tileset file and a copy
 * of its image as an AWT image, as {@link PenSheet} does for a sprite sheet. Thread: the Swing event thread.
 *
 * @param grid The grid of the tiles.
 * @param count The number of tiles.
 * @param image The copy of the image.
 */
record PenTiles(SheetGrid grid, int count, BufferedImage image)
{
    /**
     * Reads a tileset.
     *
     * @param resources The resources of the level shown, which serve the tileset file and its image.
     * @param key The key of the tileset file.
     * @return The tiles.
     * @throws com.b3dgs.lionengine.DefinitionException If the tileset file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the tileset file or its image is missing or cannot
     *             be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     */
    static PenTiles read(Resources resources, ResourceKey key)
    {
        final TilesetDefinition tileset = new TilesetLoader(resources).read(key);
        final ImageCache images = EditorImages.createCache(resources);
        final PixelBuffer pixels = images.load(tileset.getImage()).copyToBuffer();
        final int width = pixels.getWidth();
        final BufferedImage copy = new BufferedImage(width, pixels.getHeight(), BufferedImage.TYPE_INT_ARGB);
        copy.setRGB(0, 0, width, pixels.getHeight(), pixels.copyPixels(), 0, width);
        return new PenTiles(tileset.getGrid(), tileset.getTileCount(), copy);
    }

    /**
     * Draws a tile, the lower left corner of its picture at a point of the logical frame.
     *
     * @param g The graphics.
     * @param view The view, which converts the logical frame into the component.
     * @param tile The tile, a tile of the tileset.
     * @param frameX The horizontal position of the left, in pixels of the logical frame.
     * @param frameY The vertical position of the bottom, in pixels of the logical frame, Y down.
     * @param zoom The pixels of the logical frame per pixel of the image.
     */
    void draw(Graphics2D g, ViewPanel view, int tile, double frameX, double frameY, int zoom)
    {
        final int width = grid.cellWidth();
        final int height = grid.cellHeight();
        final int left = grid.margin() + tile % grid.columns() * (width + grid.spacing());
        final int top = grid.margin() + tile / grid.columns() * (height + grid.spacing());
        g.drawImage(image,
                    view.toComponentX(frameX),
                    view.toComponentY(frameY - height * zoom),
                    view.toComponentX(frameX + width * zoom),
                    view.toComponentY(frameY),
                    left,
                    top,
                    left + width,
                    top + height,
                    null);
    }
}
