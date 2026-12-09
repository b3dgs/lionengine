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
package com.b3dgs.lionengine.showcase;

/**
 * A row of a menu as the widgets of its page show it: the text of its label and of its value, read from the game at
 * each frame, and whether the platform offers it and it applies (REQ-UI-001 to REQ-UI-005, ADR-0225). Implemented by
 * the options of the menus of Neon Rally, Pearl Puff, Fox Hop and Grim Hollow; {@link MenuWidgets} makes one widget of
 * each.
 *
 * @param <G> The type of the game that holds the settings the row shows.
 * @since 11.0.0
 */
public interface MenuRow<G>
{
    /**
     * Returns the text of the label, in the language of the player.
     *
     * @param game The game.
     * @return The text.
     */
    String getLabel(G game);

    /**
     * Tells whether the row has a value that the left and right directions change: a stepped choice.
     *
     * @return {@code true} for a value, {@code false} for an action or a key.
     */
    boolean hasValue();

    /**
     * Tells whether the row binds a key: a button whose value shows the key, or {@code ...} while it is captured.
     *
     * @return {@code true} for a key.
     */
    boolean isKey();

    /**
     * Returns the text of the value: the value of a stepped row, the key of a key row.
     *
     * @param game The game.
     * @return The text, never read for an action.
     */
    String getValue(G game);

    /**
     * Tells whether the platform offers the row: a hidden widget when it does not.
     *
     * @param game The game.
     * @return {@code true} if the row is shown.
     */
    boolean isAvailable(G game);

    /**
     * Tells whether the row applies now: a disabled widget, dimmed and skipped, when it does not.
     *
     * @param game The game.
     * @return {@code true} if the row can be chosen.
     */
    boolean isActive(G game);

    /**
     * Tells whether one empty row of spacing is left above the row: the gap that separates the gameplay settings of a
     * main page from its main choices. The gap is not a row, nothing in it can be chosen, and it is not left above
     * the first row shown.
     *
     * @return {@code true} for a gap above the row, {@code false} by default.
     */
    default boolean isGapBefore()
    {
        return false;
    }
}
