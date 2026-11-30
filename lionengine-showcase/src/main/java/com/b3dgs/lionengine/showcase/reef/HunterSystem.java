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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;

/**
 * Runs the jellies: their release from the house, their way out and back home, their speed, and the hunt of the
 * jellies of the computer. Slot {@value #SLOT}, a decision slot of ADR-0034.
 *
 * <p>
 * The wish of a jelly is chosen once per tile, for the tile it heads to, as the direction whose next tile is the
 * nearest to a target, never back the way it came. In the chase phase each jelly of the computer has its own target
 * around the nearest puffer: index {@code 0} the puffer itself, {@code 1} the tiles ahead of it, {@code 2} the point
 * beyond them seen from jelly {@code 0}, {@code 3} the puffer while far and its corner when near, {@code 4} the tiles
 * beside it, {@code 5} a random tile. In the scatter phase they go to their corners; scared, they turn at random. Going
 * out of the house or back home, a jelly follows the distances of the {@link Maze}. A jelly played by a player follows
 * the player's keys when it hunts or is scared.
 * </p>
 */
final class HunterSystem implements GameSystem
{
    /** Slot of the system. */
    static final int SLOT = 1100;

    /** Index of the jelly aiming at the puffer. */
    private static final int CHASER = 0;
    /** Index of the jelly aiming ahead of the puffer. */
    private static final int AMBUSHER = 1;
    /** Index of the jelly flanking the puffer with jelly {@code 0}. */
    private static final int FLANKER = 2;
    /** Index of the shy jelly. */
    private static final int SHY = 3;
    /** Index of the jelly aiming beside the puffer. */
    private static final int SIDER = 4;
    /** Corners of the scatter phase, by index modulo 4: x then y. */
    private static final int[] CORNERS =
    {
        Maze.WIDTH - 3, Maze.HEIGHT + 1, 2, Maze.HEIGHT + 1, Maze.WIDTH - 1, -1, 0, -1
    };
    /** Values per corner. */
    private static final int CORNER = 2;
    /** Corners. */
    private static final int CORNER_COUNT = 4;

    /** The round. */
    private final Round round;
    /** The actors. */
    private final Cast cast;
    /** The jellies. */
    private final Query query;
    /** The random source of the world. */
    private final RandomSource random;
    /** Target of the jelly being steered: x then y, in tiles. */
    private final int[] target = new int[2];

    /**
     * Creates the system.
     *
     * @param round The round.
     * @param cast The actors.
     */
    HunterSystem(Round round, Cast cast)
    {
        this.round = round;
        this.cast = cast;
        query = cast.getWorld().createQuery(cast.getWalkers(), cast.getHunters());
        random = cast.getWorld().getRandomSource();
    }

    @Override
    public void update(double stepSeconds)
    {
        final int chaser = findChaser();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Hunter hunter = cast.getHunters().get(id);
            final Walker walker = cast.getWalkers().get(id);
            final boolean piloted = cast.getPilots().has(id);
            walker.setSpeed(getSpeed(hunter.getMode(), piloted));
            switch (hunter.getMode())
            {
                case HOME -> rest(hunter, walker, stepSeconds);
                case LEAVING -> leave(hunter, walker);
                case RETURNING -> goHome(id, hunter, walker);
                case ACTIVE -> hunt(hunter, walker, piloted, chaser);
                default -> flee(hunter, walker, piloted);
            }
        }
    }

    /**
     * Returns the speed of a jelly.
     *
     * @param mode The mode of the jelly.
     * @param piloted {@code true} if played by a player.
     * @return The speed, in tiles per second.
     */
    private double getSpeed(HunterMode mode, boolean piloted)
    {
        final double skill = piloted ? 1.0 : round.getDifficulty().getSpeed();
        return switch (mode)
        {
            case HOME -> 0.0;
            case LEAVING -> Tuning.HOUSE_SPEED;
            case RETURNING -> Tuning.RETURN_SPEED;
            case ACTIVE -> Tuning.HUNTER_SPEED * skill * round.getLevelFactor();
            case SCARED -> Tuning.SCARED_SPEED * round.getLevelFactor();
        };
    }

    /**
     * Finds the tile of jelly {@code 0}, for the flanker.
     *
     * @return The tile, {@link Maze#NONE} without it.
     */
    private int findChaser()
    {
        int tile = Maze.NONE;
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            if (cast.getHunters().get(id).getIndex() == CHASER)
            {
                tile = cast.getWalkers().get(id).getOccupied();
            }
        }
        return tile;
    }

    /**
     * Waits in the house until the release.
     *
     * @param hunter The jelly.
     * @param walker Its walk.
     * @param stepSeconds The step.
     */
    private static void rest(Hunter hunter, Walker walker, double stepSeconds)
    {
        hunter.setRelease(hunter.getRelease() - stepSeconds);
        if (hunter.getRelease() <= 0.0)
        {
            hunter.setMode(HunterMode.LEAVING);
            walker.setHouse(true);
        }
    }

    /**
     * Goes out of the house; hunts from the exit on.
     *
     * @param hunter The jelly.
     * @param walker Its walk.
     */
    private void leave(Hunter hunter, Walker walker)
    {
        final Maze maze = round.getMaze();
        if (walker.getNext() == maze.getExit() && walker.getDirection() != Direction.NONE)
        {
            hunter.setMode(round.getPower() > 0.0 ? HunterMode.SCARED : HunterMode.ACTIVE);
            walker.setHouse(false);
        }
        else
        {
            steerHome(hunter, walker, true);
        }
    }

    /**
     * Goes back to the center of the house; leaves again from there.
     *
     * @param id The jelly object.
     * @param hunter The jelly.
     * @param walker Its walk.
     */
    private void goHome(long id, Hunter hunter, Walker walker)
    {
        final Maze maze = round.getMaze();
        walker.setHouse(true);
        if (walker.getNext() == maze.getHome() && walker.getDirection() != Direction.NONE)
        {
            hunter.setMode(HunterMode.LEAVING);
            cast.getCollidables().get(id).setLayer(Cast.HUNTER_LAYER);
        }
        else
        {
            steerHome(hunter, walker, false);
        }
    }

    /**
     * Hunts: aims at the target of the jelly, unless played by a player.
     *
     * @param hunter The jelly.
     * @param walker Its walk.
     * @param piloted {@code true} if played by a player.
     * @param chaser The tile of jelly {@code 0}, {@link Maze#NONE} without it.
     */
    private void hunt(Hunter hunter, Walker walker, boolean piloted, int chaser)
    {
        final Maze maze = round.getMaze();
        final int next = walker.getNext();
        if (!piloted && next != hunter.getDecided())
        {
            if (round.isScatter())
            {
                final int corner = hunter.getIndex() % CORNER_COUNT * CORNER;
                target[0] = CORNERS[corner];
                target[1] = CORNERS[corner + 1];
            }
            else
            {
                aim(hunter.getIndex(), next, chaser);
            }
            walker.setWish(nearest(maze, next, walker.getDirection()));
            hunter.setDecided(next);
        }
    }

    /**
     * Flees: turns at random, unless played by a player.
     *
     * @param hunter The jelly.
     * @param walker Its walk.
     * @param piloted {@code true} if played by a player.
     */
    private void flee(Hunter hunter, Walker walker, boolean piloted)
    {
        final Maze maze = round.getMaze();
        final int next = walker.getNext();
        if (!piloted && next != hunter.getDecided())
        {
            target[0] = random.nextInt(Maze.WIDTH);
            target[1] = random.nextInt(Maze.HEIGHT);
            walker.setWish(nearest(maze, next, walker.getDirection()));
            hunter.setDecided(next);
        }
    }

    /**
     * Sets the target of a jelly of the computer in the chase phase, from the puffer nearest to the tile it heads to.
     *
     * @param index The index of the jelly.
     * @param next The tile it heads to.
     * @param chaser The tile of jelly {@code 0}, {@link Maze#NONE} without it.
     */
    private void aim(int index, int next, int chaser)
    {
        final Walker prey = findPrey(next);
        final int x = Maze.getX(prey.getOccupied());
        final int y = Maze.getY(prey.getOccupied());
        final Direction heading = prey.getDirection();
        target[0] = x;
        target[1] = y;
        if (index == AMBUSHER)
        {
            target[0] += heading.getDx() * Tuning.AMBUSH;
            target[1] += heading.getDy() * Tuning.AMBUSH;
        }
        else if (index == FLANKER && chaser != Maze.NONE)
        {
            target[0] = 2 * (x + heading.getDx() * Tuning.FLANK) - Maze.getX(chaser);
            target[1] = 2 * (y + heading.getDy() * Tuning.FLANK) - Maze.getY(chaser);
        }
        else if (index == SHY && distance(next, x, y) < Tuning.SHY_DISTANCE * Tuning.SHY_DISTANCE)
        {
            target[0] = CORNERS[SHY * CORNER];
            target[1] = CORNERS[SHY * CORNER + 1];
        }
        else if (index == SIDER)
        {
            target[0] -= heading.getDy() * Tuning.AMBUSH;
            target[1] += heading.getDx() * Tuning.AMBUSH;
        }
        else if (index > SIDER)
        {
            target[0] = random.nextInt(Maze.WIDTH);
            target[1] = random.nextInt(Maze.HEIGHT);
        }
    }

    /**
     * Returns the puffer nearest to a tile.
     *
     * @param tile The tile.
     * @return The walk of the puffer.
     */
    private Walker findPrey(int tile)
    {
        final Query eaters = cast.getEaterQuery();
        Walker prey = cast.getWalkers().get(eaters.getId(0));
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < eaters.getCount(); i++)
        {
            final Walker walker = cast.getWalkers().get(eaters.getId(i));
            final int occupied = walker.getOccupied();
            final int distance = distance(tile, Maze.getX(occupied), Maze.getY(occupied));
            if (distance < best)
            {
                best = distance;
                prey = walker;
            }
        }
        return prey;
    }

    /**
     * Steers out of or back into the house, along the distances of the maze.
     *
     * @param hunter The jelly.
     * @param walker Its walk.
     * @param out {@code true} toward the exit, {@code false} toward the center of the house.
     */
    private void steerHome(Hunter hunter, Walker walker, boolean out)
    {
        final Maze maze = round.getMaze();
        final int next = walker.getNext();
        if (next != hunter.getDecided())
        {
            Direction best = Direction.NONE;
            int shortest = Maze.FAR;
            for (final Direction direction : Direction.MOVES)
            {
                final int distance = getHomeDistance(maze, Maze.step(next, direction), out);
                if (distance < shortest)
                {
                    shortest = distance;
                    best = direction;
                }
            }
            walker.setWish(best);
            hunter.setDecided(next);
        }
    }

    /**
     * Returns the distance of a tile to the exit or to the center of the house, through the door.
     *
     * @param maze The maze.
     * @param tile The tile, {@link Maze#NONE} for none.
     * @param out {@code true} to the exit, {@code false} to the center of the house.
     * @return The distance, {@link Maze#FAR} if the tile cannot be entered.
     */
    private static int getHomeDistance(Maze maze, int tile, boolean out)
    {
        final int distance;
        if (!maze.canEnter(tile, true))
        {
            distance = Maze.FAR;
        }
        else
        {
            distance = out ? maze.getDistanceToExit(tile) : maze.getDistanceToHome(tile);
        }
        return distance;
    }

    /**
     * Returns the direction to take at a tile whose next tile is the nearest to the target, never back.
     *
     * @param maze The maze.
     * @param next The tile where the choice is made.
     * @param heading The direction toward that tile.
     * @return The direction, back only at a dead end.
     */
    private Direction nearest(Maze maze, int next, Direction heading)
    {
        Direction best = heading.opposite();
        int shortest = Integer.MAX_VALUE;
        for (final Direction direction : Direction.MOVES)
        {
            final int tile = Maze.step(next, direction);
            if (direction != heading.opposite() && maze.canEnter(tile, false))
            {
                final int distance = distance(tile, target[0], target[1]);
                if (distance < shortest)
                {
                    shortest = distance;
                    best = direction;
                }
            }
        }
        return best;
    }

    /**
     * Returns the square of the distance from a tile to a point.
     *
     * @param tile The tile.
     * @param x The column of the point.
     * @param y The row of the point.
     * @return The squared distance, in tiles.
     */
    private static int distance(int tile, int x, int y)
    {
        final int dx = Maze.getX(tile) - x;
        final int dy = Maze.getY(tile) - y;
        return dx * dx + dy * dy;
    }
}
