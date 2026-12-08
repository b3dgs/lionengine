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
package com.b3dgs.lionengine.showcase.bog;

/**
 * The eight sides a unit faces, counter-clockwise from the right (ADR-0016). Five are drawn (down, down-side, side,
 * up-side, up); the three that face left are the drawn ones mirrored.
 */
enum Facing
{
    /** To the right. */
    RIGHT,
    /** Up and to the right. */
    UP_RIGHT,
    /** Up. */
    UP,
    /** Up and to the left. */
    UP_LEFT,
    /** To the left. */
    LEFT,
    /** Down and to the left. */
    DOWN_LEFT,
    /** Down. */
    DOWN,
    /** Down and to the right. */
    DOWN_RIGHT;

    /** The facings, in order. */
    private static final Facing[] VALUES = values();
    /** Degrees of a half circle. */
    private static final double HALF_TURN = 180.0;
    /** Degrees of one eighth of a turn. */
    private static final double SECTOR = 45.0;
    /** Number of facings. */
    private static final int COUNT = 8;
    /** Number of sides drawn. */
    static final int DRAWN = 5;
    /** End of the name of the animations seen from the side. */
    private static final String SIDE = "side";
    /** End of the name of the animations seen from below and the side. */
    private static final String DOWN_SIDE = "downside";
    /** End of the name of the animations seen from above and the side. */
    private static final String UP_SIDE = "upside";

    /**
     * Returns the facing of a direction.
     *
     * @param x The horizontal component.
     * @param y The vertical component, Y up.
     * @return The facing nearest the direction.
     */
    static Facing of(double x, double y)
    {
        final double degrees = Math.toDegrees(Math.atan2(y, x));
        final int sector = (int) Math.round((degrees + 2.0 * HALF_TURN) / SECTOR);
        return VALUES[Math.floorMod(sector, COUNT)];
    }

    /**
     * Returns the end of the name of its animations.
     *
     * @return {@code down}, {@code downside}, {@code side}, {@code upside} or {@code up}.
     */
    String getDrawn()
    {
        return switch (this)
        {
            case RIGHT, LEFT -> SIDE;
            case UP_RIGHT, UP_LEFT -> UP_SIDE;
            case UP -> "up";
            case DOWN -> "down";
            default -> DOWN_SIDE;
        };
    }

    /**
     * Returns the rank of its drawn side among the five drawn: down, down-side, side, up-side, up.
     *
     * @return The rank, from {@code 0} (down) to {@code 4} (up).
     */
    int getView()
    {
        return switch (this)
        {
            case DOWN -> 0;
            case DOWN_LEFT, DOWN_RIGHT -> 1;
            case LEFT, RIGHT -> 2;
            case UP_LEFT, UP_RIGHT -> DRAWN - 2;
            default -> DRAWN - 1;
        };
    }

    /**
     * Tells whether the facing is drawn mirrored.
     *
     * @return {@code true} for the three facings to the left.
     */
    boolean isMirrored()
    {
        return this == UP_LEFT || this == LEFT || this == DOWN_LEFT;
    }
}
