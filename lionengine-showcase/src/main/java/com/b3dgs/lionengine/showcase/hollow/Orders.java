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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * What the player asks of the soldier in a step: where to walk, whether to run, whether to swing and at what, whether
 * to raise the shield.
 *
 * @since 11.0.0
 */
public final class Orders
{
    /** Horizontal move asked, from {@code -1} (left) to {@code 1} (right). */
    private double moveX;
    /** Vertical move asked, from {@code -1} (down) to {@code 1} (up). */
    private double moveY;
    /** {@code true} to run. */
    private boolean run;
    /** {@code true} to swing. */
    private boolean swing;
    /** {@code true} to raise the shield. */
    private boolean guard;
    /** Horizontal coordinate of the place aimed at, in meters. */
    private double aimX;
    /** Vertical coordinate of the place aimed at, in meters. */
    private double aimY;

    /**
     * Creates orders asking nothing.
     */
    public Orders()
    {
        super();
    }

    /**
     * Sets the move asked.
     *
     * @param x The horizontal move, from {@code -1} (left) to {@code 1} (right).
     * @param y The vertical move, from {@code -1} (down) to {@code 1} (up).
     * @param running {@code true} to run.
     */
    public void move(double x, double y, boolean running)
    {
        moveX = x;
        moveY = y;
        run = running;
    }

    /**
     * Sets the swing asked.
     *
     * @param swinging {@code true} to swing.
     * @param x The horizontal coordinate of the place aimed at, in meters.
     * @param y The vertical coordinate of the place aimed at, in meters.
     */
    public void aim(boolean swinging, double x, double y)
    {
        swing = swinging;
        aimX = x;
        aimY = y;
    }

    /**
     * Sets whether the shield is to be raised, toward the place aimed at.
     *
     * @param raised {@code true} to raise the shield.
     */
    public void guard(boolean raised)
    {
        guard = raised;
    }

    /**
     * Asks nothing.
     */
    void clear()
    {
        move(0.0, 0.0, false);
        swing = false;
        guard = false;
    }

    /**
     * Returns the horizontal move asked.
     *
     * @return The move.
     */
    double getMoveX()
    {
        return moveX;
    }

    /**
     * Returns the vertical move asked.
     *
     * @return The move.
     */
    double getMoveY()
    {
        return moveY;
    }

    /**
     * Tells whether a run is asked.
     *
     * @return {@code true} to run.
     */
    boolean isRun()
    {
        return run;
    }

    /**
     * Tells whether a swing is asked.
     *
     * @return {@code true} to swing.
     */
    boolean isSwing()
    {
        return swing;
    }

    /**
     * Tells whether the shield is to be raised.
     *
     * @return {@code true} to raise it.
     */
    boolean isGuard()
    {
        return guard;
    }

    /**
     * Returns the horizontal coordinate of the place aimed at.
     *
     * @return The coordinate, in meters.
     */
    double getAimX()
    {
        return aimX;
    }

    /**
     * Returns the vertical coordinate of the place aimed at.
     *
     * @return The coordinate, in meters.
     */
    double getAimY()
    {
        return aimY;
    }
}
