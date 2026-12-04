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
 * One line of the description of an item, given by an {@link ItemDescriber}: a text and its color (REQ-INV-009,
 * ADR-0170).
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param text The text (never {@code null}, may be empty).
 * @param color The color of the text, packed {@code 0xAARRGGBB}.
 * @since 11.0.0
 */
public record DescriptionLine(String text, int color)
{
    /**
     * Creates a line.
     *
     * @param text The text (never {@code null}, may be empty).
     * @param color The color of the text, packed {@code 0xAARRGGBB}.
     * @throws IllegalArgumentException If the text is {@code null}.
     */
    public DescriptionLine
    {
        if (text == null)
        {
            throw new IllegalArgumentException("Text of a description line must not be null");
        }
    }
}
