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
 * An attribute declaration of an {@link ItemCatalog}: an id the item definitions give a value to, the label and the
 * color of its line in a description (REQ-INV-001, REQ-INV-009, ADR-0170, ADR-0174).
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param id The id, unique among the attributes of its catalog (never {@code null}, never empty).
 * @param label The label written before the value (never {@code null}, never empty).
 * @param color The color of the line, packed {@code 0xAARRGGBB}.
 * @since 11.0.0
 */
public record ItemAttribute(String id, String label, int color)
{
    /**
     * Creates an attribute declaration.
     *
     * @param id The id, unique among the attributes of its catalog (never {@code null}, never empty).
     * @param label The label written before the value (never {@code null}, never empty).
     * @param color The color of the line, packed {@code 0xAARRGGBB}.
     * @throws IllegalArgumentException If the id or the label is {@code null} or empty.
     */
    public ItemAttribute
    {
        ItemDefinition.checkText(id, "Attribute id");
        ItemDefinition.checkText(label, "Label of attribute " + id);
    }
}
