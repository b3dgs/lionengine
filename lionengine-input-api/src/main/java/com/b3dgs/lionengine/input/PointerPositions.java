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
package com.b3dgs.lionengine.input;

/**
 * Pointer positions of an {@link InputState}: those set since the last step, and those of the current step (REQ-IN-003,
 * REQ-IN-004, ADR-0098).
 *
 * <p>
 * Positions are in logical-frame pixels, Y down; a pointer starts at {@code (0, 0)}, outside the presented frame.
 * Runtime thread only; allocates nothing after the creation.
 * </p>
 */
final class PointerPositions
{
    /** Horizontal position of each pointer (pending). */
    private final double[] pendingX = new double[InputState.POINTERS];
    /** Vertical position of each pointer (pending). */
    private final double[] pendingY = new double[InputState.POINTERS];
    /** Whether each pointer is inside the presented frame (pending). */
    private final boolean[] pendingInside = new boolean[InputState.POINTERS];
    /** Horizontal position of each pointer in the current step. */
    private final double[] stepX = new double[InputState.POINTERS];
    /** Vertical position of each pointer in the current step. */
    private final double[] stepY = new double[InputState.POINTERS];
    /** Whether each pointer is inside the presented frame in the current step. */
    private final boolean[] stepInside = new boolean[InputState.POINTERS];

    /**
     * Creates the positions.
     */
    PointerPositions()
    {
        super();
    }

    /**
     * Sets the pending position of a pointer.
     *
     * @param pointer The pointer index.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param inside {@code true} if inside the presented frame.
     * @throws IllegalArgumentException If the index is out of range or a position is not finite.
     */
    void set(int pointer, double x, double y, boolean inside)
    {
        InputState.checkPointer(pointer);
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Pointer position must be finite");
        }
        pendingX[pointer] = x;
        pendingY[pointer] = y;
        pendingInside[pointer] = inside;
    }

    /**
     * Tells whether a pointer inside the presented frame is in a rectangle (pending state).
     *
     * @param left The left edge, included.
     * @param top The top edge, included.
     * @param right The right edge, excluded.
     * @param bottom The bottom edge, excluded.
     * @return {@code true} if a pointer is in it.
     */
    boolean isTouched(double left, double top, double right, double bottom)
    {
        boolean touched = false;
        for (int pointer = 0; pointer < InputState.POINTERS && !touched; pointer++)
        {
            final boolean column = pendingX[pointer] >= left && pendingX[pointer] < right;
            final boolean row = pendingY[pointer] >= top && pendingY[pointer] < bottom;
            touched = pendingInside[pointer] && column && row;
        }
        return touched;
    }

    /**
     * Takes the pending positions as those of the step.
     */
    void advance()
    {
        System.arraycopy(pendingX, 0, stepX, 0, InputState.POINTERS);
        System.arraycopy(pendingY, 0, stepY, 0, InputState.POINTERS);
        System.arraycopy(pendingInside, 0, stepInside, 0, InputState.POINTERS);
    }

    /**
     * Returns the horizontal position of a pointer in the current step.
     *
     * @param pointer The pointer index.
     * @return The position.
     * @throws IllegalArgumentException If the index is out of range.
     */
    double getX(int pointer)
    {
        InputState.checkPointer(pointer);
        return stepX[pointer];
    }

    /**
     * Returns the vertical position of a pointer in the current step.
     *
     * @param pointer The pointer index.
     * @return The position.
     * @throws IllegalArgumentException If the index is out of range.
     */
    double getY(int pointer)
    {
        InputState.checkPointer(pointer);
        return stepY[pointer];
    }

    /**
     * Tells whether a pointer is inside the presented frame in the current step.
     *
     * @param pointer The pointer index.
     * @return {@code true} if inside.
     * @throws IllegalArgumentException If the index is out of range.
     */
    boolean isInside(int pointer)
    {
        InputState.checkPointer(pointer);
        return stepInside[pointer];
    }
}
