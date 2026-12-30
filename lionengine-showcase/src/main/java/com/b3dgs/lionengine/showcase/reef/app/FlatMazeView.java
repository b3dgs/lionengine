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
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.reef.Direction;
import com.b3dgs.lionengine.showcase.reef.Maze;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The maze seen from above, through the camera, its walls as a {@link TileMap}.
 *
 * <p>
 * The walls are the 16 tiles of the walls sheet, one per set of wall neighbors (bit {@code 1} north, {@code 2} east,
 * {@code 4} south, {@code 8} west), so each wall joins its neighbors; the door is tile {@value #DOOR}. The map is
 * filled again when the maze changes, and drawn from the pixel rectangle of the camera, so it shakes with it.
 * </p>
 */
final class FlatMazeView implements MazeView
{
    /** Tile of the door. */
    static final int DOOR = 16;

    /** Bit of a wall above. */
    private static final int NORTH = 1;
    /** Bit of a wall on the right. */
    private static final int EAST = 2;
    /** Bit of a wall below. */
    private static final int SOUTH = 4;
    /** Bit of a wall on the left. */
    private static final int WEST = 8;
    /** Rotation of a puffer facing up, in degrees. */
    private static final float UP = 90.0F;

    /** Floor of the maze. */
    private final Image floor;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Walls of the maze shown. */
    private final TileMap map;
    /** The reader of the camera, sampled once per frame. */
    private final CameraView view = new CameraView();
    /** Maze shown, {@code null} before the first. */
    private Maze shown;

    /**
     * Creates the view.
     *
     * @param assets The images.
     * @param commands The render commands of the frame.
     */
    FlatMazeView(Assets assets, CommandBuffer commands)
    {
        this.commands = commands;
        floor = assets.getFloor();
        map = assets.getWalls();
        map.setLayer(Layers.WALLS);
    }

    /**
     * Fills the walls of a maze.
     *
     * @param maze The maze.
     */
    private void build(Maze maze)
    {
        for (int y = 0; y < Maze.HEIGHT; y++)
        {
            for (int x = 0; x < Maze.WIDTH; x++)
            {
                if (maze.isWall(x, y))
                {
                    map.set(x, y, getWallTile(maze, x, y));
                }
                else if (maze.isDoor(Maze.tile(x, y)))
                {
                    map.set(x, y, DOOR);
                }
                else
                {
                    map.clear(x, y);
                }
            }
        }
    }

    /**
     * Returns the wall tile joining the walls around a position.
     *
     * @param maze The maze.
     * @param x The column.
     * @param y The row, from the bottom.
     * @return The tile.
     */
    private static int getWallTile(Maze maze, int x, int y)
    {
        int tile = maze.isWall(x, y + 1) ? NORTH : 0;
        tile |= maze.isWall(x + 1, y) ? EAST : 0;
        tile |= maze.isWall(x, y - 1) ? SOUTH : 0;
        return tile | (maze.isWall(x - 1, y) ? WEST : 0);
    }

    @Override
    public void begin(Maze maze, Camera camera, double alpha)
    {
        if (maze != shown)
        {
            build(maze);
            shown = maze;
        }
        view.sample(camera, alpha);
    }

    @Override
    public void render(int tint)
    {
        floor.draw(commands)
             .position((float) view.toScreenX(0.0), (float) view.toScreenY(Maze.HEIGHT))
             .tint(tint)
             .layer(Layers.FLOOR);
        map.render(commands, view.getPixelX(), view.getPixelY(), Game.WIDTH, Game.HEIGHT);
    }

    @Override
    public double toScreenX(double x, double y)
    {
        return view.toScreenX(x);
    }

    @Override
    public double toScreenY(double x, double y)
    {
        return view.toScreenY(y);
    }

    @Override
    public int getLayer(int flat, double x, double y)
    {
        return flat;
    }

    @Override
    public void face(CommandBuffer commands, Direction direction)
    {
        if (direction == Direction.LEFT)
        {
            commands.scale(-1.0F, 1.0F);
        }
        else if (direction == Direction.UP || direction == Direction.DOWN)
        {
            commands.rotation(direction == Direction.UP ? UP : -UP);
        }
    }
}
