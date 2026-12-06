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

package com.b3dgs.lionengine.physics;

/**
 * Casts rays against the shapes of a {@link ShapeQuery}: the solid tiles of a map, its one-way platforms, or a game's
 * own shapes (REQ-PHYS-002, ADR-0210).
 *
 * <p>
 * A cast cuts the ray into pieces of at most {@link #getPieceLength()} meters (at most {@link #MAX_PIECES} pieces, so
 * a very long ray has longer pieces), nearest first; for each piece it queries the shapes overlapping the box around
 * the piece (grown by a few ulps, so that rounding never misses a shape the ray enters) and tests the whole ray
 * against each found shape with {@link Ray#box(double, double, double, double, Box, RayHit)}. It stops after the first
 * piece whose end the nearest hit found so far does not pass: no shape of a later piece can be nearer. The result is
 * the nearest hit of every shape the ray meets; on a tie, the first shape in the query order of the first piece that
 * found it. The pieces only bound the work: the result does not depend on their length.
 * </p>
 *
 * <p>
 * Allocates nothing once its buffer fits: the buffer of the found shapes starts empty and grows to
 * {@code max(count, 2 * length)} boxes when a query finds more shapes than it holds (a warm-up cost), then the query
 * is repeated, as the tile push-out does (ADR-0083).
 * </p>
 *
 * <p>
 * Not thread-safe: a caster is owned by one caller, the runtime thread for the shapes of a world (the shape query
 * contract is runtime thread only).
 * </p>
 *
 * @since 11.0.0
 */
public final class RayCaster
{
    /** The default length of a piece, in meters: one tile of the default tile size (ADR-0028). */
    public static final double DEFAULT_PIECE_LENGTH = 1.0;
    /** The maximum number of pieces of one ray. */
    public static final int MAX_PIECES = 1 << 16;

    /** No box. */
    private static final Box[] NO_BOXES = new Box[0];
    /** No contact. */
    private static final double NONE = Double.POSITIVE_INFINITY;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Ulps of the coordinates added around a queried piece. */
    private static final double MARGIN_ULPS = 4.0;

    /** The length of a piece, in meters. */
    private final double pieceLength;
    /** The queried area. */
    private final Box area = new Box();
    /** The hit of the shape tested. */
    private final RayHit probe = new RayHit();
    /** The nearest hit found. */
    private final RayHit nearest = new RayHit();
    /** The shape of the nearest hit. */
    private final Box nearestShape = new Box();
    /** The found shapes. */
    private Box[] shapes = NO_BOXES;
    /** The fraction of the nearest hit, {@link #NONE} for none. */
    private double nearestFraction;
    /** The origin horizontal coordinate of the cast ray. */
    private double rayX;
    /** The origin vertical coordinate of the cast ray. */
    private double rayY;
    /** The displacement horizontal component of the cast ray. */
    private double rayDx;
    /** The displacement vertical component of the cast ray. */
    private double rayDy;

    /**
     * Creates a caster with pieces of {@link #DEFAULT_PIECE_LENGTH}.
     */
    public RayCaster()
    {
        this(DEFAULT_PIECE_LENGTH);
    }

    /**
     * Creates a caster.
     *
     * @param pieceLength The length of a piece, in meters, positive and finite: about the size of the shapes, so a
     *            piece finds a few of them.
     * @throws IllegalArgumentException If the length is not positive and finite.
     */
    public RayCaster(double pieceLength)
    {
        super();
        if (!(pieceLength > 0.0 && pieceLength < Double.POSITIVE_INFINITY))
        {
            throw new IllegalArgumentException("Piece length is not positive and finite: " + pieceLength);
        }
        this.pieceLength = pieceLength;
    }

    /**
     * Returns the length of a piece.
     *
     * @return The length, in meters, positive and finite.
     */
    public double getPieceLength()
    {
        return pieceLength;
    }

    /**
     * Casts a ray against the shapes of a query and finds the nearest one it meets.
     *
     * @param query The shapes, queried with boxes of this caster, not kept.
     * @param x The origin horizontal coordinate, in meters, finite.
     * @param y The origin vertical coordinate, in meters, finite.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param hit The hit receiving the nearest contact, unchanged if none.
     * @param shape The box receiving the shape met, unchanged if none.
     * @return {@code true} if the ray meets a shape within its displacement.
     * @throws IllegalArgumentException If a value is not finite or the query, the hit or the shape is {@code null}.
     */
    public boolean cast(ShapeQuery query, double x, double y, double dx, double dy, RayHit hit, Box shape)
    {
        if (query == null || hit == null || shape == null)
        {
            throw new IllegalArgumentException("Query, hit or shape is null");
        }
        checkRay(x, y, dx, dy);
        rayX = x;
        rayY = y;
        rayDx = dx;
        rayDy = dy;
        nearestFraction = NONE;
        final int pieces = getPieces(Math.sqrt(dx * dx + dy * dy));
        boolean found = false;
        for (int i = 0; i < pieces && !found; i++)
        {
            found = castPiece(query, (double) i / pieces, (double) (i + 1) / pieces);
        }
        if (found)
        {
            hit.set(nearest);
            shape.set(nearestShape);
        }
        return found;
    }

    /**
     * Returns the number of pieces of a ray.
     *
     * @param length The length of the ray, in meters.
     * @return The number of pieces, from {@code 1} to {@link #MAX_PIECES}.
     */
    private int getPieces(double length)
    {
        final double pieces = Math.min(Math.ceil(length / pieceLength), MAX_PIECES);
        return Math.max((int) pieces, 1);
    }

    /**
     * Queries the shapes around a piece of the ray and keeps the nearest hit.
     *
     * @param query The shapes.
     * @param start The fraction of the ray at the start of the piece.
     * @param end The fraction of the ray at the end of the piece.
     * @return {@code true} if the nearest hit found so far is not after the end of the piece.
     */
    private boolean castPiece(ShapeQuery query, double start, double end)
    {
        setArea(rayX + start * rayDx, rayY + start * rayDy, rayX + end * rayDx, rayY + end * rayDy);
        int count = query.query(area, shapes);
        if (count > shapes.length)
        {
            grow(count);
            count = query.query(area, shapes);
        }
        for (int i = 0; i < count; i++)
        {
            if (Ray.box(rayX, rayY, rayDx, rayDy, shapes[i], probe) && probe.getFraction() < nearestFraction)
            {
                nearestFraction = probe.getFraction();
                nearest.set(probe);
                nearestShape.set(shapes[i]);
            }
        }
        return nearestFraction <= end;
    }

    /**
     * Sets the queried area to the box around two points, grown by a few ulps of their coordinates.
     *
     * @param ax The first point horizontal coordinate.
     * @param ay The first point vertical coordinate.
     * @param bx The second point horizontal coordinate.
     * @param by The second point vertical coordinate.
     */
    private void setArea(double ax, double ay, double bx, double by)
    {
        final double magnitude = Math.max(Math.max(Math.abs(ax), Math.abs(bx)), Math.max(Math.abs(ay), Math.abs(by)));
        final double margin = Math.ulp(magnitude) * MARGIN_ULPS;
        final double minX = Math.min(ax, bx) - margin;
        final double maxX = Math.max(ax, bx) + margin;
        final double minY = Math.min(ay, by) - margin;
        final double maxY = Math.max(ay, by) + margin;
        area.set((minX + maxX) * HALF, (minY + maxY) * HALF, maxX - minX, maxY - minY);
    }

    /**
     * Checks a ray.
     *
     * @param x The origin horizontal coordinate.
     * @param y The origin vertical coordinate.
     * @param dx The displacement horizontal component.
     * @param dy The displacement vertical component.
     * @throws IllegalArgumentException If a value is not finite.
     */
    private static void checkRay(double x, double y, double dx, double dy)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(dx) || !Double.isFinite(dy))
        {
            throw new IllegalArgumentException("Ray is not finite: "
                                               + x
                                               + SEPARATOR
                                               + y
                                               + SEPARATOR
                                               + dx
                                               + SEPARATOR
                                               + dy);
        }
    }

    /**
     * Grows the buffer of the found shapes.
     *
     * @param count The number of shapes a query found.
     */
    private void grow(int count)
    {
        final Box[] grown = new Box[Math.max(count, shapes.length * 2)];
        System.arraycopy(shapes, 0, grown, 0, shapes.length);
        for (int i = shapes.length; i < grown.length; i++)
        {
            grown[i] = new Box();
        }
        shapes = grown;
    }
}
