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
package com.b3dgs.lionengine.showcase.launcher.app;

/**
 * A place of the screen that answers a click or a tap: a text in a box as wide as it.
 */
final class Button
{
    /** Margin between the text and the left and right edges, in pixels. */
    static final int SIDE = 8;
    /** Height of the letters, in pixels. */
    private static final int LETTERS = 7;

    /** Top edge, in pixels. */
    private final int top;
    /** Height, in pixels. */
    private final int height;
    /** Left edge, in pixels. */
    private int left;
    /** Width, in pixels. */
    private int width;
    /** The text. */
    private String label = "";

    /**
     * Creates a button without a text.
     *
     * @param top The top edge, in pixels.
     * @param height The height, in pixels.
     */
    Button(int top, int height)
    {
        this.top = top;
        this.height = height;
    }

    /**
     * Sets the text and the place.
     *
     * @param label The text.
     * @param textWidth The width of the text, in pixels.
     * @param left The left edge, in pixels.
     */
    void set(String label, int textWidth, int left)
    {
        this.label = label;
        this.left = left;
        width = textWidth + 2 * SIDE;
    }

    /**
     * Moves the button so that it ends at an edge.
     *
     * @param right The right edge, in pixels.
     */
    void alignRight(int right)
    {
        left = right - width;
    }

    /**
     * Tells whether a point is on the button.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @return {@code true} if it is.
     */
    boolean contains(double x, double y)
    {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    /**
     * Returns the left edge.
     *
     * @return The edge, in pixels.
     */
    int getLeft()
    {
        return left;
    }

    /**
     * Returns the top edge.
     *
     * @return The edge, in pixels.
     */
    int getTop()
    {
        return top;
    }

    /**
     * Returns the width.
     *
     * @return The width, in pixels.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height, in pixels.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Returns the text.
     *
     * @return The text.
     */
    String getLabel()
    {
        return label;
    }

    /**
     * Returns the left edge of the text.
     *
     * @return The edge, in pixels.
     */
    int getTextX()
    {
        return left + SIDE;
    }

    /**
     * Returns the top edge of the text, its letters in the middle of the button.
     *
     * @return The edge, in pixels.
     */
    int getTextY()
    {
        return top + (height - LETTERS) / 2;
    }
}
