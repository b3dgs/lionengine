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
package com.b3dgs.lionengine.editor.swing.checkpoint;

import java.util.Objects;

import com.b3dgs.lionengine.editor.swing.GroundSurface;
import com.b3dgs.lionengine.editor.swing.GroundSurfaces;

/**
 * How a game uses the start and the checkpoints of its levels.
 *
 * @param surfaces Where the player stands in the cells of the game: a new checkpoint is put on the ground.
 * @param start The name of the entry where the level starts.
 * @param feet The height of the restart over the bottom of the cell of its ground, tiles.
 * @param height The height of the area of a new checkpoint, tiles: a high one is met by a jump too.
 * @since 11.0.0
 */
public record CheckpointRules(GroundSurfaces surfaces, String start, double feet, int height)
{
    /** The height of an area. */
    private static final int AREA = 4;

    /**
     * Creates the rules.
     *
     * @throws NullPointerException If the surfaces or the start is {@code null}.
     * @throws IllegalArgumentException If the height is not at least 1, or the feet not a number.
     * @since 11.0.0
     */
    public CheckpointRules
    {
        Objects.requireNonNull(surfaces);
        Objects.requireNonNull(start);
        if (height < 1 || !Double.isFinite(feet))
        {
            throw new IllegalArgumentException("Not a checkpoint: " + height + ", " + feet);
        }
    }

    /**
     * Returns the rules of a game where the player stands on the tiles alone: the restart is on the top of the cell,
     * the area four tiles high.
     *
     * @param start The name of the entry where the level starts.
     * @return The rules.
     * @since 11.0.0
     */
    public static CheckpointRules of(String start)
    {
        return new CheckpointRules((tileset, tile, marks) -> GroundSurface.of(tileset, tile), start, 1.0, AREA);
    }
}
