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
 * The rows of a {@link ListBox}, given by the game: a save slot, a resolution, a level (REQ-UI-005, ADR-0198 decision
 * 6, ADR-0213).
 *
 * <p>
 * The list reads the source at each update and frame of its screen and never copies it: the game may add, remove or
 * change rows at any time, the list bringing its selection and its first visible row back into the new number of rows.
 * {@link #get(int, StringBuilder)} writes the text of one row into a builder the list owns and empties before each
 * call, so that drawing a row allocates nothing. Called on the runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface ListRows
{
    /**
     * Returns the number of rows.
     *
     * @return The number of rows, at least {@code 0}; {@code 0} for an empty list.
     */
    int size();

    /**
     * Writes the text of a row, without allocation: the text is appended to the builder, which the list emptied and
     * reads once the call returns; the builder must not be kept.
     *
     * @param index The index of the row, in {@code [0, size())}.
     * @param builder The builder of the list, empty, to append the text to (never {@code null}).
     */
    void get(int index, StringBuilder builder);
}
