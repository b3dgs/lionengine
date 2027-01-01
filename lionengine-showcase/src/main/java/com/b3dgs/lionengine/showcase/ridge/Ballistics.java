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

/**
 * Predicts the arc of a shot of a match with the steps of the real one: the same gravity, wind and moves, the tiles of
 * the ground and the boxes of the carts. It creates no object, changes nothing in the match and allocates nothing.
 *
 * <p>
 * {@link #trace(double, int, Crop, double, double)} plays the arc; its points and its end are read then, until the next
 * one. The arc ends at the first thing met: the berries of a cluster are not followed, a chestnut is followed to its
 * first bounce, and a cart that throws itself to the first ground its box touches. {@link #getBurstX()} and
 * {@link #getBurstY()} go on to the end of the tunnel of a carrot, and to where the bounces of a chestnut bring it at
 * the end of its fuse.
 * </p>
 *
 * @since 11.0.0
 */
public final class Ballistics
{
    /** Most points of an arc: one for each step of the longest one at 60 steps per second, and its start. */
    static final int POINTS = 721;

    /** The field. */
    private final Field field;
    /** The crops. */
    private final CropTable crops;
    /** The tops of the ground. */
    private final Skyline skyline = new Skyline();
    /** The bounces of a chestnut. */
    private final Rebounds rebounds = new Rebounds(skyline);
    /** Where the shot leaves. */
    private final Muzzle muzzle = new Muzzle();
    /** The horizontal places of the arc, in meters. */
    private final double[] pointsX = new double[POINTS];
    /** The vertical places of the arc, in meters. */
    private final double[] pointsY = new double[POINTS];
    /** The number of points. */
    private int pointCount;
    /** The step, in seconds. */
    private double step;
    /** The horizontal place, in meters. */
    private double x;
    /** The vertical place, in meters. */
    private double y;
    /** The horizontal velocity, in meters per second. */
    private double velocityX;
    /** The vertical velocity, in meters per second. */
    private double velocityY;
    /** The horizontal acceleration of the wind. */
    private double wind;
    /** The time since the shot, in seconds. */
    private double time;
    /** The longest time, in seconds. */
    private double life;
    /** What is met, {@code null} during the arc. */
    private Landing landing = Landing.NOTHING;
    /** The cart met. */
    private int target = Events.NO_CART;
    /** The cart that shoots, until the shot is out of its box. */
    private int owner = Events.NO_CART;
    /** Where the crop bursts, horizontal place, in meters. */
    private double burstX;
    /** Where the crop bursts, vertical place, in meters. */
    private double burstY;
    /** Tells whether the crop bursts on the field. */
    private boolean bursting;

    /**
     * Creates the predictions of a match.
     *
     * @param field The field of the match.
     * @param crops The crops.
     */
    Ballistics(Field field, CropTable crops)
    {
        super();

        this.field = field;
        this.crops = crops;
    }

    /**
     * Predicts the shot of a cart from where it is, with the wind of the turn.
     *
     * @param stepSeconds The step of the match, in seconds.
     * @param cart The index of the cart, on the field.
     * @param crop The crop.
     * @param angle The angle of the barrel, in degrees, brought into the range of a barrel.
     * @param power The power, brought into {@code [0.1, 1]}.
     */
    public void trace(double stepSeconds, int cart, Crop crop, double angle, double power)
    {
        refresh();
        follow(stepSeconds, field.getCarts().getAll()[cart], crop, angle, power);
    }

    /**
     * Reads the ground, before the arcs followed over it.
     */
    void refresh()
    {
        skyline.refresh(field.getSite().ground());
    }

    /**
     * Predicts a shot over the ground last read.
     *
     * @param stepSeconds The step of the match, in seconds.
     * @param cart The cart.
     * @param crop The crop.
     * @param angle The angle of the barrel, in degrees, brought into the range of a barrel.
     * @param power The power, brought into {@code [0.1, 1]}.
     */
    void follow(double stepSeconds, Cart cart, Crop crop, double angle, double power)
    {
        final CropData data = crops.get(crop);
        final CropKind kind = data.getKind();
        muzzle.set(field.getSite().ground(), cart, Math.clamp(angle, 0.0, Tuning.ANGLE_MOST));
        final double speed = data.getMuzzleSpeed() * Math.clamp(power, Tuning.POWER_LEAST, 1.0);
        step = stepSeconds;
        pointCount = 0;
        time = 0.0;
        life = kind == CropKind.BOUNCER ? data.getFuse() : Tuning.SHOT_LIFE;
        landing = null;
        target = Events.NO_CART;
        owner = cart.getIndex();
        velocityX = muzzle.getDirectionX() * speed;
        velocityY = muzzle.getDirectionY() * speed;
        wind = field.getSite().wind().getAcceleration(data);
        if (kind == CropKind.LEAP)
        {
            start(cart.getX(), cart.getY());
            leap();
        }
        else
        {
            start(muzzle.getX(), muzzle.getY());
            fly(kind);
        }
        burstX = x;
        burstY = y;
        bursting = landing == Landing.GROUND || landing == Landing.CART;
        if (kind == CropKind.DRILL && landing == Landing.GROUND)
        {
            bore(data);
        }
        else if (kind == CropKind.BOUNCER && landing == Landing.GROUND)
        {
            rebound(data, speed);
        }
    }

    /**
     * Starts the arc.
     *
     * @param startX The horizontal place, in meters.
     * @param startY The vertical place, in meters.
     */
    private void start(double startX, double startY)
    {
        x = startX;
        y = startY;
        keep();
    }

    /**
     * Keeps the place as a point of the arc.
     */
    private void keep()
    {
        if (pointCount < POINTS)
        {
            pointsX[pointCount] = x;
            pointsY[pointCount] = y;
            pointCount++;
        }
    }

    /**
     * Plays the arc of a shot to its end.
     *
     * @param kind What the crop does: a bouncer is wider and passes through the carts.
     */
    private void fly(CropKind kind)
    {
        final boolean bouncer = kind == CropKind.BOUNCER;
        final double top = getTop();
        if (muzzle.isBlocked() && !bouncer)
        {
            landing = Landing.GROUND;
        }
        while (landing == null)
        {
            accelerate();
            final double moveX = velocityX * step;
            final double moveY = velocityY * step;
            double part = march(moveX, moveY, bouncer ? Tuning.BOUNCER_RADIUS : Tuning.SHOT_RADIUS);
            boolean hit = part < 1.0;
            if (!bouncer && Math.min(y, y + moveY) <= top)
            {
                part = Math.min(part, findCart(moveX, moveY, part));
                hit |= target != Events.NO_CART;
            }
            move(moveX * part, moveY * part);
            end(hit);
        }
    }

    /**
     * Returns the height above which a shot meets no cart: most of an arc is there, where no cart is looked at.
     *
     * @return The height, in meters.
     */
    private double getTop()
    {
        double highest = 0.0;
        for (final Cart cart : field.getCarts().getAll())
        {
            if (cart.isAlive())
            {
                highest = Math.max(highest, cart.getY());
            }
        }
        return highest + Tuning.CART_HEIGHT / 2.0 + 2.0 * Tuning.SHOT_RADIUS;
    }

    /**
     * Applies the wind and the gravity of a step to the velocity.
     */
    private void accelerate()
    {
        velocityX += wind * step;
        velocityY += Tuning.GRAVITY * step;
    }

    /**
     * Moves for a step.
     *
     * @param moveX The horizontal move, in meters.
     * @param moveY The vertical move, in meters.
     */
    private void move(double moveX, double moveY)
    {
        x += moveX;
        y += moveY;
        time += step;
        keep();
    }

    /**
     * Ends the arc if it met something in the step: a side of the map, the water, then what stopped it.
     *
     * @param hit {@code true} if the ground or a cart stopped it.
     */
    private void end(boolean hit)
    {
        if (x < 0.0 || x > Tuning.WIDTH)
        {
            landing = Landing.NOTHING;
        }
        else if (y <= field.getSite().water().getLevel())
        {
            landing = Landing.WATER;
        }
        else if (hit)
        {
            landing = target == Events.NO_CART ? Landing.GROUND : Landing.CART;
        }
        else if (time >= life)
        {
            landing = life < Tuning.SHOT_LIFE ? Landing.GROUND : Landing.NOTHING;
        }
        else if (owner != Events.NO_CART && getDistance(owner, x, y) > Tuning.SHOT_RADIUS)
        {
            owner = Events.NO_CART;
        }
    }

    /**
     * Returns the part of a move done before the ground.
     *
     * @param moveX The horizontal move, in meters.
     * @param moveY The vertical move, in meters.
     * @param radius The radius of the shot, in meters.
     * @return The part, {@code 1} without ground on the way.
     */
    private double march(double moveX, double moveY, double radius)
    {
        final double part;
        if (skyline.isUnder(x, y, moveX, moveY, radius))
        {
            part = 1.0;
        }
        else
        {
            part = field.getSite().ground().march(x, y, moveX, moveY, radius);
        }
        return part;
    }

    /**
     * Finds the first cart met by a move, but the one that shoots until the shot is out of its box, and keeps it as the
     * target.
     *
     * @param moveX The horizontal move, in meters.
     * @param moveY The vertical move, in meters.
     * @param most The part of the move done before the ground.
     * @return The part of the move done before the cart, {@code 1} without cart on the way.
     */
    private double findCart(double moveX, double moveY, double most)
    {
        double part = 1.0;
        final double reach = Tuning.CART_WIDTH / 2.0 + Tuning.SHOT_RADIUS + Math.abs(moveX);
        for (final Cart cart : field.getCarts().getAll())
        {
            final boolean near = cart.isAlive() && Math.abs(cart.getX() - x) <= reach && cart.getIndex() != owner;
            if (near && target == Events.NO_CART)
            {
                final double met = meet(cart, moveX, moveY);
                if (met <= most)
                {
                    part = met;
                    target = cart.getIndex();
                }
            }
        }
        return part;
    }

    /**
     * Returns the part of a move done before a cart.
     *
     * @param cart The cart.
     * @param moveX The horizontal move, in meters.
     * @param moveY The vertical move, in meters.
     * @return The part, over {@code 1} without the cart on the way.
     */
    private double meet(Cart cart, double moveX, double moveY)
    {
        int parts = 0;
        while (parts <= Shots.PATH_PARTS && Blasts.getDistance(cart,
                                                               x + moveX * parts / Shots.PATH_PARTS,
                                                               y + moveY * parts / Shots.PATH_PARTS)
                                            > Tuning.SHOT_RADIUS)
        {
            parts++;
        }
        return (double) parts / Shots.PATH_PARTS;
    }

    /**
     * Plays the arc of a cart that throws itself, up to the first ground its box touches.
     */
    private void leap()
    {
        wind = 0.0;
        while (landing == null)
        {
            accelerate();
            final double moveX = Wheels.confine(x + velocityX * step) - x;
            final double moveY = velocityY * step;
            int parts = 0;
            while (parts < Shots.PATH_PARTS && isRoom((parts + 1) * moveX / Shots.PATH_PARTS,
                                                      (parts + 1) * moveY / Shots.PATH_PARTS))
            {
                parts++;
            }
            move(moveX * parts / Shots.PATH_PARTS, moveY * parts / Shots.PATH_PARTS);
            if (y - Tuning.CART_HEIGHT / 2.0 <= field.getSite().water().getLevel() - Tuning.SINK_DEPTH)
            {
                landing = Landing.WATER;
            }
            else if (parts < Shots.PATH_PARTS)
            {
                landing = Landing.GROUND;
            }
            else if (time >= life)
            {
                landing = Landing.NOTHING;
            }
        }
    }

    /**
     * Tells whether the box of a cart has room at a move from the place.
     *
     * @param moveX The horizontal move, in meters.
     * @param moveY The vertical move, in meters.
     * @return {@code true} without ground in it.
     */
    private boolean isRoom(double moveX, double moveY)
    {
        return field.getSite()
                    .ground()
                    .isFree(x + moveX,
                            y + moveY - Tuning.CART_HEIGHT / 2.0,
                            Tuning.CART_WIDTH,
                            Tuning.CART_HEIGHT);
    }

    /**
     * Follows a chestnut again, through its bounces, to the end of its fuse.
     *
     * @param data The numbers of the crop.
     * @param speed The speed at the muzzle, in meters per second.
     */
    private void rebound(CropData data, double speed)
    {
        final double thrown = muzzle.getDirectionX() * speed;
        rebounds.start(pointsX[0],
                       pointsY[0],
                       thrown,
                       muzzle.getDirectionY() * speed,
                       Math.toRadians(thrown * Tuning.BOUNCER_SPIN));
        bursting = rebounds.play(field.getSite(), data, wind, step, life);
        burstX = rebounds.getX();
        burstY = rebounds.getY();
    }

    /**
     * Follows a carrot in the ground up to its burst: the end of its length, the rock, a cart, or out of the ground.
     *
     * @param data The numbers of the crop.
     */
    private void bore(CropData data)
    {
        final double length = Math.sqrt(velocityX * velocityX + velocityY * velocityY);
        final double partX = velocityX / length;
        final double partY = velocityY / length;
        final double tip = data.getBoreRadius() + Tuning.TILE / 2.0;
        final double advance = data.getBoreSpeed() * step;
        final Ground ground = field.getSite().ground();
        double bored = 0.0;
        boolean inside = false;
        boolean burst = false;
        while (!burst)
        {
            burstX += partX * advance;
            burstY += partY * advance;
            bored += advance;
            final double tipX = burstX + partX * tip;
            final double tipY = burstY + partY * tip;
            final boolean solid = ground.isSolid(tipX, tipY);
            inside |= solid;
            final boolean out = !solid && (inside || bored > Tuning.BORE_GRACE);
            burst = out || bored >= data.getBoreLength() || isRock(ground, tipX, tipY) || isCart(data.getBoreRadius());
        }
    }

    /**
     * Tells whether a carrot is on rock.
     *
     * @param ground The ground.
     * @param tipX The horizontal place of its tip, in meters.
     * @param tipY The vertical place of its tip, in meters.
     * @return {@code true} if the rock stops it.
     */
    private boolean isRock(Ground ground, double tipX, double tipY)
    {
        return ground.isRock(burstX, burstY)
               || ground.isRock((burstX + tipX) / 2.0, (burstY + tipY) / 2.0)
               || ground.isRock(tipX, tipY);
    }

    /**
     * Tells whether a carrot is on a cart, but the one that shot it until it is out of its box.
     *
     * @param radius The radius of its tunnel, in meters.
     * @return {@code true} if a cart stops it.
     */
    private boolean isCart(double radius)
    {
        boolean stopped = false;
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final boolean near = field.getCarts().getAll()[i].isAlive() && getDistance(i, burstX, burstY) < radius;
            if (i != owner)
            {
                stopped |= near;
            }
            else if (!near)
            {
                owner = Events.NO_CART;
            }
        }
        return stopped;
    }

    /**
     * Returns the distance from a point to the box of a cart.
     *
     * @param cart The index of the cart.
     * @param pointX The horizontal place, in meters.
     * @param pointY The vertical place, in meters.
     * @return The distance, in meters.
     */
    private double getDistance(int cart, double pointX, double pointY)
    {
        return Blasts.getDistance(field.getCarts().getAll()[cart], pointX, pointY);
    }

    /**
     * Returns what the arc meets.
     *
     * @return The end of the last arc.
     */
    public Landing getLanding()
    {
        return landing;
    }

    /**
     * Returns the cart the arc meets.
     *
     * @return The index of the cart, {@link Events#NO_CART} unless the landing is {@link Landing#CART}.
     */
    public int getTarget()
    {
        return target;
    }

    /**
     * Returns the end of the arc.
     *
     * @return The horizontal place, in meters.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the end of the arc.
     *
     * @return The vertical place, in meters.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the time of the arc.
     *
     * @return The time from the shot to its end, in seconds.
     */
    public double getTime()
    {
        return time;
    }

    /**
     * Returns where the crop bursts: the end of the arc, but for a carrot, which bores further, and a chestnut, which
     * bounces until the end of its fuse.
     *
     * @return The horizontal place, in meters.
     */
    public double getBurstX()
    {
        return burstX;
    }

    /**
     * Returns where the crop bursts: the end of the arc, but for a carrot, which bores further, and a chestnut, which
     * bounces until the end of its fuse.
     *
     * @return The vertical place, in meters.
     */
    public double getBurstY()
    {
        return burstY;
    }

    /**
     * Tells whether the crop bursts on the field.
     *
     * @return {@code false} if it is lost in the water or beyond a side of the map, before or after its bounces.
     */
    boolean isBursting()
    {
        return bursting;
    }

    /**
     * Returns the number of points of the arc, one for each step.
     *
     * @return The number, the start and the end included.
     */
    public int getPointCount()
    {
        return pointCount;
    }

    /**
     * Returns a point of the arc.
     *
     * @param index The point, from {@code 0} at the muzzle to {@link #getPointCount()} excluded.
     * @return The horizontal place, in meters.
     */
    public double getPointX(int index)
    {
        return pointsX[index];
    }

    /**
     * Returns a point of the arc.
     *
     * @param index The point, from {@code 0} at the muzzle to {@link #getPointCount()} excluded.
     * @return The vertical place, in meters.
     */
    public double getPointY(int index)
    {
        return pointsY[index];
    }
}
