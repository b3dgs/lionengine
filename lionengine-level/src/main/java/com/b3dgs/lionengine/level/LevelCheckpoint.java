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

/**
 * A checkpoint of a level: an area that, once crossed, is where a character comes back after a loss, the farthest
 * crossed kept (REQ-EDIT-014, ADR-0428).
 *
 * <p>
 * Its order tells which is the farthest: a whole number, {@code 0} or more, unique among the checkpoints of its level;
 * a checkpoint crossed counts only when its order is greater than the order kept. Its restart point is where the
 * character comes back. Units: meters from the origin of the level, Y up. Immutable: any thread may read it.
 * </p>
 *
 * @param name The name of the checkpoint.
 * @param area The area crossed.
 * @param restartX The horizontal position of the restart point, in meters.
 * @param restartY The vertical position of the restart point, in meters, Y up.
 * @param order The order, {@code 0} or more, unique in its level.
 * @since 11.0.0
 */
public record LevelCheckpoint(String name, LevelArea area, double restartX, double restartY, int order)
{
    /**
     * Creates a checkpoint.
     *
     * @param name The name of the checkpoint (never {@code null} or empty).
     * @param area The area crossed (never {@code null}).
     * @param restartX The horizontal position of the restart point, in meters, finite.
     * @param restartY The vertical position of the restart point, in meters, finite.
     * @param order The order, {@code 0} or more.
     * @throws IllegalArgumentException If the name is {@code null} or empty, the area {@code null}, a coordinate not
     *             finite, or the order negative.
     */
    public LevelCheckpoint
    {
        LevelChecks.checkName(name, "Name");
        LevelChecks.checkNotNull(area, "Area");
        LevelChecks.checkFinite(restartX, "Restart X");
        LevelChecks.checkFinite(restartY, "Restart Y");
        if (order < 0)
        {
            throw new IllegalArgumentException("Order of a checkpoint negative: " + order);
        }
    }
}
