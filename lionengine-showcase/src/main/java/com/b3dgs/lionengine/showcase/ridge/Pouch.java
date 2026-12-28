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

import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;

/**
 * The crops a crew has left, one stack each in an inventory. The crops without stock are always there.
 *
 * @since 11.0.0
 */
public final class Pouch
{
    /** Count of a crop never used up. */
    public static final int UNLIMITED = -1;

    /** The crops. */
    private final CropTable crops;
    /** The stacks. */
    private final Inventory inventory = new Inventory(Crop.COUNT, 1);

    /**
     * Creates the pouch with the stock of the start of a match.
     *
     * @param crops The crops.
     */
    Pouch(CropTable crops)
    {
        super();

        this.crops = crops;
        for (int i = 0; i < Crop.COUNT; i++)
        {
            final Crop crop = Crop.get(i);
            if (crops.get(crop).isLimited())
            {
                add(crop, crops.get(crop).getStock());
            }
        }
    }

    /**
     * Returns the count of a crop.
     *
     * @param crop The crop.
     * @return Its count, {@link #UNLIMITED} for a crop never used up.
     */
    public int getCount(Crop crop)
    {
        return crops.get(crop).isLimited() ? inventory.count(crops.getDefinition(crop)) : UNLIMITED;
    }

    /**
     * Tells whether a crop is left.
     *
     * @param crop The crop.
     * @return {@code true} if it may be shot.
     */
    public boolean has(Crop crop)
    {
        return getCount(crop) != 0;
    }

    /**
     * Uses one of a crop.
     *
     * @param crop The crop.
     * @return {@code true} if it was left, one less now unless it is never used up.
     */
    boolean use(Crop crop)
    {
        return !crops.get(crop).isLimited() || inventory.take(crops.getDefinition(crop), 1);
    }

    /**
     * Adds a crop, up to a full stack.
     *
     * @param crop The crop, one that is used up.
     * @param count The count added, at least {@code 1}.
     */
    void add(Crop crop, int count)
    {
        final int room = crops.getDefinition(crop).getMaxStack() - getCount(crop);
        if (room > 0)
        {
            inventory.add(new Item(crops.getDefinition(crop), Math.min(room, count)));
        }
    }
}
