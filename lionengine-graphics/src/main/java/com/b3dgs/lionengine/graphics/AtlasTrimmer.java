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
package com.b3dgs.lionengine.graphics;

import java.util.ArrayList;
import java.util.List;

/**
 * Cuts the cells of a sheet to their visible part and gathers them in a smaller image, for {@link AtlasBuilder}
 * (REQ-ATLAS-005, ADR-0568).
 *
 * <p>
 * The visible part of a cell is the smallest rectangle holding every pixel that is not fully transparent. Each part
 * is surrounded by one transparent pixel, so that a filtered drawing of it blends with what surrounded it in its cell.
 * </p>
 */
final class AtlasTrimmer
{
    /** Transparent pixels on each side of a part. */
    private static final int GAP = 1;
    /** Fraction of the side added at each try of a layout. */
    private static final int GROWTH = 16;

    /**
     * Trims a sheet.
     *
     * @param pixels The image of the sheet.
     * @param grid The grid, which fits in the image.
     * @return The trimmed sheet, {@code null} if it would not be smaller than the image.
     */
    static AtlasPiece trim(PixelBuffer pixels, SheetGrid grid)
    {
        return new AtlasTrimmer(pixels, grid).trim();
    }

    /** The image of the sheet. */
    private final PixelBuffer pixels;
    /** The grid. */
    private final SheetGrid grid;
    /** The visible part of each cell in the image, as left, top, width and height. */
    private final List<SheetFrame> parts = new ArrayList<>();

    /**
     * Finds the visible part of each cell.
     *
     * @param pixels The image of the sheet.
     * @param grid The grid.
     */
    private AtlasTrimmer(PixelBuffer pixels, SheetGrid grid)
    {
        super();

        this.pixels = pixels;
        this.grid = grid;
        final int columns = SheetCells.countColumns(grid, pixels.getWidth());
        final int rows = SheetCells.countRows(grid, pixels.getHeight());
        for (int i = 0; i < columns * rows; i++)
        {
            parts.add(findPart(grid.margin() + i % columns * (grid.cellWidth() + grid.spacing()),
                               grid.margin() + i / columns * (grid.cellHeight() + grid.spacing())));
        }
    }

    /**
     * Finds the visible part of a cell.
     *
     * @param left The left edge of the cell in the image.
     * @param top The top edge of the cell in the image.
     * @return The part: its place in the image, its size, and its offset in the cell; of size 0 for an empty cell.
     */
    private SheetFrame findPart(int left, int top)
    {
        int first = grid.cellWidth();
        int last = -1;
        int firstRow = 0;
        int lastRow = -1;
        for (int i = 0; i < grid.cellWidth() * grid.cellHeight(); i++)
        {
            final int x = i % grid.cellWidth();
            final int y = i / grid.cellWidth();
            if (pixels.getPixel(left + x, top + y) >>> Argb.ALPHA_SHIFT != 0)
            {
                if (lastRow < 0)
                {
                    firstRow = y;
                }
                lastRow = y;
                first = Math.min(first, x);
                last = Math.max(last, x);
            }
        }
        final SheetFrame part;
        if (last < 0)
        {
            part = new SheetFrame(0, 0, 0, 0);
        }
        else
        {
            part = new SheetFrame(left + first,
                                  top + firstRow,
                                  last - first + 1,
                                  lastRow - firstRow + 1,
                                  first,
                                  firstRow);
        }
        return part;
    }

    /**
     * Lays out the parts and copies them.
     *
     * @return The trimmed sheet, {@code null} if it would not be smaller than the image.
     */
    private AtlasPiece trim()
    {
        final int count = parts.size();
        final int[] widths = new int[count];
        final int[] heights = new int[count];
        for (int i = 0; i < count; i++)
        {
            widths[i] = parts.get(i).width() + 2 * GAP;
            heights[i] = parts.get(i).height() + 2 * GAP;
        }
        final AtlasPacker packer = layOut(widths, heights);
        final int width = packer.getPageWidth(0);
        final int height = packer.getPageHeight(0);
        AtlasPiece piece = null;
        if ((long) width * height < (long) pixels.getWidth() * pixels.getHeight())
        {
            final PixelBuffer trimmed = new PixelBuffer(width, height);
            final List<SheetFrame> frames = new ArrayList<>(count);
            for (int i = 0; i < count; i++)
            {
                frames.add(copy(parts.get(i), trimmed, packer.getLeft(i) + GAP, packer.getTop(i) + GAP));
            }
            final SheetFrames list = new SheetFrames(grid.cellWidth(), grid.cellHeight(), frames);
            piece = new AtlasPiece(trimmed, new SheetTrim(pixels.getWidth(), pixels.getHeight(), grid, list));
        }
        return piece;
    }

    /**
     * Lays out rectangles in one square as small as found.
     *
     * @param widths The widths.
     * @param heights The heights.
     * @return The layout, of one page.
     */
    private static AtlasPacker layOut(int[] widths, int[] heights)
    {
        long area = 0L;
        int side = 1;
        for (int i = 0; i < widths.length; i++)
        {
            area += (long) widths[i] * heights[i];
            side = Math.max(side, Math.max(widths[i], heights[i]));
        }
        side = Math.max(side, (int) Math.ceil(Math.sqrt((double) area)));
        AtlasPacker packer = new AtlasPacker(widths, heights, side);
        while (packer.getPageCount() > 1)
        {
            side += side / GROWTH + 1;
            packer = new AtlasPacker(widths, heights, side);
        }
        return packer;
    }

    /**
     * Copies a part to its place.
     *
     * @param part The part in the image.
     * @param target The trimmed image.
     * @param left The left edge in it.
     * @param top The top edge in it.
     * @return The frame of the part in the trimmed image.
     */
    private SheetFrame copy(SheetFrame part, PixelBuffer target, int left, int top)
    {
        for (int row = 0; row < part.height(); row++)
        {
            System.arraycopy(pixels.array(),
                             (part.y() + row) * pixels.getWidth() + part.x(),
                             target.array(),
                             (top + row) * target.getWidth() + left,
                             part.width());
        }
        return new SheetFrame(left, top, part.width(), part.height(), part.offsetX(), part.offsetY());
    }
}
