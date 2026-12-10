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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.StateHandler;
import com.b3dgs.lionengine.StateMachine;
import com.b3dgs.lionengine.StateMachineBuilder;
import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The minds of the units (slot {@value #SLOT}): one engine {@link StateMachine} shared by every unit, each with the
 * track of its {@link Unit} (REQ-FSM-001, ADR-0230, ADR-0272).
 *
 * <p>
 * A unit at rest stays at rest; a soldier at rest looks for an enemy every {@value #SCAN} steps and fights it
 * ({@link Fights}). A moving unit ignores the enemies; it waits for its path, then has arrived within
 * {@value #ARRIVED} m of its destination, or when it stayed under {@value #SLOW} m/s for {@value #CROWDED} s within
 * {@value #NEAR} m of it (a crowd at its target); it then rests. When the next cell of its path became blocked since
 * the path was found, it asks for a new path from where it is. A worker gathering, carrying or building runs its work
 * ({@link Labor}). A unit trained with a rally point walks to it from its first update. A unit in a fight attacks,
 * walks to its target or looks for another one ({@link Fights}, ADR-0286); each update first notes the cells of the
 * posts taken around the buildings, which the paths walk round ({@link Fights#markPosts()}). An order asks for a change
 * ({@link #request(long, Mind)}), taken at the next update.
 * </p>
 */
final class Minds implements GameSystem
{
    /** Slot of the system: the decisions of the units. */
    static final int SLOT = 1100;
    /** Steps between two looks of a unit for an enemy, by turns of its id. */
    static final int SCAN = 6;
    /** Distance to its destination within which a unit has arrived, in meters. */
    static final double ARRIVED = 0.25;
    /** Speed under which a unit is slow, in meters per second. */
    static final double SLOW = 0.1;
    /** Time a slow unit near its destination waits before it rests, in seconds. */
    static final double CROWDED = 1.0;
    /** Distance to its destination within which a slow unit may rest, in meters. */
    static final double NEAR = 2.0;
    /** The minds. */
    private static final StateMachine<Mind, Minds> MACHINE = build();

    /**
     * Builds the machine: the handler of each mind and the changes allowed.
     *
     * @return The machine.
     */
    private static StateMachine<Mind, Minds> build()
    {
        final StateMachineBuilder<Mind, Minds> builder = new StateMachineBuilder<>(Mind.class);
        builder.handler(Mind.IDLE, new Idle()).handler(Mind.MOVE, new Move());
        builder.handler(Mind.ATTACK, new Attack());
        builder.handler(Mind.GATHER, new Work(Mind.GATHER))
               .handler(Mind.CARRY, new Work(Mind.CARRY))
               .handler(Mind.BUILD, new Work(Mind.BUILD));
        builder.allowAll().allow(Mind.IDLE, Mind.IDLE).allow(Mind.MOVE, Mind.MOVE).allow(Mind.ATTACK, Mind.ATTACK);
        return builder.allow(Mind.GATHER, Mind.GATHER)
                      .allow(Mind.CARRY, Mind.CARRY)
                      .allow(Mind.BUILD, Mind.BUILD)
                      .build();
    }

    /** The objects. */
    private final Board board;
    /** The passability. */
    private final Ground ground;
    /** The path requests. */
    private final Paths paths;
    /** The work of the workers. */
    private final Labor labor;
    /** The fights of the units. */
    private final Fights fights;
    /** Steps since the start, for the looks of the units at rest. */
    private long steps;
    /** The unit selected for the calls of the machine. */
    private long selected;

    /**
     * Creates the minds.
     *
     * @param board The objects.
     * @param ground The passability.
     * @param paths The path requests.
     * @param labor The work of the workers.
     * @param fights The fights of the units.
     */
    Minds(Board board, Ground ground, Paths paths, Labor labor, Fights fights)
    {
        this.board = board;
        this.ground = ground;
        this.paths = paths;
        this.labor = labor;
        this.fights = fights;
    }

    /**
     * Tells whether a change of the mind of a unit waits for its next update.
     *
     * @param id The unit, alive.
     * @return {@code true} if a change was asked.
     */
    boolean isRequested(long id)
    {
        final StateTrack<Mind> track = board.getUnit(id).getTrack();
        return track.isStarted() && track.getRequest() != null;
    }

    /**
     * Runs a step of the unit selected at rest: a soldier looks for an enemy at its turn.
     *
     * @return The mind it keeps or takes.
     */
    Mind rest()
    {
        final Unit unit = getUnit();
        final boolean turn = Math.floorMod(steps + selected, SCAN) == 0;
        return turn && !unit.getKind().isWorker() ? fights.look(selected, unit) : Mind.IDLE;
    }

    /**
     * Runs a step of the unit selected in a fight.
     *
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    Mind fight(double stepSeconds)
    {
        final boolean turn = Math.floorMod(steps + selected, SCAN) == 0;
        return fights.attack(this, selected, turn, stepSeconds);
    }

    /**
     * Asks a unit for a change of mind, taken at the next update; a unit whose mind never ran starts at rest first.
     *
     * @param id The unit, alive.
     * @param mind The mind asked.
     */
    void request(long id, Mind mind)
    {
        selected = id;
        final StateTrack<Mind> track = board.getUnit(id).getTrack();
        if (!track.isStarted())
        {
            MACHINE.start(track, this, Mind.IDLE);
        }
        MACHINE.request(track, mind);
    }

    /**
     * Returns the mind of a unit.
     *
     * @param id The unit, alive.
     * @return Its mind, {@link Mind#IDLE} while it never ran.
     */
    Mind getMind(long id)
    {
        final StateTrack<Mind> track = board.getUnit(id).getTrack();
        return track.isStarted() ? track.getState() : Mind.IDLE;
    }

    /**
     * Runs a step of the work of the selected worker.
     *
     * @param mind Its mind: {@link Mind#GATHER}, {@link Mind#CARRY} or {@link Mind#BUILD}.
     * @param stepSeconds The step, in seconds.
     * @return The mind it keeps or takes.
     */
    Mind work(Mind mind, double stepSeconds)
    {
        final Mind next;
        switch (mind)
        {
            case GATHER -> next = labor.gather(selected, stepSeconds);
            case CARRY -> next = labor.carry(selected, stepSeconds);
            default -> next = labor.build(selected, stepSeconds);
        }
        return next;
    }

    /**
     * Returns the unit selected.
     *
     * @return Its trait.
     */
    Unit getUnit()
    {
        return board.getUnit(selected);
    }

    /**
     * Tells whether the selected unit has arrived: near its destination, or slow near it for a while.
     *
     * @param stepSeconds The step, in seconds.
     * @return {@code true} if it has arrived.
     */
    boolean hasArrived(double stepSeconds)
    {
        final Unit unit = getUnit();
        final Transformable position = board.getPosition(selected);
        final Movable movable = board.getMovable(selected);
        final double distance = Math.hypot(unit.getDestinationX() - position.getX(),
                                           unit.getDestinationY() - position.getY());
        final double speed = Math.hypot(movable.getVelocityX(), movable.getVelocityY());
        final boolean slow = speed < SLOW && distance <= NEAR;
        return distance <= ARRIVED || unit.rest(slow, stepSeconds) >= CROWDED;
    }

    /**
     * Asks again for the path of the selected unit if the next cell of its path became blocked since it was found.
     */
    void check()
    {
        final Unit unit = getUnit();
        if (unit.getRevision() != ground.getRevision())
        {
            final int index = board.getSteerer(selected).getPathIndex();
            final double[] points = unit.getPoints();
            final int x = (int) Math.floor(points[index * 2]);
            final int y = (int) Math.floor(points[index * 2 + 1]);
            if (ground.isBlocked(x, y))
            {
                paths.request(selected, unit.ask());
            }
        }
    }

    @Override
    public void update(double stepSeconds)
    {
        steps++;
        final Query units = board.getUnits();
        fights.markPosts();
        for (int i = 0; i < units.getCount(); i++)
        {
            selected = units.getId(i);
            final Unit unit = getUnit();
            final StateTrack<Mind> track = unit.getTrack();
            if (!track.isStarted())
            {
                MACHINE.start(track, this, Mind.IDLE);
            }
            if (unit.takeRally())
            {
                paths.request(selected, unit.moveTo(unit.getRallyX(), unit.getRallyY(), true));
                MACHINE.request(track, Mind.MOVE);
            }
            MACHINE.update(track, this, stepSeconds);
        }
    }

    /**
     * At rest: no path; the steering keeps the unit where it is; a soldier looks for an enemy at its turn.
     */
    private static final class Idle implements StateHandler<Mind, Minds>
    {
        /**
         * Creates the handler.
         */
        Idle()
        {
            super();
        }

        @Override
        public Mind update(StateTrack<Mind> track, Minds minds, double stepSeconds)
        {
            return minds.rest();
        }
    }

    /**
     * Moving: waits for the path, follows it, rests once arrived.
     */
    private static final class Move implements StateHandler<Mind, Minds>
    {
        /**
         * Creates the handler.
         */
        Move()
        {
            super();
        }

        @Override
        public Mind update(StateTrack<Mind> track, Minds minds, double stepSeconds)
        {
            final Unit unit = minds.getUnit();
            Mind next = Mind.MOVE;
            if (!unit.isWaiting())
            {
                if (unit.getCount() == 0 || minds.hasArrived(stepSeconds))
                {
                    unit.stop();
                    next = Mind.IDLE;
                }
                else
                {
                    minds.check();
                }
            }
            return next;
        }
    }

    /**
     * Working: the work of a worker ({@link Labor}); a worker that leaves it shows no action.
     */
    private static final class Work implements StateHandler<Mind, Minds>
    {
        /** The mind of the work. */
        private final Mind mind;

        /**
         * Creates the handler.
         *
         * @param mind The mind of the work.
         */
        Work(Mind mind)
        {
            this.mind = mind;
        }

        @Override
        public Mind update(StateTrack<Mind> track, Minds minds, double stepSeconds)
        {
            return minds.work(mind, stepSeconds);
        }

        @Override
        public void exit(StateTrack<Mind> track, Minds minds)
        {
            final Chore chore = minds.getUnit().getChore();
            if (chore.getPhase() != Chore.INSIDE)
            {
                chore.stand();
            }
        }
    }

    /**
     * The fight: the attacks, the walks to the target, the looks for another one ({@link Fights}).
     */
    private static final class Attack implements StateHandler<Mind, Minds>
    {
        /**
         * Creates the handler.
         */
        Attack()
        {
            super();
        }

        @Override
        public Mind update(StateTrack<Mind> track, Minds minds, double stepSeconds)
        {
            return minds.fight(stepSeconds);
        }

        @Override
        public void exit(StateTrack<Mind> track, Minds minds)
        {
            minds.getUnit().getFight().rest();
        }
    }
}
