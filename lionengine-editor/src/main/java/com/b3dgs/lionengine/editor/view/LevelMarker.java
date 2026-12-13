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
package com.b3dgs.lionengine.editor.view;

import com.b3dgs.lionengine.level.LevelObject;

/**
 * An object of a registry id of the level a {@link LevelPreview} shows: a marker the overlay of the editor draws at the
 * position of the object, since the view never creates an object of a registry id, whose factory is game code
 * (level-format.md decision 19, ADR-0387).
 *
 * <p>
 * Its layer and its index name the object as the operations of a level document do
 * ({@code com.b3dgs.lionengine.edit.live.LevelEdits}); its position, its id and its name are those of its record.
 * </p>
 *
 * @param layer The index of its object layer in the level, from the bottom.
 * @param index The index of the object in its layer.
 * @param object The record of the object, of a registry id.
 * @param drawn {@code true} if the view draws the sprite the launcher pairs with its object kind at its position
 *            ({@link com.b3dgs.lionengine.editor.EditorRegistry#getKindSprite(String)}), {@code false} if the marker
 *            alone shows it.
 * @since 11.0.0
 */
public record LevelMarker(int layer, int index, LevelObject object, boolean drawn)
{
    /**
     * Creates a marker.
     *
     * @param layer The index of its object layer in the level, from {@code 0}.
     * @param index The index of the object in its layer, from {@code 0}.
     * @param object The record of the object, of a registry id (never {@code null}).
     * @param drawn {@code true} if the view draws the sprite of its object kind.
     * @throws IllegalArgumentException If an index is negative, or the object is {@code null} or of a file.
     */
    public LevelMarker
    {
        if (layer < 0 || index < 0)
        {
            throw new IllegalArgumentException("Negative index of a marker: " + layer + ", " + index);
        }
        if (object == null || object.id() == null)
        {
            throw new IllegalArgumentException("Not an object of a registry id: " + object);
        }
    }
}
