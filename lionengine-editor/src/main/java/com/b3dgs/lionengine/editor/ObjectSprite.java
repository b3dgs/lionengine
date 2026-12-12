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

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The sprite a game draws the objects of an object definition file with (object-editors.md decision 8, ADR-0370): a
 * sprite sheet file and the name of one of its animations, given by the extension of the game to the
 * {@link EditorRegistry} ({@link EditorRegistry#addObjectSprite(ResourceKey, ResourceKey, String)}). Game data of the
 * launcher, never a member of the object file.
 *
 * @param sheet The key of the sprite sheet file, in the resources of the object file (never {@code null}).
 * @param animation The name of the animation of the sheet (never {@code null} or empty).
 * @since 11.0.0
 */
public record ObjectSprite(ResourceKey sheet, String animation)
{
    /**
     * Creates a sprite, for the registry.
     *
     * @param sheet The key of the sprite sheet file (never {@code null}).
     * @param animation The name of the animation of the sheet (never {@code null} or empty).
     * @return The sprite.
     * @throws IllegalArgumentException If the key is {@code null}, or the animation is {@code null} or empty.
     */
    static ObjectSprite of(ResourceKey sheet, String animation)
    {
        return new ObjectSprite(sheet, animation);
    }

    /**
     * Checks the sprite.
     *
     * @throws IllegalArgumentException If the key is {@code null}, or the animation is {@code null} or empty.
     */
    public ObjectSprite
    {
        if (sheet == null)
        {
            throw new IllegalArgumentException("Sheet key must not be null");
        }
        if (animation == null || animation.isEmpty())
        {
            throw new IllegalArgumentException("Animation name must not be empty: " + sheet);
        }
    }
}
