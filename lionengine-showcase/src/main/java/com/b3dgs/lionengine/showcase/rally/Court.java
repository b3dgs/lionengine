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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Where the court is on screen: converts court coordinates ({@link Tuning}) to logical-frame pixels and back, for the
 * horizontal or the vertical view, and draws the images of the court in the orientation of the view.
 *
 * <p>
 * The court is centered in the logical frame. In the horizontal view the court {@code x} goes right and {@code y} goes
 * down: player 1 is on the left. In the vertical view the court is turned a quarter turn counter-clockwise: {@code x}
 * goes up and {@code y} goes right, player 1 is at the bottom. In both views a paddle moves along the screen axis its
 * keys and the mouse follow: {@link #toCourtY(double, double)} reads the pointer on that axis. Images are drawn as they
 * are in the horizontal view and turned with the render command rotation in the vertical one.
 * </p>
 */
final class Court
{
    /** Rotation of the images in the vertical view, in degrees counter-clockwise. */
    private static final float QUARTER_TURN = 90.0F;
    /** Center of the logical frame. */
    private static final double CENTER_X = Game.WIDTH / 2.0;
    /** Center of the logical frame. */
    private static final double CENTER_Y = Game.HEIGHT / 2.0;
    /** Half of the court length. */
    private static final double HALF_LENGTH = Tuning.LENGTH / 2.0;
    /** Half of the court width. */
    private static final double HALF_WIDTH = Tuning.WIDTH / 2.0;

    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Current view. */
    private View view = View.HORIZONTAL;

    /**
     * Creates the court in the horizontal view.
     *
     * @param commands The render commands of the frame.
     */
    Court(CommandBuffer commands)
    {
        this.commands = commands;
    }

    /**
     * Sets the view.
     *
     * @param view The view.
     */
    void setView(View view)
    {
        this.view = view;
    }

    /**
     * Returns the view.
     *
     * @return The view.
     */
    View getView()
    {
        return view;
    }

    /**
     * Converts a court position to a horizontal frame position.
     *
     * @param x The position along the court.
     * @param y The position across the court.
     * @return The horizontal position in logical-frame pixels.
     */
    double toFrameX(double x, double y)
    {
        final double frameX;
        if (view == View.HORIZONTAL)
        {
            frameX = CENTER_X + x - HALF_LENGTH;
        }
        else
        {
            frameX = CENTER_X + y - HALF_WIDTH;
        }
        return frameX;
    }

    /**
     * Converts a court position to a vertical frame position.
     *
     * @param x The position along the court.
     * @param y The position across the court.
     * @return The vertical position in logical-frame pixels.
     */
    double toFrameY(double x, double y)
    {
        final double frameY;
        if (view == View.HORIZONTAL)
        {
            frameY = CENTER_Y + y - HALF_WIDTH;
        }
        else
        {
            frameY = CENTER_Y + HALF_LENGTH - x;
        }
        return frameY;
    }

    /**
     * Converts a frame position, such as the mouse pointer, to a position across the court.
     *
     * @param frameX The horizontal position in logical-frame pixels.
     * @param frameY The vertical position in logical-frame pixels.
     * @return The position across the court, on the axis the paddles move along.
     */
    double toCourtY(double frameX, double frameY)
    {
        final double y;
        if (view == View.HORIZONTAL)
        {
            y = frameY - CENTER_Y + HALF_WIDTH;
        }
        else
        {
            y = frameX - CENTER_X + HALF_WIDTH;
        }
        return y;
    }

    /**
     * Draws an image of the horizontal view centered on a court position, turned for the view.
     *
     * @param image The image.
     * @param x The position along the court.
     * @param y The position across the court.
     * @param stretch The scale across the court, {@code 1} for none.
     * @param color The tint, packed {@code 0xAARRGGBB}.
     * @param layer The layer.
     */
    void draw(Image image, double x, double y, double stretch, int color, int layer)
    {
        final int width = image.getWidth();
        final int height = image.getHeight();
        commands.add(image.getTexture(), 0, 0, width, height)
                .pivot((float) (width / 2.0), (float) (height / 2.0))
                .position((float) toFrameX(x, y), (float) toFrameY(x, y))
                .scale(1.0F, (float) stretch)
                .rotation(view == View.HORIZONTAL ? 0.0F : QUARTER_TURN)
                .tint(color)
                .layer(layer);
    }
}
