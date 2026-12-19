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

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The level a {@link LevelDrawing} draws over (ADR-0449): the key of its file, the resources it is read with, the
 * level as the view shows it and the selected object. A game whose drawing needs the files beside the level (a
 * placement file, the stage that names it, the types of its actors) reads them through the resources, by keys
 * relative to the key of the level. Immutable.
 *
 * @param key The key of the level file in the resources (never {@code null}).
 * @param resources The resources of the project, the level and the files beside it read through them in their state in
 *            the editor, a change not saved included (never {@code null}).
 * @param level The level as edited, as the view shows it (never {@code null}).
 * @param selected The object selected by the tools of the tab, one of the objects of the level (the same instance, so
 *            it may be compared with {@code ==}), {@code null} if no object is selected.
 * @since 11.0.0
 */
public record LevelShown(ResourceKey key, Resources resources, Level level, LevelObject selected)
{
    /**
     * Creates a level shown.
     *
     * @param key The key of the level file (never {@code null}).
     * @param resources The resources of the project (never {@code null}).
     * @param level The level as edited (never {@code null}).
     * @param selected The selected object, {@code null} for none.
     * @throws IllegalArgumentException If the key, the resources or the level is {@code null}.
     */
    public LevelShown
    {
        if (key == null || resources == null || level == null)
        {
            throw new IllegalArgumentException("Key, resources and level must not be null");
        }
    }
}
