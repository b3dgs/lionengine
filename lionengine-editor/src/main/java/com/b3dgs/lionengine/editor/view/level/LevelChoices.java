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

import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.level.LevelObject;

/**
 * What a front end offers to the gestures of a level, and what the user selected in it (ADR-0480): the palettes of the
 * desktop editor. Thread: the one of the view.
 *
 * @param tiles The tiles (never {@code null}).
 * @param classes The classes of the brush (never {@code null}).
 * @param blocks The blocks (never {@code null}).
 * @param mark Gives the selected mark, a bit from {@code 0} to {@code 31} (never {@code null}).
 * @param definition Gives an object of the selected definition, its file or its id, {@code null} if none is selected
 *            (never {@code null}).
 * @since 11.0.0
 */
public record LevelChoices(TileChoices tiles,
                           ClassChoices classes,
                           BlockChoices blocks,
                           IntSupplier mark,
                           Supplier<LevelObject> definition)
{
    /**
     * Creates the choices.
     *
     * @param tiles The tiles (never {@code null}).
     * @param classes The classes of the brush (never {@code null}).
     * @param blocks The blocks (never {@code null}).
     * @param mark Gives the selected mark (never {@code null}).
     * @param definition Gives an object of the selected definition (never {@code null}).
     * @throws IllegalArgumentException If a value is {@code null}.
     */
    public LevelChoices
    {
        Checks.notNull(tiles, "Tiles");
        Checks.notNull(classes, "Classes");
        Checks.notNull(blocks, "Blocks");
        Checks.notNull(mark, "Mark");
        Checks.notNull(definition, "Definition");
    }
}
