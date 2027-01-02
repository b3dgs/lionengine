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
package com.b3dgs.lionengine.showcase.demos.colonnade;

import com.b3dgs.lionengine.showcase.demos.DemoControls;

/**
 * What the player asks of the walk at a step: the keys or the gamepad, and the mouse button or the finger held on the
 * frame, whose distance from where it was put steers and changes the speed, as a stick would (ADR-0637).
 */
final class Steering
{
    /** Distance from which the pointer held asks something, in pixels. */
    static final double DEAD_ZONE = 6.0;
    /** Distance at which it asks the most, in pixels. */
    static final double REACH = 70.0;

    /**
     * Turns a distance into what it asks.
     *
     * @param distance The distance from where the pointer was put, in pixels.
     * @return The part of the most, from {@code -1} to {@code 1}.
     */
    private static double reach(double distance)
    {
        final double beyond = Math.max(0.0, Math.abs(distance) - DEAD_ZONE);
        return Math.copySign(Math.min(1.0, beyond / (REACH - DEAD_ZONE)), distance);
    }

    /** What the player does. */
    private final DemoControls controls;
    /** Where the pointer was put, in pixels. */
    private double startX;
    /** Where the pointer was put, in pixels. */
    private double startY;

    /**
     * Creates the steering.
     *
     * @param controls What the player does.
     */
    Steering(DemoControls controls)
    {
        super();

        this.controls = controls;
    }

    /**
     * Notes where the pointer is put; called once per step, after the input has advanced.
     */
    void update()
    {
        if (controls.wasPointed())
        {
            startX = controls.getPointerX();
            startY = controls.getPointerY();
        }
    }

    /**
     * Returns the move asked across the walk.
     *
     * @return The move, from {@code -1} to the left to {@code 1} to the right.
     */
    double getSteer()
    {
        return ask(controls.getMoveX(), controls.getPointerX() - startX);
    }

    /**
     * Returns the change of speed asked.
     *
     * @return The change, from {@code -1} slower to {@code 1} faster.
     */
    double getThrottle()
    {
        return ask(controls.getMoveY(), startY - controls.getPointerY());
    }

    /**
     * Adds what the pointer asks to the rest.
     *
     * @param keys What the keys and the gamepad ask.
     * @param distance The distance of the pointer from where it was put, in pixels.
     * @return What is asked, from {@code -1} to {@code 1}.
     */
    private double ask(double keys, double distance)
    {
        final double held = controls.isPointing() ? reach(distance) : 0.0;
        return Math.clamp(keys + held, -1.0, 1.0);
    }
}
