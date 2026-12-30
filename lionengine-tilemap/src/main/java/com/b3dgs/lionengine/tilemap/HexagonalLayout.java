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

import com.b3dgs.lionengine.Checks;

/**
 * Cells drawn as hexagons, one row or one column out of two shifted by half a cell (REQ-MAP-026, ADR-0610): the
 * orientation {@code hexagonal} of Tiled, and with a side of {@code 0} its orientation {@code staggered}, diamonds in
 * shifted rows or columns.
 *
 * <p>
 * The {@link TileStagger} tells which rows or columns are shifted, and with them how the hexagons stand. Shifted rows:
 * a corner at the top, two vertical sides of the side length, the rows {@code (cellHeight + sideLength) / 2} pixels
 * apart. Shifted columns: a side of the side length at the top, the columns {@code (cellWidth + sideLength) / 2} pixels
 * apart.
 * </p>
 *
 * <p>
 * Each cell has six neighbors, which depend on the parity of its row or column: {@code GridMoves} of
 * {@code pathfinding} has the moves of the same four staggers. The world is the drawn plane: a position is in map
 * pixels, or in meters at the scale of the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class HexagonalLayout extends TileLayout
{
    /** The neighbors by side of a staggered diamond. */
    private static final int[] DIAMOND_SIDES =
    {
        3, 1, 7, 5
    };
    /** The neighbors by side of a hexagon with vertical sides. */
    private static final int[] ROW_SIDES =
    {
        3, 2, 1, 7, 6, 5
    };
    /** The neighbors by side of a hexagon with horizontal sides. */
    private static final int[] COLUMN_SIDES =
    {
        4, 3, 1, 0, 7, 5
    };

    /** The shifted rows or columns. */
    private final TileStagger stagger;
    /** Length of the side along the axis of the stagger, in pixels. */
    private final int sideLength;
    /** Height of the slanted part of a cell along the axis of the stagger, in pixels. */
    private final int slant;
    /** Distance between two rows, or two columns, in pixels. */
    private final int spacing;
    /** Width of the drawn map, in pixels. */
    private final int pixelWidth;
    /** Height of the drawn map, in pixels. */
    private final int pixelHeight;

    /**
     * Creates a layout.
     *
     * @param width The width in cells (positive).
     * @param height The height in cells (positive).
     * @param cellWidth The width of the box of a cell, in pixels (positive and even).
     * @param cellHeight The height of the box of a cell, in pixels (positive and even).
     * @param sideLength The length of the vertical sides with shifted rows, of the horizontal sides with shifted
     *            columns, in pixels, from {@code 0} (diamonds) to the size of the box on that axis (rectangles).
     * @param stagger The shifted rows or columns (never {@code null}).
     * @throws IllegalArgumentException If the stagger is {@code null}, a size is not positive, a size of a cell is
     *             odd, the side is out of its range, there are more than {@link TileMap#MAX_CELLS} cells, or the drawn
     *             map is too large for an {@code int}.
     */
    public HexagonalLayout(int width, int height, int cellWidth, int cellHeight, int sideLength, TileStagger stagger)
    {
        super(width, height, cellWidth, cellHeight);

        Checks.notNull(stagger, "Stagger");
        final int along = stagger.isRows() ? cellHeight : cellWidth;
        if (sideLength < 0 || sideLength > along)
        {
            throw new IllegalArgumentException("Side length outside [0, " + along + "]: " + sideLength);
        }
        this.stagger = stagger;
        this.sideLength = sideLength;
        slant = (along - sideLength) / 2;
        spacing = slant + sideLength;
        if (stagger.isRows())
        {
            pixelWidth = checkPixels((long) width * cellWidth + getShift(height, cellWidth));
            pixelHeight = checkPixels((height - 1L) * spacing + cellHeight);
        }
        else
        {
            pixelWidth = checkPixels((width - 1L) * spacing + cellWidth);
            pixelHeight = checkPixels((long) height * cellHeight + getShift(width, cellHeight));
        }
    }

    /**
     * Returns the shifted rows or columns.
     *
     * @return The stagger.
     */
    public TileStagger getStagger()
    {
        return stagger;
    }

    /**
     * Returns the length of the sides along the axis of the stagger.
     *
     * @return The length in pixels, {@code 0} for diamonds.
     */
    public int getSideLength()
    {
        return sideLength;
    }

    @Override
    public int getPixelWidth()
    {
        return pixelWidth;
    }

    @Override
    public int getPixelHeight()
    {
        return pixelHeight;
    }

    @Override
    public int getCellLeft(int tx, int ty)
    {
        checkCell(tx, ty);
        return stagger.isRows() ? tx * getCellWidth() + getOffset(ty, getCellWidth()) : tx * spacing;
    }

    @Override
    public int getCellBottom(int tx, int ty)
    {
        checkCell(tx, ty);
        return stagger.isRows() ? ty * spacing : ty * getCellHeight() + getOffset(tx, getCellHeight());
    }

    @Override
    public int getCellAt(double px, double py)
    {
        final boolean rows = stagger.isRows();
        final double along = rows ? py : px;
        final double across = rows ? px : py;
        int cell = NONE;
        if (px >= 0.0 && py >= 0.0 && px < pixelWidth && py < pixelHeight)
        {
            final int size = rows ? getCellWidth() : getCellHeight();
            final int strip = getStrip(along, across, size);
            final int index = (int) Math.floor((across - getOffset(strip, size)) / size);
            cell = rows ? toCell(index, strip) : toCell(strip, index);
        }
        return cell;
    }

    @Override
    public int getOutline(int tx, int ty, int[] xs, int[] ys)
    {
        checkOutline(tx, ty, xs, ys);
        final int left = getCellLeft(tx, ty);
        final int bottom = getCellBottom(tx, ty);
        final int count;
        if (sideLength == 0)
        {
            count = setDiamond(left, bottom, xs, ys);
        }
        else
        {
            count = MAX_OUTLINE;
            if (stagger.isRows())
            {
                setHexagon(bottom, left, ys, xs);
            }
            else
            {
                setHexagon(left, bottom, xs, ys);
                reverse(xs);
                reverse(ys);
            }
        }
        return count;
    }

    @Override
    int getLineCount()
    {
        return stagger.isRows() ? getHeight() : getHeight() * 2;
    }

    @Override
    int getLineSpacing()
    {
        return stagger.isRows() ? spacing : getCellHeight() / 2;
    }

    @Override
    int getLineStart(int line)
    {
        return stagger.isRows() ? line * getWidth() : line / 2 * getWidth() + getFirstColumn(line);
    }

    @Override
    int getLineLength(int line)
    {
        return stagger.isRows() ? getWidth() : (getWidth() - getFirstColumn(line) + 1) / 2;
    }

    @Override
    int getLineLeft(int line)
    {
        return stagger.isRows() ? getOffset(line, getCellWidth()) : getFirstColumn(line) * spacing;
    }

    @Override
    int getLineAdvance()
    {
        return stagger.isRows() ? getCellWidth() : spacing * 2;
    }

    @Override
    int getLineStep()
    {
        return stagger.isRows() ? 1 : 2;
    }

    @Override
    int[] getSides()
    {
        final int[] sides;
        if (sideLength == 0)
        {
            sides = DIAMOND_SIDES;
        }
        else
        {
            sides = stagger.isRows() ? ROW_SIDES : COLUMN_SIDES;
        }
        return sides;
    }

    /**
     * Returns the strip of cells holding a point: a row with shifted rows, a column with shifted columns.
     *
     * @param along The position on the axis of the stagger, zero or positive.
     * @param across The position on the other axis, zero or positive.
     * @param size The size of a cell on the other axis.
     * @return The strip, possibly outside the map.
     */
    private int getStrip(double along, double across, int size)
    {
        final int strip = (int) (along / spacing);
        final double within = along - (double) strip * spacing;
        final double half = size * HALF;
        final double local = across - getOffset(strip, size);
        final double inCell = local - Math.floor(local / size) * size;
        final double edge = slant * Math.abs(inCell - half) / half;
        return within >= edge ? strip : strip - 1;
    }

    /**
     * Returns the shift of a strip.
     *
     * @param strip The row or the column.
     * @param size The size of a cell on the axis of the shift.
     * @return Half of the size if the strip is shifted, else {@code 0}.
     */
    private int getOffset(int strip, int size)
    {
        return stagger.isShifted(strip) ? size / 2 : 0;
    }

    /**
     * Returns the largest shift of the strips of the map.
     *
     * @param strips The number of strips.
     * @param size The size of a cell on the axis of the shift.
     * @return Half of the size if a strip is shifted, else {@code 0}.
     */
    private int getShift(int strips, int size)
    {
        return Math.max(getOffset(0, size), strips > 1 ? getOffset(1, size) : 0);
    }

    /**
     * Returns the first column of a depth line of shifted columns.
     *
     * @param line The line, an odd one of raised columns.
     * @return The first column of the line, {@code 0} or {@code 1}.
     */
    private int getFirstColumn(int line)
    {
        final boolean raised = (line & 1) != 0;
        return stagger.isShifted(0) == raised ? 0 : 1;
    }

    /**
     * Gives the corners of a hexagon with a corner at the start of an axis, turning toward the end of the other one.
     *
     * @param start The start of the box on the axis of the stagger.
     * @param side The start of the box on the other axis.
     * @param along The positions on the axis of the stagger, filled.
     * @param across The positions on the other axis, filled.
     */
    private void setHexagon(int start, int side, int[] along, int[] across)
    {
        final int size = stagger.isRows() ? getCellWidth() : getCellHeight();
        final int length = stagger.isRows() ? getCellHeight() : getCellWidth();
        final int middle = side + size / 2;
        set(along, across, 0, start, middle);
        set(along, across, 1, start + slant, side + size);
        set(along, across, 2, start + slant + sideLength, side + size);
        set(along, across, MAX_OUTLINE / 2, start + length, middle);
        set(along, across, MAX_OUTLINE - 2, start + slant + sideLength, side);
        set(along, across, MAX_OUTLINE - 1, start + slant, side);
    }

    /**
     * Reverses the corners of an outline, so that the first two are the bottom ones.
     *
     * @param values The positions of the corners.
     */
    private static void reverse(int[] values)
    {
        for (int i = 0; i < MAX_OUTLINE / 2; i++)
        {
            final int value = values[i];
            values[i] = values[MAX_OUTLINE - 1 - i];
            values[MAX_OUTLINE - 1 - i] = value;
        }
    }
}
