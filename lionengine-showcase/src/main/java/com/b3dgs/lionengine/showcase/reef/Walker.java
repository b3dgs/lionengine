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
 * direction it wishes to take next ({@link #getWish()}), its speed in tiles per second, and whether it may cross the
 * door of the house. {@link WalkSystem} moves it: at the center of a tile it turns to its wish if the wished tile can
 * be entered, else goes on if it can, else stops; a wish to go back reverses at once. Who sets the wish: the
 * {@link PilotSystem} for a player, the {@link HunterSystem} and the {@link EaterSystem} for the computer. Reset state:
 * tile {@code 0}, no direction, no wish, no progress, no speed, no door.
 * </p>
 */
final class Walker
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
     * Sets the tile it left, or where it stands.
     *
     * @param tile The tile.
     */
    void setTile(int tile)
    {
        this.tile = tile;
    }

    /**
     * Returns the direction.
     *
     * @return The direction, {@link Direction#NONE} when stopped.
     */
    Direction getDirection()
    {
        return direction;
    }

    /**
     * Sets the direction.
     *
     * @param direction The direction.
     */
    void setDirection(Direction direction)
    {
        this.direction = direction;
    }

    /**
     * Returns the direction wished at the next center.
     *
     * @return The wish, {@link Direction#NONE} if none.
     */
    Direction getWish()
    {
        return wish;
    }

    /**
     * Sets the direction wished at the next center; the opposite of the direction reverses at once.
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
     * Sets the progress toward the next tile.
     *
     * @param progress The progress, in {@code [0, 1)}.
     */
    void setProgress(double progress)
    {
        this.progress = progress;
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
