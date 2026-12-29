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

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ContactManifold;
import com.b3dgs.lionengine.physics.ConvexShape;

/**
 * The contact of one part of a body with a part of another body or with a tile (REQ-DYN-003, REQ-DYN-006, ADR-0227,
 * ADR-0590).
 */
final class PartCollider
{
    /** The manifold of the parts tested last. */
    private final ContactManifold manifold = new ContactManifold();

    /**
     * Creates the collider.
     */
    PartCollider()
    {
        super();
    }

    /**
     * Returns the manifold of the parts tested last.
     *
     * @return The manifold, the first part {@code A}.
     */
    ContactManifold getManifold()
    {
        return manifold;
    }

    /**
     * Tells whether the bounds of a part are close enough to an area to be tested.
     *
     * @param shape The shape, placed.
     * @param part The part.
     * @param minX The left bound of the area.
     * @param minY The bottom bound of the area.
     * @param maxX The right bound of the area.
     * @param maxY The top bound of the area.
     * @return {@code true} if the bounds overlap or touch the area.
     */
    static boolean isNear(BodyShape shape, int part, double minX, double minY, double maxX, double maxY)
    {
        return shape.getMinX(part) <= maxX
               && shape.getMaxX(part) >= minX
               && shape.getMinY(part) <= maxY
               && shape.getMaxY(part) >= minY;
    }

    /**
     * Fills the manifold of two parts.
     *
     * @param a The shape of the body {@code A}, placed.
     * @param partA The part of {@code A}.
     * @param b The shape of the body {@code B}, placed.
     * @param partB The part of {@code B}.
     * @return {@code true} if they meet.
     */
    boolean collide(BodyShape a, int partA, BodyShape b, int partB)
    {
        final boolean meet;
        if (!b.isRound(partB))
        {
            meet = collide(a, partA, b.getHull(partB));
        }
        else if (a.isRound(partA))
        {
            meet = manifold.collide(a.getRound(partA), b.getRound(partB));
        }
        else
        {
            meet = manifold.collide(a.getHull(partA), b.getRound(partB));
        }
        return meet;
    }

    /**
     * Fills the manifold of a part and a tile.
     *
     * @param a The shape of the body, placed.
     * @param partA The part.
     * @param tile The shape of the tile.
     * @return {@code true} if they meet.
     */
    boolean collide(BodyShape a, int partA, ConvexShape tile)
    {
        return a.isRound(partA) ? manifold.collide(a.getRound(partA), tile)
                                : manifold.collide(a.getHull(partA), tile);
    }

    /**
     * Writes the bounding box of a shape, grown on each side.
     *
     * @param shape The shape, placed.
     * @param margin The growth on each side, in meters.
     * @param bounds The box, written.
     */
    static void toBounds(BodyShape shape, double margin, Box bounds)
    {
        final double minX = shape.getMinX();
        final double minY = shape.getMinY();
        final double maxX = shape.getMaxX();
        final double maxY = shape.getMaxY();
        bounds.set((minX + maxX) / 2.0, (minY + maxY) / 2.0, maxX - minX + margin * 2.0, maxY - minY + margin * 2.0);
    }
}
