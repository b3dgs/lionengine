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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.dynamics.DynamicsSettings;
import com.b3dgs.lionengine.dynamics.RigidBody;

/**
 * Follows a chestnut from its shot to the end of its fuse, as the rigid bodies play it: a disc that meets the
 * nearest corner or side of the ground, bounces with its restitution, and rubs with its spin. It creates no object and
 * allocates nothing.
 *
 * <p>
 * It is an approximation: one point of the ground is met at a time, so a chestnut that enters a corner of two walls may
 * end a little further.
 * </p>
 */
final class Rebounds
{
    /** Parts of a move tried against the ground. */
    private static final int PARTS = 4;
    /** Halvings of the part that meets the ground. */
    private static final int HALVINGS = 9;
    /** Distance to the ground under which the chestnut touches it, in meters. */
    private static final double TOUCH = 0.005;
    /** Slip lost by a disc for each part of a rub: one of its move, two of its spin. */
    private static final double DISC_SLIP = 3.0;
    /** Spin given to a disc by a rub, for a radius of one meter. */
    private static final double DISC_SPIN = 2.0;

    /** The tops of the ground. */
    private final Skyline skyline;
    /** The horizontal place, in meters. */
    private double x;
    /** The vertical place, in meters. */
    private double y;
    /** The horizontal velocity, in meters per second. */
    private double velocityX;
    /** The vertical velocity, in meters per second. */
    private double velocityY;
    /** The spin, in radians per second. */
    private double spin;
    /** The direction from the ground met, horizontal part. */
    private double normalX;
    /** The direction from the ground met, vertical part. */
    private double normalY;

    /**
     * Creates the follower.
     *
     * @param skyline The tops of the ground, kept up to date by the caller.
     */
    Rebounds(Skyline skyline)
    {
        super();

        this.skyline = skyline;
    }

    /**
     * Starts at the muzzle.
     *
     * @param startX The horizontal place, in meters.
     * @param startY The vertical place, in meters.
     * @param speedX The horizontal velocity, in meters per second.
     * @param speedY The vertical velocity, in meters per second.
     * @param startSpin The spin, in radians per second.
     */
    void start(double startX, double startY, double speedX, double speedY, double startSpin)
    {
        x = startX;
        y = startY;
        velocityX = speedX;
        velocityY = speedY;
        spin = startSpin;
    }

    /**
     * Plays the arc and the bounces up to the end of the fuse.
     *
     * @param site The ground and the water.
     * @param data The numbers of the crop.
     * @param wind The acceleration of the wind on the crop.
     * @param step The step, in seconds.
     * @param fuse The time from the shot to the burst, in seconds.
     * @return {@code true} if the chestnut bursts, {@code false} if it is lost in the water or beyond a side of the
     *         map.
     */
    boolean play(Site site, CropData data, double wind, double step, double fuse)
    {
        final Ground ground = site.ground();
        boolean there = true;
        for (double time = 0.0; time < fuse && there; time += step)
        {
            velocityY += Tuning.GRAVITY * step;
            spin /= 1.0 + Tuning.BOUNCER_DAMPING * step;
            if (skyline.isUnder(x, y, 0.0, 0.0, Tuning.BOUNCER_RADIUS + TOUCH) || !touch(ground, x, y, TOUCH))
            {
                velocityX += wind * step;
            }
            else
            {
                bounce(data.getRestitution());
            }
            move(ground, velocityX * step, velocityY * step);
            there = x >= 0.0 && x <= Tuning.WIDTH && y > site.water().getLevel();
        }
        return there;
    }

    /**
     * Moves up to the ground.
     *
     * @param ground The ground.
     * @param moveX The horizontal move, in meters.
     * @param moveY The vertical move, in meters.
     */
    private void move(Ground ground, double moveX, double moveY)
    {
        double part = 1.0;
        if (!skyline.isUnder(x, y, moveX, moveY, Tuning.BOUNCER_RADIUS))
        {
            int parts = 1;
            while (parts <= PARTS && !touch(ground, x + moveX * parts / PARTS, y + moveY * parts / PARTS, 0.0))
            {
                parts++;
            }
            if (parts <= PARTS)
            {
                part = halve(ground, moveX, moveY, (parts - 1.0) / PARTS);
            }
        }
        x += moveX * part;
        y += moveY * part;
    }

    /**
     * Searches the part of a move that brings the chestnut on the ground.
     *
     * @param ground The ground.
     * @param moveX The horizontal move, in meters.
     * @param moveY The vertical move, in meters.
     * @param free The last part tried before the ground.
     * @return The part, just before the ground.
     */
    private double halve(Ground ground, double moveX, double moveY, double free)
    {
        double low = free;
        double high = free + 1.0 / PARTS;
        for (int i = 0; i < HALVINGS; i++)
        {
            final double middle = (low + high) / 2.0;
            if (touch(ground, x + moveX * middle, y + moveY * middle, 0.0))
            {
                high = middle;
            }
            else
            {
                low = middle;
            }
        }
        return low;
    }

    /**
     * Bounces on the ground met: the restitution over the speed the rigid bodies need for it, and the friction, that
     * turns a part of the speed into spin.
     *
     * @param restitution The restitution.
     */
    private void bounce(double restitution)
    {
        final double approach = velocityX * normalX + velocityY * normalY;
        if (approach < 0.0)
        {
            final double kept = approach < -DynamicsSettings.DEFAULT_RESTITUTION_THRESHOLD ? restitution : 0.0;
            final double push = -approach * (1.0 + kept);
            final double most = push * RigidBody.DEFAULT_FRICTION;
            final double slip = velocityX * normalY - velocityY * normalX + spin * Tuning.BOUNCER_RADIUS;
            final double rub = Math.clamp(-slip / DISC_SLIP, -most, most);
            velocityX += push * normalX + rub * normalY;
            velocityY += push * normalY - rub * normalX;
            spin += DISC_SPIN * rub / Tuning.BOUNCER_RADIUS;
        }
    }

    /**
     * Finds the point of the ground nearest to a place and keeps its direction.
     *
     * @param ground The ground.
     * @param placeX The horizontal center, in meters.
     * @param placeY The vertical center, in meters.
     * @param margin The distance under which the chestnut touches, in meters.
     * @return {@code true} if it touches the ground.
     */
    private boolean touch(Ground ground, double placeX, double placeY, double margin)
    {
        final double reach = Tuning.BOUNCER_RADIUS + margin;
        final int right = (int) Math.floor((placeX + reach) / Tuning.TILE);
        final int top = (int) Math.floor((placeY + reach) / Tuning.TILE);
        double nearest = reach * reach;
        boolean touched = false;
        for (int row = (int) Math.floor((placeY - reach) / Tuning.TILE); row <= top; row++)
        {
            for (int column = (int) Math.floor((placeX - reach) / Tuning.TILE); column <= right; column++)
            {
                final double cellX = column * Tuning.TILE;
                final double cellY = row * Tuning.TILE;
                final double dx = placeX - Math.clamp(placeX, cellX, cellX + Tuning.TILE);
                final double dy = placeY - Math.clamp(placeY, cellY, cellY + Tuning.TILE);
                final double square = dx * dx + dy * dy;
                if (square < nearest && ground.isSolid(cellX + Tuning.TILE / 2.0, cellY + Tuning.TILE / 2.0))
                {
                    nearest = square;
                    touched = true;
                    face(dx, dy, square);
                }
            }
        }
        return touched;
    }

    /**
     * Keeps the direction from the ground met.
     *
     * @param dx The horizontal distance from it, in meters.
     * @param dy The vertical distance from it, in meters.
     * @param square The square of the distance, {@code 0} in the ground, left upward then.
     */
    private void face(double dx, double dy, double square)
    {
        final double length = Math.sqrt(square);
        normalX = length > 0.0 ? dx / length : 0.0;
        normalY = length > 0.0 ? dy / length : 1.0;
    }

    /**
     * Returns where the chestnut is at the end.
     *
     * @return The horizontal place, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns where the chestnut is at the end.
     *
     * @return The vertical place, in meters.
     */
    double getY()
    {
        return y;
    }
}
