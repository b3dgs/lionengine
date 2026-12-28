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
package com.b3dgs.lionengine.camera;

import com.b3dgs.lionengine.Angles;

/**
 * The turn of a frame about its center, for the rotation of a camera: the place of a pixel before and after it, and how
 * far the turned frame shows beyond the one that is not turned (REQ-CAM-012, ADR-0557). Package-private. Pixels, Y
 * down; every method gives a position back unchanged, bit for bit, when the camera is not turned.
 */
final class ViewTurn
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** Rotation of the camera, in degrees, counter-clockwise, in [0, 360). */
    private double rotation;
    /** Cosine of the rotation. */
    private double cos = 1.0;
    /** Sine of the rotation. */
    private double sin;
    /** Horizontal position of the center of the frame, in pixels. */
    private double middleX;
    /** Vertical position of the center of the frame, in pixels. */
    private double middleY;
    /** Pixels shown beyond the left and the right edge. */
    private int marginX;
    /** Pixels shown beyond the top and the bottom edge. */
    private int marginY;

    /**
     * Creates a turn of no angle.
     */
    ViewTurn()
    {
        super();
    }

    /**
     * Returns a side of the upright box that holds a turned rectangle.
     *
     * @param side The side of the rectangle on the axis of the box.
     * @param other The other side of the rectangle.
     * @param degrees The angle, in degrees, finite.
     * @return The side of the box, exactly {@code side} for no angle.
     */
    static double getBoxSide(double side, double other, double degrees)
    {
        return project(side, Angles.cos(degrees)) + project(other, Angles.sin(degrees));
    }

    /**
     * Returns the length of a side projected on an axis.
     *
     * @param side The length of the side, infinite for an area without limit.
     * @param factor The cosine or the sine of its angle to the axis.
     * @return The length on the axis, {@code 0} for a side across it, whatever its length.
     */
    private static double project(double side, double factor)
    {
        return Double.compare(Math.abs(factor), 0.0) == 0 ? 0.0 : side * Math.abs(factor);
    }

    /**
     * Returns how far a side of the box of a turned frame goes beyond the frame.
     *
     * @param box The side of the box, in pixels.
     * @param side The side of the frame on the same axis, in pixels.
     * @return The distance on each side, in whole pixels rounded up, zero or positive.
     */
    private static int getMargin(double box, int side)
    {
        return (int) Math.max(0.0, Math.ceil((box - side) * HALF));
    }

    /**
     * Sets the turn of a frame.
     *
     * @param degrees The rotation of the camera, in degrees, counter-clockwise, in [0, 360).
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    void set(double degrees, int width, int height)
    {
        rotation = degrees;
        cos = Angles.cos(degrees);
        sin = Angles.sin(degrees);
        middleX = width * HALF;
        middleY = height * HALF;
        marginX = getMargin(getBoxSide(width, height, degrees), width);
        marginY = getMargin(getBoxSide(height, width, degrees), height);
    }

    /**
     * Tells whether the camera is turned.
     *
     * @return {@code true} if it is.
     */
    private boolean isTurned()
    {
        return Double.compare(rotation, 0.0) != 0;
    }

    /**
     * Returns the horizontal position a point drawn before the turn is seen at.
     *
     * @param x The horizontal position before the turn.
     * @param y The vertical position before the turn.
     * @return The horizontal position in the frame.
     */
    double turnX(double x, double y)
    {
        return isTurned() ? middleX + (cos * (x - middleX) - sin * (y - middleY)) : x;
    }

    /**
     * Returns the vertical position a point drawn before the turn is seen at.
     *
     * @param x The horizontal position before the turn.
     * @param y The vertical position before the turn.
     * @return The vertical position in the frame.
     */
    double turnY(double x, double y)
    {
        return isTurned() ? middleY + (sin * (x - middleX) + cos * (y - middleY)) : y;
    }

    /**
     * Returns the horizontal position before the turn of a pixel of the frame.
     *
     * @param x The horizontal position in the frame.
     * @param y The vertical position in the frame.
     * @return The horizontal position before the turn.
     */
    double unturnX(double x, double y)
    {
        return isTurned() ? middleX + (cos * (x - middleX) + sin * (y - middleY)) : x;
    }

    /**
     * Returns the vertical position before the turn of a pixel of the frame.
     *
     * @param x The horizontal position in the frame.
     * @param y The vertical position in the frame.
     * @return The vertical position before the turn.
     */
    double unturnY(double x, double y)
    {
        return isTurned() ? middleY + (cos * (y - middleY) - sin * (x - middleX)) : y;
    }

    /**
     * Returns the rotation of the camera.
     *
     * @return The rotation, in degrees, in [0, 360).
     */
    double getRotation()
    {
        return rotation;
    }

    /**
     * Returns the pixels shown beyond the left and the right edge.
     *
     * @return The margin, in whole pixels, zero or positive.
     */
    int getMarginX()
    {
        return marginX;
    }

    /**
     * Returns the pixels shown beyond the top and the bottom edge.
     *
     * @return The margin, in whole pixels, zero or positive.
     */
    int getMarginY()
    {
        return marginY;
    }
}
