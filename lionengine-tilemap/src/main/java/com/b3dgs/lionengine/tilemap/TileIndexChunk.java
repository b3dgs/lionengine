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
package com.b3dgs.lionengine.tilemap;

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.SpriteSheet;

/**
 * Painter of the index-map chunks of {@link TileMapChunks}: the slots of the cells of a chunk, read from the index map
 * of the tileset image and turned as the cells are (REQ-RASTER-004, ADR-0245, ADR-0249).
 *
 * <p>
 * A chunk drawn with its index-map chunk shows the pixels of its tiles drawn one by one with the index map of the
 * tileset: each pixel of the chunk holds the slot of the pixel of the tile it was copied from. Checks also that a
 * raster fits a tileset, for the map. Stateless.
 * </p>
 */
final class TileIndexChunk
{
    /**
     * Hidden constructor of a utility class.
     */
    private TileIndexChunk()
    {
        super();
    }

    /**
     * Checks that a raster fits the image of a tileset: an index map of its size, at its place in its texture, with as
     * many colors as the line palette.
     *
     * @param tileset The tileset.
     * @param map The index map.
     * @param palette The line palette.
     * @throws IllegalArgumentException If one of the two is {@code null}, or they do not fit.
     * @throws IllegalStateException If the index map is released or the line palette is closed.
     */
    static void check(Tileset tileset, IndexMap map, LinePalette palette)
    {
        if (map == null || palette == null)
        {
            throw new IllegalArgumentException("Raster with an index map and no line palette, or the reverse: "
                                               + tileset.getId());
        }
        palette.getHandle();
        final Image own = tileset.getSheet().getImage();
        if (map.getWidth() != own.getWidth() || map.getHeight() != own.getHeight())
        {
            throw new IllegalArgumentException("Index map not of the size of the tileset "
                                               + tileset.getId()
                                               + ": "
                                               + map.getWidth()
                                               + "x"
                                               + map.getHeight());
        }
        if (map.getTextureX() != own.getTextureX() || map.getTextureY() != own.getTextureY())
        {
            throw new IllegalArgumentException("Index map not at the place of the tileset in its texture "
                                               + tileset.getId());
        }
        if (map.getColorCount() != palette.getColorCount())
        {
            throw new IllegalArgumentException("Index map of "
                                               + map.getColorCount()
                                               + " colors for a line palette of "
                                               + palette.getColorCount());
        }
    }

    /**
     * Paints the slots of the cells of a chunk, rows from the top, an oriented cell turned as its pixels are; an empty
     * cell and an animated one, which the chunk leaves transparent, keep the slot {@code 0}.
     *
     * @param map The map.
     * @param indexMap The index map of the tileset image.
     * @param target The slots of the chunk, at least as long as the chunk.
     * @param firstTx The first column of the chunk, in tiles.
     * @param firstTy The first row of the chunk, in tiles.
     * @param lastTx The last column of the chunk, in tiles.
     * @param lastTy The last row of the chunk, in tiles.
     * @throws IllegalStateException If the index map is released.
     */
    static void paint(TileMap map, IndexMap indexMap, byte[] target, int firstTx, int firstTy, int lastTx, int lastTy)
    {
        final int tileWidth = map.getTileWidth();
        final int tileHeight = map.getTileHeight();
        final int stride = (lastTx - firstTx + 1) * tileWidth;
        Arrays.fill(target, 0, stride * (lastTy - firstTy + 1) * tileHeight, (byte) 0);
        final int[] cells = map.getCells();
        final Tileset tiles = map.getTileset();
        for (int ty = firstTy; ty <= lastTy; ty++)
        {
            final int offsetY = (lastTy - ty) * tileHeight;
            for (int tx = firstTx; tx <= lastTx; tx++)
            {
                final int cell = cells[ty * map.getWidth() + tx];
                final int tile = TileCells.tileOf(cell);
                if (tile != TileMap.EMPTY && !tiles.isAnimated(tile))
                {
                    final int offset = offsetY * stride + (tx - firstTx) * tileWidth;
                    copy(map, indexMap, cell, target, stride, offset);
                }
            }
        }
    }

    /**
     * Copies the slots of the tile of a cell into a chunk, turned as the pixels of the cell: the target pixel of the
     * tile reads the source pixel found by undoing the flips of its orientation in the reverse order of the bits, the
     * vertical one first (ADR-0231).
     *
     * @param map The map.
     * @param indexMap The index map of the tileset image.
     * @param cell The cell: its tile and its orientation.
     * @param target The slots of the chunk.
     * @param stride The width of the chunk, in pixels.
     * @param offset The index of the top-left pixel of the tile in the chunk.
     */
    private static void copy(TileMap map, IndexMap indexMap, int cell, byte[] target, int stride, int offset)
    {
        final SpriteSheet sheet = map.getTileset().getSheet();
        final Image tileset = sheet.getImage();
        final int tile = TileCells.tileOf(cell);
        final int orientation = TileCells.orientationOf(cell);
        final int sourceX = sheet.getCellX(tile) - tileset.getTextureX();
        final int sourceY = sheet.getCellY(tile) - tileset.getTextureY();
        final boolean diagonal = TileOrientation.isDiagonal(orientation);
        final int lastX = map.getTileWidth() - 1;
        final int lastY = map.getTileHeight() - 1;
        for (int py = 0; py <= lastY; py++)
        {
            final int line = offset + py * stride;
            final int y = TileMapChunks.flip(py, lastY, orientation, TileOrientation.FLIP_VERTICAL);
            for (int px = 0; px <= lastX; px++)
            {
                final int x = TileMapChunks.flip(px, lastX, orientation, TileOrientation.FLIP_HORIZONTAL);
                final int slot;
                if (diagonal)
                {
                    slot = indexMap.getSlot(sourceX + y, sourceY + x);
                }
                else
                {
                    slot = indexMap.getSlot(sourceX + x, sourceY + y);
                }
                target[line + px] = (byte) slot;
            }
        }
    }
}
