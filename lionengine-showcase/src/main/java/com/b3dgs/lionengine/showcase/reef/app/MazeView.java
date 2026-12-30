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
package com.b3dgs.lionengine.showcase.reef.app;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.reef.Direction;
import com.b3dgs.lionengine.showcase.reef.Maze;

/**
 * Where a round is drawn: the floor and the walls of a maze, and the place on screen of what moves over it.
 *
 * <p>
 * {@link #begin(Maze, Camera, double)} comes first in a frame, then the places are those of this frame. A position is
 * the one of the rules, in tiles, {@code (0, 0)} the lower left corner of the maze.
 * </p>
 */
interface MazeView
{
    /**
     * Follows the camera and the maze of the frame.
     *
     * @param maze The maze shown.
     * @param camera The camera, which only shakes.
     * @param alpha The position between the last two steps, from {@code 0} to {@code 1}.
     */
    void begin(Maze maze, Camera camera, double alpha);

    /**
     * Draws the floor and the walls.
     *
     * @param tint The tint of the floor.
     */
    void render(int tint);

    /**
     * Returns the horizontal place of a position.
     *
     * @param x The horizontal position, in tiles.
     * @param y The vertical position, in tiles.
     * @return The place, in pixels from the left of the frame.
     */
    double toScreenX(double x, double y);

    /**
     * Returns the vertical place of the center of a sprite standing at a position.
     *
     * @param x The horizontal position, in tiles.
     * @param y The vertical position, in tiles.
     * @return The place, in pixels from the top of the frame.
     */
    double toScreenY(double x, double y);

    /**
     * Returns the layer of a sprite standing at a position.
     *
     * @param flat The layer of the sprite when nothing can hide it.
     * @param x The horizontal position, in tiles.
     * @param y The vertical position, in tiles.
     * @return The layer.
     */
    int getLayer(int flat, double x, double y);

    /**
     * Turns the last sprite drawn, which faces right, toward a direction.
     *
     * @param commands The render commands, on the sprite.
     * @param direction The direction.
     */
    void face(CommandBuffer commands, Direction direction);
}
