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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The picture of a data file or of an object kind in the desktop editor: a cell of a sprite sheet (ADR-0630).
 *
 * <p>
 * Immutable.
 * </p>
 *
 * @param sheet The key of the sprite sheet file, in the resources of the file (never {@code null}).
 * @param animation The animation whose first frame is the picture, {@code null} for the cell.
 * @param cell The cell of the sheet when no animation is given, {@link #CHOSEN} to let the editor choose.
 * @since 11.0.0
 */
public record FileIcon(ResourceKey sheet, String animation, int cell)
{
    /** The cell the editor chooses: the first frame of the animation of an object at rest, else of the first one. */
    public static final int CHOSEN = -1;

    /**
     * Returns the picture the editor chooses in a sheet.
     *
     * @param sheet The key of the sprite sheet file (never {@code null}).
     * @return The picture.
     * @throws IllegalArgumentException If the key is {@code null}.
     */
    public static FileIcon of(ResourceKey sheet)
    {
        return new FileIcon(sheet, null, CHOSEN);
    }

    /**
     * Returns the picture of the sprite of an object: the first frame of its animation.
     *
     * @param sprite The sprite (never {@code null}).
     * @return The picture.
     * @throws IllegalArgumentException If the sprite is {@code null}.
     */
    public static FileIcon of(ObjectSprite sprite)
    {
        Checks.notNull(sprite, "Sprite");
        return new FileIcon(sprite.sheet(), sprite.animation(), CHOSEN);
    }

    /**
     * Checks the picture.
     *
     * @throws IllegalArgumentException If the key is {@code null}, the animation is empty, or the cell is below
     *             {@link #CHOSEN}.
     */
    public FileIcon
    {
        Checks.notNull(sheet, "Sheet key");
        if (animation != null && animation.isEmpty())
        {
            throw new IllegalArgumentException("Animation name must not be empty: " + sheet);
        }
        if (cell < CHOSEN)
        {
            throw new IllegalArgumentException("Cell of an icon must be positive or " + CHOSEN + ": " + cell);
        }
    }
}
