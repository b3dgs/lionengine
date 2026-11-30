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

import java.util.Arrays;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitStorage;

/**
 * Plays the puffer of the computer, in the reverse mode: it eats the pearls and keeps away from the jellies. Slot
 * {@value #SLOT}, a decision slot of ADR-0034, after the jellies.
 *
 * <p>
 * Each step, a breadth-first search from the jellies that hunt gives the danger of every tile: how soon a jelly can be
 * there. A second search, from the tile the puffer heads to, keeps only the tiles it reaches before any jelly, with the
 * margin of the difficulty. Among them it goes, in order: for a scared jelly during the power of a sea star; for a sea
 * star when a jelly is near, unless it is easy; for the nearest pearl or star; else for the safest tile. When a jelly
 * is about to reach the tile ahead, it turns back at once. Allocates nothing per step.
 * </p>
 */
final class EaterSystem implements GameSystem
{
    /** Slot of the system. */
    static final int SLOT = 1200;

    /** The round. */
    private final Round round;
    /** The actors. */
    private final Cast cast;
    /** The puffers of the computer. */
    private final Query query;
    /** How soon a jelly can reach each tile, in tiles. */
    private final int[] danger = new int[Maze.SIZE];
    /** Distance of each tile from the tile ahead of the puffer, among the safe ones. */
    private final int[] reach = new int[Maze.SIZE];
    /** First direction from the tile ahead of the puffer toward each tile reached. */
    private final Direction[] first = new Direction[Maze.SIZE];
    /** Tiles of the scared jellies. */
    private final boolean[] prey = new boolean[Maze.SIZE];
    /** Search queue, also the tiles reached in order of distance. */
    private final int[] queue = new int[Maze.SIZE];
    /** Tiles reached by the last search. */
    private int reached;

    /**
     * Creates the system.
     *
     * @param round The round.
     * @param cast The actors.
     */
    EaterSystem(Round round, Cast cast)
    {
        this.round = round;
        this.cast = cast;
        query = cast.getWorld().createQuery(new TraitStorage<?>[]
        {
            cast.getWalkers(), cast.getEaters()
        }, new TraitStorage<?>[]
        {
            cast.getPilots()
        });
    }

    @Override
    public void update(double stepSeconds)
    {
        if (query.getCount() > 0)
        {
            final Maze maze = round.getMaze();
            mapDanger(maze);
            for (int i = 0; i < query.getCount(); i++)
            {
                steer(maze, cast.getWalkers().get(query.getId(i)));
            }
        }
    }

    /**
     * Computes the danger of every tile and marks the tiles of the scared jellies.
     *
     * @param maze The maze.
     */
    private void mapDanger(Maze maze)
    {
        Arrays.fill(danger, Maze.FAR);
        Arrays.fill(prey, false);
        final Query hunters = cast.getHunterQuery();
        int tail = 0;
        for (int i = 0; i < hunters.getCount(); i++)
        {
            final long id = hunters.getId(i);
            final HunterMode mode = cast.getHunters().get(id).getMode();
            final int tile = cast.getWalkers().get(id).getOccupied();
            if (mode == HunterMode.ACTIVE || mode == HunterMode.LEAVING)
            {
                danger[tile] = 0;
                queue[tail] = tile;
                tail++;
            }
            else if (mode == HunterMode.SCARED)
            {
                prey[tile] = true;
            }
        }
        int head = 0;
        while (head < tail)
        {
            final int tile = queue[head];
            head++;
            for (final Direction direction : Direction.MOVES)
            {
                final int next = Maze.step(tile, direction);
                if (maze.canEnter(next, false) && danger[next] == Maze.FAR)
                {
                    danger[next] = danger[tile] + 1;
                    queue[tail] = next;
                    tail++;
                }
            }
        }
    }

    /**
     * Chooses the wish of a puffer.
     *
     * @param maze The maze.
     * @param walker The walk of the puffer.
     */
    private void steer(Maze maze, Walker walker)
    {
        final int margin = round.getDifficulty().getMargin();
        final int next = walker.getNext();
        final Direction heading = walker.getDirection();
        if (heading != Direction.NONE && danger[next] <= margin + 1 && danger[walker.getTile()] > danger[next])
        {
            walker.setWish(heading.opposite());
        }
        else
        {
            search(maze, next, margin);
            final int target = choose(next, margin);
            walker.setWish(target == Maze.NONE ? safest(maze, next) : first[target]);
        }
    }

    /**
     * Searches the tiles the puffer reaches before any jelly, from the tile it heads to.
     *
     * @param maze The maze.
     * @param start The tile it heads to.
     * @param margin The margin kept from the jellies, in tiles.
     */
    private void search(Maze maze, int start, int margin)
    {
        Arrays.fill(reach, Maze.FAR);
        reach[start] = 0;
        first[start] = Direction.NONE;
        queue[0] = start;
        int head = 0;
        reached = 1;
        while (head < reached)
        {
            final int tile = queue[head];
            head++;
            for (final Direction direction : Direction.MOVES)
            {
                final int next = Maze.step(tile, direction);
                final int distance = reach[tile] + 1;
                if (maze.canEnter(next, false) && reach[next] == Maze.FAR && distance + margin < danger[next])
                {
                    reach[next] = distance;
                    first[next] = tile == start ? direction : first[tile];
                    queue[reached] = next;
                    reached++;
                }
            }
        }
    }

    /**
     * Chooses the target among the tiles reached.
     *
     * @param start The tile the puffer heads to.
     * @param margin The margin kept from the jellies, {@code 0} for an easy puffer.
     * @return The target, {@link Maze#NONE} if nothing to go for and no tile but the start was reached.
     */
    private int choose(int start, int margin)
    {
        int target = Maze.NONE;
        if (round.getPower() > 0.0)
        {
            target = find(prey, null);
        }
        if (target == Maze.NONE && margin > 0 && danger[start] < Tuning.STAR_ALERT)
        {
            target = find(null, round.getStars());
        }
        if (target == Maze.NONE)
        {
            target = find(round.getPearls(), round.getStars());
        }
        if (target == Maze.NONE && reached > 1)
        {
            target = queue[1];
            for (int i = 2; i < reached; i++)
            {
                if (danger[queue[i]] > danger[target])
                {
                    target = queue[i];
                }
            }
        }
        return target;
    }

    /**
     * Finds the nearest tile reached, marked in one of two maps; the tile ahead itself keeps the direction.
     *
     * @param marks The first map, {@code null} for none.
     * @param others The second map, {@code null} for none.
     * @return The tile, {@link Maze#NONE} if none.
     */
    private int find(boolean[] marks, boolean[] others)
    {
        int found = Maze.NONE;
        for (int i = 0; i < reached && found == Maze.NONE; i++)
        {
            final int tile = queue[i];
            if (marks != null && marks[tile] || others != null && others[tile])
            {
                found = tile;
            }
        }
        return found;
    }

    /**
     * Returns the direction toward the safest tile around a tile, when nothing safe is reached.
     *
     * @param maze The maze.
     * @param tile The tile.
     * @return The direction.
     */
    private Direction safest(Maze maze, int tile)
    {
        Direction best = Direction.NONE;
        int safest = -1;
        for (final Direction direction : Direction.MOVES)
        {
            final int next = Maze.step(tile, direction);
            if (maze.canEnter(next, false) && danger[next] > safest)
            {
                safest = danger[next];
                best = direction;
            }
        }
        return best;
    }
}
