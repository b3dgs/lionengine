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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.dynamics.RigidContact;
import com.b3dgs.lionengine.dynamics.RigidContactListener;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * The supply crates: where they fall, what they give, who takes them, and what destroys them.
 */
final class Crates implements RigidContactListener
{
    /** Columns under a crate, one more on each side. */
    private static final int COLUMNS = 5;
    /** Height of a crate that starts to fall, just over the map, in meters. */
    private static final double SKY = Tuning.HEIGHT + Tuning.CRATE_SIDE;

    /** What the crates act on. */
    private final Site site;
    /** The carts. */
    private final Carts carts;
    /** The crops of each crew. */
    private final Pouch[] pouches;
    /** The crates, those on the field first. */
    private final Crate[] all = new Crate[Tuning.CRATES];
    /** The shape of a crate, copied by its body. */
    private final OrientedBox shape = new OrientedBox(0.0,
                                                      0.0,
                                                      Tuning.CRATE_SIDE / 2.0,
                                                      Tuning.CRATE_SIDE / 2.0,
                                                      0.0);
    /** Number of crates, those gone in the step included. */
    private int count;

    /**
     * Creates the crates, none on the field.
     *
     * @param site What they act on.
     * @param carts The carts.
     * @param pouches The crops of each crew, shared with the caller.
     */
    private Crates(Site site, Carts carts, Pouch[] pouches)
    {
        super();

        this.site = site;
        this.carts = carts;
        this.pouches = pouches;
        for (int i = 0; i < all.length; i++)
        {
            all[i] = new Crate();
        }
    }

    /**
     * Creates the crates of a match, none on the field, told their contacts by the world.
     *
     * @param site What they act on.
     * @param carts The carts.
     * @param pouches The crops of each crew, shared with the caller.
     * @return The crates.
     */
    static Crates create(Site site, Carts carts, Pouch[] pouches)
    {
        final Crates crates = new Crates(site, carts, pouches);
        site.space().getPipeline().addContactListener(crates);
        return crates;
    }

    /**
     * Drops a crate from the sky, unless the field has its most or no place is left. Its place and its content are
     * drawn from the random source of the world; it comes nearer to the carts only when no place is far from all.
     */
    void drop()
    {
        if (count < all.length)
        {
            final RandomSource random = site.space().getWorld().getRandomSource();
            final int wanted = random.nextInt(0, Tuning.COLUMNS - 1);
            int column = -1;
            for (double gap = Tuning.CRATE_GAP; column < 0 && gap >= Tuning.CRATE_GAP_LEAST; gap -= Tuning.TILE)
            {
                column = findPlace(wanted, gap);
            }
            final int content = random.nextInt(0, Tuning.CRATE_CONTENTS - 1);
            if (column >= 0)
            {
                final double x = column * Tuning.TILE + Tuning.TILE / 2.0;
                enter(x, content > 0 && content < Crop.COUNT ? Crop.get(content) : null);
                site.events().add(EventKind.CRATE, x, SKY, 0.0, null);
            }
        }
    }

    /**
     * Makes a crate.
     *
     * @param x The horizontal center, in meters.
     * @param content The crop it gives, {@code null} for a repair.
     */
    void enter(double x, Crop content)
    {
        final Space space = site.space();
        final long id = space.create(x, SKY, Tuning.CRATE_SIDE, Tuning.CRATE_SIDE);
        final RigidBody body = space.getBodies().add(id);
        body.setShape(shape);
        body.setSwept(true);
        all[count].enter(id, space.getPlaces().getStaged(id), body, content);
        count++;
    }

    /**
     * Finds the good place nearest to a column.
     *
     * @param wanted The column.
     * @param gap The least distance to a cart, in meters.
     * @return The column of the place, {@code -1} without any.
     */
    private int findPlace(int wanted, double gap)
    {
        int found = -1;
        for (int offset = 0; offset < Tuning.COLUMNS && found < 0; offset++)
        {
            if (isGood(wanted + offset, gap))
            {
                found = wanted + offset;
            }
            else if (isGood(wanted - offset, gap))
            {
                found = wanted - offset;
            }
        }
        return found;
    }

    /**
     * Tells whether a crate may fall on a column.
     *
     * @param column The column.
     * @param gap The least distance to a cart, in meters.
     * @return {@code true} on dry and nearly flat ground, far from every cart and from the other crates.
     */
    private boolean isGood(int column, double gap)
    {
        final double x = column * Tuning.TILE + Tuning.TILE / 2.0;
        boolean good = column >= COLUMNS / 2 && column < Tuning.COLUMNS - COLUMNS / 2;
        for (int i = 0; i < Tuning.CARTS && good; i++)
        {
            final Cart cart = carts.getAll()[i];
            good = !cart.isAlive() || Math.abs(cart.getX() - x) >= gap;
        }
        for (int i = 0; i < count && good; i++)
        {
            good = Math.abs(all[i].getX() - x) >= Tuning.CRATE_SIDE * 2.0;
        }
        return good && isDry(column);
    }

    /**
     * Tells whether the ground of a place is dry, also after the next tide, and nearly flat.
     *
     * @param column The column of the middle of the place.
     * @return {@code true} if a crate may lie on it.
     */
    private boolean isDry(int column)
    {
        double lowest = Tuning.HEIGHT;
        double highest = 0.0;
        for (int i = 0; i < COLUMNS; i++)
        {
            final double surface = site.ground().getSurface(column - COLUMNS / 2 + i);
            lowest = Math.min(lowest, surface);
            highest = Math.max(highest, surface);
        }
        return lowest >= site.water().getTarget() + Tuning.DRY_HEIGHT
               && highest - lowest <= Tuning.STEP_TILES * Tuning.TILE;
    }

    /**
     * Plays a step of the crates: a cart that touches one takes it, the water sinks it.
     */
    void update()
    {
        for (int i = 0; i < count; i++)
        {
            final Crate crate = all[i];
            if (crate.isActive() && site.space().getWorld().isAlive(crate.getId()))
            {
                final Cart cart = findCart(crate);
                if (cart != null)
                {
                    give(crate, cart);
                    remove(crate);
                }
                else if (crate.getY() <= site.water().getLevel())
                {
                    site.events().add(EventKind.SPLASH, crate.getX(), site.water().getLevel(), 0.0, null);
                    remove(crate);
                }
            }
        }
    }

    /**
     * Destroys the crates a blast reaches, and lets the others move again: the ground changed.
     *
     * @param x The horizontal center of the blast, in meters.
     * @param y The vertical center of the blast, in meters.
     * @param reach The distance it reaches, in meters.
     */
    void burst(double x, double y, double reach)
    {
        for (int i = 0; i < count; i++)
        {
            final Crate crate = all[i];
            if (crate.isActive())
            {
                final double dx = Math.max(0.0, Math.abs(crate.getX() - x) - Tuning.CRATE_SIDE / 2.0);
                final double dy = Math.max(0.0, Math.abs(crate.getY() - y) - Tuning.CRATE_SIDE / 2.0);
                if (dx * dx + dy * dy < reach * reach)
                {
                    remove(crate);
                }
            }
        }
        wake();
    }

    /**
     * Lets the crates move again after a change of the ground.
     */
    void wake()
    {
        for (int i = 0; i < count; i++)
        {
            if (all[i].isActive())
            {
                all[i].wake();
            }
        }
    }

    /**
     * Puts the crates on the field first, in their order; called between two steps.
     */
    void compact()
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            final Crate crate = all[i];
            if (crate.isActive())
            {
                all[i] = all[kept];
                all[kept] = crate;
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Tells whether a crate falls under its parachute.
     *
     * @return {@code true} until every crate landed.
     */
    boolean isFalling()
    {
        boolean falling = false;
        for (int i = 0; i < count; i++)
        {
            falling |= all[i].isFalling();
        }
        return falling;
    }

    /**
     * Tells whether every crate is at rest.
     *
     * @return {@code true} without a crate that moves.
     */
    boolean isResting()
    {
        boolean resting = true;
        for (int i = 0; i < count; i++)
        {
            resting &= all[i].isResting();
        }
        return resting;
    }

    /**
     * Returns the number of crates.
     *
     * @return The number, up to {@value Tuning#CRATES}.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns a crate.
     *
     * @param index The index, from {@code 0} to {@link #getCount()} excluded.
     * @return The crate.
     */
    Crate get(int index)
    {
        return all[index];
    }

    /**
     * Finds a cart that touches a crate.
     *
     * @param crate The crate.
     * @return The first cart with health left over it, {@code null} for none.
     */
    private Cart findCart(Crate crate)
    {
        Cart found = null;
        for (final Cart cart : carts.getAll())
        {
            final boolean over = Math.abs(cart.getX() - crate.getX()) < (Tuning.CART_WIDTH + Tuning.CRATE_SIDE) / 2.0
                                 && Math.abs(cart.getY() - crate.getY()) < (Tuning.CART_HEIGHT + Tuning.CRATE_SIDE)
                                                                           / 2.0;
            if (over && found == null && cart.isAlive() && cart.getHealth() > 0)
            {
                found = cart;
            }
        }
        return found;
    }

    /**
     * Gives the content of a crate to a cart.
     *
     * @param crate The crate.
     * @param cart The cart.
     */
    private void give(Crate crate, Cart cart)
    {
        final Crop crop = crate.getContent();
        final int value;
        if (crop == null)
        {
            final int health = cart.getHealth();
            cart.repair(Tuning.CRATE_REPAIR);
            value = cart.getHealth() - health;
        }
        else
        {
            value = crop == Crop.GRAPES || crop == Crop.CHESTNUT ? Tuning.CRATE_MANY : 1;
            pouches[cart.getCrew()].add(crop, value);
        }
        site.events().add(EventKind.PICKUP, crate.getX(), crate.getY(), value, crop, cart.getIndex());
    }

    /**
     * Takes a crate off the field.
     *
     * @param crate The crate.
     */
    private void remove(Crate crate)
    {
        site.space().getWorld().remove(crate.leave());
    }

    @Override
    public void onBegin(RigidContact contact)
    {
        for (int i = 0; i < count && contact.isTile(); i++)
        {
            final Crate crate = all[i];
            if (crate.isActive() && crate.getId() == contact.getObjectA() && crate.isFalling())
            {
                crate.land();
                site.events().add(EventKind.CRATE_LANDED, crate.getX(), crate.getY(), 0.0, null);
            }
        }
    }

    @Override
    public void onEnd(RigidContact contact)
    {
        // A crate thrown again off the ground falls without a parachute.
    }
}
