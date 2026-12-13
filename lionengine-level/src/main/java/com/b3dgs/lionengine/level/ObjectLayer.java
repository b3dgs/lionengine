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
package com.b3dgs.lionengine.level;

import java.util.List;

/**
 * An object layer of a level (ADR-0380, decision 7 of the level format): the objects placed in it and its named
 * shapes, in the order of the file.
 *
 * <p>
 * Immutable: any thread may read it.
 * </p>
 *
 * @param name The name of the layer, unique in its level.
 * @param objects The objects, in the order of the file; unmodifiable.
 * @param shapes The shapes, in the order of the file; unmodifiable.
 * @since 11.0.0
 */
public record ObjectLayer(String name, List<LevelObject> objects, List<LevelShape> shapes) implements LevelLayer
{
    /**
     * Creates an object layer.
     *
     * @param name The name of the layer, unique in its level (never {@code null} or empty).
     * @param objects The objects (never {@code null}, without {@code null}); copied.
     * @param shapes The shapes (never {@code null}, without {@code null}); copied.
     * @throws IllegalArgumentException If an argument or an element is {@code null}, or the name is empty.
     */
    public ObjectLayer
    {
        LevelChecks.checkName(name, "Name");
        objects = LevelChecks.copy(objects, "Objects");
        shapes = LevelChecks.copy(shapes, "Shapes");
    }
}
