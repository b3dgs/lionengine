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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Moves the walkers along the corridors (see {@link Walker}), and sets their position for the drawing and the
 * collisions. Slot {@value #SLOT}, the movement slot of ADR-0034; the standard movement is not used.
 *
 * <p>
 * A walk is exact and the same at any step: the distance of the step is spent tile by tile, with a decision at each
 * center crossed. A walker leaving a tunnel on one side comes back on the other: its previous position is moved with
 * it, so the drawing does not sweep across the maze.
 * </p>
 */
final class WalkSystem implements GameSystem
{
    /** Slot of the system. */
    static final int SLOT = 3000;

    /** The round, for its maze. */
    private final Round round;
    /** The actors. */
    private final Cast cast;
    /** The walkers. */
    private final Query query;

    /**
     * Creates the system.
     *
     * @param round The round.
     * @param cast The actors.
     */
    WalkSystem(Round round, Cast cast)
    {
        this.round = round;
        this.cast = cast;
        query = cast.getWorld().createQuery(cast.getWalkers(), cast.getTransformables());
    }

    @Override
    public void update(double stepSeconds)
    {
        final Maze maze = round.getMaze();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Walker walker = cast.getWalkers().get(id);
            walk(maze, walker, walker.getSpeed() * stepSeconds);
            final Transformable transformable = cast.getTransformables().get(id);
            final double x = walker.getX();
            final double y = walker.getY();
            transformable.setPosition(x, y);
            if (Math.abs(x - transformable.getPreviousX()) > 1.0)
            {
                transformable.setPreviousPosition(x, y);
            }
        }
    }

    /**
     * Walks a distance.
     *
     * @param maze The maze.
     * @param walker The walker.
     * @param distance The distance, in tiles.
     */
    static void walk(Maze maze, Walker walker, double distance)
    {
        double left = distance;
        boolean walking = true;
        while (walking)
        {
            if (walker.getProgress() <= 0.0)
            {
                decide(maze, walker);
            }
            final Direction direction = walker.getDirection();
            if (direction != Direction.NONE && walker.getWish() == direction.opposite())
            {
                walker.reverse();
            }
            final double remaining = 1.0 - walker.getProgress();
            if (walker.getDirection() == Direction.NONE || left < remaining)
            {
                walker.setProgress(walker.getDirection() == Direction.NONE ? 0.0 : walker.getProgress() + left);
                walking = false;
            }
            else
            {
                left -= remaining;
                walker.setTile(Maze.step(walker.getTile(), walker.getDirection()));
                walker.setProgress(0.0);
            }
        }
    }

    /**
     * Chooses the direction at the center of a tile: the wish if its tile can be entered, else the same direction if
     * it can, else a stop.
     *
     * @param maze The maze.
     * @param walker The walker.
     */
    private static void decide(Maze maze, Walker walker)
    {
        final int tile = walker.getTile();
        final Direction wish = walker.getWish();
        if (wish != Direction.NONE && maze.canEnter(Maze.step(tile, wish), walker.isHouse()))
        {
            walker.setDirection(wish);
        }
        else if (!maze.canEnter(Maze.step(tile, walker.getDirection()), walker.isHouse()))
        {
            walker.setDirection(Direction.NONE);
        }
    }
}
