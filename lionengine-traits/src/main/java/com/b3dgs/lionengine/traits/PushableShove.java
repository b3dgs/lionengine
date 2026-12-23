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

import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.physics.Box;

/**
 * The push of the pushables on X by a mover of role {@link CollisionRole#NONE} walking into them (REQ-STD-017,
 * ADR-0210, ADR-0220, ADR-0463), a part of {@link TilePushOut}.
 *
 * <p>
 * Each pushable, in ascending ID, is put against the side of the box of the mover, then pushed back out of the solid
 * shapes, the solid objects, the other pushables and the other movers it then overlaps, never behind its position (no
 * chain), and follows the slope under its point. Its velocity is left as is; its contacts with the shapes and the
 * objects are reported. Allocates nothing per step once its buffer fits.
 * </p>
 */
final class PushableShove
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The positions of the movers. */
    private final TraitReader<Transformable> transformables;
    /** The shapes of the movers. */
    private final TraitReader<Collidable> collidables;
    /** The solid and pushable objects. */
    private final SolidPass solidPass;
    /** The static shapes. */
    private final TilePass tiles;
    /** The slopes. */
    private final SlopePass slopes;
    /** The tile contact listeners. */
    private final TileListeners listeners;
    /** The box of the pushable at its target, then where it ends. */
    private final Box box = new Box();
    /** The rows of the pushable in which a shape or a mover stops it. */
    private final Box rows = new Box();
    /** The box of a mover that may stop the pushable. */
    private final Box blocker = new Box();
    /** The solid shapes the pushable overlaps. */
    private final FoundBoxes solids = new FoundBoxes();

    /**
     * Creates the push.
     *
     * @param transformables The positions of the movers, by query position.
     * @param collidables The shapes of the movers.
     * @param solidPass The solid and pushable objects of the push-out.
     * @param tiles The static shapes of the push-out.
     */
    PushableShove(TraitReader<Transformable> transformables,
                  TraitReader<Collidable> collidables,
                  SolidPass solidPass,
                  TilePass tiles)
    {
        this.transformables = transformables;
        this.collidables = collidables;
        this.solidPass = solidPass;
        this.tiles = tiles;
        slopes = tiles.getSlopes();
        listeners = tiles.getListeners();
    }

    /**
     * Pushes the pushables a mover walks into, among the objects last found by {@link SolidPass#findSolids(Box,
     * Box, Collidable, int, boolean)}, which are to be found again after it: the pushables moved.
     *
     * @param mover The mover, of role {@link CollisionRole#NONE}.
     * @param end The box of the mover at its end X and its vertical reference.
     * @param right {@code true} for a mover moving right, {@code false} left.
     * @return The first pushable that ended against the box of the mover, {@link SolidObjects#NONE} if none.
     */
    int push(Mover mover, Box end, boolean right)
    {
        final double edge = right ? end.getMaxX() : end.getMinX();
        final int count = solidPass.findShoved(mover.getStartMinX(), mover.getStartMaxX(), right);
        int touching = SolidObjects.NONE;
        for (int i = 0; i < count; i++)
        {
            final int entry = solidPass.getShoved(i);
            final double target = place(entry, edge, right);
            solids.find(tiles.getShapeQuery(), rows);
            if (push(entry, target, right, mover.getPosition()) && touching == SolidObjects.NONE)
            {
                touching = entry;
            }
        }
        return touching;
    }

    /**
     * Sets {@link #box} to the box of a pushable put against an edge, and {@link #rows} to its rows.
     *
     * @param entry The pushable.
     * @param edge The side of the box of the mover it is put against, in meters.
     * @param right {@code true} for a push right, {@code false} left.
     * @return The horizontal position of the pushable there, in meters.
     */
    private double place(int entry, double edge, boolean right)
    {
        final int position = solidPass.getPushablePosition(entry);
        final Collidable collidable = collidables.get(position);
        final double offset = collidable.getOffsetX();
        final double half = collidable.getWidth() * HALF;
        final double target = right ? TilePushOut.above(edge, offset, half) : TilePushOut.below(edge, offset, half);
        box.set(target + offset,
                transformables.get(position).getY() + collidable.getOffsetY(),
                collidable.getWidth(),
                collidable.getHeight());
        TilePushOut.toRows(box, rows);
        return target;
    }

    /**
     * Moves a pushable to its target, back out of what it overlaps there.
     *
     * @param entry The pushable, its box at its target in {@link #box}, the solid shapes there in {@link #solids}.
     * @param target The horizontal position where it touches the mover, in meters.
     * @param right {@code true} for a push right, {@code false} left.
     * @param pusher The query position of the mover pushing it.
     * @return {@code true} if it ended at its target.
     */
    private boolean push(int entry, double target, boolean right, int pusher)
    {
        final int position = solidPass.getPushablePosition(entry);
        final Transformable transformable = transformables.get(position);
        final Collidable collidable = collidables.get(position);
        final int objects = solidPass.findSolids(box, rows, collidable, position, true);
        final double movers = findBlockers(pusher, collidable, right);
        double placed = target;
        if (solids.getCount() + objects > 0 || Double.isFinite(movers))
        {
            final long id = solidPass.getId(entry);
            final double center = box.getY();
            final MoverSide side = right ? MoverSide.RIGHT : MoverSide.LEFT;
            final double limit = getLimit(movers, right);
            placed = back(transformable.getX(), target, limit, collidable, right);
            listeners.contact(id, side, listeners.find(solids, false, limit, center, Double.POSITIVE_INFINITY));
            solidPass.report(id, side, limit, center);
        }
        transformable.setPosition(placed, follow(transformable, collidable, placed));
        solidPass.update(position, transformable, collidable);
        return Double.compare(placed, target) == 0;
    }

    /**
     * Returns the bound that stops the pushable: the nearest side of the solid shapes and objects found and of the
     * movers.
     *
     * @param movers The bound of the movers, in meters.
     * @param right {@code true} for a push right, {@code false} left.
     * @return The bound, in meters.
     */
    private double getLimit(double movers, boolean right)
    {
        final FoundBoxes objects = solidPass.getSeen();
        final double limit;
        if (right)
        {
            limit = Math.min(Math.min(solids.lowest(false, Double.NEGATIVE_INFINITY),
                                      objects.lowest(false, Double.NEGATIVE_INFINITY)),
                             movers);
        }
        else
        {
            limit = Math.max(Math.max(solids.highest(false, Double.POSITIVE_INFINITY),
                                      objects.highest(false, Double.POSITIVE_INFINITY)),
                             movers);
        }
        return limit;
    }

    /**
     * Returns the horizontal position of a pushable put back against a bound, never behind its position.
     *
     * @param current The horizontal position of the pushable before the push, in meters.
     * @param target The horizontal position where it touches the mover, in meters.
     * @param limit The bound, in meters.
     * @param collidable The shape of the pushable.
     * @param right {@code true} for a push right, {@code false} left.
     * @return The horizontal position, in meters.
     */
    private static double back(double current, double target, double limit, Collidable collidable, boolean right)
    {
        final double offset = collidable.getOffsetX();
        final double half = collidable.getWidth() * HALF;
        final double placed;
        if (right)
        {
            placed = Math.clamp(TilePushOut.below(limit, offset, half), current, Math.max(current, target));
        }
        else
        {
            placed = Math.clamp(TilePushOut.above(limit, offset, half), Math.min(current, target), current);
        }
        return placed;
    }

    /**
     * Returns the vertical position of a pushed pushable that follows the slopes: put on the surface under its point at
     * its new X by the rules of {@link SlopePass#floor(Box, double, double, boolean, double)}, its current position as
     * its reference, grounded if its point stands on a slope there.
     *
     * @param transformable The position of the pushable, before the push.
     * @param collidable The shape of the pushable.
     * @param placed The horizontal position it is pushed to, in meters.
     * @return The vertical position, its current one if no slope meets it.
     */
    private double follow(Transformable transformable, Collidable collidable, double placed)
    {
        final double y = transformable.getY();
        double followed = y;
        if (slopes.isSet())
        {
            final double offsetY = collidable.getOffsetY();
            final double half = collidable.getHeight() * HALF;
            final double bottom = y + offsetY - half;
            final double width = collidable.getWidth();
            final boolean on = slopes.isOn(transformable.getX() + collidable.getOffsetX(), bottom, width);
            box.set(placed + collidable.getOffsetX(), y + offsetY, width, collidable.getHeight());
            final double move = Math.abs(placed - transformable.getX());
            final double surface = slopes.floor(box, bottom, move, on, slopes.getSteepness());
            if (surface > Double.NEGATIVE_INFINITY)
            {
                followed = TilePushOut.above(surface, offsetY, half);
            }
        }
        return followed;
    }

    /**
     * Returns the bound of the movers that stop the pushable, its rows at its target in {@link #rows}: the non-trigger
     * movers of role {@link CollisionRole#NONE} but the pusher, blocking it by the layers and masks, whose box overlaps
     * it (at its current position once resolved, else at its current X and its vertical reference).
     *
     * @param pusher The query position of the mover pushing it.
     * @param pushable The shape of the pushable.
     * @param right {@code true} for a push right, {@code false} left.
     * @return The lowest left side of these movers for a push right, the highest right side for a push left, an
     *         infinity of the direction of the push if none.
     */
    private double findBlockers(int pusher, Collidable pushable, boolean right)
    {
        double limit = right ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
        final MappedGrid movers = solidPass.getMoverGrid();
        final int count = movers.query(rows);
        for (int i = 0; i < count; i++)
        {
            final int position = movers.get(i);
            final Collidable other = collidables.get(position);
            if (position != pusher && isBlocker(pushable, other) && overlapsBlocker(position, other))
            {
                limit = right ? Math.min(limit, blocker.getMinX()) : Math.max(limit, blocker.getMaxX());
            }
        }
        return limit;
    }

    /**
     * Tells whether a mover stops a pushable.
     *
     * @param pushable The shape of the pushable.
     * @param other The shape of the mover.
     * @return {@code true} for a non-trigger mover of role {@link CollisionRole#NONE} whose layers and masks block the
     *         pushable, as for a solid object.
     */
    private static boolean isBlocker(Collidable pushable, Collidable other)
    {
        final boolean blocked = (pushable.getMask() & other.getLayer()) != 0;
        final boolean blocks = (other.getMask() & pushable.getLayer()) != 0;
        return blocked && blocks && !other.isTrigger() && other.getRole() == CollisionRole.NONE;
    }

    /**
     * Sets {@link #blocker} to the box of a mover and tells whether it overlaps {@link #rows}.
     *
     * @param position The query position of the mover.
     * @param collidable The shape of the mover.
     * @return {@code true} if its box at its current position once resolved, else at its current X and its vertical
     *         reference, overlaps the box.
     */
    private boolean overlapsBlocker(int position, Collidable collidable)
    {
        final Transformable transformable = transformables.get(position);
        if (solidPass.isResolved(position))
        {
            collidable.toBox(transformable, blocker);
        }
        else
        {
            blocker.set(transformable.getX() + collidable.getOffsetX(),
                        transformable.getPreviousY() + solidPass.getCarriedY(position) + collidable.getOffsetY(),
                        collidable.getWidth(),
                        collidable.getHeight());
        }
        return blocker.overlaps(rows);
    }
}
