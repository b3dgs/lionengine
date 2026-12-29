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
 * A hero whose states hold others: what the ground states share, and what the air states share, is written once
 * (REQ-FSM-002, ADR-0588).
 *
 * <p>
 * {@link Move#GROUND} holds {@link Move#IDLE} and {@link Move#RUN}, {@link Move#AIR} holds {@link Move#JUMP} and
 * {@link Move#FALL}. The handler of the ground makes the hero jump, whatever it does there; the one of the air applies
 * gravity and lands it. A hit, from another system, requests {@link Move#HURT}, a transition declared once for each of
 * the two holders. The hero is always in a state that holds no other; a change to a holder enters the first state
 * nested in it, so landing gives {@link Move#IDLE}. The steps are a power of two of a second so that the positions are
 * exact. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class NestedStatesExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 64.0;
    /** Number of steps of the run. */
    public static final int STEPS = 160;
    /** Step from which the hero runs. */
    public static final int RUN_STEP = 10;
    /** Step of the jump. */
    public static final int JUMP_STEP = 20;
    /** Step of the hit, in the air. */
    public static final int HIT_STEP = 60;
    /** Upward speed of a jump, in meters per second. */
    public static final double JUMP_SPEED = 4.0;
    /** Gravity, in meters per second squared. */
    public static final double GRAVITY = 8.0;
    /** Duration of the hurt state, in seconds. */
    public static final double HURT_SECONDS = 0.5;

    /** The machine of the hero. */
    private static final StateMachine<Move, Hero> MACHINE = createMachine();

    /**
     * Private constructor.
     */
    private NestedStatesExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the machine: the states each one holds, the first one being entered, their handlers and the transitions.
     *
     * @return The machine.
     */
    private static StateMachine<Move, Hero> createMachine()
    {
        final StateMachineBuilder<Move, Hero> builder = new StateMachineBuilder<>(Move.class);
        builder.nest(Move.GROUND, Move.IDLE).nest(Move.GROUND, Move.RUN);
        builder.nest(Move.AIR, Move.JUMP).nest(Move.AIR, Move.FALL);
        final StateHandler<Move, Hero> walk = new Walk();
        builder.handler(Move.GROUND, new Ground());
        builder.handler(Move.IDLE, walk);
        builder.handler(Move.RUN, walk);
        builder.handler(Move.AIR, new Air());
        builder.handler(Move.JUMP, new Jump());
        builder.handler(Move.HURT, new Hurt());
        builder.allow(Move.IDLE, Move.RUN).allow(Move.RUN, Move.IDLE);
        builder.allow(Move.JUMP, Move.FALL);
        builder.allow(Move.GROUND, Move.AIR).allow(Move.AIR, Move.GROUND);
        builder.allow(Move.GROUND, Move.HURT).allow(Move.AIR, Move.HURT);
        builder.allow(Move.HURT, Move.FALL);
        return builder.build();
    }

    /**
     * Runs the example.
     *
     * @return The states entered with the step of their entry, in order, such as {@code "IDLE 0, RUN 10"}, then the
     *         number of steps spent on the ground.
     */
    public static String run()
    {
        final Hero hero = new Hero();
        final StateTrack<Move> track = hero.track;
        final StringBuilder entries = new StringBuilder();
        MACHINE.start(track, hero, Move.GROUND);
        entries.append(track.getState()).append(' ').append(0);

        int ground = 0;
        for (int step = 1; step <= STEPS; step++)
        {
            hero.runs = step >= RUN_STEP;
            hero.jumps = step == JUMP_STEP;
            if (step == HIT_STEP)
            {
                MACHINE.request(track, Move.HURT);
            }
            MACHINE.update(track, hero, STEP_SECONDS);
            if (track.isEntered())
            {
                entries.append(", ").append(track.getState()).append(' ').append(step);
            }
            if (MACHINE.isIn(track, Move.GROUND))
            {
                ground++;
            }
        }
        return entries.append("; ground ").append(ground).toString();
    }

    /**
     * What the hero does.
     *
     * @since 11.0.0
     */
    public enum Move
    {
        /** On the ground: holds {@link #IDLE} and {@link #RUN}. */
        GROUND,
        /** Stands. */
        IDLE,
        /** Runs. */
        RUN,
        /** In the air: holds {@link #JUMP} and {@link #FALL}. */
        AIR,
        /** Goes up. */
        JUMP,
        /** Goes down. */
        FALL,
        /** Was hit, on the ground or in the air. */
        HURT
    }

    /**
     * The context of the handlers: the hero, with its track, and the keys held.
     */
    private static final class Hero
    {
        /** What the hero does. */
        private final StateTrack<Move> track = new StateTrack<>();
        /** Height, in meters. */
        private double y;
        /** Vertical speed, in meters per second. */
        private double speed;
        /** Whether the run key is held. */
        private boolean runs;
        /** Whether the jump key is pressed. */
        private boolean jumps;

        /**
         * Creates a hero standing on the ground.
         */
        Hero()
        {
            super();
        }
    }

    /**
     * On the ground: jumps, whatever the hero does there.
     */
    private static final class Ground implements StateHandler<Move, Hero>
    {
        /**
         * Creates the handler.
         */
        Ground()
        {
            super();
        }

        @Override
        public Move update(StateTrack<Move> track, Hero hero, double stepSeconds)
        {
            return hero.jumps ? Move.AIR : Move.GROUND;
        }
    }

    /**
     * Stands or runs, as the key is held.
     */
    private static final class Walk implements StateHandler<Move, Hero>
    {
        /**
         * Creates the handler.
         */
        Walk()
        {
            super();
        }

        @Override
        public Move update(StateTrack<Move> track, Hero hero, double stepSeconds)
        {
            return hero.runs ? Move.RUN : Move.IDLE;
        }
    }

    /**
     * In the air: falls faster and faster, and lands.
     */
    private static final class Air implements StateHandler<Move, Hero>
    {
        /**
         * Creates the handler.
         */
        Air()
        {
            super();
        }

        @Override
        public Move update(StateTrack<Move> track, Hero hero, double stepSeconds)
        {
            hero.speed -= GRAVITY * stepSeconds;
            hero.y = Math.max(0.0, hero.y + hero.speed * stepSeconds);
            return hero.y > 0.0 ? Move.AIR : Move.GROUND;
        }
    }

    /**
     * Leaves the ground, until the top of the jump.
     */
    private static final class Jump implements StateHandler<Move, Hero>
    {
        /**
         * Creates the handler.
         */
        Jump()
        {
            super();
        }

        @Override
        public void enter(StateTrack<Move> track, Hero hero)
        {
            hero.speed = JUMP_SPEED;
        }

        @Override
        public Move update(StateTrack<Move> track, Hero hero, double stepSeconds)
        {
            return hero.speed > 0.0 ? Move.JUMP : Move.FALL;
        }
    }

    /**
     * Was hit: hangs for a while, then falls.
     */
    private static final class Hurt implements StateHandler<Move, Hero>
    {
        /**
         * Creates the handler.
         */
        Hurt()
        {
            super();
        }

        @Override
        public void enter(StateTrack<Move> track, Hero hero)
        {
            hero.speed = 0.0;
        }

        @Override
        public Move update(StateTrack<Move> track, Hero hero, double stepSeconds)
        {
            return track.getTime() >= HURT_SECONDS ? Move.FALL : Move.HURT;
        }
    }
}
