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

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;

/**
 * Pointer positions of an {@link InputState}: those set since the last step, and those of the current step (REQ-IN-003,
 * REQ-IN-004, ADR-0098), and the pointers that touch (ADR-0551).
 *
 * <p>
 * Positions are in logical-frame pixels, Y down; a pointer starts at {@code (0, 0)}, outside the presented frame. A
 * pointer touches while it is inside, and pointer {@code 0}, which a mouse moves too, only with the left button held.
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
    /** Whether each pointer is on the surface, inside the presented frame or beside it (pending). */
    private final boolean[] pendingPresent = new boolean[InputState.POINTERS];
    /** Horizontal position of each pointer in the current step. */
    private final double[] stepX = new double[InputState.POINTERS];
    /** Vertical position of each pointer in the current step. */
    private final double[] stepY = new double[InputState.POINTERS];
    /** Whether each pointer is inside the presented frame in the current step. */
    private final boolean[] stepInside = new boolean[InputState.POINTERS];
    /** Whether each pointer touches (pending). */
    private final boolean[] pendingTouch = new boolean[InputState.POINTERS];
    /** Whether each pointer started to touch since the last step (pending). */
    private final boolean[] pendingLanded = new boolean[InputState.POINTERS];
    /** Whether each pointer touches in the current step. */
    private final boolean[] stepTouch = new boolean[InputState.POINTERS];
    /** Whether each pointer started to touch in the current step. */
    private final boolean[] stepLanded = new boolean[InputState.POINTERS];
    /** Horizontal position where each pointer last started to touch. */
    private final double[] landingX = new double[InputState.POINTERS];
    /** Vertical position where each pointer last started to touch. */
    private final double[] landingY = new double[InputState.POINTERS];
    /** Whether the left button is held (pending). */
    private boolean button;
    /** Whether the pointers beside the frame touch too. */
    private boolean borders;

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
     * @param present {@code true} if on the surface, inside the presented frame or beside it.
     * @throws IllegalArgumentException If the index is out of range or a position is not finite.
     */
    void set(int pointer, double x, double y, boolean inside, boolean present)
    {
        checkPointer(pointer);
        Checks.finite(x, y, "Pointer position");
        pendingX[pointer] = x;
        pendingY[pointer] = y;
        pendingInside[pointer] = inside;
        pendingPresent[pointer] = present;
        follow(pointer);
    }

    /**
     * Sets whether the left button is held (pending state).
     *
     * @param held {@code true} if held.
     */
    void setButton(boolean held)
    {
        button = held;
        follow(0);
    }

    /**
     * Sets whether the pointers beside the frame touch too.
     *
     * @param counted {@code true} to count them.
     */
    void setBorders(boolean counted)
    {
        borders = counted;
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            follow(pointer);
        }
    }

    /**
     * Tells whether the pointers beside the frame touch too.
     *
     * @return {@code true} if they do.
     */
    boolean isBorders()
    {
        return borders;
    }

    /**
     * Tells whether the place of a pointer counts (pending state).
     *
     * @param pointer The pointer index, valid.
     * @return {@code true} if it is inside the frame, or beside it when the borders count.
     */
    private boolean isCounted(int pointer)
    {
        return borders ? pendingPresent[pointer] : pendingInside[pointer];
    }

    /**
     * Follows the touch of a pointer.
     *
     * @param pointer The pointer index.
     */
    private void follow(int pointer)
    {
        final boolean touch = isCounted(pointer) && (pointer != 0 || button);
        if (touch && !pendingTouch[pointer])
        {
            pendingLanded[pointer] = true;
            landingX[pointer] = pendingX[pointer];
            landingY[pointer] = pendingY[pointer];
        }
        pendingTouch[pointer] = touch;
    }

    /**
     * Tells whether a pointer inside the presented frame is in a rectangle (pending state).
     *
     * @param ignored The pointers that do not count, one bit each.
     * @param left The left edge, included.
     * @param top The top edge, included.
     * @param right The right edge, excluded.
     * @param bottom The bottom edge, excluded.
     * @return {@code true} if a pointer is in it.
     */
    boolean isTouched(int ignored, double left, double top, double right, double bottom)
    {
        boolean touched = false;
        for (int pointer = 0; pointer < InputState.POINTERS && !touched; pointer++)
        {
            final boolean column = pendingX[pointer] >= left && pendingX[pointer] < right;
            final boolean row = pendingY[pointer] >= top && pendingY[pointer] < bottom;
            final boolean counted = isCounted(pointer) && (ignored & 1 << pointer) == 0;
            touched = counted && column && row;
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
        System.arraycopy(pendingTouch, 0, stepTouch, 0, InputState.POINTERS);
        System.arraycopy(pendingLanded, 0, stepLanded, 0, InputState.POINTERS);
        Arrays.fill(pendingLanded, false);
    }

    /**
     * Tells whether a pointer touches (pending state).
     *
     * @param pointer The pointer index, in range.
     * @return {@code true} if it does.
     */
    boolean isPendingTouch(int pointer)
    {
        return pendingTouch[pointer];
    }

    /**
     * Tells whether a pointer started to touch since the last step (pending state).
     *
     * @param pointer The pointer index, in range.
     * @return {@code true} if it did, whether or not it still touches.
     */
    boolean isPendingLanded(int pointer)
    {
        return pendingLanded[pointer];
    }

    /**
     * Returns the horizontal position of a pointer (pending state).
     *
     * @param pointer The pointer index, in range.
     * @return The position.
     */
    double getPendingX(int pointer)
    {
        return pendingX[pointer];
    }

    /**
     * Returns the vertical position of a pointer (pending state).
     *
     * @param pointer The pointer index, in range.
     * @return The position.
     */
    double getPendingY(int pointer)
    {
        return pendingY[pointer];
    }

    /**
     * Tells whether a pointer touches in the current step.
     *
     * @param pointer The pointer index, in range.
     * @return {@code true} if it does.
     */
    boolean isTouch(int pointer)
    {
        return stepTouch[pointer];
    }

    /**
     * Tells whether a pointer started to touch in the current step.
     *
     * @param pointer The pointer index, in range.
     * @return {@code true} if it did, whether or not it still touches.
     */
    boolean isLanded(int pointer)
    {
        return stepLanded[pointer];
    }

    /**
     * Returns where a pointer last started to touch.
     *
     * @param pointer The pointer index, in range.
     * @return The horizontal position.
     */
    double getLandingX(int pointer)
    {
        return landingX[pointer];
    }

    /**
     * Returns where a pointer last started to touch.
     *
     * @param pointer The pointer index, in range.
     * @return The vertical position.
     */
    double getLandingY(int pointer)
    {
        return landingY[pointer];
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
        checkPointer(pointer);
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
        checkPointer(pointer);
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
        checkPointer(pointer);
        return stepInside[pointer];
    }

    /**
     * Checks a pointer index.
     *
     * @param pointer The index.
     * @throws IllegalArgumentException If out of {@code [0, }{@link InputState#POINTERS}{@code )}.
     */
    static void checkPointer(int pointer)
    {
        if (pointer < 0 || pointer >= InputState.POINTERS)
        {
            throw new IllegalArgumentException(InputState.ERROR_POINTER + pointer);
        }
    }
}
