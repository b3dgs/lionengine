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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.MarkQuery;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;
import com.b3dgs.lionengine.physics.TileShapes;

/**
 * The lines that follow the surface of their cells ({@link HangKind#surface()}): a place on such a line, moved from
 * cell to cell (REQ-STD-024, ADR-0517).
 *
 * <p>
 * The line of a cell is the surface of its slope, or the height of the kind in a cell without slope; a slope with a
 * height outside its cell, steeper than 45 degrees in a square cell, has no line. A line goes on in the next column
 * with the cell of the same row, of the row above or of the row under it, in this order, whose line starts where the
 * line of this one ends. Allocates nothing once its buffer fits.
 * </p>
 */
final class HangSurface
{
    /** The greatest distance between the ends of two cells of one line, in meters. */
    private static final double JOIN = 1e-6;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** No next cell. */
    private static final int NONE = Integer.MIN_VALUE;
    /** The rows searched for the next cell of a line, from the one of the cell. */
    private static final int[] ROWS =
    {
        0, 1, -1
    };

    /** The area of the search of a slope. */
    private final Box area = new Box();
    /** The slopes found. */
    private final SlopeBuffer slopes = new SlopeBuffer();
    /** The marks of the cells, {@code null} for none. */
    private MarkQuery marks;
    /** The slopes of the cells, {@code null} for none. */
    private SlopeQuery tiles;
    /** The kind of the line. */
    private HangKind kind;
    /** Horizontal center of the cell, in meters. */
    private double cellX;
    /** Vertical center of the cell, in meters. */
    private double cellY;
    /** Width of the cell, in meters. */
    private double width;
    /** Height of the cell, in meters. */
    private double height;
    /** Height of the line at the left edge of the cell, a fraction of its height. */
    private double left;
    /** Height of the line at the right edge of the cell, a fraction of its height. */
    private double right;
    /** Height of the line at the left edge of the cell read last, a fraction of its height. */
    private double readLeft;
    /** Height of the line at the right edge of the cell read last, a fraction of its height. */
    private double readRight;
    /** Height of the line under the hands read last, in meters. */
    private double heldY;
    /** Gradient of the line under the hands read last. */
    private double heldGradient;

    /**
     * Creates the lines, without marks nor slopes.
     */
    HangSurface()
    {
        super();
    }

    /**
     * Sets the marks of the cells.
     *
     * @param marks The marks, {@code null} for none.
     */
    void setMarks(MarkQuery marks)
    {
        this.marks = marks;
    }

    /**
     * Sets the shapes whose slopes are read.
     *
     * @param shapes The shapes, {@code null} for none; without slope if they are no {@link TileShapes}.
     */
    void setTiles(Object shapes)
    {
        tiles = shapes instanceof final TileShapes found ? found::querySlopes : null;
    }

    /**
     * Goes to a cell.
     *
     * @param lineKind The kind of the line.
     * @param x The horizontal center of the cell, in meters.
     * @param y The vertical center of the cell, in meters.
     * @param cellWidth The width of the cell, in meters, positive.
     * @param cellHeight The height of the cell, in meters, positive.
     * @return {@code true} if the cell has a line of the kind, {@code false} if not, the place then unknown.
     */
    boolean set(HangKind lineKind, double x, double y, double cellWidth, double cellHeight)
    {
        kind = lineKind;
        width = cellWidth;
        height = cellHeight;
        final boolean found = marks != null && read(x, y);
        if (found)
        {
            enter(x, y);
        }
        return found;
    }

    /**
     * Goes to the cell of the line that holds a horizontal place, or to the end of the line on its side.
     *
     * @param x The place, in meters.
     * @return {@code true} if the place is over the cell, its edges included, {@code false} if it is past the end of
     *         the line.
     */
    boolean seek(double x)
    {
        boolean on = true;
        while (on && x > getMaxX())
        {
            on = next(1);
        }
        while (on && x < getMinX())
        {
            on = next(-1);
        }
        return on;
    }

    /**
     * Goes to an end of the line.
     *
     * @param side {@code 1} for the right end, {@code -1} for the left one.
     */
    void end(int side)
    {
        boolean on = true;
        while (on)
        {
            on = next(side);
        }
    }

    /**
     * Returns the height of the line of the cell at a horizontal place.
     *
     * @param x The place, in meters, the edges of the cell the limits.
     * @return The height, in meters.
     */
    double getY(double x)
    {
        final double part = Math.clamp((x - getMinX()) / width, 0.0, 1.0);
        return cellY - height * HALF + (left + part * (right - left)) * height;
    }

    /**
     * Returns the gradient of the line at a horizontal place of the cell: at an edge, the steeper of the two cells that
     * meet there, the one rising to the right if they are as steep.
     *
     * @param x The place, in meters.
     * @return The rise over the run, positive rising to the right.
     */
    double getGradient(double x)
    {
        final int side;
        if (x >= getMaxX() - JOIN)
        {
            side = 1;
        }
        else
        {
            side = x <= getMinX() + JOIN ? -1 : 0;
        }
        double steepest = right - left;
        if (side != 0 && find(side) != NONE)
        {
            steepest = steeper(steepest, readRight - readLeft);
        }
        return steepest * height / width;
    }

    /**
     * Returns the steeper of two gradients, the one rising to the right if they are as steep.
     *
     * @param first The first gradient.
     * @param second The second gradient.
     * @return The gradient.
     */
    static double steeper(double first, double second)
    {
        final int order = Double.compare(Math.abs(first), Math.abs(second));
        final double steepest;
        if (order == 0)
        {
            steepest = Math.max(first, second);
        }
        else
        {
            steepest = order > 0 ? first : second;
        }
        return steepest;
    }

    /**
     * Follows the line held by a hanger to the cell under its hands, and writes this cell and the ends of the line.
     *
     * @param hanger The hanger, hanging.
     * @param lineKind The kind of its line.
     * @param x The horizontal place of its hands, in meters.
     * @return {@code true} if done, {@code false} if the cell the hands were on has no line of the kind any more.
     */
    boolean follow(Hanger hanger, HangKind lineKind, double x)
    {
        final boolean held = goTo(hanger, lineKind);
        if (held)
        {
            seek(x);
            hanger.setCell(cellX, cellY, height);
            end(-1);
            final double minX = getMinX();
            goTo(hanger, lineKind);
            end(1);
            hanger.setSpan(minX, getMaxX());
        }
        return held;
    }

    /**
     * Writes the height and the gradient of the line under the two hands of a hanger ({@link #sample(double, double)}).
     *
     * @param hanger The hanger, its line followed ({@link #follow(Hanger, HangKind, double)}).
     * @param lineKind The kind of its line.
     * @param x The horizontal place of its hands, in meters.
     */
    void hold(Hanger hanger, HangKind lineKind, double x)
    {
        goTo(hanger, lineKind);
        sample(x, hanger.getGrip());
        hanger.setLine(heldY, heldGradient);
    }

    /**
     * Reads the height and the gradient of the line under two hands, from the cell of the place, which stays the same:
     * the middle of the heights under the hands and the steeper of their gradients, a hand past an end left out, and
     * the end of the line when both are.
     *
     * @param x The horizontal place of the hands, in meters.
     * @param grip The distance between the hands, in meters.
     */
    void sample(double x, double grip)
    {
        final double fromX = cellX;
        final double fromY = cellY;
        final double half = grip * HALF;
        final boolean onLeft = seek(x - half);
        final double leftY = getY(x - half);
        final double leftGradient = getGradient(x - half);
        set(kind, fromX, fromY, width, height);
        final boolean onRight = seek(x + half);
        final double rightY = getY(x + half);
        final double rightGradient = getGradient(x + half);
        set(kind, fromX, fromY, width, height);
        if (onLeft == onRight)
        {
            heldY = (leftY + rightY) * HALF;
            heldGradient = steeper(leftGradient, rightGradient);
        }
        else
        {
            heldY = onLeft ? leftY : rightY;
            heldGradient = onLeft ? leftGradient : rightGradient;
        }
    }

    /**
     * Returns the height read by {@link #sample(double, double)}.
     *
     * @return The height, in meters.
     */
    double getHeldY()
    {
        return heldY;
    }

    /**
     * Returns the gradient read by {@link #sample(double, double)}.
     *
     * @return The rise over the run, positive rising to the right.
     */
    double getHeldGradient()
    {
        return heldGradient;
    }

    /**
     * Goes to the cell held by a hanger.
     *
     * @param hanger The hanger.
     * @param lineKind The kind of its line.
     * @return {@code true} if the cell has a line of the kind.
     */
    private boolean goTo(Hanger hanger, HangKind lineKind)
    {
        return set(lineKind, hanger.getCellX(), hanger.getCellY(), hanger.getCellWidth(), hanger.getCellHeight());
    }

    /**
     * Returns the horizontal center of the cell.
     *
     * @return The center, in meters.
     */
    double getCellX()
    {
        return cellX;
    }

    /**
     * Returns the vertical center of the cell.
     *
     * @return The center, in meters.
     */
    double getCellY()
    {
        return cellY;
    }

    /**
     * Returns the left edge of the cell.
     *
     * @return The edge, in meters.
     */
    double getMinX()
    {
        return cellX - width * HALF;
    }

    /**
     * Returns the right edge of the cell.
     *
     * @return The edge, in meters.
     */
    double getMaxX()
    {
        return cellX + width * HALF;
    }

    /**
     * Goes to the next cell of the line.
     *
     * @param side {@code 1} for the cell on the right, {@code -1} for the one on the left.
     * @return {@code true} if there is one, {@code false} at the end of the line, the place unchanged.
     */
    private boolean next(int side)
    {
        final int row = find(side);
        if (row != NONE)
        {
            enter(cellX + side * width, cellY + row * height);
        }
        return row != NONE;
    }

    /**
     * Finds the next cell of the line and reads its heights.
     *
     * @param side {@code 1} for the cell on the right, {@code -1} for the one on the left.
     * @return Its row from the one of the cell, {@link #NONE} at the end of the line.
     */
    private int find(int side)
    {
        final double edge = side > 0 ? right : left;
        int found = NONE;
        for (int i = 0; i < ROWS.length && found == NONE; i++)
        {
            final int row = ROWS[i];
            if (read(cellX + side * width, cellY + row * height))
            {
                final double start = row + (side > 0 ? readLeft : readRight);
                found = Math.abs(start - edge) * height <= JOIN ? row : NONE;
            }
        }
        return found;
    }

    /**
     * Makes the cell read last the one of the place.
     *
     * @param x Its horizontal center, in meters.
     * @param y Its vertical center, in meters.
     */
    private void enter(double x, double y)
    {
        cellX = x;
        cellY = y;
        left = readLeft;
        right = readRight;
    }

    /**
     * Reads the heights of the line of a cell.
     *
     * @param x The horizontal center of the cell, in meters.
     * @param y The vertical center of the cell, in meters.
     * @return {@code true} if the cell has a line of the kind.
     */
    private boolean read(double x, double y)
    {
        boolean found = HangLines.isOf(marks, kind.marks(), x, y);
        if (found)
        {
            readLeft = kind.height();
            readRight = kind.height();
            area.set(x, y, width * HALF, height * HALF);
            if (slopes.query(tiles, area) > 0)
            {
                final Slope slope = slopes.get(0);
                readLeft = slope.getLeft();
                readRight = slope.getRight();
                found = isInside(readLeft) && isInside(readRight);
            }
        }
        return found;
    }

    /**
     * Tells whether a height is inside a cell.
     *
     * @param part The height, a fraction of the height of the cell.
     * @return {@code true} from its bottom to its top.
     */
    private static boolean isInside(double part)
    {
        return part >= 0.0 && part <= 1.0;
    }
}
