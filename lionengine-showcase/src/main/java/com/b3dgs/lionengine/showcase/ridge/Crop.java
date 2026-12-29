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
 * The crops the carts throw, in the order of the bar, each bound to an item of the catalog, whose numbers are read with
 * {@link CropTable#get(Crop)}.
 *
 * @since 11.0.0
 */
public enum Crop
{
    /** The plain shell, never used up. */
    APPLE("apple"),
    /** Bursts into berries. */
    GRAPES("grapes"),
    /** Bounces, then bursts. */
    CHESTNUT("chestnut"),
    /** Bores, then bursts. */
    CARROT("carrot"),
    /** The largest blast, thrown the shortest. */
    PUMPKIN("pumpkin"),
    /** Raises the ground. */
    CLOD("clod"),
    /** Throws the cart. */
    BEAN("bean");

    /** Number of crops. */
    public static final int COUNT = 7;
    /** The crops, read once. */
    private static final Crop[] VALUES = values();

    /**
     * Returns the crop at a place of the bar.
     *
     * @param index The place, from {@code 0} to {@value #COUNT} excluded.
     * @return The crop.
     */
    public static Crop get(int index)
    {
        return VALUES[index];
    }

    /** The id of the item in the catalog. */
    private final String id;

    /**
     * Creates the crop.
     *
     * @param id The id of the item in the catalog.
     */
    Crop(String id)
    {
        this.id = id;
    }

    /**
     * Returns the id of the item in the catalog.
     *
     * @return The id.
     */
    public String getId()
    {
        return id;
    }
}
