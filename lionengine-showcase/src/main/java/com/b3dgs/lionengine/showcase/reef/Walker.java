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

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Trait of an object that walks the corridors of the maze, from the center of a tile to the center of the next one.
 *
 * <p>
 * Data: the tile it left ({@link #getTile()}), its direction, the progress toward the next tile in {@code [0, 1)}, the
 * direction it wishes to take next ({@link #setWish(Direction)}), its speed in tiles per second, and whether it may
 * cross the door of the house. The {@link WalkSystem} makes it walk ({@link #walk(Maze, double)}): at the center of a
 * tile it turns to its wish if the wished tile can be entered, else goes on if it can, else stops; a wish to go back
 * reverses it without waiting for a center. Who sets the wish: the {@link PilotSystem} for a player, the {@link
 * HunterSystem} and the {@link EaterSystem} for the computer. Reset state: tile {@code 0}, no direction, no wish, no
 * progress, no speed, no door.
 * </p>
 *
 * @since 11.0.0
 */
public final class Walker
{
    /** Trait type. */
    static final TraitType<Walker> TYPE = new TraitType<>()
    {
        @Override
        public Walker create()
        {
            return new Walker();
        }

        @Override
        public void reset(Walker trait)
        {
            trait.place(0, Direction.NONE);
            trait.speed = 0.0;
            trait.house = false;
        }
    };

    /** Half a tile. */
    private static final double HALF = 0.5;

    /** Tile left, or tile where it stands. */
    private int tile;
    /** Direction. */
    private Direction direction = Direction.NONE;
    /** Direction wished at the next center. */
    private Direction wish = Direction.NONE;
    /** Progress toward the next tile, in {@code [0, 1)}. */
    private double progress;
    /** Speed, in tiles per second. */
    private double speed;
    /** {@code true} if it may cross the door and walk in the house. */
    private boolean house;

    /**
     * Creates the trait in its reset state.
     */
    Walker()
    {
        super();
    }

    /**
     * Places it at the center of a tile.
     *
     * @param tile The tile.
     * @param direction The direction it starts with.
     */
    void place(int tile, Direction direction)
    {
        this.tile = tile;
        this.direction = direction;
        wish = Direction.NONE;
        progress = 0.0;
    }

    /**
     * Walks a distance: it is spent tile by tile, with a decision at each center crossed, so the walk is the same
     * whatever the steps.
     *
     * @param maze The maze.
     * @param distance The distance, in tiles.
     */
    void walk(Maze maze, double distance)
    {
        double left = distance;
        boolean walking = true;
        while (walking)
        {
            if (progress <= 0.0)
            {
                decide(maze);
            }
            if (direction != Direction.NONE && wish == direction.opposite())
            {
                reverse();
            }
            final double remaining = 1.0 - progress;
            if (direction == Direction.NONE)
            {
                progress = 0.0;
                walking = false;
            }
            else if (left < remaining)
            {
                progress += left;
                walking = false;
            }
            else
            {
                left -= remaining;
                tile = Maze.step(tile, direction);
                progress = 0.0;
            }
        }
    }

    /**
     * Chooses the direction at the center of a tile: the wish if its tile can be entered, else the same direction if
     * it can, else a stop.
     *
     * @param maze The maze.
     */
    private void decide(Maze maze)
    {
        if (wish != Direction.NONE && maze.canEnter(Maze.step(tile, wish), house))
        {
            direction = wish;
        }
        else if (!maze.canEnter(Maze.step(tile, direction), house))
        {
            direction = Direction.NONE;
        }
    }

    /**
     * Reverses the direction at once, toward the tile it came from.
     */
    void reverse()
    {
        if (direction != Direction.NONE)
        {
            if (progress > 0.0)
            {
                tile = Maze.step(tile, direction);
                progress = 1.0 - progress;
            }
            direction = direction.opposite();
        }
    }

    /**
     * Returns the tile it heads to: the next one, or the one where it stands.
     *
     * @return The tile.
     */
    int getNext()
    {
        return direction == Direction.NONE ? tile : Maze.step(tile, direction);
    }

    /**
     * Returns the tile its center is in.
     *
     * @return The tile left before half the way, the next one after.
     */
    int getOccupied()
    {
        return progress < HALF ? tile : getNext();
    }

    /**
     * Returns the horizontal position of its center.
     *
     * @return The position, in meters, beyond the maze edge in a tunnel.
     */
    double getX()
    {
        return Maze.getCenterX(tile) + direction.getDx() * progress;
    }

    /**
     * Returns the vertical position of its center.
     *
     * @return The position, in meters.
     */
    double getY()
    {
        return Maze.getCenterY(tile) + direction.getDy() * progress;
    }

    /**
     * Returns the tile it left, or where it stands.
     *
     * @return The tile.
     */
    int getTile()
    {
        return tile;
    }

    /**
     * Returns the direction.
     *
     * @return The direction, {@link Direction#NONE} when stopped.
     */
    public Direction getDirection()
    {
        return direction;
    }

    /**
     * Sets the direction wished at the next center; the opposite of the direction reverses at the next walk, wherever
     * it is.
     *
     * @param wish The wish.
     */
    void setWish(Direction wish)
    {
        this.wish = wish;
    }

    /**
     * Returns the progress toward the next tile.
     *
     * @return The progress, in {@code [0, 1)}.
     */
    double getProgress()
    {
        return progress;
    }

    /**
     * Returns the speed.
     *
     * @return The speed, in tiles per second.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Sets the speed.
     *
     * @param speed The speed, in tiles per second.
     */
    void setSpeed(double speed)
    {
        this.speed = speed;
    }

    /**
     * Tells whether it may cross the door and walk in the house.
     *
     * @return {@code true} if it may.
     */
    boolean isHouse()
    {
        return house;
    }

    /**
     * Sets whether it may cross the door and walk in the house.
     *
     * @param house {@code true} if it may.
     */
    void setHouse(boolean house)
    {
        this.house = house;
    }
}
