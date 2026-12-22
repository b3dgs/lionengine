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
 * The object {@link TilePushOut} resolves: its traits, its place in the query, and where its move of the step starts
 * from (REQ-STD-010, REQ-STD-018, ADR-0463). One instance, set again for each mover.
 *
 * <p>
 * The move is measured from a reference: the previous X, and the previous Y plus the vertical displacement of the
 * object that carried the mover during the step, if any. Positions in meters, Y up.
 * </p>
 */
final class Mover
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The position in the push-out query. */
    private int position;
    /** The object. */
    private long id;
    /** The position trait. */
    private Transformable transformable;
    /** The shape. */
    private Collidable collidable;
    /** The velocity. */
    private Movable movable;
    /** The vertical reference, in meters. */
    private double referenceY;
    /** {@code true} if grounded at the previous step, or by the sweep of this one. */
    private boolean grounded;
    /** The steepness of the slope stood on at the reference, {@code 0} for none. */
    private double steepness;

    /**
     * Creates the context, without mover.
     */
    Mover()
    {
        super();
    }

    /**
     * Sets the mover, not grounded.
     *
     * @param position Its position in the push-out query.
     * @param id The object.
     * @param transformable Its position.
     * @param collidable Its shape.
     * @param movable Its velocity.
     */
    void set(int position, long id, Transformable transformable, Collidable collidable, Movable movable)
    {
        this.position = position;
        this.id = id;
        this.transformable = transformable;
        this.collidable = collidable;
        this.movable = movable;
        grounded = false;
        steepness = 0.0;
        referenceY = transformable.getPreviousY();
    }

    /**
     * Moves the vertical reference by the displacement of the object that carried the mover.
     *
     * @param carriedY The displacement, in meters.
     */
    void setCarriedY(double carriedY)
    {
        referenceY = transformable.getPreviousY() + carriedY;
    }

    /**
     * Sets whether the mover was grounded at the previous step, or is by the sweep of this one.
     *
     * @param grounded {@code true} if grounded.
     */
    void setGrounded(boolean grounded)
    {
        this.grounded = grounded;
    }

    /**
     * Sets the steepness of the slope the point of the mover, the middle of the bottom of its box, stood on at its
     * reference, grounded at the previous step.
     *
     * @param steepness The steepness, {@code 1} or more.
     */
    void setSteepness(double steepness)
    {
        this.steepness = steepness;
    }

    /**
     * Puts the box of the mover against a bound on the axis of a side, touching it without overlapping it, and sets its
     * velocity component into it to {@code 0}.
     *
     * @param side The side of the mover stopped.
     * @param limit The bound, in meters.
     */
    void stop(MoverSide side, double limit)
    {
        final double x = transformable.getX();
        final double y = transformable.getY();
        final double placed = place(side, limit);
        if (isVertical(side))
        {
            transformable.setPosition(x, placed);
        }
        else
        {
            transformable.setPosition(placed, y);
        }
        TileSweep.stop(movable, side);
    }

    /**
     * Returns the position on the axis of a side putting the box of the mover against a bound.
     *
     * @param side The side of the mover stopped.
     * @param limit The bound, in meters.
     * @return The position, the box touching the bound without going beyond it.
     */
    double place(MoverSide side, double limit)
    {
        final boolean vertical = isVertical(side);
        final double offset = vertical ? collidable.getOffsetY() : collidable.getOffsetX();
        final double half = (vertical ? collidable.getHeight() : collidable.getWidth()) * HALF;
        return switch (side)
        {
            case FLOOR, LEFT -> TilePushOut.above(limit, offset, half);
            case CEILING, RIGHT -> TilePushOut.below(limit, offset, half);
        };
    }

    /**
     * Tells whether a side stops a move on Y.
     *
     * @param side The side.
     * @return {@code true} for a floor or a ceiling.
     */
    static boolean isVertical(MoverSide side)
    {
        return side == MoverSide.FLOOR || side == MoverSide.CEILING;
    }

    /**
     * Writes the box of the mover at its current position.
     *
     * @param box The box written.
     */
    void toBox(Box box)
    {
        collidable.toBox(transformable, box);
    }

    /**
     * Returns the position in the push-out query.
     *
     * @return The query position.
     */
    int getPosition()
    {
        return position;
    }

    /**
     * Returns the object.
     *
     * @return The object ID.
     */
    long getId()
    {
        return id;
    }

    /**
     * Returns the position trait.
     *
     * @return The position, moved by the push-out.
     */
    Transformable getTransformable()
    {
        return transformable;
    }

    /**
     * Returns the shape.
     *
     * @return The shape.
     */
    Collidable getCollidable()
    {
        return collidable;
    }

    /**
     * Returns the velocity.
     *
     * @return The velocity.
     */
    Movable getMovable()
    {
        return movable;
    }

    /**
     * Returns the vertical reference.
     *
     * @return The previous Y plus the displacement of the carrier, in meters.
     */
    double getReferenceY()
    {
        return referenceY;
    }

    /**
     * Returns the horizontal distance from the reference to the current position.
     *
     * @return The distance, in meters, positive or zero.
     */
    double getMoveX()
    {
        return Math.abs(transformable.getX() - transformable.getPreviousX());
    }

    /**
     * Returns the left of the box at the reference.
     *
     * @return The left, in meters.
     */
    double getStartMinX()
    {
        return transformable.getPreviousX() + collidable.getOffsetX() - collidable.getWidth() * HALF;
    }

    /**
     * Returns the right of the box at the reference.
     *
     * @return The right, in meters.
     */
    double getStartMaxX()
    {
        return transformable.getPreviousX() + collidable.getOffsetX() + collidable.getWidth() * HALF;
    }

    /**
     * Returns the bottom of the box at the reference.
     *
     * @return The bottom, in meters.
     */
    double getStartMinY()
    {
        return referenceY + collidable.getOffsetY() - collidable.getHeight() * HALF;
    }

    /**
     * Returns the top of the box at the reference.
     *
     * @return The top, in meters.
     */
    double getStartMaxY()
    {
        return referenceY + collidable.getOffsetY() + collidable.getHeight() * HALF;
    }

    /**
     * Tells whether the mover was grounded at the previous step, or is by the sweep of this one.
     *
     * @return {@code true} if grounded.
     */
    boolean isGrounded()
    {
        return grounded;
    }

    /**
     * Returns the steepness of the slope stood on at the reference.
     *
     * @return The steepness, {@code 0} if the mover stood on no slope.
     */
    double getSteepness()
    {
        return steepness;
    }

    /**
     * Returns how far under or over its box a mover that stood on a slope follows the ground: the steepness of that
     * slope times half the width of its box plus its horizontal move, plus {@value SlopePass#TOLERANCE} m.
     *
     * @return The distance, in meters, {@code 0} if the mover stood on no slope.
     */
    double getReach()
    {
        return steepness > 0.0 ? steepness * (collidable.getWidth() * HALF + getMoveX()) + SlopePass.TOLERANCE : 0.0;
    }
}
