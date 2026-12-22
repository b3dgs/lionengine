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
package com.b3dgs.lionengine.examples.ecs;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The levels of the game of {@link BombEditor}, loaded with the schema of their properties.
 */
final class BombLevels
{
    /**
     * Private constructor.
     */
    private BombLevels()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads a level.
     *
     * @param resources The resources of the level.
     * @param key The key of the level file.
     * @return The level.
     */
    static Level load(Resources resources, ResourceKey key)
    {
        return new LevelLoader(resources).withProperties(BombEditor.getLevelProperties()).load(key);
    }
}
