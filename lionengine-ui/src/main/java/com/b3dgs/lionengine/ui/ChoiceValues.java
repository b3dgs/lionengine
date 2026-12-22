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
 * The values of a {@link Choice}, given by the game: the resolutions of the screen, the languages installed, an option
 * the game steps itself (REQ-UI-005, ADR-0467).
 *
 * <p>
 * The choice reads the source at each update and frame of its screen and never copies it, as a {@link ListBox} reads
 * its {@link ListRows}: the game may add, remove or change values at any time, the choice bringing its index back into
 * the new number of values. A game that keeps the current value itself, with its own next and previous, answers {@link
 * #UNCOUNTED} to {@link #size()}: the choice then has no index, shows the text of the index {@code 0}, and each step
 * only tells the listener its direction ({@link UiListener#onStepped(Widget, int)}). Called on the runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface ChoiceValues
{
    /** Number of values of a source whose current value the game keeps and steps itself. */
    int UNCOUNTED = -1;

    /**
     * Returns the number of values.
     *
     * @return The number of values, at least {@code 0} ({@code 0} shows an empty text and never changes), or
     *         {@link #UNCOUNTED} when the game steps the value itself.
     */
    int size();

    /**
     * Writes the text of a value, without allocation: the text is appended to the builder, which the choice emptied and
     * reads once the call returns; the builder must not be kept.
     *
     * @param index The index of the value, in {@code [0, size())}; {@code 0}, the current value of the game, for an
     *            {@link #UNCOUNTED} source.
     * @param builder The builder of the choice, empty, to append the text to (never {@code null}).
     */
    void get(int index, StringBuilder builder);
}
