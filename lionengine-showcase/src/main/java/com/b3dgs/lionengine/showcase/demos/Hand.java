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
package com.b3dgs.lionengine.showcase.demos;

/**
 * The place the player points at, moved by the pointer or by the directions, and the time since the player last did.
 *
 * @since 11.0.0
 */
public final class Hand
{
    /** Seconds without a move of the player before a demo plays alone. */
    private static final double WAIT = 3.0;
    /** Speed with the directions, in pixels per second. */
    private static final double SPEED = 220.0;

    /** Horizontal place, in pixels of the frame. */
    private double x;
    /** Vertical place, in pixels of the frame, down. */
    private double y;
    /** Seconds since the last move of the player. */
    private double idle = WAIT;

    /**
     * Creates a place.
     *
     * @param x The first horizontal place, in pixels of the frame.
     * @param y The first vertical place, in pixels of the frame, down.
     */
    public Hand(double x, double y)
    {
        super();

        this.x = x;
        this.y = y;
    }

    /**
     * Moves the place where the player asks, inside the view.
     *
     * @param controls What the player does.
     * @param seconds The time of the step, in seconds.
     */
    public void update(DemoControls controls, double seconds)
    {
        final boolean asked = controls.isPointing() || controls.isMoving();
        idle = asked ? 0.0 : Math.min(WAIT, idle + seconds);
        if (controls.isPointing())
        {
            x = controls.getPointerX();
            y = controls.getPointerY();
        }
        x = Math.clamp(x + controls.getMoveX() * SPEED * seconds, 0.0, DemoKit.WIDTH - 1.0);
        y = Math.clamp(y - controls.getMoveY() * SPEED * seconds, DemoKit.TOP, DemoKit.BOTTOM - 1.0);
    }

    /**
     * Returns whether the player has let go for a while.
     *
     * @return {@code true} if a demo may play alone.
     */
    public boolean isIdle()
    {
        return idle >= WAIT;
    }

    /**
     * Keeps the demo from playing alone for a while.
     */
    public void hold()
    {
        idle = 0.0;
    }

    /**
     * Moves the place without the player.
     *
     * @param newX The horizontal place, in pixels of the frame.
     * @param newY The vertical place, in pixels of the frame, down.
     */
    public void place(double newX, double newY)
    {
        x = newX;
        y = newY;
    }

    /**
     * Returns the horizontal place.
     *
     * @return The place, in pixels of the frame.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical place.
     *
     * @return The place, in pixels of the frame, down.
     */
    public double getY()
    {
        return y;
    }
}
