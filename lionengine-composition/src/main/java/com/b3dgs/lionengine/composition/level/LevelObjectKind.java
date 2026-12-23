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
package com.b3dgs.lionengine.composition.level;

/**
 * An object kind of a game, placed in its levels by a registry id (REQ-EDIT-008, ADR-0333, ADR-0383, level-format.md,
 * "Objects in a world"): what the factory registered under the id in the {@link com.b3dgs.lionengine.Registry} of the
 * object kinds of the game returns, from the values of a placed object, for {@link LevelObjects} to create it at the
 * position of the object.
 *
 * <p>
 * The factory ({@link com.b3dgs.lionengine.RegistryFactory}) reads the values of the object through the parameters of
 * its schema and returns a kind holding what it read; it creates nothing in the world. The builder then calls
 * {@link #create(double, double)} once, with the position of the object, and the kind creates the object in the world
 * of the builder, with the traits of the game:
 * </p>
 *
 * <pre>
 * kinds.register("game:monster", MONSTER, values -&gt;
 * {
 *     final String kind = KIND.read(values);
 *     return (x, y) -&gt; monsters.create(kind, x, y);
 * });
 * </pre>
 *
 * <p>
 * Called on the runtime thread, by the builder, outside an update and a flush of the world.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface LevelObjectKind
{
    /**
     * Creates the object in the world of the builder, pending until the next flush.
     *
     * @param x The horizontal position of the object in the level, in meters from its left.
     * @param y The vertical position of the object in the level, in meters from its bottom, Y up.
     * @return The ID of the object created, pending or alive in the world of the builder.
     */
    long create(double x, double y);
}
