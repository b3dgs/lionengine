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
 * The blasts: they dig the ground, hurt the carts around and throw them away, the less the further, and destroy the
 * supply crates.
 */
final class Blasts
{
    /** What the blasts act on. */
    private final Site site;
    /** The carts. */
    private final Carts carts;
    /** The supply crates. */
    private final Crates crates;
    /** The carts that burst together. */
    private final boolean[] wrecks = new boolean[Tuning.CARTS];

    /**
     * Creates the blasts.
     *
     * @param site What they act on.
     * @param carts The carts.
     * @param crates The supply crates.
     */
    Blasts(Site site, Carts carts, Crates crates)
    {
        super();

        this.site = site;
        this.carts = carts;
        this.crates = crates;
    }

    /**
     * Bursts at a place.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param burst The strength.
     * @param crop The crop, {@code null} for a cart.
     * @return The number of carts hurt.
     */
    int burst(double x, double y, Burst burst, Crop crop)
    {
        site.events().add(EventKind.BLAST, x, y, burst.radius(), crop);
        site.ground().dig(x, y, burst.radius());
        crates.burst(x, y, burst.radius() * Tuning.BLAST_REACH);
        int hurt = 0;
        for (final Cart cart : carts.getAll())
        {
            if (cart.isAlive() && strike(cart, x, y, burst))
            {
                hurt++;
            }
        }
        return hurt;
    }

    /**
     * Bursts every cart left without health, together; called between two steps.
     *
     * @return {@code true} if one of the blasts hurt a cart still on the field.
     */
    boolean burstWrecks()
    {
        loseWrecks();
        int hurt = 0;
        for (final Cart cart : carts.getAll())
        {
            if (wrecks[cart.getIndex()])
            {
                hurt += burst(cart.getX(), cart.getY(), Burst.WRECK, null);
            }
        }
        crates.compact();
        return hurt > 0;
    }

    /**
     * Marks the carts left without health and loses them all, before any of their blasts.
     */
    private void loseWrecks()
    {
        for (final Cart cart : carts.getAll())
        {
            wrecks[cart.getIndex()] = cart.isAlive() && cart.getHealth() == 0;
            if (wrecks[cart.getIndex()])
            {
                carts.lose(cart, false);
            }
        }
    }

    /**
     * Hurts and throws a cart.
     *
     * @param cart The cart.
     * @param x The horizontal center of the blast, in meters.
     * @param y The vertical center of the blast, in meters.
     * @param burst The strength.
     * @return {@code true} if the cart is within the reach.
     */
    private boolean strike(Cart cart, double x, double y, Burst burst)
    {
        final double distance = getDistance(cart, x, y);
        final double part = burst.getPart(distance);
        if (part > 0.0)
        {
            final int damage = burst.getDamage(distance);
            cart.hurt(damage);
            site.events().add(EventKind.HURT, cart, damage);
            final double dx = cart.getX() - x;
            final double dy = cart.getY() - y;
            final double length = Math.sqrt(dx * dx + dy * dy);
            final double push = burst.push() * part;
            final double sideways = length > 0.0 ? dx / length : 0.0;
            final double upward = length > 0.0 ? dy / length : 1.0;
            cart.push(push * sideways, push * (upward + Tuning.BLAST_LIFT));
        }
        return part > 0.0;
    }

    /**
     * Returns the distance from a point to the box of a cart.
     *
     * @param cart The cart.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @return The distance to its nearest point, in meters, {@code 0} inside.
     */
    static double getDistance(Cart cart, double x, double y)
    {
        final double dx = Math.max(0.0, Math.abs(cart.getX() - x) - Tuning.CART_WIDTH / 2.0);
        final double dy = Math.max(0.0, Math.abs(cart.getY() - y) - Tuning.CART_HEIGHT / 2.0);
        return Math.sqrt(dx * dx + dy * dy);
    }
}
