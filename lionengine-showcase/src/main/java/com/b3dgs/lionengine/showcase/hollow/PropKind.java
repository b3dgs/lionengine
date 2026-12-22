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

/**
 * What stands in the hollow beside the tiles: each is an object of the map, drawn among the walkers by its foot.
 *
 * @since 11.0.0
 */
public enum PropKind
{
    /** A tree in leaf: only its trunk stops the walkers, who pass behind its top. */
    TREE("tree", true),
    /** A dead tree, as the tree. */
    DEAD_TREE("dead_tree", true),
    /** A barrel: it stops the walkers until it is broken, and leaves what it held. */
    BARREL("barrel", true),
    /** A fire: nothing stops there, and who stands in it burns. */
    FIRE("fire", false);

    /**
     * Finds a kind by its name in the level.
     *
     * @param name The name.
     * @return The kind.
     * @throws IllegalArgumentException If no kind has this name.
     */
    static PropKind of(String name)
    {
        for (final PropKind kind : values())
        {
            if (kind.label.equals(name))
            {
                return kind;
            }
        }
        throw new IllegalArgumentException("Unknown prop: " + name);
    }

    /** Name in the level. */
    private final String label;
    /** {@code true} if it stops the walkers. */
    private final boolean standing;

    /**
     * Creates a kind.
     *
     * @param label The name in the level.
     * @param standing {@code true} if it stops the walkers.
     */
    PropKind(String label, boolean standing)
    {
        this.label = label;
        this.standing = standing;
    }

    /**
     * Returns the name of the kind in the level.
     *
     * @return The name.
     */
    String getLabel()
    {
        return label;
    }

    /**
     * Tells whether the kind stops the walkers.
     *
     * @return {@code true} for the trees and the barrels.
     */
    public boolean isStanding()
    {
        return standing;
    }
}
