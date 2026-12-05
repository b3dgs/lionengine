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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.pathfinding.GridDistances;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The minds of the monsters: they rest and wander until they see the soldier, run after it around what stands in the
 * way, strike when close, and catch their breath.
 *
 * <p>
 * The way to the soldier is a field of distances over the grid of the level ({@link GridDistances}, a breadth-first
 * search from the cell of the soldier, computed again only when the soldier enters another cell): a monster walks to
 * the neighbor cell nearest to the soldier, diagonally only between two free cells, and straight at the soldier once
 * within {@value #DIRECT} m. A wandering monster picks a cell up to {@value Tuning#WANDER_TILES} tiles away and walks
 * as far toward it as the cells are free. Monsters closer than {@value Tuning#CROWD} m push each other apart, so they
 * surround the soldier instead of stacking. The blow of a strike lands {@value Tuning#STRIKE_HIT} s after its start,
 * if the soldier is still within {@value Tuning#STRIKE_REACH} m: stepping back in time avoids it. The system only
 * marks the blow ({@link Monster#takeBlow()}); the rules deal it. Runs before the movement; allocates nothing.
 * </p>
 */
final class MonsterSystem implements GameSystem
{
    /** Slot of the system, before the movement. */
    static final int SLOT = 1500;

    /** Distance under which a monster walks straight at the soldier, in meters. */
    private static final double DIRECT = 1.6;
    /** Center of a cell, from its corner, in meters. */
    private static final double CENTER = 0.5;
    /** Distance under which a place is reached, in meters. */
    private static final double REACHED = 0.12;
    /** Rest of a monster that found nowhere to walk, in seconds. */
    private static final double SHORT_REST = 0.3;
    /** Horizontal moves to the eight neighbor cells, the straight ones first. */
    private static final int[] NEIGHBOR_X =
    {
        1, -1, 0, 0, 1, 1, -1, -1
    };
    /** Vertical moves to the eight neighbor cells, the straight ones first. */
    private static final int[] NEIGHBOR_Y =
    {
        0, 0, 1, -1, 1, -1, 1, -1
    };
    /** Count of straight moves. */
    private static final int STRAIGHT = 4;

    /** The objects. */
    private final Realm realm;
    /** The ground of the hunt. */
    private final Field level;
    /** The search of the distances to the soldier. */
    private final GridDistances search;
    /** The distance of each cell to the soldier, in moves. */
    private final int[] distances;
    /** Column of the cell the distances were computed for, {@code -1} before the first search. */
    private int fieldX = -1;
    /** Row of the cell the distances were computed for. */
    private int fieldY = -1;
    /** {@code true} while the monsters hunt the soldier. */
    private boolean hunting;
    /** {@code true} if a monster saw the soldier in this step. */
    private boolean alarm;
    /** Horizontal coordinate of the soldier in this step, in meters. */
    private double preyX;
    /** Vertical coordinate of the soldier in this step, in meters. */
    private double preyY;
    /** Horizontal push of the crowd on the monster updated, in meters per second. */
    private double pushX;
    /** Vertical push of the crowd on the monster updated, in meters per second. */
    private double pushY;

    /**
     * Creates the system.
     *
     * @param realm The objects, and the ground they walk on.
     */
    MonsterSystem(Realm realm)
    {
        this.realm = realm;
        level = realm.getField();
        search = new GridDistances(level.getWidth(), level.getHeight());
        distances = new int[level.getWidth() * level.getHeight()];
    }

    /**
     * Sets whether the monsters hunt the soldier.
     *
     * @param hunting {@code true} while the hunt runs and the soldier lives; {@code false} and they only wander.
     */
    void setHunting(boolean hunting)
    {
        this.hunting = hunting;
    }

    /**
     * Takes the alarm of the step.
     *
     * @return {@code true} if a monster saw the soldier since the last call.
     */
    boolean takeAlarm()
    {
        final boolean raised = alarm;
        alarm = false;
        return raised;
    }

    @Override
    public void update(double stepSeconds)
    {
        final Transformable prey = realm.getPosition(realm.getSoldier());
        preyX = prey.getX();
        preyY = prey.getY();
        refresh((int) Math.floor(preyX), (int) Math.floor(preyY));
        final Query query = realm.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Fighter fighter = realm.getFighter(id);
            final Monster monster = realm.getMonster(id);
            fighter.tick(stepSeconds);
            monster.tick(stepSeconds);
            if (fighter.isStunned())
            {
                realm.getMotion(id).setVelocity(fighter.getKnockX(), fighter.getKnockY());
            }
            else if (monster.getMind() == Mind.DEAD)
            {
                realm.getMotion(id).setVelocity(0.0, 0.0);
            }
            else
            {
                think(id, monster, fighter);
            }
        }
    }

    /**
     * Computes the distances to the soldier again if it entered another cell.
     *
     * @param x The column of the soldier.
     * @param y The row of the soldier.
     */
    private void refresh(int x, int y)
    {
        final boolean moved = x != fieldX || y != fieldY;
        if (moved && level.isFree(x, y))
        {
            search.compute(level, x, y, false, false, distances);
            fieldX = x;
            fieldY = y;
        }
    }

    /**
     * Lets a monster act on what it has in mind.
     *
     * @param id The monster.
     * @param monster Its trait.
     * @param fighter Its fighter.
     */
    private void think(long id, Monster monster, Fighter fighter)
    {
        final Transformable position = realm.getPosition(id);
        final double distance = Math.hypot(preyX - position.getX(), preyY - position.getY());
        final Mind mind = monster.getMind();
        if (mind == Mind.STRIKE)
        {
            strike(id, monster, distance);
        }
        else if (mind == Mind.RECOVER)
        {
            stop(id, fighter, Pose.IDLE);
            if (monster.getTimer() < 0.0)
            {
                monster.think(Mind.CHASE, 0.0);
            }
        }
        else if (mind == Mind.CHASE)
        {
            chase(id, monster, fighter, distance);
        }
        else if (hunting && distance < Tuning.SIGHT)
        {
            monster.think(Mind.CHASE, 0.0);
            alarm = true;
        }
        else
        {
            roam(id, monster, fighter);
        }
    }

    /**
     * Rests, then walks to a place nearby, then rests again.
     *
     * @param id The monster.
     * @param monster Its trait.
     * @param fighter Its fighter.
     */
    private void roam(long id, Monster monster, Fighter fighter)
    {
        final Transformable position = realm.getPosition(id);
        final RandomSource random = realm.getRandom();
        if (monster.getMind() == Mind.REST)
        {
            stop(id, fighter, Pose.IDLE);
            if (monster.getTimer() < 0.0)
            {
                wander(monster, position, random);
            }
        }
        else
        {
            final double dx = monster.getTargetX() - position.getX();
            final double dy = monster.getTargetY() - position.getY();
            if (monster.getTimer() < 0.0 || Math.hypot(dx, dy) < REACHED)
            {
                monster.think(Mind.REST, Tuning.REST_MIN + random.nextDouble() * (Tuning.REST_MAX - Tuning.REST_MIN));
            }
            else
            {
                steer(id, fighter, dx, dy, monster.getKind().getSpeed() * Tuning.WANDER_PACE);
            }
        }
    }

    /**
     * Picks a place to walk to: a cell up to {@value Tuning#WANDER_TILES} tiles away, or the last free cell on the
     * straight way to it.
     *
     * @param monster The monster.
     * @param position Its position.
     * @param random The random source of the world.
     */
    private void wander(Monster monster, Transformable position, RandomSource random)
    {
        final int span = 2 * Tuning.WANDER_TILES + 1;
        final int dx = random.nextInt(span) - Tuning.WANDER_TILES;
        final int dy = random.nextInt(span) - Tuning.WANDER_TILES;
        final int steps = Math.max(Math.abs(dx), Math.abs(dy));
        int reached = 0;
        for (int step = 1; step <= steps; step++)
        {
            final int x = (int) Math.floor(position.getX() + (double) dx * step / steps);
            final int y = (int) Math.floor(position.getY() + (double) dy * step / steps);
            if (!level.isFree(x, y))
            {
                break;
            }
            monster.aim(x + CENTER, y + CENTER);
            reached = step;
        }
        if (reached > 0)
        {
            monster.think(Mind.WANDER, Tuning.WANDER_TIME);
        }
        else
        {
            monster.think(Mind.REST, SHORT_REST);
        }
    }

    /**
     * Runs after the soldier, and starts a blow once close.
     *
     * @param id The monster.
     * @param monster Its trait.
     * @param fighter Its fighter.
     * @param distance The distance to the soldier, in meters.
     */
    private void chase(long id, Monster monster, Fighter fighter, double distance)
    {
        final Transformable position = realm.getPosition(id);
        final double dx = preyX - position.getX();
        final double dy = preyY - position.getY();
        if (!hunting || distance > Tuning.LOSE)
        {
            monster.think(Mind.REST, SHORT_REST);
        }
        else if (distance < monster.getKind().getStrikeRange())
        {
            monster.think(Mind.STRIKE, monster.getKind().getStrikeTime());
            stop(id, fighter, Pose.ATTACK);
            fighter.restart(Pose.ATTACK);
            fighter.face(Facing.of(dx, dy));
        }
        else if (distance < DIRECT)
        {
            steer(id, fighter, dx, dy, monster.getKind().getSpeed());
        }
        else
        {
            final int x = (int) Math.floor(position.getX());
            final int y = (int) Math.floor(position.getY());
            final int next = next(x, y);
            final double toX = x + NEIGHBOR_X[next] + CENTER - position.getX();
            final double toY = y + NEIGHBOR_Y[next] + CENTER - position.getY();
            steer(id, fighter, toX, toY, monster.getKind().getSpeed());
        }
    }

    /**
     * Returns the move to the neighbor cell nearest to the soldier.
     *
     * @param x The column of the monster.
     * @param y The row of the monster.
     * @return The index of the move; a diagonal one only between two free cells.
     */
    private int next(int x, int y)
    {
        int best = 0;
        int least = GridDistances.UNREACHABLE;
        for (int move = 0; move < NEIGHBOR_X.length; move++)
        {
            final int nx = x + NEIGHBOR_X[move];
            final int ny = y + NEIGHBOR_Y[move];
            final boolean open = move < STRAIGHT || level.isFree(nx, y) && level.isFree(x, ny);
            if (open && level.isFree(nx, ny) && distances[ny * level.getWidth() + nx] < least)
            {
                least = distances[ny * level.getWidth() + nx];
                best = move;
            }
        }
        return best;
    }

    /**
     * Swings at the soldier: the blow lands partway, if the soldier is still in reach.
     *
     * @param id The monster.
     * @param monster Its trait.
     * @param distance The distance to the soldier, in meters.
     */
    private void strike(long id, Monster monster, double distance)
    {
        realm.getMotion(id).setVelocity(0.0, 0.0);
        final Kind kind = monster.getKind();
        if (kind.getStrikeTime() - monster.getTimer() >= kind.getStrikeHit())
        {
            monster.deal(hunting && distance <= kind.getStrikeReach());
        }
        if (monster.getTimer() < 0.0)
        {
            monster.think(Mind.RECOVER, kind.getRecover());
        }
    }

    /**
     * Walks a monster toward a place, pushed aside by the monsters around it.
     *
     * @param id The monster.
     * @param fighter Its fighter.
     * @param dx The horizontal way to the place, in meters.
     * @param dy The vertical way to the place, in meters.
     * @param speed The speed, in meters per second.
     */
    private void steer(long id, Fighter fighter, double dx, double dy, double speed)
    {
        final double length = Math.max(REACHED, Math.hypot(dx, dy));
        crowd(id);
        realm.getMotion(id).setVelocity(dx / length * speed + pushX, dy / length * speed + pushY);
        fighter.show(Pose.WALK);
        fighter.face(Facing.of(dx, dy));
    }

    /**
     * Computes the push of the monsters around one.
     *
     * @param id The monster pushed.
     */
    private void crowd(long id)
    {
        final Transformable position = realm.getPosition(id);
        final Query query = realm.getMonsterQuery();
        pushX = 0.0;
        pushY = 0.0;
        for (int i = 0; i < query.getCount(); i++)
        {
            final long other = query.getId(i);
            final Transformable near = realm.getPosition(other);
            final double dx = position.getX() - near.getX();
            final double dy = position.getY() - near.getY();
            final double distance = Math.hypot(dx, dy);
            if (other != id && distance < Tuning.CROWD && realm.getMonster(other).getMind() != Mind.DEAD)
            {
                final double away = Math.max(REACHED, distance);
                pushX += dx / away * Tuning.CROWD_PUSH;
                pushY += dy / away * Tuning.CROWD_PUSH;
            }
        }
    }

    /**
     * Stops a monster.
     *
     * @param id The monster.
     * @param fighter Its fighter.
     * @param pose The pose it takes.
     */
    private void stop(long id, Fighter fighter, Pose pose)
    {
        realm.getMotion(id).setVelocity(0.0, 0.0);
        fighter.show(pose);
    }
}
