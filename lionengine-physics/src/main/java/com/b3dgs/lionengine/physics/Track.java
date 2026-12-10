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

import com.b3dgs.lionengine.EighthTurn;

/**
 * A track in world coordinates: a path of straight lines and circular arcs joined end to end, which an object rides
 * with the angle of its ground, walls and ceilings included, in meters and degrees (REQ-STD-022, ADR-0312).
 *
 * <p>
 * The track starts at a point, going in a direction: an angle in degrees, counter-clockwise from {@code +X} (X right,
 * Y up). {@link #line(double)} and {@link #arc(double, double)} add a piece at its end, going on in the direction the
 * track ends with, so the track has no corner. An arc of a positive sweep turns left (counter-clockwise), of a negative
 * sweep right. A place of the track is given by its distance from the start along the track, in
 * {@code [0, getLength()]}: a distance outside is clamped. At each distance the track has a point
 * ({@link #getX(double)}, {@link #getY(double)}), a direction ({@link #getAngle(double)},
 * {@link #getDirectionX(double)}, {@link #getDirectionY(double)}) and an up side, on its left: the side an object
 * riding the track stands on, its up vector {@code (-getDirectionY(d), getDirectionX(d))}. The loop of a platform game
 * is an arc of {@code 360} degrees that starts going right: its up side is its inside, its top a ceiling.
 * </p>
 *
 * <p>
 * The point of an arc is computed from its center and the angle reached, the sine and the cosine of an angle reduced
 * by the symmetries of the circle and computed with {@link EighthTurn}: the same bits on every platform, without
 * allocation. An arc of {@code 360} degrees ends where it starts, to the rounding of its center.
 * </p>
 *
 * <p>
 * Invariants: every value is finite, a line is longer than {@code 0}, an arc has a radius over {@code 0} and a sweep
 * of at most a full turn either way, not {@code 0}. A new track has no piece and a length of {@code 0}: every distance
 * is its start. The pieces are added once, before the track is used: the queries allocate nothing. Not thread-safe; no
 * ECS, tile map or platform type.
 * </p>
 *
 * @since 11.0.0
 */
public final class Track
{
    /** The distance {@link #cross(double, double, double, double)} returns when the segment does not cross. */
    public static final double NO_CROSSING = -1.0;

    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** A full turn, in degrees. */
    private static final double FULL_TURN = 360.0;
    /** A quarter turn, in degrees. */
    private static final double QUARTER_TURN = 90.0;
    /** An eighth of a turn, in degrees. */
    private static final double EIGHTH_TURN = 45.0;
    /** The last quarter of a turn. */
    private static final int LAST_QUARTER = 3;
    /** Radians per degree. */
    private static final double RADIANS = Math.PI / 180.0;
    /** Degrees per radian. */
    private static final double DEGREES = 180.0 / Math.PI;
    /** Values per piece. */
    private static final int STRIDE = 7;
    /** Offset of the distance of the start of a piece. */
    private static final int START = 0;
    /** Offset of the horizontal coordinate of the start of a line, or of the center of an arc. */
    private static final int X = 1;
    /** Offset of the vertical coordinate of the start of a line, or of the center of an arc. */
    private static final int Y = 2;
    /** Offset of the angle of the start of a piece, in degrees in {@code [0, 360)}. */
    private static final int ANGLE = 3;
    /** Offset of the length of a piece. */
    private static final int LENGTH = 4;
    /** Offset of the radius of an arc, {@code 0} for a line. */
    private static final int RADIUS = 5;
    /** Offset of the turn of an arc: {@code 1} left, {@code -1} right, {@code 0} for a line. */
    private static final int TURN = 6;
    /** Pieces before the first growth. */
    private static final int CAPACITY = 4;

    /** Pieces, {@link #STRIDE} values each. */
    private double[] pieces = new double[CAPACITY * STRIDE];
    /** Number of pieces. */
    private int count;
    /** Horizontal coordinate of the start. */
    private final double startX;
    /** Vertical coordinate of the start. */
    private final double startY;
    /** Angle of the start, in degrees in {@code [0, 360)}. */
    private final double startAngle;
    /** Horizontal coordinate of the end. */
    private double endX;
    /** Vertical coordinate of the end. */
    private double endY;
    /** Angle of the end, in degrees in {@code [0, 360)}. */
    private double endAngle;
    /** Length, in meters. */
    private double total;

    /**
     * Creates a track without piece.
     *
     * @param x The horizontal coordinate of the start, in meters, finite.
     * @param y The vertical coordinate of the start, in meters, finite.
     * @param angle The direction of the start, in degrees counter-clockwise from {@code +X}, finite, any value: it is
     *            brought into {@code [0, 360)}.
     * @throws IllegalArgumentException If a value is infinite or not a number.
     */
    public Track(double x, double y, double angle)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(angle))
        {
            throw new IllegalArgumentException("Track start is not finite: " + x + SEPARATOR + y + SEPARATOR + angle);
        }
        startX = x;
        startY = y;
        startAngle = normalize(angle);
        endX = x;
        endY = y;
        endAngle = startAngle;
    }

    /**
     * Returns an angle brought into {@code [0, 360)}.
     *
     * @param degrees The angle, in degrees, finite.
     * @return The same direction, in degrees in {@code [0, 360)}.
     */
    private static double normalize(double degrees)
    {
        double normalized = degrees % FULL_TURN;
        if (normalized < 0.0)
        {
            normalized += FULL_TURN;
        }
        if (normalized >= FULL_TURN)
        {
            normalized = 0.0;
        }
        return normalized;
    }

    /**
     * Returns the sine or the cosine of an angle in {@code [0, 90]}, computed within an eighth of a turn.
     *
     * @param rest The angle, in degrees in {@code [0, 90]}.
     * @param sine {@code true} for the sine, {@code false} for the cosine.
     * @return The sine or the cosine.
     */
    private static double quarter(double rest, boolean sine)
    {
        final double value;
        if (rest <= EIGHTH_TURN)
        {
            value = sine ? EighthTurn.sin(rest * RADIANS) : EighthTurn.cos(rest * RADIANS);
        }
        else
        {
            final double other = (QUARTER_TURN - rest) * RADIANS;
            value = sine ? EighthTurn.cos(other) : EighthTurn.sin(other);
        }
        return value;
    }

    /**
     * Returns the cosine of an angle.
     *
     * @param degrees The angle, in degrees in {@code [0, 360)}.
     * @return The cosine.
     */
    private static double cos(double degrees)
    {
        final int turn = Math.min(LAST_QUARTER, (int) (degrees / QUARTER_TURN));
        final double rest = degrees - turn * QUARTER_TURN;
        return switch (turn)
        {
            case 0 -> quarter(rest, false);
            case 1 -> -quarter(rest, true);
            case 2 -> -quarter(rest, false);
            default -> quarter(rest, true);
        };
    }

    /**
     * Returns the sine of an angle.
     *
     * @param degrees The angle, in degrees in {@code [0, 360)}.
     * @return The sine.
     */
    private static double sin(double degrees)
    {
        final int turn = Math.min(LAST_QUARTER, (int) (degrees / QUARTER_TURN));
        final double rest = degrees - turn * QUARTER_TURN;
        return switch (turn)
        {
            case 0 -> quarter(rest, true);
            case 1 -> quarter(rest, false);
            case 2 -> -quarter(rest, true);
            default -> -quarter(rest, false);
        };
    }

    /**
     * Adds a straight line at the end of the track, in the direction the track ends with.
     *
     * @param length The length of the line, in meters, over {@code 0}, finite.
     * @return This track.
     * @throws IllegalArgumentException If the length is not over {@code 0}, infinite or not a number, or the length of
     *             the track would be infinite; the track is left unchanged.
     */
    public Track line(double length)
    {
        if (Double.isNaN(length) || length <= 0.0 || !Double.isFinite(total + length))
        {
            throw new IllegalArgumentException("Track line length is not positive and finite: " + length);
        }
        final int piece = add(endX, endY, length, 0.0, 0.0);
        endX += length * cos(endAngle);
        endY += length * sin(endAngle);
        total += length;
        pieces[piece + START] = total - length;
        return this;
    }

    /**
     * Adds a circular arc at the end of the track, starting in the direction the track ends with.
     *
     * @param radius The radius of the arc, in meters, over {@code 0}, finite.
     * @param sweep The angle the arc turns, in degrees: positive to the left (counter-clockwise), negative to the
     *            right, not {@code 0}, at most {@code 360} either way.
     * @return This track.
     * @throws IllegalArgumentException If the radius is not over {@code 0} or not finite, the sweep is {@code 0},
     *             beyond a full turn or not a number, or the length of the track would be infinite; the track is left
     *             unchanged.
     */
    public Track arc(double radius, double sweep)
    {
        final double size = Math.abs(sweep);
        final double arcLength = radius * size * RADIANS;
        if (Double.isNaN(radius) || radius <= 0.0 || invalidSweep(size) || !Double.isFinite(total + arcLength))
        {
            throw new IllegalArgumentException("Track arc is not valid: " + radius + SEPARATOR + sweep);
        }
        final double turn = Math.signum(sweep);
        final double centerX = endX - turn * radius * sin(endAngle);
        final double centerY = endY + turn * radius * cos(endAngle);
        final int piece = add(centerX, centerY, arcLength, radius, turn);
        total += arcLength;
        pieces[piece + START] = total - arcLength;
        endAngle = normalize(endAngle + sweep);
        endX = centerX + turn * radius * sin(endAngle);
        endY = centerY - turn * radius * cos(endAngle);
        return this;
    }

    /**
     * Adds a piece starting with the angle of the end of the track; the caller sets its start distance.
     *
     * @param x The horizontal coordinate of the start of a line, or of the center of an arc.
     * @param y The vertical coordinate of the start of a line, or of the center of an arc.
     * @param pieceLength The length of the piece.
     * @param radius The radius of an arc, {@code 0} for a line.
     * @param turn The turn of an arc, {@code 0} for a line.
     * @return The index of the first value of the piece.
     */
    private int add(double x, double y, double pieceLength, double radius, double turn)
    {
        if ((count + 1) * STRIDE > pieces.length)
        {
            final double[] grown = new double[pieces.length * 2];
            System.arraycopy(pieces, 0, grown, 0, pieces.length);
            pieces = grown;
        }
        final int piece = count * STRIDE;
        pieces[piece + X] = x;
        pieces[piece + Y] = y;
        pieces[piece + ANGLE] = endAngle;
        pieces[piece + LENGTH] = pieceLength;
        pieces[piece + RADIUS] = radius;
        pieces[piece + TURN] = turn;
        count++;
        return piece;
    }

    /**
     * Checks a sweep size.
     *
     * @param size The absolute sweep, in degrees.
     * @return {@code true} if it is not over {@code 0} or beyond a full turn, or not a number.
     */
    private static boolean invalidSweep(double size)
    {
        return Double.isNaN(size) || size <= 0.0 || size > FULL_TURN;
    }

    /**
     * Returns the length of the track.
     *
     * @return The length, in meters, positive or zero.
     */
    public double getLength()
    {
        return total;
    }

    /**
     * Returns the horizontal coordinate of a place of the track.
     *
     * @param distance The distance from the start along the track, in meters, clamped to {@code [0, getLength()]}.
     * @return The horizontal coordinate, in meters.
     */
    public double getX(double distance)
    {
        final int piece = find(distance);
        final double x;
        if (piece < 0)
        {
            x = startX;
        }
        else if (pieces[piece + RADIUS] > 0.0)
        {
            final double radius = pieces[piece + RADIUS];
            x = pieces[piece + X] + pieces[piece + TURN] * radius * sin(angle(piece, along(piece, distance)));
        }
        else
        {
            x = pieces[piece + X] + along(piece, distance) * cos(pieces[piece + ANGLE]);
        }
        return x;
    }

    /**
     * Returns the vertical coordinate of a place of the track.
     *
     * @param distance The distance from the start along the track, in meters, clamped to {@code [0, getLength()]}.
     * @return The vertical coordinate, in meters.
     */
    public double getY(double distance)
    {
        final int piece = find(distance);
        final double y;
        if (piece < 0)
        {
            y = startY;
        }
        else if (pieces[piece + RADIUS] > 0.0)
        {
            final double radius = pieces[piece + RADIUS];
            y = pieces[piece + Y] - pieces[piece + TURN] * radius * cos(angle(piece, along(piece, distance)));
        }
        else
        {
            y = pieces[piece + Y] + along(piece, distance) * sin(pieces[piece + ANGLE]);
        }
        return y;
    }

    /**
     * Returns the direction of a place of the track as an angle: the angle a rider standing there is turned by.
     *
     * @param distance The distance from the start along the track, in meters, clamped to {@code [0, getLength()]}.
     * @return The angle the track goes in, in degrees in {@code [0, 360)}, counter-clockwise from {@code +X}.
     */
    public double getAngle(double distance)
    {
        final int piece = find(distance);
        if (piece < 0)
        {
            return startAngle;
        }
        return angle(piece, along(piece, distance));
    }

    /**
     * Returns the horizontal component of the direction of a place of the track.
     *
     * @param distance The distance from the start along the track, in meters, clamped to {@code [0, getLength()]}.
     * @return The cosine of {@link #getAngle(double)}, in {@code [-1, 1]}; also the vertical component of the up
     *         vector, positive where the up side faces up (a floor), negative where it faces down (a ceiling).
     */
    public double getDirectionX(double distance)
    {
        return cos(getAngle(distance));
    }

    /**
     * Returns the vertical component of the direction of a place of the track.
     *
     * @param distance The distance from the start along the track, in meters, clamped to {@code [0, getLength()]}.
     * @return The sine of {@link #getAngle(double)}, in {@code [-1, 1]}: positive going up.
     */
    public double getDirectionY(double distance)
    {
        return sin(getAngle(distance));
    }

    /**
     * Returns the first place where a segment crosses the track from its up side: where the segment, starting strictly
     * on the up side of a piece, reaches the piece or goes beyond it, the first such place along the segment. A rider
     * falling onto a floor of the track crosses it this way; a segment going from the other side to the up side does
     * not cross. A coordinate not a number crosses nothing.
     *
     * @param x0 The horizontal coordinate of the start of the segment, in meters.
     * @param y0 The vertical coordinate of the start of the segment, in meters.
     * @param x1 The horizontal coordinate of the end of the segment, in meters.
     * @param y1 The vertical coordinate of the end of the segment, in meters.
     * @return The distance of the place crossed from the start along the track, in meters in
     *         {@code [0, getLength()]}, or {@link #NO_CROSSING} if the segment crosses no piece that way.
     */
    public double cross(double x0, double y0, double x1, double y1)
    {
        double first = Double.POSITIVE_INFINITY;
        double distance = NO_CROSSING;
        for (int i = 0; i < count; i++)
        {
            final int piece = i * STRIDE;
            final double crossing;
            if (pieces[piece + RADIUS] > 0.0)
            {
                crossing = crossArc(piece, x0, y0, x1, y1);
            }
            else
            {
                crossing = crossLine(piece, x0, y0, x1, y1);
            }
            if (crossing < first)
            {
                first = crossing;
                distance = locate(piece, x0 + (x1 - x0) * crossing, y0 + (y1 - y0) * crossing);
            }
        }
        return distance;
    }

    /**
     * Returns where a segment crosses a line from its up side.
     *
     * @param piece The index of the first value of the line.
     * @param x0 The horizontal coordinate of the start of the segment.
     * @param y0 The vertical coordinate of the start of the segment.
     * @param x1 The horizontal coordinate of the end of the segment.
     * @param y1 The vertical coordinate of the end of the segment.
     * @return The fraction of the segment in {@code [0, 1]} where it crosses, {@link Double#POSITIVE_INFINITY} if it
     *         does not.
     */
    private double crossLine(int piece, double x0, double y0, double x1, double y1)
    {
        final double directionX = cos(pieces[piece + ANGLE]);
        final double directionY = sin(pieces[piece + ANGLE]);
        final double side0 = (y0 - pieces[piece + Y]) * directionX - (x0 - pieces[piece + X]) * directionY;
        final double side1 = (y1 - pieces[piece + Y]) * directionX - (x1 - pieces[piece + X]) * directionY;
        double crossing = Double.POSITIVE_INFINITY;
        if (side0 > 0.0 && side1 <= 0.0)
        {
            final double fraction = Math.min(1.0, side0 / (side0 - side1));
            final double x = x0 + (x1 - x0) * fraction;
            final double y = y0 + (y1 - y0) * fraction;
            final double along = (x - pieces[piece + X]) * directionX + (y - pieces[piece + Y]) * directionY;
            if (along >= 0.0 && along <= pieces[piece + LENGTH])
            {
                crossing = fraction;
            }
        }
        return crossing;
    }

    /**
     * Returns where a segment crosses an arc from its up side: from inside its circle when it turns left, from outside
     * when it turns right.
     *
     * @param piece The index of the first value of the arc.
     * @param x0 The horizontal coordinate of the start of the segment.
     * @param y0 The vertical coordinate of the start of the segment.
     * @param x1 The horizontal coordinate of the end of the segment.
     * @param y1 The vertical coordinate of the end of the segment.
     * @return The fraction of the segment in {@code [0, 1]} where it crosses, {@link Double#POSITIVE_INFINITY} if it
     *         does not.
     */
    private double crossArc(int piece, double x0, double y0, double x1, double y1)
    {
        final double turn = pieces[piece + TURN];
        final double radius = pieces[piece + RADIUS];
        final double relativeX = x0 - pieces[piece + X];
        final double relativeY = y0 - pieces[piece + Y];
        final double moveX = x1 - x0;
        final double moveY = y1 - y0;
        final double squared = radius * radius;
        final double inside0 = (relativeX * relativeX + relativeY * relativeY - squared) * turn;
        final double endX1 = x1 - pieces[piece + X];
        final double endY1 = y1 - pieces[piece + Y];
        final double inside1 = (endX1 * endX1 + endY1 * endY1 - squared) * turn;
        double crossing = Double.POSITIVE_INFINITY;
        if (inside0 < 0.0 && inside1 >= 0.0)
        {
            final double a = moveX * moveX + moveY * moveY;
            final double b = relativeX * moveX + relativeY * moveY;
            final double c = relativeX * relativeX + relativeY * relativeY - squared;
            final double root = Math.sqrt(Math.max(0.0, b * b - a * c));
            final double fraction = Math.clamp((-b + turn * root) / a, 0.0, 1.0);
            final double x = relativeX + moveX * fraction;
            final double y = relativeY + moveY * fraction;
            final double reached = normalize(turn * (heading(turn, x, y) - pieces[piece + ANGLE]));
            if (reached * RADIANS * radius <= pieces[piece + LENGTH])
            {
                crossing = fraction;
            }
        }
        return crossing;
    }

    /**
     * Returns the direction of an arc at a point of its circle.
     *
     * @param turn The turn of the arc.
     * @param x The horizontal coordinate of the point, from the center.
     * @param y The vertical coordinate of the point, from the center.
     * @return The direction, in degrees in {@code [0, 360)}.
     */
    private static double heading(double turn, double x, double y)
    {
        return normalize(StrictMath.atan2(turn * x, -turn * y) * DEGREES);
    }

    /**
     * Returns the distance from the start of the track of a point of a piece.
     *
     * @param piece The index of the first value of the piece.
     * @param x The horizontal coordinate of the point.
     * @param y The vertical coordinate of the point.
     * @return The distance, in meters in {@code [0, getLength()]}.
     */
    private double locate(int piece, double x, double y)
    {
        final double angle = pieces[piece + ANGLE];
        final double along;
        if (pieces[piece + RADIUS] > 0.0)
        {
            final double turn = pieces[piece + TURN];
            final double reached = normalize(turn
                                             * (heading(turn, x - pieces[piece + X], y - pieces[piece + Y])
                                                - angle));
            along = reached * RADIANS * pieces[piece + RADIUS];
        }
        else
        {
            along = (x - pieces[piece + X]) * cos(angle) + (y - pieces[piece + Y]) * sin(angle);
        }
        return pieces[piece + START] + Math.clamp(along, 0.0, pieces[piece + LENGTH]);
    }

    /**
     * Returns the piece of a distance.
     *
     * @param distance The distance, clamped to the track.
     * @return The index of the first value of the piece, negative for a track without piece.
     */
    private int find(double distance)
    {
        int piece = (count - 1) * STRIDE;
        while (piece > 0 && distance < pieces[piece + START])
        {
            piece -= STRIDE;
        }
        return piece;
    }

    /**
     * Returns the distance along a piece.
     *
     * @param piece The index of the first value of the piece.
     * @param distance The distance from the start of the track.
     * @return The distance from the start of the piece, clamped to the piece.
     */
    private double along(int piece, double distance)
    {
        return Math.clamp(distance - pieces[piece + START], 0.0, pieces[piece + LENGTH]);
    }

    /**
     * Returns the direction at a distance along a piece.
     *
     * @param piece The index of the first value of the piece.
     * @param along The distance from the start of the piece.
     * @return The direction, in degrees in {@code [0, 360)}.
     */
    private double angle(int piece, double along)
    {
        final double radius = pieces[piece + RADIUS];
        if (radius > 0.0)
        {
            return normalize(pieces[piece + ANGLE] + pieces[piece + TURN] * along / radius * DEGREES);
        }
        return pieces[piece + ANGLE];
    }
}
