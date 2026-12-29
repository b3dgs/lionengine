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

import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemDefinition;

/**
 * The crops of the catalog, by crop: their items and their numbers.
 *
 * @since 11.0.0
 */
public final class CropTable
{
    /** The items, by crop. */
    private final ItemDefinition[] definitions = new ItemDefinition[Crop.COUNT];
    /** The numbers, by crop. */
    private final CropData[] crops = new CropData[Crop.COUNT];

    /**
     * Reads the crops.
     *
     * @param catalog The catalog, that has the item of every crop.
     */
    CropTable(ItemCatalog catalog)
    {
        super();

        for (int i = 0; i < Crop.COUNT; i++)
        {
            definitions[i] = catalog.getDefinition(Crop.get(i).getId());
            crops[i] = new CropData(definitions[i]);
        }
    }

    /**
     * Returns the item of a crop.
     *
     * @param crop The crop.
     * @return Its definition in the catalog.
     */
    public ItemDefinition getDefinition(Crop crop)
    {
        return definitions[crop.ordinal()];
    }

    /**
     * Returns the numbers of a crop.
     *
     * @param crop The crop.
     * @return Its numbers.
     */
    public CropData get(Crop crop)
    {
        return crops[crop.ordinal()];
    }
}
