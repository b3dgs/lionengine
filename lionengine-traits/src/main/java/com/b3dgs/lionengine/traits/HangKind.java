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

import com.b3dgs.lionengine.Checks;

/**
 * A kind of hanging line a {@link Hanger} catches: a rope, a climbing edge, declared by the game to its
 * {@link HangSystem} (REQ-STD-024, ADR-0426).
 *
 * <p>
 * A cell is of the kind when its marks, read through the {@link com.b3dgs.lionengine.physics.MarkQuery} of the
 * system, meet the marks of the kind (at least one mark in common). A line of the kind is a run of consecutive cells of
 * one row of that kind: it spans from the left edge of its first cell to the right edge of its last cell, at the height
 * of the kind in its cells, a fraction of the height of a cell from its bottom; two cells of a row with a gap between
 * them are two lines.
 * </p>
 *
 * <p>
 * The line of a kind that follows the surface ({@link #surface(int, boolean, boolean)}, ADR-0517) is the floor of its
 * cells: the surface of the slope of a cell, read from the {@link com.b3dgs.lionengine.physics.TileShapes} given to
 * {@link HangSystem#setTiles(com.b3dgs.lionengine.physics.ShapeQuery)}, and the height of the kind in a cell without
 * slope. It goes on from a cell to the one of the next column in the same row, the row above or the row under it when
 * their surfaces meet at their common edge, within {@code 1e-6} m, so a sloping rope is one line. A slope with a height
 * outside its cell, steeper than 45 degrees in a square cell, has no line.
 * </p>
 *
 * @param marks The marks that make a cell of the kind, a mask (the mark {@code n} the bit {@code 1 << n}), not
 *            {@code 0}.
 * @param move {@code true} if a hanger moves along the line with its horizontal velocity, {@code false} if it is held
 *            still.
 * @param climb {@code true} if a hanger may climb up onto the line ({@link HangSystem#climb(long)}).
 * @param height The height of the line in its cells, a fraction of the height of a cell from its bottom, in
 *            {@code [0, 1]}: {@code 1} the top of the cell; in its cells without slope for a line that follows the
 *            surface.
 * @param surface {@code true} if the line follows the surface of its cells across the rows, {@code false} if it is
 *            horizontal, in one row.
 * @since 11.0.0
 */
public record HangKind(int marks, boolean move, boolean climb, double height, boolean surface)
{
    /** The height of a line at the top of its cells. */
    public static final double TOP = 1.0;

    /**
     * Creates the kind of a rope: a hanger moves along it and does not climb onto it, its line at the top of its cells
     * (ADR-0463).
     *
     * @param marks The marks that make a cell of the kind, a mask, not {@code 0}.
     * @return The kind.
     * @throws IllegalArgumentException If the marks are {@code 0}.
     */
    public static HangKind rope(int marks)
    {
        return new HangKind(marks, true, false);
    }

    /**
     * Creates the kind of a ledge: a hanger is held still on it and climbs up onto it, its line at the top of its cells
     * (ADR-0463).
     *
     * @param marks The marks that make a cell of the kind, a mask, not {@code 0}.
     * @return The kind.
     * @throws IllegalArgumentException If the marks are {@code 0}.
     */
    public static HangKind ledge(int marks)
    {
        return new HangKind(marks, false, true);
    }

    /**
     * Creates a kind whose line follows the surface of its cells: the slope of a cell, or the top of a cell without
     * slope (ADR-0517).
     *
     * @param marks The marks that make a cell of the kind, a mask, not {@code 0}.
     * @param move {@code true} if a hanger moves along the line.
     * @param climb {@code true} if a hanger may climb up onto the line.
     * @return The kind.
     * @throws IllegalArgumentException If the marks are {@code 0}.
     */
    public static HangKind surface(int marks, boolean move, boolean climb)
    {
        return new HangKind(marks, move, climb, TOP, true);
    }

    /**
     * Creates a kind, checking its values.
     *
     * @param marks The marks that make a cell of the kind, not {@code 0}.
     * @param move {@code true} if a hanger moves along the line.
     * @param climb {@code true} if a hanger may climb up onto the line.
     * @param height The height of the line in its cells, in {@code [0, 1]}.
     * @param surface {@code true} if the line follows the surface of its cells.
     * @throws IllegalArgumentException If the marks are {@code 0} or the height is outside {@code [0, 1]} or not a
     *             number.
     */
    public HangKind
    {
        if (marks == 0)
        {
            throw new IllegalArgumentException("Hang kind without marks");
        }
        Checks.unit(height, "Hang kind height");
    }

    /**
     * Creates a kind whose line is horizontal, at a height in its cells.
     *
     * @param marks The marks that make a cell of the kind, not {@code 0}.
     * @param move {@code true} if a hanger moves along the line.
     * @param climb {@code true} if a hanger may climb up onto the line.
     * @param height The height of the line in its cells, in {@code [0, 1]}.
     * @throws IllegalArgumentException If the marks are {@code 0} or the height is outside {@code [0, 1]} or not a
     *             number.
     */
    public HangKind(int marks, boolean move, boolean climb, double height)
    {
        this(marks, move, climb, height, false);
    }

    /**
     * Creates a kind whose line is at the top of its cells; {@link #rope(int)} and {@link #ledge(int)} name the usual
     * ones.
     *
     * @param marks The marks that make a cell of the kind, not {@code 0}.
     * @param move {@code true} if a hanger moves along the line.
     * @param climb {@code true} if a hanger may climb up onto the line.
     * @throws IllegalArgumentException If the marks are {@code 0}.
     */
    public HangKind(int marks, boolean move, boolean climb)
    {
        this(marks, move, climb, TOP);
    }
}
