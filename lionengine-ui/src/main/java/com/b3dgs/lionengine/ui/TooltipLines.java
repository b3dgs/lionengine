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
package com.b3dgs.lionengine.ui;

/**
 * The lines a {@link TooltipBox} draws, each with its color, read at each frame (REQ-UI-007, REQ-INV-014, ADR-0477).
 *
 * <p>
 * Implemented by who shows a tooltip: the {@link UiScreen} over the tooltip text of a widget, the inventory interface
 * over the description of an item, or a game that shows a box of its own. Reading a line allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public interface TooltipLines
{
    /**
     * Returns the number of lines.
     *
     * @return The number, at least {@code 0}.
     */
    int size();

    /**
     * Returns the text of a line, read before the next call: the same instance may be reused for each line.
     *
     * @param index The index of the line, from {@code 0} at the top to {@link #size()} excluded.
     * @return The text, without line break (never {@code null}, may be empty).
     */
    CharSequence getText(int index);

    /**
     * Returns the color of a line.
     *
     * @param index The index of the line, from {@code 0} at the top to {@link #size()} excluded.
     * @return The tint of its glyphs, packed {@code 0xAARRGGBB}.
     */
    int getColor(int index);
}
