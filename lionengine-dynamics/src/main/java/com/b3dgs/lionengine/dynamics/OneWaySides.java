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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.physics.TileSides;

/**
 * Tells whether a body meets the one-way platforms and the sided cells of the tiles (REQ-DYN-007, ADR-0591).
 *
 * <p>
 * A body meets such a tile by one of its solid sides only: the contact pushes the body out of that side, and either
 * lasts since the previous step or finds the whole body beyond that side before its move, within a margin. A body that
 * comes from another side, or that was already inside, crosses the tile.
 * </p>
 */
final class OneWaySides
{
    /** The tiles. */
    private final TileBuffer tiles;
    /** The left of the body before its move, plus the margin, in meters. */
    private double left;
    /** The right of the body before its move, less the margin, in meters. */
    private double right;
    /** The bottom of the body before its move, plus the margin, in meters. */
    private double bottom;
    /** The top of the body before its move, less the margin, in meters. */
    private double top;

    /**
     * Creates the test.
     *
     * @param tiles The tiles.
     */
    OneWaySides(TileBuffer tiles)
    {
        super();
        this.tiles = tiles;
    }

    /**
     * Sets the body.
     *
     * @param shape The shape of the body, placed.
     * @param moveX The horizontal move that led to this place, in meters.
     * @param moveY The vertical move that led to this place, in meters.
     * @param margin The margin, in meters.
     */
    void begin(BodyShape shape, double moveX, double moveY, double margin)
    {
        left = shape.getMinX() + Math.max(0.0, -moveX) + margin;
        right = shape.getMaxX() - Math.max(0.0, moveX) - margin;
        bottom = shape.getMinY() + Math.max(0.0, -moveY) + margin;
        top = shape.getMaxY() - Math.max(0.0, moveY) - margin;
    }

    /**
     * Tells whether the body meets a tile.
     *
     * @param rank The rank of the tile.
     * @param outX The horizontal component of the normal from the tile toward the body.
     * @param outY The vertical component of this normal.
     * @param lasting {@code true} for a contact of the previous step.
     * @return {@code true} if the tile holds the body.
     */
    boolean isMet(int rank, double outX, double outY, boolean lasting)
    {
        final int kind = tiles.getKind(rank);
        boolean met = kind == TileBuffer.SOLID || kind == TileBuffer.SLOPE;
        if (!met)
        {
            final int horizontal = outX > 0.0 ? TileSides.RIGHT : TileSides.LEFT;
            final int vertical = outY > 0.0 ? TileSides.TOP : TileSides.BOTTOM;
            met = Math.abs(outX) > 0.0 && isHeld(rank, horizontal, lasting)
                  || Math.abs(outY) > 0.0 && isHeld(rank, vertical, lasting);
        }
        return met;
    }

    /**
     * Tells whether a side holds the body.
     *
     * @param rank The rank of the tile.
     * @param side The side.
     * @param lasting {@code true} for a contact of the previous step.
     * @return {@code true} if the side is solid and the body comes from it.
     */
    private boolean isHeld(int rank, int side, boolean lasting)
    {
        return (tiles.getSides(rank) & side) != 0 && (lasting || isBeyond(rank, side));
    }

    /**
     * Tells whether the whole body was beyond a side before its move.
     *
     * @param rank The rank of the tile.
     * @param side The side.
     * @return {@code true} if it was.
     */
    private boolean isBeyond(int rank, int side)
    {
        final double halfWidth = tiles.getWidth(rank) / 2.0;
        final double halfHeight = tiles.getHeight(rank) / 2.0;
        return switch (side)
        {
            case TileSides.RIGHT -> left >= tiles.getX(rank) + halfWidth;
            case TileSides.LEFT -> right <= tiles.getX(rank) - halfWidth;
            case TileSides.TOP -> bottom >= tiles.getY(rank) + halfHeight;
            default -> top <= tiles.getY(rank) - halfHeight;
        };
    }
}
