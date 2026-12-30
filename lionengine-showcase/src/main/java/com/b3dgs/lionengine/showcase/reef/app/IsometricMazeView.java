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
import com.b3dgs.lionengine.tilemap.IsometricLayout;
import com.b3dgs.lionengine.tilemap.TileLayoutView;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The maze seen from a corner: an {@link IsometricLayout} tells where each tile is drawn, one diamond a tile, and a
 * {@link TileLayoutView} sorted by depth draws the walls, which stand on the floor and hide what is behind them
 * (REQ-MAP-026, REQ-MAP-030, ADR-0621).
 *
 * <p>
 * The columns of the maze go down to the right and its rows up to the right, so the right key goes down to the right
 * and the up key up to the right. The camera keeps the scale of the view from above: only its shake is read, as the
 * way its center moved.
 * </p>
 */
final class IsometricMazeView implements MazeView
{
    /** Width of the diamond of a tile, in pixels. */
    static final int CELL_WIDTH = 20;
    /** Height of the diamond of a tile, in pixels. */
    static final int CELL_HEIGHT = 10;
    /** Height of the image of a wall, in pixels: its diamond and what stands above the floor. */
    static final int WALL_HEIGHT = 16;
    /** Tiles of the walls, which take turns so that a long wall does not repeat. */
    static final int WALL_TILES = 4;
    /** Tile of the door. */
    private static final int DOOR = WALL_TILES;
    /** Left of the maze on screen, in pixels. */
    private static final int LEFT = (Game.WIDTH - (Maze.WIDTH + Maze.HEIGHT) * CELL_WIDTH / 2) / 2;
    /** Space under the maze on screen, in pixels. */
    private static final int BOTTOM = 24;
    /** Height of the center of a sprite above the floor, in pixels. */
    private static final int STAND = 5;
    /** Angle of a side of a diamond, in degrees. */
    private static final float SLOPE = (float) Math.toDegrees(Math.atan2(CELL_HEIGHT, CELL_WIDTH));

    /** Floor of the maze. */
    private final Image floor;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Walls of the maze shown. */
    private final TileMap map;
    /** Where the tiles are drawn. */
    private final IsometricLayout layout = new IsometricLayout(Maze.WIDTH, Maze.HEIGHT, CELL_WIDTH, CELL_HEIGHT);
    /** Draws the walls. */
    private final TileLayoutView walls;
    /** The reader of the camera, sampled once per frame. */
    private final CameraView view = new CameraView();
    /** Maze shown, {@code null} before the first. */
    private Maze shown;
    /** Horizontal move of the shake, in pixels to the right. */
    private int shakeX;
    /** Vertical move of the shake, in pixels upward. */
    private int shakeY;

    /**
     * Creates the view.
     *
     * @param assets The images.
     * @param commands The render commands of the frame.
     */
    IsometricMazeView(Assets assets, CommandBuffer commands)
    {
        this.commands = commands;
        floor = assets.getIsometricFloor();
        map = assets.getIsometricWalls();
        map.setLayer(Layers.WALLS);
        walls = new TileLayoutView(map, layout);
        walls.setDepthSorted(true);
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
                    map.set(x, y, (x + y * 2) % WALL_TILES);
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

    @Override
    public void begin(Maze maze, Camera camera, double alpha)
    {
        if (maze != shown)
        {
            build(maze);
            shown = maze;
        }
        view.sample(camera, alpha);
        shakeX = (int) Math.round(view.toScreenX(MatchScene.CENTER_X)) - Game.WIDTH / 2;
        shakeY = Game.HEIGHT / 2 - (int) Math.round(view.toScreenY(MatchScene.CENTER_Y));
    }

    @Override
    public void render(int tint)
    {
        final double x = (double) LEFT + shakeX;
        final double y = (double) Game.HEIGHT - BOTTOM - shakeY - layout.getPixelHeight();
        floor.draw(commands)
             .position((float) x, (float) y)
             .tint(tint)
             .layer(Layers.FLOOR);
        walls.render(commands, -LEFT - shakeX, -BOTTOM - shakeY, Game.WIDTH, Game.HEIGHT);
    }

    @Override
    public double toScreenX(double x, double y)
    {
        return LEFT + shakeX + layout.toPixelX(x, y);
    }

    @Override
    public double toScreenY(double x, double y)
    {
        return Game.HEIGHT - BOTTOM - shakeY - layout.toPixelY(x, y) - STAND;
    }

    @Override
    public int getLayer(int flat, double x, double y)
    {
        return walls.getLayerAt(layout.toPixelY(x, y));
    }

    @Override
    public void face(CommandBuffer commands, Direction direction)
    {
        if (direction == Direction.LEFT || direction == Direction.DOWN)
        {
            commands.scale(-1.0F, 1.0F);
        }
        if (direction != Direction.NONE)
        {
            commands.rotation(direction == Direction.UP || direction == Direction.DOWN ? SLOPE : -SLOPE);
        }
    }
}
