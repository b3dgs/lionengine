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

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A drop of blood in the air. It turns along its speed, and a fast one is drawn as a streak. Its places are in meters,
 * Y up.
 */
final class Drop
{
    /** Speed from which a drop is drawn as a streak, in meters per second. */
    private static final double FAST = 2.4;
    /** Sizes of a drop in the sheet; the streaks of the same sizes follow, then the clots. */
    private static final int SIZES = 3;
    /** Acceleration to the ground, in meters per second squared. */
    private static final double GRAVITY = 13.0;
    /** Degrees in a radian. */
    private static final double DEGREES = 180.0 / Math.PI;

    /** Cell. */
    private int frame;
    /** Place along the ground. */
    private double x;
    /** Height. */
    private double y;
    /** Place before the last step. */
    private double previousX;
    /** Height before the last step. */
    private double previousY;
    /** Speed along the ground, in meters per second. */
    private double speedX;
    /** Speed up. */
    private double speedY;
    /** Height of the ground it falls on, nearer or farther than the soldiers. */
    private double ground;
    /** {@code true} while it flies. */
    private boolean flying;

    /**
     * Creates a drop that does not fly.
     */
    Drop()
    {
        super();
    }

    /**
     * Starts another drop.
     *
     * @param newFrame Its cell.
     * @param newX The place along the ground.
     * @param newY The height.
     * @param newGround The height of the ground it falls on.
     */
    void start(int newFrame, double newX, double newY, double newGround)
    {
        frame = newFrame;
        x = newX;
        y = newY;
        previousX = newX;
        previousY = newY;
        ground = newGround;
        flying = true;
    }

    /**
     * Throws the drop.
     *
     * @param newSpeedX The speed along the ground, in meters per second.
     * @param newSpeedY The speed up.
     */
    void launch(double newSpeedX, double newSpeedY)
    {
        speedX = newSpeedX;
        speedY = newSpeedY;
    }

    /**
     * Removes the drop.
     */
    void stop()
    {
        flying = false;
    }

    /**
     * Advances the drop.
     *
     * @param step The step, in seconds.
     * @return {@code true} if it fell on its ground in this step.
     */
    boolean update(double step)
    {
        previousX = x;
        previousY = y;
        speedY -= GRAVITY * step;
        x += speedX * step;
        y += speedY * step;
        final boolean landed = y <= ground && speedY < 0.0;
        flying = !landed;
        return landed;
    }

    /**
     * Tells whether the drop flies.
     *
     * @return {@code false} once it is on the ground.
     */
    boolean isFlying()
    {
        return flying;
    }

    /**
     * Tells whether the drop is a clot.
     *
     * @return {@code true} for a clot, which leaves the largest spot.
     */
    boolean isClot()
    {
        return frame >= SIZES * 2;
    }

    /**
     * Returns the place along the ground.
     *
     * @return The place, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the height of the ground the drop falls on.
     *
     * @return The height, in meters.
     */
    double getGround()
    {
        return ground;
    }

    /**
     * Returns the cell shown.
     *
     * @return The cell: a streak for a drop that flies fast.
     */
    int getFrame()
    {
        final boolean fast = speedX * speedX + speedY * speedY > FAST * FAST;
        return fast && !isClot() ? frame + SIZES : frame;
    }

    /**
     * Draws the drop.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param sheet The sheet of the blood.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, SpriteSheet sheet, double alpha, int layer)
    {
        final double shownX = Posture.mix(previousX, x, alpha);
        final double shownY = Posture.mix(previousY, y, alpha);
        view.stamp(commands, sheet, getFrame(), sheet.getImage(), shownX, shownY)
            .rotation((float) (Math.atan2(speedY, speedX) * DEGREES))
            .layer(layer);
    }
}
