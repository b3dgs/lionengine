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
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * The narrow phase of the dynamic bodies with the tiles (REQ-DYN-003, REQ-DYN-007, ADR-0227, ADR-0591).
 *
 * <p>
 * The tiles overlapping the grown box of a body are met whatever its layer and mask, in the order of
 * {@link TileBuffer}. A solid tile is a static box and a slope the polygon under its surface. A platform and a cell
 * solid on some of its sides are one-way: a contact begins only on a solid side the whole body was beyond at the start
 * of the step, and lasts while its normal leads out of a solid side.
 * </p>
 */
final class TilePhase
{
    /** The tiles of a body. */
    private final TileBuffer tiles = new TileBuffer();
    /** The one-way sides. */
    private final OneWaySides sides = new OneWaySides(tiles);
    /** The edges the slopes hide. */
    private final TileSeams seams = new TileSeams(tiles);
    /** The collider of the parts. */
    private final PartCollider collider = new PartCollider();
    /** The grown bounding box of a body. */
    private final Box bounds = new Box();

    /**
     * Creates the phase.
     */
    TilePhase()
    {
        super();
    }

    /**
     * Finds the contacts of a dynamic body with the tiles.
     *
     * @param bodies The bodies.
     * @param i The body index.
     * @param query The tiles.
     * @param settings The settings.
     * @param previous The contacts of the previous step.
     * @param out The contacts.
     * @param step The step, in seconds.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    void find(Bodies bodies,
              int i,
              ShapeQuery query,
              DynamicsSettings settings,
              PreviousContacts previous,
              ContactSet out,
              double step)
    {
        final BodyShape shape = bodies.traits[i].geometry;
        final double slop = settings.getSlop();
        PartCollider.toBounds(shape, slop, bounds);
        final double turn = Math.abs(bodies.spin[i]) * shape.getReach() * step;
        sides.begin(shape, bodies.velocityX[i] * step, bodies.velocityY[i] * step, 2.0 * slop + turn);
        final int count = tiles.query(query, bounds);
        for (int t = 0; t < count; t++)
        {
            for (int part = 0; part < shape.getPartCount(); part++)
            {
                if (isNear(shape, part, t, slop))
                {
                    findPart(bodies, i, t, part, settings, previous, out);
                }
            }
        }
    }

    /**
     * Adds the contact of a part of a body with a tile, if the tile holds the body by it.
     *
     * @param bodies The bodies.
     * @param i The body index.
     * @param t The rank of the tile.
     * @param part The part of the body.
     * @param settings The settings.
     * @param previous The contacts of the previous step.
     * @param out The contacts.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private void findPart(Bodies bodies,
                          int i,
                          int t,
                          int part,
                          DynamicsSettings settings,
                          PreviousContacts previous,
                          ContactSet out)
    {
        final double slop = settings.getSlop();
        final double x = tiles.getX(t);
        final double shift = previous.find(bodies.ids[i], 0L, x, tiles.getY(t), part, tiles.getKind(t), slop);
        final ConvexShape tile = tiles.place(t, previous.getShiftX(), previous.getShiftY());
        if (tile != null
            && collider.collide(bodies.traits[i].geometry, part, tile)
            && isMet(t, shift > 0.0)
            && !seams.isHidden(t, tile, collider.getManifold(), slop))
        {
            add(bodies, i, t, part, settings, out, shift);
        }
    }

    /**
     * Adds the contact of the parts tested last.
     *
     * @param bodies The bodies.
     * @param i The body index.
     * @param t The rank of the tile.
     * @param part The part of the body.
     * @param settings The settings.
     * @param out The contacts.
     * @param shift The displacement of the tile for the manifold.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private void add(Bodies bodies, int i, int t, int part, DynamicsSettings settings, ContactSet out, double shift)
    {
        final RigidBody body = bodies.traits[i];
        final ContactManifold manifold = collider.getManifold();
        final int c = out.add(bodies, i, ContactSet.TILE, tiles.getX(t), tiles.getY(t), manifold, shift);
        out.parts[2 * c] = part;
        out.parts[2 * c + 1] = tiles.getKind(t);
        out.friction[c] = Math.sqrt(body.getFriction() * settings.getTileFriction());
        out.restitution[c] = Math.max(body.getRestitution(), settings.getTileRestitution());
        out.state[c] = body.isTrigger() ? ContactSet.TRIGGER : ContactSet.SOLVED;
    }

    /**
     * Tells whether a part is close enough to a tile to be tested.
     *
     * @param shape The shape of the body.
     * @param part The part.
     * @param t The rank of the tile.
     * @param slop The slop, in meters.
     * @return {@code true} if the part may meet the tile, moved by the slop.
     */
    private boolean isNear(BodyShape shape, int part, int t, double slop)
    {
        final double halfWidth = tiles.getWidth(t) / 2.0 + 2.0 * slop;
        final double halfHeight = tiles.getHeight(t) / 2.0 + 2.0 * slop;
        return PartCollider.isNear(shape,
                                   part,
                                   tiles.getX(t) - halfWidth,
                                   tiles.getY(t) - halfHeight,
                                   tiles.getX(t) + halfWidth,
                                   tiles.getY(t) + halfHeight);
    }

    /**
     * Tells whether a tile holds the body, from the last manifold.
     *
     * @param t The rank of the tile.
     * @param lasting {@code true} for a contact of the previous step.
     * @return {@code true} if it does.
     */
    private boolean isMet(int t, boolean lasting)
    {
        final ContactManifold manifold = collider.getManifold();
        return sides.isMet(t, -manifold.getNormalX(), -manifold.getNormalY(), lasting);
    }
}
