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
 * What each kind of crop does where it ends: a blast, berries thrown up and apart, a tunnel then a blast, or a heap of
 * soil.
 */
final class Impacts
{
    /** What the crops act on. */
    private final Site site;
    /** The carts. */
    private final Carts carts;
    /** The crops. */
    private final CropTable crops;
    /** The things that fly. */
    private final FlyingPool pool;
    /** The blasts. */
    private final Blasts blasts;
    /** The supply crates. */
    private final Crates crates;

    /**
     * Creates the impacts.
     *
     * @param site What they act on.
     * @param carts The carts.
     * @param crops The crops.
     * @param pool The things that fly.
     * @param blasts The blasts.
     * @param crates The supply crates.
     */
    Impacts(Site site, Carts carts, CropTable crops, FlyingPool pool, Blasts blasts, Crates crates)
    {
        super();

        this.site = site;
        this.carts = carts;
        this.crops = crops;
        this.pool = pool;
        this.blasts = blasts;
        this.crates = crates;
    }

    /**
     * Ends a shot on the ground.
     *
     * @param crop The crop.
     * @param owner The cart that shot it and whose box it did not leave, {@link Events#NO_CART} for none.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param directionX The horizontal part of its direction, any length.
     * @param directionY The vertical part of its direction, any length.
     */
    void land(Crop crop, int owner, double x, double y, double directionX, double directionY)
    {
        if (crops.get(crop).getKind() == CropKind.DRILL)
        {
            startBoring(crop, owner, x, y, directionX, directionY);
        }
        else
        {
            strike(crop, x, y);
        }
    }

    /**
     * Ends a shot on a cart, or one that does not bore on the ground.
     *
     * @param crop The crop.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     */
    void strike(Crop crop, double x, double y)
    {
        final CropData data = crops.get(crop);
        if (data.getKind() == CropKind.EARTH)
        {
            site.events().add(EventKind.HEAP, x, y, data.getRadius(), crop);
            site.ground().heap(x, y, data.getRadius(), carts.getAll(), crates);
            crates.wake();
        }
        else
        {
            blasts.burst(x, y, data.getBurst(), crop);
            if (data.getKind() == CropKind.CLUSTER)
            {
                split(crop, x, y);
            }
        }
    }

    /**
     * Ends a berry.
     *
     * @param crop The crop it comes from.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     */
    void burstBerry(Crop crop, double x, double y)
    {
        blasts.burst(x, y, crops.get(crop).getBerry(), crop);
    }

    /**
     * Plays a step of a borer: it digs its tunnel, and bursts at the end of its length, on rock, on a cart, or once out
     * of the ground.
     *
     * @param borer The borer.
     * @param stepSeconds The step, in seconds.
     */
    void bore(Flying borer, double stepSeconds)
    {
        final CropData data = crops.get(borer.getCrop());
        final double x = borer.getX();
        final double y = borer.getY();
        final double reach = data.getBoreRadius() + Tuning.TILE / 2.0;
        final double tipX = x + borer.getVelocityX() / data.getBoreSpeed() * reach;
        final double tipY = y + borer.getVelocityY() / data.getBoreSpeed() * reach;
        final boolean solid = site.ground().isSolid(tipX, tipY);
        borer.bore(data.getBoreSpeed() * stepSeconds);
        if (solid)
        {
            borer.setInside();
        }
        final boolean out = !solid && (borer.isInside() || borer.getBored() > Tuning.BORE_GRACE);
        final boolean rock = site.ground().isRock(x, y)
                             || site.ground().isRock((x + tipX) / 2.0, (y + tipY) / 2.0)
                             || site.ground().isRock(tipX, tipY);
        final boolean stopped = rock || touchesCart(borer, data.getBoreRadius());
        if (out || stopped || borer.getBored() >= data.getBoreLength())
        {
            pool.end(borer);
            blasts.burst(x, y, data.getBurst(), borer.getCrop());
        }
        else
        {
            site.ground().dig(x, y, data.getBoreRadius());
            crates.wake();
        }
    }

    /**
     * Starts to bore.
     *
     * @param crop The crop.
     * @param owner The cart that shot it and whose box it did not leave, {@link Events#NO_CART} for none.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param directionX The horizontal part of its direction, any length but {@code 0} with the vertical one.
     * @param directionY The vertical part of its direction.
     */
    private void startBoring(Crop crop, int owner, double x, double y, double directionX, double directionY)
    {
        final Flying borer = pool.addBorer(crop, owner, x, y);
        if (borer != null)
        {
            final CropData data = crops.get(crop);
            final double length = Math.sqrt(directionX * directionX + directionY * directionY);
            borer.throwAt(directionX / length * data.getBoreSpeed(), directionY / length * data.getBoreSpeed());
            site.events().add(EventKind.BORE, x, y, data.getBoreLength(), crop);
        }
    }

    /**
     * Throws the berries of a cluster up and apart, from the first one on the left to the last one on the right.
     *
     * @param crop The crop.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     */
    private void split(Crop crop, double x, double y)
    {
        final int count = crops.get(crop).getBerries();
        site.events().add(EventKind.SPLIT, x, y, count, crop);
        for (int i = 0; i < count; i++)
        {
            final Flying berry = pool.addShot(crop, FlyingState.BERRY, Events.NO_CART, x, y);
            if (berry != null)
            {
                final double side = count > 1 ? 2.0 * i / (count - 1) - 1.0 : 0.0;
                final double jitter = getRandom(-Tuning.BERRY_JITTER, Tuning.BERRY_JITTER);
                berry.throwAt(side * Tuning.BERRY_SPREAD + jitter,
                              getRandom(Tuning.BERRY_LIFT_LEAST, Tuning.BERRY_LIFT_MOST));
            }
        }
    }

    /**
     * Tells whether a borer touches a cart other than the one that shot it, forgotten once out of its box.
     *
     * @param borer The borer.
     * @param radius The radius of the tunnel, in meters.
     * @return {@code true} if it bursts on a cart.
     */
    private boolean touchesCart(Flying borer, double radius)
    {
        boolean touches = false;
        for (final Cart cart : carts.getAll())
        {
            final boolean near = cart.isAlive() && Blasts.getDistance(cart, borer.getX(), borer.getY()) < radius;
            if (cart.getIndex() != borer.getOwner())
            {
                touches |= near;
            }
            else if (!near)
            {
                borer.disown();
            }
        }
        return touches;
    }

    /**
     * Draws a number from the random source of the world.
     *
     * @param least The least value.
     * @param most The greatest value.
     * @return The number.
     */
    private double getRandom(double least, double most)
    {
        return site.space().getWorld().getRandomSource().nextDouble(least, most);
    }
}
