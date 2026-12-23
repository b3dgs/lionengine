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
 * An object layer of a level (ADR-0380, level-format.md, "Level and layers"): the objects placed in it, its named
 * shapes, and its entries, checkpoints and exits (REQ-EDIT-014, ADR-0428), each in the order of the file.
 *
 * <p>
 * The names of the entries and the orders of the checkpoints are unique in the whole level ({@link Level} checks
 * them). Immutable: any thread may read it.
 * </p>
 *
 * @param name The name of the layer, unique in its level.
 * @param objects The objects, in the order of the file; unmodifiable.
 * @param shapes The shapes, in the order of the file; unmodifiable.
 * @param entries The entries, in the order of the file; unmodifiable.
 * @param checkpoints The checkpoints, in the order of the file; unmodifiable.
 * @param exits The exits, in the order of the file; unmodifiable.
 * @since 11.0.0
 */
public record ObjectLayer(String name,
                          List<LevelObject> objects,
                          List<LevelShape> shapes,
                          List<LevelEntry> entries,
                          List<LevelCheckpoint> checkpoints,
                          List<LevelExit> exits) implements LevelLayer
{
    /**
     * Creates an object layer.
     *
     * @param name The name of the layer, unique in its level (never {@code null} or empty).
     * @param objects The objects (never {@code null}, without {@code null}); copied.
     * @param shapes The shapes (never {@code null}, without {@code null}); copied.
     * @param entries The entries (never {@code null}, without {@code null}); copied.
     * @param checkpoints The checkpoints (never {@code null}, without {@code null}); copied.
     * @param exits The exits (never {@code null}, without {@code null}); copied.
     * @throws IllegalArgumentException If an argument or an element is {@code null}, or the name is empty.
     */
    public ObjectLayer
    {
        LevelChecks.checkName(name, "Name");
        objects = LevelChecks.copy(objects, "Objects");
        shapes = LevelChecks.copy(shapes, "Shapes");
        entries = LevelChecks.copy(entries, "Entries");
        checkpoints = LevelChecks.copy(checkpoints, "Checkpoints");
        exits = LevelChecks.copy(exits, "Exits");
    }

    /**
     * Creates an object layer without entry, checkpoint or exit.
     *
     * @param name The name of the layer, unique in its level (never {@code null} or empty).
     * @param objects The objects (never {@code null}, without {@code null}); copied.
     * @param shapes The shapes (never {@code null}, without {@code null}); copied.
     * @throws IllegalArgumentException If an argument or an element is {@code null}, or the name is empty.
     */
    public ObjectLayer(String name, List<LevelObject> objects, List<LevelShape> shapes)
    {
        this(name, objects, shapes, List.of(), List.of(), List.of());
    }
}
