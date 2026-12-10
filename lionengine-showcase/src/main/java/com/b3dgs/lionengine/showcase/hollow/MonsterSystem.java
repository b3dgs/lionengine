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
import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.pathfinding.GridDistances;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.Steering;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Runs the minds of the monsters ({@link MindMachine#MINDS}) and gives them their moves: they rest and wander until
 * they see the soldier, run after it around what stands in the way, strike when close, and catch their breath.
 *
 * <p>
 * Each step, for each monster, the system selects it, starts its track at its first update, then updates its mind,
 * the context of the handlers being the system. A monster thrown back by a blow moves at the speed of the blow.
 * </p>
 *
 * <p>
 * A monster walks by the steering of the engine ({@link Steering}): it arrives at the place it walks to, slowing down
 * within {@value #REACHED} m of it, and keeps apart from the monsters still alive within {@value Tuning#CROWD} m, so
 * that they surround the soldier instead of stacking; its maximum speed is the pace of its mind. The way to the
 * soldier is a field of distances over the grid of the level ({@link GridDistances}, a breadth-first search from the
 * cell of the soldier, computed again only when the soldier enters another cell): a monster walks to the neighbor cell
 * nearest to the soldier, diagonally only between two free cells, and straight at the soldier once within
 * {@value #DIRECT} m. A wandering monster picks a cell up to {@value Tuning#WANDER_TILES} tiles away and walks as far
 * toward it as the cells are free. The system only marks the blow of a strike ({@link Monster#takeBlow()}); the rules
 * deal it. Runs before the movement; allocates nothing.
 * </p>
 */
final class MonsterSystem implements GameSystem
{
    /** Slot of the system, before the movement. */
    static final int SLOT = 1500;
    /** Distance under which a place is reached, and within which a monster slows down to it, in meters. */
    static final double REACHED = 0.12;

    /** Distance under which a monster walks straight at the soldier, in meters. */
    private static final double DIRECT = 1.6;
    /** Center of a cell, from its corner, in meters. */
    private static final double CENTER = 0.5;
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
    /** The steering of the walks. */
    private final Steering steering = new Steering();
    /** The positions of the monsters still alive: those not buried. */
    private final TraitReader<Transformable> herd;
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
    /** The step, in seconds. */
    private double step;
    /** The monster selected. */
    private Monster monster;
    /** The fighter of the monster selected. */
    private Fighter fighter;
    /** The position of the monster selected. */
    private Transformable position;
    /** The velocity of the monster selected. */
    private Movable motion;
    /** The steerer of the monster selected. */
    private Steerer steerer;
    /** The distance of the monster selected to the soldier, in meters. */
    private double distance;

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
        final Query living = realm.getWorld().createQuery(new TraitStorage<?>[]
        {
            realm.getTransformables(), realm.getMonsters()
        }, new TraitStorage<?>[]
        {
            realm.getLifetimes()
        });
        herd = realm.getTransformables().createReader(living);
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

    /**
     * Raises the alarm: the monster selected saw the soldier; its growl is heard only from near the screen
     * ({@link Events#isHeard(double, double)}).
     */
    void raiseAlarm()
    {
        alarm |= Events.isHeard(position.getX() - preyX, position.getY() - preyY);
    }

    /**
     * Tells whether the monsters hunt the soldier.
     *
     * @return {@code true} while the hunt runs and the soldier lives.
     */
    boolean isHunting()
    {
        return hunting;
    }

    /**
     * Tells whether the monster selected is thrown back by a blow.
     *
     * @return {@code true} while it is stunned.
     */
    boolean isStunned()
    {
        return fighter.isStunned();
    }

    /**
     * Returns the monster selected.
     *
     * @return The monster.
     */
    Monster getMonster()
    {
        return monster;
    }

    /**
     * Returns the fighter of the monster selected.
     *
     * @return The fighter.
     */
    Fighter getFighter()
    {
        return fighter;
    }

    /**
     * Returns the distance of the monster selected to the soldier.
     *
     * @return The distance, in meters.
     */
    double getDistance()
    {
        return distance;
    }

    /**
     * Returns the distance of the monster selected to the place it walks to.
     *
     * @return The distance, in meters.
     */
    double getTargetDistance()
    {
        return Math.hypot(monster.getTargetX() - position.getX(), monster.getTargetY() - position.getY());
    }

    /**
     * Returns the random source of the world.
     *
     * @return The random source.
     */
    RandomSource getRandom()
    {
        return realm.getRandom();
    }

    @Override
    public void update(double stepSeconds)
    {
        step = stepSeconds;
        final Transformable prey = realm.getPosition(realm.getSoldier());
        preyX = prey.getX();
        preyY = prey.getY();
        refresh((int) Math.floor(preyX), (int) Math.floor(preyY));
        final Query query = realm.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            select(query.getId(i));
            fighter.tick(stepSeconds);
            final StateTrack<Mind> track = monster.getTrack();
            if (!track.isStarted())
            {
                MindMachine.MINDS.start(track, this, monster.getInitial());
            }
            MindMachine.MINDS.update(track, this, stepSeconds);
            if (fighter.isStunned())
            {
                motion.setMaxSpeed(Tuning.KNOCK_SPEED);
                motion.setVelocity(fighter.getKnockX(), fighter.getKnockY());
            }
        }
    }

    /**
     * Stops the monster selected.
     *
     * @param pose The pose it takes.
     */
    void stop(Pose pose)
    {
        halt();
        fighter.show(pose);
    }

    /**
     * Stops the monster selected, its pose unchanged.
     */
    void halt()
    {
        motion.setVelocity(0.0, 0.0);
    }

    /**
     * Turns the monster selected toward the soldier.
     */
    void faceSoldier()
    {
        fighter.face(Facing.of(preyX - position.getX(), preyY - position.getY()));
    }

    /**
     * Walks the monster selected to the place it walks to.
     *
     * @param speed The speed, in meters per second.
     */
    void walkToTarget(double speed)
    {
        walk(monster.getTargetX() - position.getX(), monster.getTargetY() - position.getY(), speed);
    }

    /**
     * Runs the monster selected after the soldier: straight at it within {@value #DIRECT} m, otherwise to the neighbor
     * cell nearest to it.
     *
     * @param speed The speed, in meters per second.
     */
    void pursue(double speed)
    {
        if (distance < DIRECT)
        {
            walk(preyX - position.getX(), preyY - position.getY(), speed);
        }
        else
        {
            final int x = (int) Math.floor(position.getX());
            final int y = (int) Math.floor(position.getY());
            final int next = next(x, y);
            final double toX = x + NEIGHBOR_X[next] + CENTER - position.getX();
            final double toY = y + NEIGHBOR_Y[next] + CENTER - position.getY();
            walk(toX, toY, speed);
        }
    }

    /**
     * Picks a place for the monster selected to walk to: a cell up to {@value Tuning#WANDER_TILES} tiles away, or the
     * last free cell on the straight way to it.
     *
     * @return {@code true} if a place was found, {@code false} if the first cell on the way is not free.
     */
    boolean pickPlace()
    {
        final RandomSource random = realm.getRandom();
        final int span = 2 * Tuning.WANDER_TILES + 1;
        final int dx = random.nextInt(span) - Tuning.WANDER_TILES;
        final int dy = random.nextInt(span) - Tuning.WANDER_TILES;
        final int steps = Math.max(Math.abs(dx), Math.abs(dy));
        int reached = 0;
        for (int i = 1; i <= steps; i++)
        {
            final int x = (int) Math.floor(position.getX() + (double) dx * i / steps);
            final int y = (int) Math.floor(position.getY() + (double) dy * i / steps);
            if (!level.isFree(x, y))
            {
                break;
            }
            monster.aim(x + CENTER, y + CENTER);
            reached = i;
        }
        return reached > 0;
    }

    /**
     * Selects a monster for the calls of its mind.
     *
     * @param id The monster.
     */
    private void select(long id)
    {
        monster = realm.getMonster(id);
        fighter = realm.getFighter(id);
        position = realm.getPosition(id);
        motion = realm.getMotion(id);
        steerer = realm.getSteerer(id);
        distance = Math.hypot(preyX - position.getX(), preyY - position.getY());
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
     * Walks the monster selected toward a place with the steering: it arrives there, slowing down within
     * {@value #REACHED} m, and keeps apart from the monsters around it; its maximum speed is the speed given.
     *
     * @param dx The horizontal way to the place, in meters.
     * @param dy The vertical way to the place, in meters.
     * @param speed The speed, in meters per second.
     */
    private void walk(double dx, double dy, double speed)
    {
        motion.setMaxSpeed(speed);
        steering.start(position, motion, steerer, step);
        steering.arrive(position.getX() + dx, position.getY() + dy, REACHED, 1.0);
        steering.separate(herd, Tuning.CROWD, Tuning.CROWD_WEIGHT);
        steering.apply();
        fighter.show(Pose.WALK);
        fighter.face(Facing.of(dx, dy));
    }
}
