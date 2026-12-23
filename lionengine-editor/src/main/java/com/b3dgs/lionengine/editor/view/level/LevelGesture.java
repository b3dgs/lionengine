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
package com.b3dgs.lionengine.editor.view.level;

/**
 * What a group of tools of the level tab ({@link LevelTool.Group}) does with the left button, from the press to the
 * release: a gesture applies its own group to the level document. The {@link LevelTools} give each press to the
 * gesture of the selected tool; a gesture not in progress ignores a drag. Thread: the thread of the view.
 *
 * @since 11.0.0
 */
public interface LevelGesture
{
    /**
     * Starts a gesture of the selected tool, the one in progress dropped.
     *
     * @param press The pointer.
     * @return {@code true} if a gesture started, a tile was picked, an item was selected or a group was applied.
     */
    boolean press(LevelPress press);

    /**
     * Continues the gesture in progress over the cells, the button held; nothing by default.
     *
     * @param press The pointer.
     */
    default void drag(LevelPress press)
    {
        // Only the strokes of cells follow the drag; the others follow the pointer
    }

    /**
     * Follows the pointer, the button held or not; nothing by default.
     *
     * @param press The pointer.
     */
    default void point(LevelPress press)
    {
        // Only the tools of positions show something at the pointer
    }

    /**
     * Ends the gesture in progress and applies its group.
     *
     * @param press The pointer.
     * @return {@code true} if a group was applied to the document.
     */
    boolean release(LevelPress press);

    /**
     * Drops the gesture in progress and what it waits for.
     */
    void cancel();

    /**
     * Follows the level shown, just changed: the gesture in progress dropped by default.
     */
    default void update()
    {
        cancel();
    }

    /**
     * Tells whether a gesture is in progress.
     *
     * @return {@code true} from a press that started one to its end.
     */
    boolean isActive();
}
