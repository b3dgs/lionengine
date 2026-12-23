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

package com.b3dgs.lionengine.examples.physics;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxBuffer;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayCaster;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * A line of sight and a fast ball against the walls of a room, with the rays and sweeps of {@code physics}
 * (REQ-PHYS-002, ADR-0210, ADR-0476).
 *
 * <p>
 * The room is {@value #WIDTH} by {@value #HEIGHT} cells of one meter, written as text, the first line being row 0:
 * {@code #} is a wall. The game adapts its walls to a {@link ShapeQuery} with a few lines, here the text; a tile map
 * is one already. A guard sees a target when a {@link RayCaster} cast from the guard to the target meets no wall; the
 * wall met and the point where the view stops are kept. A door turned on its hinge, an oriented box, stops the view by
 * {@link Ray#shape(double, double, double, double, ConvexShape, RayHit)}. A ball of radius {@value #BALL_RADIUS} m
 * thrown far in one step is swept against the walls around its path with {@link Ray#sweepCircle(Circle, double, double,
 * Box, RayHit)}, so it stops at the first wall instead of passing through it; the walls around its path are asked
 * through a {@link BoxBuffer}, which grows to hold them all. Everything is reused: no allocation once the buffer fits.
 * Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class LineOfSightExample
{
    /** Width of the room, in cells. */
    public static final int WIDTH = 10;
    /** Height of the room, in cells. */
    public static final int HEIGHT = 6;
    /** Radius of the ball, in meters. */
    public static final double BALL_RADIUS = 0.25;
    /** Outer wall rows. */
    private static final String OUTER = "##########";
    /** Rows of the pillar. */
    private static final String PILLAR = "#...#....#";
    /** Free rows. */
    private static final String FREE = "#........#";
    /** The room, row 0 first. */
    private static final String[] ROOM =
    {
        OUTER, FREE, PILLAR, PILLAR, FREE, OUTER
    };
    /** Half of a cell. */
    private static final double HALF = 0.5;

    /** The caster of the views. */
    private final RayCaster caster = new RayCaster();
    /** The walls. */
    private final ShapeQuery walls = LineOfSightExample::query;
    /** The contact of the last view or throw. */
    private final RayHit hit = new RayHit();
    /** The contact of the wall tested. */
    private final RayHit probe = new RayHit();
    /** The wall met by the last view or throw. */
    private final Box wall = new Box();
    /** The area around the path of the ball. */
    private final Box path = new Box();
    /** The ball. */
    private final Circle ball = new Circle();
    /** The walls around the path of the ball. */
    private final BoxBuffer near = new BoxBuffer();

    /**
     * Creates the room.
     */
    public LineOfSightExample()
    {
        super();
    }

    /**
     * Tells whether a guard sees a target: whether the segment between them meets no wall.
     *
     * @param x The guard horizontal coordinate, in meters.
     * @param y The guard vertical coordinate, in meters.
     * @param targetX The target horizontal coordinate, in meters.
     * @param targetY The target vertical coordinate, in meters.
     * @return {@code true} if no wall stands between them; otherwise {@link #getHit()} and {@link #getWall()} tell
     *         where the view stops.
     */
    public boolean sees(double x, double y, double targetX, double targetY)
    {
        return !caster.cast(walls, x, y, targetX - x, targetY - y, hit, wall);
    }

    /**
     * Tells whether a guard sees a target past a door: whether the segment between them meets no wall and not the door,
     * at whatever angle it is open.
     *
     * @param x The guard horizontal coordinate, in meters.
     * @param y The guard vertical coordinate, in meters.
     * @param targetX The target horizontal coordinate, in meters.
     * @param targetY The target vertical coordinate, in meters.
     * @param door The door, at its angle.
     * @return {@code true} if neither a wall nor the door stands between them.
     */
    public boolean seesPast(double x, double y, double targetX, double targetY, ConvexShape door)
    {
        return sees(x, y, targetX, targetY) && !Ray.shape(x, y, targetX - x, targetY - y, door, hit);
    }

    /**
     * Throws the ball far in one step and stops it at the first wall on its path.
     *
     * @param x The ball center horizontal coordinate, in meters.
     * @param y The ball center vertical coordinate, in meters.
     * @param dx The displacement of the step, horizontal, in meters.
     * @param dy The displacement of the step, vertical, in meters.
     * @return {@code true} if a wall stopped the ball; {@link #getHit()} then holds its center at the contact and the
     *         normal of the wall, and {@link #getWall()} the wall.
     */
    public boolean throwBall(double x, double y, double dx, double dy)
    {
        ball.set(x, y, BALL_RADIUS);
        path.set(x + dx * HALF, y + dy * HALF, Math.abs(dx) + BALL_RADIUS * 2, Math.abs(dy) + BALL_RADIUS * 2);
        final int count = near.query(walls, path);
        boolean met = false;
        for (int i = 0; i < count; i++)
        {
            if (Ray.sweepCircle(ball, dx, dy, near.get(i), probe) && (!met || probe.getFraction() < hit.getFraction()))
            {
                hit.set(probe);
                wall.set(near.get(i));
                met = true;
            }
        }
        return met;
    }

    /**
     * Returns the contact of the last view stopped or ball thrown.
     *
     * @return The contact, reused.
     */
    public RayHit getHit()
    {
        return hit;
    }

    /**
     * Returns the wall met by the last view stopped or ball thrown.
     *
     * @return The wall, reused.
     */
    public Box getWall()
    {
        return wall;
    }

    /**
     * Finds the walls overlapping an area, row by row.
     *
     * @param area The area.
     * @param results The boxes receiving the walls.
     * @return The number of walls overlapping the area.
     */
    private static int query(Box area, Box[] results)
    {
        int count = 0;
        final int minColumn = Math.max(0, (int) Math.floor(area.getMinX()));
        final int maxColumn = Math.min(WIDTH - 1, (int) Math.floor(area.getMaxX()));
        final int minRow = Math.max(0, (int) Math.floor(area.getMinY()));
        final int maxRow = Math.min(HEIGHT - 1, (int) Math.floor(area.getMaxY()));
        for (int row = minRow; row <= maxRow; row++)
        {
            for (int column = minColumn; column <= maxColumn; column++)
            {
                count += addWall(column, row, area, results, count);
            }
        }
        return count;
    }

    /**
     * Writes a cell into the results if it is a wall overlapping the area.
     *
     * @param column The column.
     * @param row The row.
     * @param area The area.
     * @param results The boxes receiving the walls.
     * @param count The walls already found.
     * @return {@code 1} if the cell is a wall overlapping the area, {@code 0} otherwise.
     */
    private static int addWall(int column, int row, Box area, Box[] results, int count)
    {
        final double x = column + HALF;
        final double y = row + HALF;
        final boolean found = ROOM[row].charAt(column) == '#'
                              && Box.overlaps(column, column + 1.0, area.getMinX(), area.getMaxX())
                              && Box.overlaps(row, row + 1.0, area.getMinY(), area.getMaxY());
        if (found && count < results.length)
        {
            results[count].set(x, y, 1.0, 1.0);
        }
        return found ? 1 : 0;
    }
}
