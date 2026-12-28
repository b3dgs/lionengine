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
package com.b3dgs.lionengine.camera;

import com.b3dgs.lionengine.Checks;

/**
 * The follow of a {@link Camera}: the object or the point it follows, the smoothing, the snap distance, the dead zone
 * and the follow offset (REQ-CAM-004, REQ-CAM-005, REQ-CAM-010, ADR-0029, ADR-0034, ADR-0092, ADR-0095).
 *
 * <p>
 * Each camera owns one, reached by {@link Camera#getFollow()}; it is created with the camera and never replaced. The
 * game sets a {@link FollowLookup} once ({@link #setLookup(FollowLookup)}), then follows an object by its key, the ECS
 * object ID ({@link #start(long)}); the camera samples the target in {@link Camera#update(double)}, at the end of each
 * update step, after the world's systems and flush, and moves its center towards it.
 * </p>
 *
 * <p>
 * A game that has the position at hand needs neither lookup nor key: it gives the point to follow at each update step,
 * before {@link Camera#update(double)}, with {@link #setTarget(double, double)} (ADR-0461). The last call of
 * {@link #start(long)}, {@link #setTarget(double, double)} and {@link #stop()} decides what is followed. The first two
 * stop the {@linkplain Camera#getFraming() framing} of several points, and the start of the framing stops the follow
 * (ADR-0502).
 * </p>
 *
 * <p>
 * <b>Point followed.</b> The point the camera follows is the target position plus the
 * {@linkplain #setOffset(double, double) follow offset}, in meters, {@code (0, 0)} by default: for example a camera
 * looking ahead of the hero.
 * </p>
 *
 * <p>
 * <b>Dead zone.</b> A rectangle centered on the view, sized as a fraction of the view per axis, in [0, 1], {@code 0}
 * by default ({@link #setDeadZone(double, double)}): while the point stays inside it, the camera does not move; when it
 * leaves it, the camera moves just enough to bring the point back to the edge of the zone. The size follows the view,
 * so it keeps its place on the screen when zooming (ADR-0034) and when the camera turns (ADR-0557). At {@code 0} the
 * camera centers on the point.
 * </p>
 *
 * <p>
 * <b>Smoothing.</b> Exponential, frame-rate independent: each step moves the center by
 * {@code (desired - center) * (1 - exp(-step / timeConstant))}, the desired center given by the dead zone; the time
 * constant is {@link #DEFAULT_TIME_CONSTANT} by default, rigid: the center is the desired center (REQ-CAM-005).
 * Following another key moves smoothly from the current center; {@link Camera#snap()} jumps onto the point without
 * sweep, and a point farther than the snap distance ({@link #setSnapDistance(double)}, off by default) is snapped to
 * instead of smoothed; a snap centers on the point, ignoring the dead zone. A target the lookup reports absent, for
 * example a removed object, stops the follow and the camera keeps its last position, never an exception. The bounds of
 * the camera ({@link CameraBounds#set(double, double, double, double)}) apply after the follow and the smoothing.
 * </p>
 *
 * <p>
 * Not thread-safe: runtime thread only, in the update phase (REQ-LOOP-003). Every setter checks its arguments and
 * leaves the follow unchanged on a refusal; no method allocates except the message of a refusal.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraFollow
{
    /** Key of no followed object: the invalid ECS object ID (ADR-0074). */
    public static final long NO_TARGET = 0L;
    /** Default time constant of the smoothing, in seconds: rigid, the center is the desired center (ADR-0029). */
    public static final double DEFAULT_TIME_CONSTANT = 0.0;
    /** Default snap distance, in meters: off, the point is never snapped by its distance (ADR-0029). */
    public static final double DEFAULT_SNAP_DISTANCE = Double.POSITIVE_INFINITY;
    /** Default size of the dead zone on each axis, as a fraction of the view: none (ADR-0034). */
    public static final double DEFAULT_DEAD_ZONE = 0.0;
    /** Default follow offset on each axis, in meters: none (ADR-0034). */
    public static final double DEFAULT_OFFSET = 0.0;

    /** Error message of a target that is not finite. */
    private static final String ERROR_TARGET = "Follow target not finite: ";
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The camera, whose framing a follow stops. */
    private final Camera camera;
    /** Position followed, written by the lookup or given by the game: horizontal then vertical, in meters. */
    private final double[] target = new double[FollowLookup.POSITION_LENGTH];
    /** Lookup of the followed object, {@code null} until set. */
    private FollowLookup lookup;
    /** Key of the followed object, {@link #NO_TARGET} when the camera follows none. */
    private long key;
    /** {@code true} while the camera follows the point given by the game. */
    private boolean pointed;
    /** Time constant of the smoothing, in seconds, {@code 0} for rigid. */
    private double timeConstant = DEFAULT_TIME_CONSTANT;
    /** Snap distance, in meters, positive, infinite when off. */
    private double snapDistance = DEFAULT_SNAP_DISTANCE;
    /** Width of the dead zone, as a fraction of the view width, in [0, 1]. */
    private double deadZoneWidth = DEFAULT_DEAD_ZONE;
    /** Height of the dead zone, as a fraction of the view height, in [0, 1]. */
    private double deadZoneHeight = DEFAULT_DEAD_ZONE;
    /** Horizontal follow offset, in meters. */
    private double offsetX = DEFAULT_OFFSET;
    /** Vertical follow offset, in meters, Y up. */
    private double offsetY = DEFAULT_OFFSET;
    /** Horizontal coordinate of the followed point of the last sample, in meters. */
    private double pointX;
    /** Vertical coordinate of the followed point of the last sample, in meters. */
    private double pointY;
    /** Horizontal coordinate of the center computed by the last step, in meters. */
    private double nextX;
    /** Vertical coordinate of the center computed by the last step, in meters. */
    private double nextY;
    /** {@code true} if the last step snapped: a cut without sweep. */
    private boolean cut;

    /**
     * Creates a follow without lookup, not following. Only the camera creates it.
     *
     * @param camera The camera.
     */
    CameraFollow(Camera camera)
    {
        super();

        this.camera = camera;
    }

    /**
     * Returns the desired center on one axis: the center if the point is inside the dead zone, else the center moved
     * just enough to bring the point to the edge of the zone.
     *
     * @param center The current center, in meters.
     * @param point The followed point, in meters.
     * @param halfZone The half size of the dead zone, in meters, zero or positive.
     * @return The desired center, in meters; the point itself when the zone is empty.
     */
    private static double desire(double center, double point, double halfZone)
    {
        final double desired;
        if (point > center + halfZone)
        {
            desired = point - halfZone;
        }
        else if (point < center - halfZone)
        {
            desired = point + halfZone;
        }
        else
        {
            desired = center;
        }
        return desired;
    }

    /**
     * Checks a dead zone fraction.
     *
     * @param fraction The fraction.
     * @return {@code true} if it is in [0, 1].
     */
    private static boolean isFraction(double fraction)
    {
        return fraction >= 0.0 && fraction <= 1.0;
    }

    /**
     * Sets the lookup giving the position of the followed object. A follow in progress keeps its key and uses the new
     * lookup from the next sample.
     *
     * @param lookup The lookup, not {@code null}, kept by the camera.
     * @throws IllegalArgumentException If the lookup is {@code null}; the follow is left unchanged.
     */
    public void setLookup(FollowLookup lookup)
    {
        Checks.notNull(lookup, "Follow lookup");
        this.lookup = lookup;
    }

    /**
     * Follows an object, or switches to another one: from the next {@link Camera#update(double)}, the center moves
     * towards its position plus the offset, smoothly from the current center when the time constant is positive. The
     * camera does not move now. Stops the framing.
     *
     * @param key The key of the object, the ECS object ID, not {@link #NO_TARGET}.
     * @throws IllegalArgumentException If the key is {@link #NO_TARGET}; the follow is left unchanged.
     * @throws IllegalStateException If no lookup is set; the follow is left unchanged.
     */
    public void start(long key)
    {
        if (key == NO_TARGET)
        {
            throw new IllegalArgumentException("Follow key invalid: " + key);
        }
        if (lookup == null)
        {
            throw new IllegalStateException("No follow lookup set");
        }
        this.key = key;
        pointed = false;
        camera.getFraming().stop();
    }

    /**
     * Follows a point, without lookup: from the next {@link Camera#update(double)}, the center moves towards it plus
     * the offset, as it does towards the position of an object. The point is kept until the next call: call it at each
     * update step while the point moves. It ends the follow of an object and the framing; the camera does not move now.
     * Allocates nothing.
     *
     * @param x The horizontal coordinate of the point, in meters, finite.
     * @param y The vertical coordinate of the point, in meters, Y up, finite.
     * @throws IllegalArgumentException If a coordinate is not finite; the follow is left unchanged.
     */
    public void setTarget(double x, double y)
    {
        Checks.finite(x, y, "Follow target");
        target[0] = x;
        target[1] = y;
        key = NO_TARGET;
        pointed = true;
        camera.getFraming().stop();
    }

    /**
     * Stops the follow; the camera keeps its position. Does nothing if the camera does not follow.
     */
    public void stop()
    {
        key = NO_TARGET;
        pointed = false;
    }

    /**
     * Tells whether the camera follows an object or a point. It stops following when the lookup reports the object
     * absent.
     *
     * @return {@code true} if it follows an object or a point.
     */
    public boolean isActive()
    {
        return pointed || key != NO_TARGET;
    }

    /**
     * Returns the key of the followed object.
     *
     * @return The key, {@link #NO_TARGET} if the camera does not follow an object.
     */
    public long getKey()
    {
        return key;
    }

    /**
     * Sets the time constant of the smoothing: the time the center takes to cover about 63 % of the distance to a still
     * desired center, whatever the step. Applies from the next {@link Camera#update(double)}.
     *
     * @param seconds The time constant, in seconds, zero or positive and finite: {@code 0} is rigid, the center is the
     *            desired center.
     * @throws IllegalArgumentException If the time constant is negative or not finite; the follow is left unchanged.
     */
    public void setTimeConstant(double seconds)
    {
        Checks.notNegative(seconds, "Time constant");
        timeConstant = seconds;
    }

    /**
     * Returns the time constant of the smoothing.
     *
     * @return The time constant, in seconds, {@code 0} for rigid.
     */
    public double getTimeConstant()
    {
        return timeConstant;
    }

    /**
     * Sets the snap distance: at a {@link Camera#update(double)}, a point (target plus offset) farther than it from the
     * center is snapped to (as by {@link Camera#snap()}) instead of smoothed. {@link #DEFAULT_SNAP_DISTANCE} turns it
     * off.
     *
     * @param meters The distance, in meters, positive, or {@link Double#POSITIVE_INFINITY} for off.
     * @throws IllegalArgumentException If the distance is not positive (zero, negative or {@code NaN}); the follow is
     *             left unchanged.
     */
    public void setSnapDistance(double meters)
    {
        if (meters <= 0.0 || Double.isNaN(meters))
        {
            throw new IllegalArgumentException("Snap distance not positive: " + meters);
        }
        snapDistance = meters;
    }

    /**
     * Returns the snap distance.
     *
     * @return The distance, in meters, {@link Double#POSITIVE_INFINITY} when off.
     */
    public double getSnapDistance()
    {
        return snapDistance;
    }

    /**
     * Sets the dead zone: a rectangle centered on the view, sized as a fraction of the view on each axis, inside which
     * the followed point moves without moving the camera. The view size is the one of the step, at its zoom. Applies
     * from the next {@link Camera#update(double)}.
     *
     * @param width The width, as a fraction of the view width, in [0, 1]: {@code 0} for none.
     * @param height The height, as a fraction of the view height, in [0, 1]: {@code 0} for none.
     * @throws IllegalArgumentException If a fraction is outside [0, 1] or {@code NaN}; the follow is left unchanged.
     */
    public void setDeadZone(double width, double height)
    {
        if (!isFraction(width) || !isFraction(height))
        {
            throw new IllegalArgumentException("Dead zone outside [0, 1]: " + width + CameraMath.SEPARATOR + height);
        }
        deadZoneWidth = width;
        deadZoneHeight = height;
    }

    /**
     * Returns the width of the dead zone.
     *
     * @return The width, as a fraction of the view width, in [0, 1].
     */
    public double getDeadZoneWidth()
    {
        return deadZoneWidth;
    }

    /**
     * Returns the height of the dead zone.
     *
     * @return The height, as a fraction of the view height, in [0, 1].
     */
    public double getDeadZoneHeight()
    {
        return deadZoneHeight;
    }

    /**
     * Sets the follow offset: the vector added to the target position to give the followed point, before the dead
     * zone. Applies from the next sample.
     *
     * @param x The horizontal offset, in meters, finite.
     * @param y The vertical offset, in meters, Y up, finite.
     * @throws IllegalArgumentException If a value is not finite; the follow is left unchanged.
     */
    public void setOffset(double x, double y)
    {
        Checks.finite(x, y, "Follow offset");
        offsetX = x;
        offsetY = y;
    }

    /**
     * Returns the horizontal follow offset.
     *
     * @return The offset, in meters.
     */
    public double getOffsetX()
    {
        return offsetX;
    }

    /**
     * Returns the vertical follow offset.
     *
     * @return The offset, in meters, Y up.
     */
    public double getOffsetY()
    {
        return offsetY;
    }

    /**
     * Samples the followed object, or takes the point given by the game, and computes the followed point, its position
     * plus the offset; stops the follow if the lookup reports the object absent.
     *
     * @return {@code true} if the camera follows an object or a point and the followed point was computed.
     * @throws IllegalStateException If the lookup writes a position that is not finite.
     */
    boolean locate()
    {
        final boolean found = pointed || key != NO_TARGET && lookup.locate(key, target);
        if (!found)
        {
            key = NO_TARGET;
        }
        else if (!Double.isFinite(target[0]) || !Double.isFinite(target[1]))
        {
            throw new IllegalStateException(ERROR_TARGET
                                            + target[0]
                                            + CameraMath.SEPARATOR
                                            + target[1]);
        }
        else
        {
            pointX = target[0] + offsetX;
            pointY = target[1] + offsetY;
        }
        return found;
    }

    /**
     * Returns the horizontal coordinate of the followed point of the last sample.
     *
     * @return The coordinate, in meters.
     */
    double getPointX()
    {
        return pointX;
    }

    /**
     * Returns the vertical coordinate of the followed point of the last sample.
     *
     * @return The coordinate, in meters, Y up.
     */
    double getPointY()
    {
        return pointY;
    }

    /**
     * Computes the center after one update step: samples the target, then snaps onto the point if it is farther than
     * the snap distance, else moves towards the center the dead zone desires, rigidly or smoothed. The result is read
     * with {@link #getNextX()}, {@link #getNextY()} and {@link #isCut()}.
     *
     * @param x The horizontal coordinate of the center, in meters.
     * @param y The vertical coordinate of the center, in meters.
     * @param viewWidth The width of the view of the step, in meters.
     * @param viewHeight The height of the view of the step, in meters.
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     * @return {@code true} if the camera follows an object or a point and the center was computed.
     * @throws IllegalStateException If the lookup writes a position that is not finite.
     */
    boolean step(double x, double y, double viewWidth, double viewHeight, double stepSeconds)
    {
        cut = false;
        final boolean found = locate();
        if (found)
        {
            final double dx = pointX - x;
            final double dy = pointY - y;
            if (dx * dx + dy * dy > snapDistance * snapDistance)
            {
                nextX = pointX;
                nextY = pointY;
                cut = true;
            }
            else
            {
                smooth(x, y, viewWidth, viewHeight, stepSeconds);
            }
        }
        return found;
    }

    /**
     * Computes the center after one step without snap: the center the dead zone desires, reached at once when the time
     * constant is {@code 0}, else approached by {@code (desired - center) * (1 - exp(-stepSeconds / timeConstant))}.
     *
     * @param x The horizontal coordinate of the center, in meters.
     * @param y The vertical coordinate of the center, in meters.
     * @param viewWidth The width of the view of the step, in meters.
     * @param viewHeight The height of the view of the step, in meters.
     * @param stepSeconds The duration of the step, in seconds, positive and finite.
     */
    private void smooth(double x, double y, double viewWidth, double viewHeight, double stepSeconds)
    {
        final double halfWidth = viewWidth * deadZoneWidth * HALF;
        final double halfHeight = viewHeight * deadZoneHeight * HALF;
        final double cos = camera.getRotation().getCos();
        final double sin = camera.getRotation().getSin();
        final double desiredX;
        final double desiredY;
        if (Double.compare(cos, 1.0) == 0)
        {
            desiredX = desire(x, pointX, halfWidth);
            desiredY = desire(y, pointY, halfHeight);
        }
        else
        {
            // The zone turns with the view: the point is taken along the sides of the frame, from the center.
            final double dx = pointX - x;
            final double dy = pointY - y;
            final double along = desire(0.0, dx * cos + dy * sin, halfWidth);
            final double up = desire(0.0, dy * cos - dx * sin, halfHeight);
            desiredX = x + (along * cos - up * sin);
            desiredY = y + (along * sin + up * cos);
        }
        nextX = CameraMath.approach(x, desiredX, timeConstant, stepSeconds);
        nextY = CameraMath.approach(y, desiredY, timeConstant, stepSeconds);
    }

    /**
     * Returns the horizontal coordinate of the center computed by the last {@link #step}.
     *
     * @return The coordinate, in meters.
     */
    double getNextX()
    {
        return nextX;
    }

    /**
     * Returns the vertical coordinate of the center computed by the last {@link #step}.
     *
     * @return The coordinate, in meters.
     */
    double getNextY()
    {
        return nextY;
    }

    /**
     * Tells whether the last {@link #step} snapped onto the point: a cut without sweep.
     *
     * @return {@code true} if it snapped.
     */
    boolean isCut()
    {
        return cut;
    }
}
