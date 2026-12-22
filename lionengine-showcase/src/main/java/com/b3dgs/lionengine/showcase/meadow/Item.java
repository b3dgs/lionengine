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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Game trait of what the fox picks up by touching it: a heart out of a bonus block, or the den that ends the level.
 *
 * @since 11.0.0
 */
public final class Item
{
    /** Type of the trait. */
    static final TraitType<Item> TYPE = new TraitType<>()
    {
        @Override
        public Item create()
        {
            return new Item();
        }

        @Override
        public void reset(Item trait)
        {
            trait.goal = false;
        }
    };

    /** {@code true} for the den, {@code false} for a heart. */
    private boolean goal;

    /**
     * Creates the trait.
     */
    Item()
    {
        super();
    }

    /**
     * Tells whether the item is the den.
     *
     * @return {@code true} for the den, {@code false} for a heart.
     */
    public boolean isGoal()
    {
        return goal;
    }

    /**
     * Sets whether the item is the den.
     *
     * @param goal {@code true} for the den, {@code false} for a heart.
     */
    void setGoal(boolean goal)
    {
        this.goal = goal;
    }
}
