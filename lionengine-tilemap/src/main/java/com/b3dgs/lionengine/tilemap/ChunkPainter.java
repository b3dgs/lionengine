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
import com.b3dgs.lionengine.graphics.SpriteSheet;

/**
 * Painter of the chunks of {@link TileMapChunks}: the colors, the normals or the raster slots of the cells of a chunk,
 * read from the tileset image, its normal map or its index map (REQ-SPRITE-007, REQ-SPRITE-017, REQ-RASTER-004,
 * ADR-0158, ADR-0223, ADR-0231, ADR-0245, ADR-0462).
 *
 * <p>
 * One walk paints the three: the rows of the chunk from the top, each cell copied pixel by pixel, an oriented cell
 * turned, its normals turned with it. An empty cell and an animated one, drawn over the chunk each frame, are left at
 * {@code 0}, transparent. The chunk is set first ({@link #setArea(int, int, int, int)}), then painted. Allocates
 * nothing; runtime thread only, with its chunks.
 * </p>
 */
final class ChunkPainter
{
    /** Shift of the red component in a pixel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green component in a pixel. */
    private static final int GREEN_SHIFT = 8;
    /** Largest value of a component. */
    private static final int COMPONENT = 0xFF;
    /** Components kept when a normal is turned: the alpha and the blue ones. */
    private static final int KEPT = 0xFF0000FF;

    /** The map. */
    private final TileMap map;
    /** The first column of the chunk, in tiles. */
    private int firstTx;
    /** The first row of the chunk, in tiles. */
    private int firstTy;
    /** The last column of the chunk, in tiles. */
    private int lastTx;
    /** The last row of the chunk, in tiles. */
    private int lastTy;
    /** The image painted, {@code null} while slots are painted. */
    private Image image;
    /** {@code true} if the image is the normal map, whose normals are turned with the cells. */
    private boolean normals;
    /** The pixels painted. */
    private int[] pixels;
    /** The index map painted. */
    private IndexMap indexMap;
    /** The slots painted. */
    private byte[] slots;

    /**
     * Creates the painter of the chunks of a map.
     *
     * @param map The map.
     */
    ChunkPainter(TileMap map)
    {
        super();

        this.map = map;
    }

    /**
     * Turns a normal of the normal map for an orientation (ADR-0231): the diagonal flip first, which swaps the red and
     * green components and negates both, then the horizontal flip, which negates the red one, then the vertical flip,
     * which negates the green one; a component {@code c} is negated as {@code 255 - c}.
     *
     * @param normal The normal, packed {@code 0xAARRGGBB}, red to the right and green up.
     * @param orientation The orientation of the cell, valid.
     * @return The turned normal, its alpha and blue components kept.
     */
    static int turnNormal(int normal, int orientation)
    {
        int red = normal >> RED_SHIFT & COMPONENT;
        int green = normal >> GREEN_SHIFT & COMPONENT;
        if (TileOrientation.isDiagonal(orientation))
        {
            final int swapped = red;
            red = COMPONENT - green;
            green = COMPONENT - swapped;
        }
        if ((orientation & TileOrientation.FLIP_HORIZONTAL) != 0)
        {
            red = COMPONENT - red;
        }
        if ((orientation & TileOrientation.FLIP_VERTICAL) != 0)
        {
            green = COMPONENT - green;
        }
        return normal & KEPT | red << RED_SHIFT | green << GREEN_SHIFT;
    }

    /**
     * Flips a coordinate in a tile when an orientation has a flip bit.
     *
     * @param value The coordinate, in {@code [0, last]}.
     * @param last The last coordinate of the tile on the axis.
     * @param orientation The orientation.
     * @param bit The flip bit of the axis.
     * @return {@code last - value} with the bit, otherwise {@code value}.
     */
    private static int flip(int value, int last, int orientation, int bit)
    {
        if ((orientation & bit) != 0)
        {
            return last - value;
        }
        return value;
    }

    /**
     * Sets the chunk painted next, its cells inside the map.
     *
     * @param firstTx The first column of the chunk, in tiles.
     * @param firstTy The first row of the chunk, in tiles.
     * @param lastTx The last column of the chunk, in tiles.
     * @param lastTy The last row of the chunk, in tiles.
     */
    void setArea(int firstTx, int firstTy, int lastTx, int lastTy)
    {
        this.firstTx = firstTx;
        this.firstTy = firstTy;
        this.lastTx = lastTx;
        this.lastTy = lastTy;
    }

    /**
     * Returns the width of the chunk.
     *
     * @return The width, in pixels.
     */
    int getWidth()
    {
        return (lastTx - firstTx + 1) * map.getTileWidth();
    }

    /**
     * Returns the height of the chunk.
     *
     * @return The height, in pixels.
     */
    int getHeight()
    {
        return (lastTy - firstTy + 1) * map.getTileHeight();
    }

    /**
     * Paints the colors of the chunk from the tileset image.
     *
     * @param target The pixels of the chunk, at least as long as the chunk.
     */
    void paintColors(int[] target)
    {
        paint(map.getTileset().getSheet().getImage(), target, false);
    }

    /**
     * Paints the normals of the chunk, those of an oriented cell turned.
     *
     * @param normalMap The normal map of the tileset image.
     * @param target The normals of the chunk, at least as long as the chunk.
     * @throws IllegalStateException If the normal map is released.
     */
    void paintNormals(Image normalMap, int[] target)
    {
        paint(normalMap, target, true);
    }

    /**
     * Paints the raster slots of the chunk: each pixel holds the slot of the pixel of the tile it was copied from.
     *
     * @param source The index map of the tileset image.
     * @param target The slots of the chunk, at least as long as the chunk.
     * @throws IllegalStateException If the index map is released.
     */
    void paintSlots(IndexMap source, byte[] target)
    {
        Arrays.fill(target, 0, getWidth() * getHeight(), (byte) 0);
        image = null;
        indexMap = source;
        slots = target;
        paintCells();
    }

    /**
     * Paints pixels from an image of the size of the tileset image.
     *
     * @param source The tileset image, or its normal map.
     * @param target The pixels of the chunk.
     * @param turned {@code true} to turn the normals of an oriented cell.
     */
    private void paint(Image source, int[] target, boolean turned)
    {
        Arrays.fill(target, 0, getWidth() * getHeight(), 0);
        image = source;
        pixels = target;
        normals = turned;
        paintCells();
    }

    /**
     * Paints the cells of the chunk that are neither empty nor animated, then forgets the images and the arrays.
     */
    private void paintCells()
    {
        try
        {
            for (int ty = firstTy; ty <= lastTy; ty++)
            {
                paintRow(ty);
            }
        }
        finally
        {
            image = null;
            pixels = null;
            indexMap = null;
            slots = null;
        }
    }

    /**
     * Paints the cells of a row of the chunk that are neither empty nor animated.
     *
     * @param ty The row of the map.
     */
    private void paintRow(int ty)
    {
        final int[] cells = map.getCells();
        final Tileset tiles = map.getTileset();
        final int tileWidth = map.getTileWidth();
        final int row = ty * map.getWidth();
        final int offset = (lastTy - ty) * getWidth() * map.getTileHeight();
        for (int tx = firstTx; tx <= lastTx; tx++)
        {
            final int cell = cells[row + tx];
            final int tile = TileCells.tileOf(cell);
            if (tile != TileMap.EMPTY && !tiles.isAnimated(tile))
            {
                paintCell(tile, TileCells.orientationOf(cell), offset + (tx - firstTx) * tileWidth);
            }
        }
    }

    /**
     * Paints a cell: the target pixel {@code (px, py)} of the tile reads the source pixel found by undoing the flips in
     * the reverse order of the bits, the vertical one first (ADR-0231). Along a line of the target, the source moves
     * by one pixel along a row, or along a column with the diagonal flip.
     *
     * @param tile The tile of the cell.
     * @param orientation The orientation of the cell; square tiles with the diagonal flip.
     * @param offset The index of the top-left pixel of the cell in the chunk.
     */
    private void paintCell(int tile, int orientation, int offset)
    {
        final SpriteSheet sheet = map.getTileset().getSheet();
        final Image tileset = sheet.getImage();
        final int sourceX = sheet.getCellX(tile) - tileset.getTextureX();
        final int sourceY = sheet.getCellY(tile) - tileset.getTextureY();
        final int stride = getWidth();
        final int lastX = map.getTileWidth() - 1;
        final int lastY = map.getTileHeight() - 1;
        final int first = flip(0, lastX, orientation, TileOrientation.FLIP_HORIZONTAL);
        final int step = first == 0 ? 1 : -1;
        for (int py = 0; py <= lastY; py++)
        {
            final int line = offset + py * stride;
            final int across = flip(py, lastY, orientation, TileOrientation.FLIP_VERTICAL);
            if (TileOrientation.isDiagonal(orientation))
            {
                paintLine(sourceX + across, sourceY + first, 0, step, line, orientation);
            }
            else
            {
                paintLine(sourceX + first, sourceY + across, step, 0, line, orientation);
            }
        }
    }

    /**
     * Paints a line of a cell: colors as they are, normals turned, or slots.
     *
     * @param firstX The column of the first source pixel in the image.
     * @param firstY The row of the first source pixel in the image.
     * @param stepX The move of the source column from a pixel to the next.
     * @param stepY The move of the source row from a pixel to the next.
     * @param line The index of the first pixel of the line in the chunk.
     * @param orientation The orientation of the cell, for its normals.
     */
    private void paintLine(int firstX, int firstY, int stepX, int stepY, int line, int orientation)
    {
        final int count = map.getTileWidth();
        if (image == null)
        {
            for (int i = 0; i < count; i++)
            {
                slots[line + i] = (byte) indexMap.getSlot(firstX + i * stepX, firstY + i * stepY);
            }
        }
        else
        {
            for (int i = 0; i < count; i++)
            {
                pixels[line + i] = image.getPixel(firstX + i * stepX, firstY + i * stepY);
            }
            if (normals && orientation != TileOrientation.NONE)
            {
                for (int i = line; i < line + count; i++)
                {
                    pixels[i] = turnNormal(pixels[i], orientation);
                }
            }
        }
    }
}
