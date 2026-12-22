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
import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;

/**
 * Runs the jellies: their modes on the state machine of the engine ({@link HunterMachine#MODES}), their speed, their
 * way out of the house and back home, and the hunt of the jellies of the computer. Slot {@value #SLOT}, a decision slot
 * of ADR-0034.
 *
 * <p>
 * Each step, for each jelly, the system selects it, sets its speed from its mode, starts its track at its first update
 * after a restart, then updates its mode, the context of the handlers being the system.
 * </p>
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
    /** Columns of the corners of the scatter phase, by index modulo 4. */
    private static final int[] CORNER_X =
    {
        Maze.WIDTH - 3, 2, Maze.WIDTH - 1, 0
    };
    /** Rows of the corners of the scatter phase, in the same order. */
    private static final int[] CORNER_Y =
    {
        Maze.HEIGHT + 1, Maze.HEIGHT + 1, -1, -1
    };

    /** The round. */
    private final Round round;
    /** The actors. */
    private final Cast cast;
    /** The jellies. */
    private final Query query;
    /** The random source of the world. */
    private final RandomSource random;
    /** Column of the target of the jelly being steered. */
    private int targetX;
    /** Row of the target of the jelly being steered. */
    private int targetY;
    /** The tile of jelly {@code 0} in this step, {@link Maze#NONE} without it. */
    private int chaserTile = Maze.NONE;
    /** The jelly selected. */
    private long selected;
    /** The trait of the jelly selected. */
    private Hunter hunter;
    /** The walk of the jelly selected. */
    private Walker walker;
    /** {@code true} if the jelly selected is played by a player. */
    private boolean piloted;

    /**
     * Creates the system.
     *
     * @param round The round, whose cast is created.
     */
    HunterSystem(Round round)
    {
        this.round = round;
        cast = round.getCast();
        query = cast.getWorld().createQuery(cast.getWalkers(), cast.getHunters());
        random = cast.getWorld().getRandomSource();
    }

    @Override
    public void update(double stepSeconds)
    {
        chaserTile = findChaser();
        for (int i = 0; i < query.getCount(); i++)
        {
            selected = query.getId(i);
            hunter = cast.getHunters().get(selected);
            walker = cast.getWalkers().get(selected);
            piloted = cast.getPilots().has(selected);
            walker.setSpeed(getSpeed(hunter.getMode(), piloted));
            final StateTrack<HunterMode> track = hunter.getTrack();
            if (!track.isStarted())
            {
                HunterMachine.MODES.start(track, this, hunter.getInitial());
            }
            HunterMachine.MODES.update(track, this, stepSeconds);
        }
    }

    /**
     * Returns the trait of the jelly selected.
     *
     * @return The trait.
     */
    Hunter getHunter()
    {
        return hunter;
    }

    /**
     * Returns the walk of the jelly selected.
     *
     * @return The walk.
     */
    Walker getWalker()
    {
        return walker;
    }

    /**
     * Tells whether a sea star has power.
     *
     * @return {@code true} while the jellies are to be scared.
     */
    boolean isPowered()
    {
        return round.getPower() > 0.0;
    }

    /**
     * Tells whether the jelly selected reaches the exit of the house, moving.
     *
     * @return {@code true} if it heads to the exit.
     */
    boolean isAtExit()
    {
        return walker.getNext() == round.getMaze().getExit() && walker.getDirection() != Direction.NONE;
    }

    /**
     * Tells whether the jelly selected reaches the center of the house, moving.
     *
     * @return {@code true} if it heads to the center of the house.
     */
    boolean isAtHome()
    {
        return walker.getNext() == round.getMaze().getHome() && walker.getDirection() != Direction.NONE;
    }

    /**
     * Makes the jelly selected touchable again, back from the house.
     */
    void restoreLayer()
    {
        cast.getCollidables().get(selected).setLayer(Cast.HUNTER_LAYER);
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
     * Hunts with the jelly selected: aims at its target, unless played by a player.
     */
    void hunt()
    {
        if (isChoosing())
        {
            if (round.isScatter())
            {
                aimCorner(hunter.getIndex());
            }
            else
            {
                aimPrey(hunter.getIndex());
            }
            turnToTarget();
        }
    }

    /**
     * Flees with the jelly selected: turns at random, unless played by a player.
     */
    void flee()
    {
        if (isChoosing())
        {
            aimAnywhere();
            turnToTarget();
        }
    }

    /**
     * Tells whether the computer has to choose the wish of the jelly selected: once per tile.
     *
     * @return {@code true} if it heads to a new tile and is not played by a player.
     */
    private boolean isChoosing()
    {
        return !piloted && walker.getNext() != hunter.getDecided();
    }

    /**
     * Gives the jelly selected the wish that brings it the nearest to its target.
     */
    private void turnToTarget()
    {
        final int next = walker.getNext();
        walker.setWish(nearest(next, walker.getDirection()));
        hunter.setDecided(next);
    }

    /**
     * Aims at a corner of the maze.
     *
     * @param index The index of the jelly going to that corner.
     */
    private void aimCorner(int index)
    {
        targetX = CORNER_X[index % CORNER_X.length];
        targetY = CORNER_Y[index % CORNER_Y.length];
    }

    /**
     * Aims at a random tile.
     */
    private void aimAnywhere()
    {
        targetX = random.nextInt(Maze.WIDTH);
        targetY = random.nextInt(Maze.HEIGHT);
    }

    /**
     * Aims around the puffer nearest to the jelly selected, each jelly in its own way.
     *
     * @param index The index of the jelly.
     */
    private void aimPrey(int index)
    {
        final int next = walker.getNext();
        final Walker prey = findPrey(next);
        final int x = Maze.getX(prey.getOccupied());
        final int y = Maze.getY(prey.getOccupied());
        final Direction heading = prey.getDirection();
        targetX = x;
        targetY = y;
        if (index == AMBUSHER)
        {
            targetX += heading.getDx() * Tuning.AMBUSH;
            targetY += heading.getDy() * Tuning.AMBUSH;
        }
        else if (index == FLANKER && chaserTile != Maze.NONE)
        {
            targetX = 2 * (x + heading.getDx() * Tuning.FLANK) - Maze.getX(chaserTile);
            targetY = 2 * (y + heading.getDy() * Tuning.FLANK) - Maze.getY(chaserTile);
        }
        else if (index == SHY && distance(next, x, y) < Tuning.SHY_DISTANCE * Tuning.SHY_DISTANCE)
        {
            aimCorner(SHY);
        }
        else if (index == SIDER)
        {
            targetX -= heading.getDy() * Tuning.AMBUSH;
            targetY += heading.getDx() * Tuning.AMBUSH;
        }
        else if (index > SIDER)
        {
            aimAnywhere();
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
            final Walker eater = cast.getWalkers().get(eaters.getId(i));
            final int occupied = eater.getOccupied();
            final int distance = distance(tile, Maze.getX(occupied), Maze.getY(occupied));
            if (distance < best)
            {
                best = distance;
                prey = eater;
            }
        }
        return prey;
    }

    /**
     * Steers the jelly selected out of or back into the house, along the distances of the maze.
     *
     * @param out {@code true} toward the exit, {@code false} toward the center of the house.
     */
    void steerHome(boolean out)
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
     * @param next The tile where the choice is made.
     * @param heading The direction toward that tile.
     * @return The direction, back only at a dead end.
     */
    private Direction nearest(int next, Direction heading)
    {
        final Maze maze = round.getMaze();
        Direction best = heading.opposite();
        int shortest = Integer.MAX_VALUE;
        for (final Direction direction : Direction.MOVES)
        {
            final int tile = Maze.step(next, direction);
            if (direction != heading.opposite() && maze.canEnter(tile, false))
            {
                final int distance = distance(tile, targetX, targetY);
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
