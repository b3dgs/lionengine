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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ui.InventoryPanel;
import com.b3dgs.lionengine.inventory.ui.InventoryUiListener;
import com.b3dgs.lionengine.showcase.hollow.Stage;

/**
 * What the inventory screen asks of the game: the listener of the screen of the engine, for {@link BagScreen}.
 *
 * <p>
 * The buttons of the bag and of the backpack ask to open or close the backpack, the sort button sorts it, a thing used
 * goes to the rules of the hunt, and a thing put outside the panels is thrown on the ground toward the pointer, unless
 * the hunt is over. What happened is kept as flags until {@link #take()}.
 * </p>
 */
final class BagActions implements InventoryUiListener
{
    /** The backpack is to be opened or closed. */
    static final int TOGGLE = 1;
    /** An item was thrown on the ground. */
    static final int TOSSED = 2;

    /** Button of the bag. */
    private static final String BAG = "bag";
    /** Button closing the backpack. */
    private static final String CLOSE = "close";
    /** Button sorting the backpack. */
    private static final String SORT = "sort";

    /** The hunt. */
    private Stage stage;
    /** Horizontal coordinate of the pointer in the world, in meters. */
    private double aimX;
    /** Vertical coordinate of the pointer in the world, in meters. */
    private double aimY;
    /** What happened since the last call of {@link #take()}. */
    private int flags;

    /**
     * Creates the listener.
     */
    BagActions()
    {
        super();
    }

    /**
     * Sets the hunt.
     *
     * @param hunt The hunt.
     */
    void bind(Stage hunt)
    {
        stage = hunt;
        flags = 0;
    }

    /**
     * Sets where the pointer is in the world.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    void aim(double x, double y)
    {
        aimX = x;
        aimY = y;
    }

    /**
     * Takes what happened.
     *
     * @return The flags raised since the last call.
     */
    int take()
    {
        final int taken = flags;
        flags = 0;
        return taken;
    }

    @Override
    public void onButtonPressed(InventoryPanel panel, String button)
    {
        if (SORT.equals(button))
        {
            stage.getBag().getBackpack().sort();
        }
        else if (BAG.equals(button) || CLOSE.equals(button))
        {
            flags |= TOGGLE;
        }
    }

    @Override
    public void onItemUsed(InventoryPanel panel, Item item)
    {
        stage.use(item);
    }

    @Override
    public boolean onItemOffered(Item item)
    {
        final boolean taken = !stage.isOver();
        if (taken)
        {
            stage.toss(item, aimX, aimY);
            flags |= TOSSED;
        }
        return taken;
    }
}
