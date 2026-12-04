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
package com.b3dgs.lionengine.inventory;

/**
 * A quality of an {@link ItemCatalog}: an id the item definitions name, a display name and the color of the names of
 * its items in a description (REQ-INV-001, REQ-INV-009, ADR-0170, ADR-0174).
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param id The id, unique among the qualities of its catalog (never {@code null}, never empty).
 * @param name The display name (never {@code null}, never empty).
 * @param color The color, packed {@code 0xAARRGGBB}.
 * @since 11.0.0
 */
public record ItemQuality(String id, String name, int color)
{
    /**
     * Creates a quality.
     *
     * @param id The id, unique among the qualities of its catalog (never {@code null}, never empty).
     * @param name The display name (never {@code null}, never empty).
     * @param color The color, packed {@code 0xAARRGGBB}.
     * @throws IllegalArgumentException If the id or the name is {@code null} or empty.
     */
    public ItemQuality
    {
        ItemDefinition.checkText(id, "Quality id");
        ItemDefinition.checkText(name, "Name of quality " + id);
    }
}
