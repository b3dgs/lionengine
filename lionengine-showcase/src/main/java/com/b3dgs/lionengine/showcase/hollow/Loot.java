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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.inventory.Item;

/**
 * The trait of an item lying on the ground.
 *
 * <p>
 * An item the soldier left there (thrown out of its backpack, or found with no room for it) is not picked up again
 * until the soldier walked away from it, so that it does not come back at once.
 * </p>
 *
 * @since 11.0.0
 */
public final class Loot
{
    /** Type of the trait. */
    public static final TraitType<Loot> TYPE = new TraitType<>()
    {
        @Override
        public Loot create()
        {
            return new Loot();
        }

        @Override
        public void reset(Loot trait)
        {
            trait.item = null;
            trait.left = false;
            trait.age = 0.0;
        }
    };

    /** The item, {@code null} while the trait is not used. */
    private Item item;
    /** {@code true} while the soldier left it there and did not walk away yet. */
    private boolean left;
    /** Time on the ground, in seconds. */
    private double age;

    /**
     * Creates an empty trait.
     */
    public Loot()
    {
        super();
    }

    /**
     * Lays an item.
     *
     * @param laid The item, in no inventory and no slot.
     * @param byHand {@code true} if the soldier left it there.
     */
    public void lay(Item laid, boolean byHand)
    {
        item = laid;
        left = byHand;
        age = 0.0;
    }

    /**
     * Advances the time on the ground.
     *
     * @param seconds The step, in seconds.
     */
    public void tick(double seconds)
    {
        age += seconds;
    }

    /**
     * Sets whether the soldier left the item there.
     *
     * @param byHand {@code true} to keep it on the ground until the soldier walks away.
     */
    public void setLeft(boolean byHand)
    {
        left = byHand;
    }

    /**
     * Tells whether the soldier left the item there.
     *
     * @return {@code true} while it is not to be picked up.
     */
    public boolean isLeft()
    {
        return left;
    }

    /**
     * Returns the item.
     *
     * @return The item.
     */
    public Item getItem()
    {
        return item;
    }

    /**
     * Returns the time on the ground.
     *
     * @return The time, in seconds.
     */
    public double getAge()
    {
        return age;
    }
}
