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
package com.b3dgs.lionengine.showcase.reef;

/**
 * A direction of movement in the maze, in world coordinates: Y up. {@link #MOVES} lists the four moves in the order
 * that breaks ties: up, left, down, right.
 *
 * @since 11.0.0
 */
public enum Direction
{
    /** No movement. */
    NONE(0, 0),
    /** Toward a larger Y. */
    UP(0, 1),
    /** Toward a smaller X. */
    LEFT(-1, 0),
    /** Toward a smaller Y. */
    DOWN(0, -1),
    /** Toward a larger X. */
    RIGHT(1, 0);

    /** The four moves, in the order that breaks ties. */
    static final Direction[] MOVES =
    {
        UP, LEFT, DOWN, RIGHT
    };
    /** The number of moves. */
    public static final int COUNT = MOVES.length;

    /**
     * Returns a move by its rank, in the order that breaks ties: up, left, down, right.
     *
     * @param rank The rank, from {@code 0} to {@link #COUNT} excluded.
     * @return The direction.
     */
    public static Direction move(int rank)
    {
        return MOVES[rank];
    }

    /**
     * Returns the direction a move points to: its dominant axis, the vertical one if they are equal.
     *
     * @param dx The horizontal move, not {@code 0} together with the vertical one.
     * @param dy The vertical move, up when positive.
     * @return The direction, one of {@link #MOVES}.
     */
    public static Direction toward(double dx, double dy)
    {
        final Direction direction;
        if (Math.abs(dy) >= Math.abs(dx))
        {
            direction = dy > 0.0 ? UP : DOWN;
        }
        else
        {
            direction = dx < 0.0 ? LEFT : RIGHT;
        }
        return direction;
    }

    /** Horizontal step, in tiles. */
    private final int dx;
    /** Vertical step, in tiles. */
    private final int dy;

    /**
     * Creates a direction.
     *
     * @param dx The horizontal step, in tiles.
     * @param dy The vertical step, in tiles.
     */
    Direction(int dx, int dy)
    {
        this.dx = dx;
        this.dy = dy;
    }

    /**
     * Returns the horizontal step.
     *
     * @return The step, in tiles: {@code -1}, {@code 0} or {@code 1}.
     */
    int getDx()
    {
        return dx;
    }

    /**
     * Returns the vertical step.
     *
     * @return The step, in tiles: {@code -1}, {@code 0} or {@code 1}.
     */
    int getDy()
    {
        return dy;
    }

    /**
     * Returns the opposite direction.
     *
     * @return The opposite, {@link #NONE} for {@link #NONE}.
     */
    Direction opposite()
    {
        return switch (this)
        {
            case UP -> DOWN;
            case DOWN -> UP;
            case LEFT -> RIGHT;
            case RIGHT -> LEFT;
            case NONE -> NONE;
        };
    }
}
