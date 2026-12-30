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
package com.b3dgs.lionengine.ui;

/**
 * The mirror of a screen for a language read from right to left (REQ-UI-011, ADR-0626): the one place where the places
 * of the page, which never change, become those of the frame.
 *
 * <p>
 * Everything a page and its widgets hold and compute is in pixels of the page. Without a mirror, these are the pixels
 * of the frame. With one, a pixel at a distance of the left edge of the page is drawn at the same distance of the right
 * edge of the frame; the pointer and the left and right directions are turned the other way before a widget reads them.
 * </p>
 */
final class Mirror
{
    /** The width of the frame, {@code 0} without a mirror. */
    private int frameWidth;

    /**
     * Creates a mirror that changes nothing.
     */
    Mirror()
    {
        super();
    }

    /**
     * Sets the width of the frame.
     *
     * @param width The width, in pixels, {@code 0} for no mirror.
     */
    void setFrameWidth(int width)
    {
        frameWidth = width;
    }

    /**
     * Tells whether the places are mirrored.
     *
     * @return {@code true} if they are.
     */
    boolean isActive()
    {
        return frameWidth > 0;
    }

    /**
     * Turns the left edge of a rectangle from the page to the frame, or back.
     *
     * @param x The left edge.
     * @param width The width of the rectangle.
     * @return The left edge on the other side.
     */
    int place(int x, int width)
    {
        final int left;
        if (isActive())
        {
            left = frameWidth - x - width;
        }
        else
        {
            left = x;
        }
        return left;
    }

    /**
     * Turns a pointer position from the frame to the page.
     *
     * @param px The position in the frame.
     * @return The position in the page, just below the mirrored one: the first pixel of a rectangle of the frame is
     *         then in the last one of the rectangle of the page, whose right edge is out.
     */
    double point(double px)
    {
        final double x;
        if (isActive())
        {
            x = Math.nextDown(frameWidth - px);
        }
        else
        {
            x = px;
        }
        return x;
    }

    /**
     * Turns a direction from the frame to the page.
     *
     * @param direction The direction, {@code null} for none.
     * @return The other side for the left and the right with a mirror, else the direction.
     */
    Direction turn(Direction direction)
    {
        Direction turned = direction;
        if (isActive())
        {
            if (direction == Direction.LEFT)
            {
                turned = Direction.RIGHT;
            }
            else if (direction == Direction.RIGHT)
            {
                turned = Direction.LEFT;
            }
        }
        return turned;
    }
}
