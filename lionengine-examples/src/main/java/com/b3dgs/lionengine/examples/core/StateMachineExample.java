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
package com.b3dgs.lionengine.examples.core;

import com.b3dgs.lionengine.StateHandler;
import com.b3dgs.lionengine.StateMachine;
import com.b3dgs.lionengine.StateMachineBuilder;
import com.b3dgs.lionengine.StateTrack;

/**
 * A guard that patrols, chases an intruder, attacks it and gives up, driven by a {@link StateMachine} that every guard
 * of a game would share, each with its own {@link StateTrack} (REQ-FSM-001, ADR-0230, ADR-0235).
 *
 * <p>
 * The guard walks to and fro along a line and sees ahead of it only. At {@link #INTRUDER_SECONDS} an intruder appears
 * ahead: the patrol returns {@link Mode#CHASE}, whose entry turns the guard toward it; within {@link #REACH} the chase
 * returns {@link Mode#ATTACK}, which lasts {@link #ATTACK_SECONDS} and lands its hit when it is left: the intruder
 * flees, the chase sees no one and returns {@link Mode#GIVE_UP}, which searches for {@link #SEARCH_SECONDS} before the
 * patrol goes on. At {@link #ALARM_SECONDS} the intruder comes back behind the guard, who does not see it: an alarm,
 * standing for another system, requests {@link Mode#CHASE}, applied at the next update. Each update makes at most one
 * change. The steps are a power of two of a second so that the positions are exact. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class StateMachineExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 64.0;
    /** Duration of the run, in seconds. */
    public static final double RUN_SECONDS = 10.0;
    /** Time of the first appearance of the intruder, ahead of the guard, in seconds. */
    public static final double INTRUDER_SECONDS = 1.0;
    /** Distance of the intruder ahead of the guard at its first appearance, in meters. */
    public static final double INTRUDER_AHEAD = 2.0;
    /** Time of the alarm, when the intruder comes back behind the guard, in seconds. */
    public static final double ALARM_SECONDS = 6.0;
    /** Distance of the intruder behind the guard at the alarm, in meters. */
    public static final double INTRUDER_BEHIND = 3.0;
    /** Speed of the patrol, in meters per second. */
    public static final double PATROL_SPEED = 1.0;
    /** Half length of the patrol, around {@code 0}, in meters. */
    public static final double PATROL_RANGE = 2.0;
    /** Speed of the chase, in meters per second. */
    public static final double CHASE_SPEED = 2.0;
    /** Distance of sight, in meters. */
    public static final double SIGHT = 4.0;
    /** Distance of an attack, in meters. */
    public static final double REACH = 0.5;
    /** Duration of an attack, in seconds. */
    public static final double ATTACK_SECONDS = 0.5;
    /** Duration of the search after the intruder is lost, in seconds. */
    public static final double SEARCH_SECONDS = 1.0;

    /** The machine of the guards: one per kind of object, shared by all of them. */
    private static final StateMachine<Mode, Guard> MACHINE = createMachine();

    /**
     * Private constructor.
     */
    private StateMachineExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the machine of the guards: a handler per state and the six transitions of the story.
     *
     * @return The machine.
     */
    private static StateMachine<Mode, Guard> createMachine()
    {
        final StateMachineBuilder<Mode, Guard> builder = new StateMachineBuilder<>(Mode.class);
        builder.handler(Mode.PATROL, new Patrol());
        builder.handler(Mode.CHASE, new Chase());
        builder.handler(Mode.ATTACK, new Attack());
        builder.handler(Mode.GIVE_UP, new GiveUp());
        builder.allow(Mode.PATROL, Mode.CHASE);
        builder.allow(Mode.CHASE, Mode.ATTACK);
        builder.allow(Mode.CHASE, Mode.GIVE_UP);
        builder.allow(Mode.ATTACK, Mode.CHASE);
        builder.allow(Mode.GIVE_UP, Mode.CHASE);
        builder.allow(Mode.GIVE_UP, Mode.PATROL);
        return builder.build();
    }

    /**
     * Runs the example.
     *
     * @return The states entered with the step of their entry, in order, such as {@code "PATROL 0, CHASE 64"}.
     */
    public static String run()
    {
        final Guard guard = new Guard();
        final StateTrack<Mode> track = new StateTrack<>();
        final StringBuilder entries = new StringBuilder();
        MACHINE.start(track, guard, Mode.PATROL);
        entries.append(track.getState()).append(' ').append(0);

        final int steps = (int) (RUN_SECONDS / STEP_SECONDS);
        final int intruderStep = (int) (INTRUDER_SECONDS / STEP_SECONDS);
        final int alarmStep = (int) (ALARM_SECONDS / STEP_SECONDS);
        for (int step = 1; step <= steps; step++)
        {
            if (step == intruderStep)
            {
                guard.intruder = guard.x + INTRUDER_AHEAD * guard.direction;
            }
            else if (step == alarmStep)
            {
                guard.intruder = guard.x - INTRUDER_BEHIND * guard.direction;
                MACHINE.request(track, Mode.CHASE);
            }
            MACHINE.update(track, guard, STEP_SECONDS);
            if (track.isEntered())
            {
                entries.append(", ").append(track.getState()).append(' ').append(step);
            }
        }
        return entries.toString();
    }

    /**
     * What the guard does.
     *
     * @since 11.0.0
     */
    public enum Mode
    {
        /** Walks to and fro, looking ahead. */
        PATROL,
        /** Runs to the intruder. */
        CHASE,
        /** Hits the intruder. */
        ATTACK,
        /** Searches for the intruder lost, then patrols again. */
        GIVE_UP
    }

    /**
     * The context of the handlers: the guard and the intruder it may see.
     */
    private static final class Guard
    {
        /** Position of the guard, in meters. */
        private double x;
        /** Direction of the guard, {@code 1} or {@code -1}. */
        private double direction = 1.0;
        /** Position of the intruder, in meters, {@code NaN} when there is none. */
        private double intruder = Double.NaN;

        /**
         * Creates a guard at {@code 0} facing {@code +X}, with no intruder.
         */
        Guard()
        {
            super();
        }

        /**
         * Returns whether the guard sees the intruder.
         *
         * @param aheadOnly {@code true} to see ahead only, {@code false} to see around.
         * @return {@code true} if the intruder is there, within sight.
         */
        boolean sees(boolean aheadOnly)
        {
            final double distance = intruder - x;
            final boolean ahead = !aheadOnly || distance * direction >= 0.0;
            return !Double.isNaN(intruder) && Math.abs(distance) <= SIGHT && ahead;
        }
    }

    /**
     * Patrol: walks to and fro, and chases the intruder seen ahead.
     */
    private static final class Patrol implements StateHandler<Mode, Guard>
    {
        /**
         * Creates the handler.
         */
        Patrol()
        {
            super();
        }

        @Override
        public Mode update(StateTrack<Mode> track, Guard guard, double stepSeconds)
        {
            final Mode next;
            if (guard.sees(true))
            {
                next = Mode.CHASE;
            }
            else
            {
                if (Math.abs(guard.x) >= PATROL_RANGE)
                {
                    guard.direction = -Math.signum(guard.x);
                }
                guard.x += guard.direction * PATROL_SPEED * stepSeconds;
                next = Mode.PATROL;
            }
            return next;
        }
    }

    /**
     * Chase: turns to the intruder on entry, runs to it, attacks it within reach, gives up when it is not seen.
     */
    private static final class Chase implements StateHandler<Mode, Guard>
    {
        /**
         * Creates the handler.
         */
        Chase()
        {
            super();
        }

        @Override
        public void enter(StateTrack<Mode> track, Guard guard)
        {
            guard.direction = Math.signum(guard.intruder - guard.x);
        }

        @Override
        public Mode update(StateTrack<Mode> track, Guard guard, double stepSeconds)
        {
            final Mode next;
            if (guard.sees(false))
            {
                guard.direction = Math.signum(guard.intruder - guard.x);
                guard.x += guard.direction * CHASE_SPEED * stepSeconds;
                next = Math.abs(guard.intruder - guard.x) <= REACH ? Mode.ATTACK : Mode.CHASE;
            }
            else
            {
                next = Mode.GIVE_UP;
            }
            return next;
        }
    }

    /**
     * Attack: lasts its duration, then chases again; its hit, landed when it is left, makes the intruder flee.
     */
    private static final class Attack implements StateHandler<Mode, Guard>
    {
        /**
         * Creates the handler.
         */
        Attack()
        {
            super();
        }

        @Override
        public Mode update(StateTrack<Mode> track, Guard guard, double stepSeconds)
        {
            return track.getTime() >= ATTACK_SECONDS ? Mode.CHASE : Mode.ATTACK;
        }

        @Override
        public void exit(StateTrack<Mode> track, Guard guard)
        {
            guard.intruder = Double.NaN;
        }
    }

    /**
     * Give up: searches around for a while, chasing the intruder seen again, then patrols.
     */
    private static final class GiveUp implements StateHandler<Mode, Guard>
    {
        /**
         * Creates the handler.
         */
        GiveUp()
        {
            super();
        }

        @Override
        public Mode update(StateTrack<Mode> track, Guard guard, double stepSeconds)
        {
            final Mode next;
            if (guard.sees(false))
            {
                next = Mode.CHASE;
            }
            else if (track.getTime() >= SEARCH_SECONDS)
            {
                next = Mode.PATROL;
            }
            else
            {
                next = Mode.GIVE_UP;
            }
            return next;
        }
    }
}
