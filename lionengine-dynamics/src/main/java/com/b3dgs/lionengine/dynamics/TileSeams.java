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

import com.b3dgs.lionengine.physics.ContactManifold;
import com.b3dgs.lionengine.physics.ConvexShape;

/**
 * Finds the contacts with an edge that the slopes hide: the side of a slope against the next tile, or the side of a
 * solid tile where a slope ends (REQ-DYN-007, ADR-0591).
 *
 * <p>
 * A surface made of slopes and solid tiles is one surface for a body: nothing sticks out where two tiles meet. But the
 * least way out of a tile, just after its edge, is back over this edge. Such a contact would stop a body that slides
 * along the surface, so it is left out, and the next step finds the surface of the tile. A contact is hidden when its
 * normal leans, from the normal of the surface of its tile, toward an edge behind which another tile fills the point of
 * contact, and leans more than the surface of this other tile does. Two solid tiles are not concerned.
 * </p>
 */
final class TileSeams
{
    /** The largest lean of a normal that still is the surface, a sine. */
    private static final double LEAN = 0.2;
    /** The distance looked at behind an edge, in slops. */
    private static final double BEHIND = 0.25;
    /** The distance looked at under the point of contact, in slops. */
    private static final double UNDER = 2.0;

    /** The tiles. */
    private final TileBuffer tiles;

    /**
     * Creates the test.
     *
     * @param tiles The tiles.
     */
    TileSeams(TileBuffer tiles)
    {
        super();
        this.tiles = tiles;
    }

    /**
     * Tells whether a contact is with a hidden edge.
     *
     * @param rank The rank of the tile.
     * @param tile The shape of the tile, placed.
     * @param manifold The contact, its normal from the body toward the tile.
     * @param slop The slop, in meters.
     * @return {@code true} for a contact to leave out.
     */
    boolean isHidden(int rank, ConvexShape tile, ContactManifold manifold, double slop)
    {
        final double lean = getLean(tiles.getSurfaceX(rank), manifold);
        if (!tiles.hasSlopes() || tiles.isOneWay(rank) || Math.abs(lean) <= LEAN)
        {
            return false;
        }
        final double x = lean > 0.0 ? tile.getMinX() - BEHIND * slop : tile.getMaxX() + BEHIND * slop;
        final int behind = tiles.findFilled(rank, x, getTop(manifold) - UNDER * slop);
        return behind != TileBuffer.NONE
               && isJoined(rank, behind)
               && Math.signum(lean) * getLean(tiles.getSurfaceX(behind), manifold) > LEAN
               && isEnclosed(rank, tile, manifold, slop);
    }

    /**
     * Returns the height of a contact.
     *
     * @param manifold The contact.
     * @return The vertical coordinate of its highest point, in meters.
     */
    private static double getTop(ContactManifold manifold)
    {
        double y = manifold.getPointY(0);
        for (int i = 1; i < manifold.getCount(); i++)
        {
            y = Math.max(y, manifold.getPointY(i));
        }
        return y;
    }

    /**
     * Tells whether one of two tiles is a slope.
     *
     * @param rank The rank of the first tile.
     * @param behind The rank of the second tile.
     * @return {@code true} if one is.
     */
    private boolean isJoined(int rank, int behind)
    {
        return tiles.getKind(rank) == TileBuffer.SLOPE || tiles.getKind(behind) == TileBuffer.SLOPE;
    }

    /**
     * Returns how far the normal of a contact leans from a surface.
     *
     * @param surfaceX The horizontal component of the normal of the surface, that goes up.
     * @param manifold The contact, its normal from the body toward the tile.
     * @return The sine of the angle, positive to the left, {@code 1} or {@code -1} past a right angle.
     */
    private static double getLean(double surfaceX, ContactManifold manifold)
    {
        final double surfaceY = Math.sqrt(1.0 - surfaceX * surfaceX);
        final double outX = -manifold.getNormalX();
        final double outY = -manifold.getNormalY();
        final double sine = surfaceX * outY - surfaceY * outX;
        return surfaceX * outX + surfaceY * outY < 0.0 ? Math.copySign(1.0, sine) : sine;
    }

    /**
     * Tells whether nothing shows of the corner of a contact: its normal does not go down, or another tile is under the
     * point of contact.
     *
     * @param rank The rank of the tile.
     * @param tile The shape of the tile, placed.
     * @param manifold The contact.
     * @param slop The slop, in meters.
     * @return {@code true} if the bottom of the tile is not met.
     */
    private boolean isEnclosed(int rank, ConvexShape tile, ContactManifold manifold, double slop)
    {
        final double inside = BEHIND * slop;
        final double x = Math.clamp(manifold.getPointX(0), tile.getMinX() + inside, tile.getMaxX() - inside);
        return manifold.getNormalY() <= 0.0
               || tiles.findFilled(rank, x, tile.getMinY() - UNDER * slop) != TileBuffer.NONE;
    }
}
