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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.pathfinding.CostField;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Hand;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Three hundred walkers that find one goal through walls, with one computation for all.
 *
 * @since 11.0.0
 */
public final class PathsDemo implements Demo
{
    /** Size of a cell, in pixels. */
    private static final int CELL = 16;
    /** Tile of a wall. */
    private static final int WALL = 7;
    /** Width of the image of a walker, in pixels. */
    private static final int WALKER_WIDTH = 10;
    /** Height of the image of a walker, in pixels. */
    private static final int WALKER_HEIGHT = 14;
    /** Images of a walk. */
    private static final int FRAMES = 4;
    /** Images of a walk in a second. */
    private static final double PACE = 8.0;
    /** From the center of a walker to its feet, in pixels. */
    private static final double FOOT = 5.0;
    /** Color of the directions. */
    private static final int ARROW = 0xC0FFFFFF;
    /** Color of the goal. */
    private static final int GOAL = 0xFFF4D23C;
    /** Half of the length of an arrow, in pixels. */
    private static final double HALF_ARROW = 5.0;
    /** Radius of the goal, in pixels. */
    private static final float RADIUS = 7.0F;
    /** Layer of the walkers. */
    private static final int LAYER_WALKERS = 2;
    /** Speed of the goal alone, in radians per second. */
    private static final double TURN = 0.22;
    /** Turns down of the goal alone. */
    private static final double DOWN = 2.3;
    /** Part of the view the goal alone crosses. */
    private static final double REACH = 0.44;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The walls. */
    private final Maze maze = new Maze();
    /** The walkers. */
    private final Herd herd = new Herd(maze);
    /** The ground. */
    private final TileMap map;
    /** The images of the walkers. */
    private final SpriteSheet walkers;
    /** The goal. */
    private final Hand hand = new Hand(DemoKit.WIDTH / 2.0, DemoKit.HEIGHT / 2.0);
    /** Number of computations. */
    private int computed = 1;
    /** Whether the directions are shown. */
    private boolean shown;
    /** Time, in seconds. */
    private double time;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public PathsDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        map = new TileMap(kit.getSheets(), kit.loadSheet("circuit-tiles", CELL, CELL).getId(), Maze.WIDTH, Maze.HEIGHT);
        kit.own(map::close);
        walkers = kit.loadSheet("crowd-walkers", WALKER_WIDTH, WALKER_HEIGHT);
        draw();
    }

    /**
     * Returns the walkers.
     *
     * @return The walkers.
     */
    Herd getHerd()
    {
        return herd;
    }

    /**
     * Returns the walls.
     *
     * @return The walls.
     */
    Maze getMaze()
    {
        return maze;
    }

    /**
     * Draws the walls on the map.
     */
    private void draw()
    {
        for (int cell = 0; cell < Maze.WIDTH * Maze.HEIGHT; cell++)
        {
            final int tx = cell % Maze.WIDTH;
            final int ty = cell / Maze.WIDTH;
            map.set(tx, ty, maze.isPassable(tx, ty) ? (tx + ty) % 2 : WALL);
        }
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        time += seconds;
        if (controls.wasPressed(DemoControls.FIRST))
        {
            maze.renew();
            computed++;
            herd.scatter();
            draw();
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            shown = !shown;
        }
        hand.update(controls, seconds);
        if (hand.isIdle())
        {
            hand.place(DemoKit.WIDTH * (1.0 / 2.0 + REACH * Turn.sin(TURN * time)),
                       DemoKit.HEIGHT * (1.0 / 2.0 + REACH * Turn.sin(DOWN * TURN * time)));
        }
        final int tx = Math.clamp((int) (hand.getX() / CELL), 0, Maze.WIDTH - 1);
        final int ty = Math.clamp((int) ((DemoKit.BOTTOM - hand.getY()) / CELL), 0, Maze.HEIGHT - 1);
        if (maze.setGoal(tx, ty))
        {
            computed++;
        }
        herd.update(seconds);
        final Report report = kit.getReport();
        report.set(0, "walkers", Herd.COUNT);
        report.set(1, "computed", computed);
    }

    /**
     * Draws the direction of each cell.
     *
     * @param commands The commands of the frame.
     */
    private void renderArrows(CommandBuffer commands)
    {
        kit.getShapes().layer(1).color(ARROW);
        for (int cell = 0; cell < Maze.WIDTH * Maze.HEIGHT; cell++)
        {
            final int next = maze.getField().getNext(cell);
            if (next != CostField.NONE && maze.isPassable(cell % Maze.WIDTH, cell / Maze.WIDTH))
            {
                final int row = cell / Maze.WIDTH;
                final int nextRow = next / Maze.WIDTH;
                final double x = (cell % Maze.WIDTH + 1.0 / 2.0) * CELL;
                final double y = DemoKit.BOTTOM - (row + 1.0 / 2.0) * CELL;
                final double dx = (next % Maze.WIDTH - cell % Maze.WIDTH) * HALF_ARROW;
                final double dy = ((double) row - nextRow) * HALF_ARROW;
                kit.getShapes().line(commands, (float) (x - dx), (float) (y - dy), (float) (x + dx), (float) (y + dy));
                kit.fill(commands, 1, ARROW, x + dx - 1.0, y + dy - 1.0, 2.0 + 1.0, 2.0 + 1.0);
            }
        }
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        map.render(commands, 0, DemoKit.BOTTOM - DemoKit.HEIGHT, DemoKit.WIDTH, DemoKit.HEIGHT);
        if (shown)
        {
            renderArrows(commands);
        }
        final float goalX = (float) ((maze.getGoal() % Maze.WIDTH + 1.0 / 2.0) * CELL);
        final int goalRow = maze.getGoal() / Maze.WIDTH;
        final float goalY = (float) (DemoKit.BOTTOM - (goalRow + 1.0 / 2.0) * CELL);
        kit.getShapes().layer(LAYER_WALKERS + 1).color(GOAL).fillCircle(commands, goalX, goalY, RADIUS);
        for (int i = 0; i < Herd.COUNT; i++)
        {
            final Transformable place = herd.getPlace(i);
            final int side = herd.getSpeed(i).getVelocityX() < 0.0 ? FRAMES : 0;
            final int frame = ((int) (time * PACE) + i) % FRAMES;
            walkers.draw(commands, side + frame)
                   .position((float) (place.getX(alpha) * CELL - WALKER_WIDTH / 2.0),
                             (float) (DemoKit.BOTTOM - place.getY(alpha) * CELL + FOOT - WALKER_HEIGHT))
                   .layer(LAYER_WALKERS);
        }
    }
}
