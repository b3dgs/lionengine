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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.physics.Box;

/**
 * The bodies of another system that the push-out of a {@link CollisionSystem} sees as solid objects, such as the rigid
 * bodies of the optional module {@code dynamics} (REQ-DYN-005, ADR-0221, ADR-0257).
 *
 * <p>
 * Set on a system with {@link CollisionSystem#setSolidBodies(SolidBodies)}. At each step,
 * its push-out reads the bodies once, before carrying and pushing the movers, and adds each one to its solid objects as
 * an object of role {@link CollisionRole#SOLID} at its boxes: the movers whose layers and masks accept it are carried
 * and pushed by it when it moves, stand on it, are stopped by it and crushed against it (ADR-0210); its contacts and
 * crushes go to the {@link SolidContactListener}s with its ID. A body with an outline ({@link #getSolidOutline(int,
 * double[], double[])}) meets the movers by that outline, a turned crate by its tilted sides, not by its bounding box;
 * a body stops a mover only when it is, at the start of the step, on the side the mover moves toward, and leaves free a
 * mover that starts a step inside it by more than 1 cm (ADR-0307). A body is read at its index of the step, in {@code
 * [0, getSolidCount())}, valid until the next step of the system that provides the bodies. A body of several convex
 * shapes is given as several solids of the same object at consecutive indices, one per shape: a mover is carried by one
 * of them, and its contact with each is reported (ADR-0590). An object that is already a
 * solid, platform or pushable object of the collision system is not given again.
 * </p>
 *
 * <p>
 * A mover of role {@link CollisionRole#NONE}, not swept, that the X pass puts against a body tells the body, once per
 * step, with its velocity before the stop ({@link #push(int, long, double, double, double)}): the body decides whether
 * it gives way, the mover then keeping its velocity, or stops it, the mover then losing its velocity component into
 * the body, as against any solid object.
 * </p>
 *
 * <p>
 * Units: meters, seconds. Runtime thread only: the methods are called during the step of the collision system, and
 * must not allocate (REQ-RT-006) nor change the structure of the world.
 * </p>
 *
 * @since 11.0.0
 */
public interface SolidBodies
{
    /** The most corners of the outline of a body ({@link #getSolidOutline(int, double[], double[])}). */
    int MAX_CORNERS = 8;

    /**
     * Returns the number of bodies of the step.
     *
     * @return The number of bodies, positive or zero.
     */
    int getSolidCount();

    /**
     * Returns the object of a body.
     *
     * @param index The body index, in {@code [0, getSolidCount())}.
     * @return The object ID, alive; the same ID only for the shapes of one body, at consecutive indices.
     */
    long getSolidId(int index);

    /**
     * Returns the layer of a body, matched with the masks of the movers by the rule of {@link Collidable}: each mask
     * includes the other's layer (ADR-0082).
     *
     * @param index The body index, in {@code [0, getSolidCount())}.
     * @return The layer bits.
     */
    int getSolidLayer(int index);

    /**
     * Returns the mask of a body.
     *
     * @param index The body index, in {@code [0, getSolidCount())}.
     * @return The mask bits.
     */
    int getSolidMask(int index);

    /**
     * Writes the bounding boxes of a body at the start and at the end of the step.
     *
     * @param index The body index, in {@code [0, getSolidCount())}.
     * @param previous The box at the start of the step, written, in meters.
     * @param end The box at the end of the step, written, in meters.
     */
    void getSolidBoxes(int index, Box previous, Box end);

    /**
     * Writes the outline of a body at the start and at the end of the step: the corners of its convex shape turned
     * with the body, counterclockwise, in the same order at both times (ADR-0307). The movers collide with this outline
     * instead of the boxes of {@link #getSolidBoxes(int, Box, Box)}, which must hold it; a body without an outline (a
     * circle, whose box is its extent along both axes) collides by its boxes.
     *
     * @param index The body index, in {@code [0, getSolidCount())}.
     * @param previous The corners at the start of the step, written as {@code x0, y0, x1, y1, ...}, in meters, at least
     *            {@code 2 * MAX_CORNERS} long.
     * @param end The corners at the end of the step, written the same way.
     * @return The number of corners, in {@code [3, MAX_CORNERS]}, or {@code 0} for a body without an outline.
     */
    int getSolidOutline(int index, double[] previous, double[] end);

    /**
     * Tells a body that a mover walking into it on X was put against it.
     *
     * @param index The body index, in {@code [0, getSolidCount())}.
     * @param mover The mover, alive.
     * @param velocityX The horizontal velocity of the mover before the stop, in meters per second, its sign the side
     *            walked to.
     * @param pointX The horizontal coordinate of the contact, the side of the box of the body, in meters.
     * @param pointY The vertical coordinate of the contact, the middle of the overlap of the two boxes on Y, in meters.
     * @return {@code true} if the body gives way: the mover keeps its velocity; {@code false} to stop the mover.
     */
    boolean push(int index, long mover, double velocityX, double pointX, double pointY);
}
