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
package com.b3dgs.lionengine.showcase.reef;

/**
 * What a game starts with, as chosen in the menu.
 *
 * @param players The number of players, {@code 1} or {@code 2}; not read for a spectator.
 * @param side The side of the players.
 * @param hunters The number of jellies; the players who are jellies are added if there are too few.
 * @param maze The maze of the first level: a crafted layout, or {@link MazeLayouts#RANDOM}.
 * @param difficulty The skill of the computer.
 * @param lives The lives at the start.
 * @since 11.0.0
 */
public record RoundOptions(int players, Side side, int hunters, int maze, Difficulty difficulty, int lives)
{
    // Values only.
}
