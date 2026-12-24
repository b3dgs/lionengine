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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The place of the arena on the frame and the light of the hour. The arena is in meters, Y up; the pictures are drawn
 * at {@value #ART} pixels a meter.
 */
final class View
{
    /** Pixels of the pictures in a meter. */
    static final double ART = 64.0;

    /** Column of the middle of the arena. */
    private double originX;
    /** Line of the ground. */
    private double groundY;
    /** Pixels of the frame in a pixel of the pictures. */
    private double factor = 1.0;
    /** Light of the hour. */
    private int tint = CommandBuffer.NO_TINT;

    /**
     * Creates the view.
     */
    View()
    {
        super();
    }

    /**
     * Sets the view of the frame.
     *
     * @param newOriginX The column of the middle of the arena, in pixels.
     * @param newGroundY The line of the ground, in pixels.
     * @param pixelsPerMeter The pixels of the frame in a meter.
     * @param newTint The light of the hour.
     */
    void set(double newOriginX, double newGroundY, double pixelsPerMeter, int newTint)
    {
        originX = newOriginX;
        groundY = newGroundY;
        factor = pixelsPerMeter / ART;
        tint = newTint;
    }

    /**
     * Returns the column of a place.
     *
     * @param x The place along the ground, in meters.
     * @return The column, in pixels of the frame.
     */
    double getColumn(double x)
    {
        return originX + x * ART * factor;
    }

    /**
     * Returns the line of a height.
     *
     * @param height The height, in meters.
     * @return The line, in pixels of the frame.
     */
    double getLine(double height)
    {
        return groundY - height * ART * factor;
    }

    /**
     * Returns the scale of the pictures.
     *
     * @return The pixels of the frame in a pixel of the pictures.
     */
    double getFactor()
    {
        return factor;
    }

    /**
     * Returns the pixels of the frame in a meter.
     *
     * @return The pixels.
     */
    double getScale()
    {
        return factor * ART;
    }

    /**
     * Returns the light of the hour.
     *
     * @return The color to multiply the pictures with.
     */
    int getTint()
    {
        return tint;
    }

    /**
     * Adds a picture under the light of the hour, its pivot on a place.
     *
     * @param commands The render commands.
     * @param sheet The sheet.
     * @param frame The cell.
     * @param image The image of the sheet or a variant of it.
     * @param x The place along the ground, in meters.
     * @param height The height, in meters.
     * @return The render commands, for the caller to turn, scale and fade the picture.
     */
    CommandBuffer stamp(CommandBuffer commands, SpriteSheet sheet, int frame, Image image, double x, double height)
    {
        return sheet.draw(commands, frame, image)
                    .pivot((float) sheet.getPivotX(), (float) sheet.getPivotY())
                    .position((float) getColumn(x), (float) getLine(height))
                    .scale((float) factor, (float) factor)
                    .tint(tint);
    }
}
