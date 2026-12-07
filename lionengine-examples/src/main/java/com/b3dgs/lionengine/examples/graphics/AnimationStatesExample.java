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
package com.b3dgs.lionengine.examples.graphics;

import com.b3dgs.lionengine.StateHandler;
import com.b3dgs.lionengine.StateMachine;
import com.b3dgs.lionengine.StateMachineBuilder;
import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.AnimationStates;
import com.b3dgs.lionengine.graphics.AnimationStatesBuilder;
import com.b3dgs.lionengine.graphics.Animator;

/**
 * A hero whose animation follows its state: it stands, runs, jumps and attacks, the attack going back to idle when its
 * animation finishes (REQ-ANIM-004, REQ-FSM-001, ADR-0230, ADR-0238).
 *
 * <p>
 * A {@link StateMachine} and an {@link AnimationStates} are built once for every hero; each hero has its own
 * {@link StateTrack} and {@link Animator}. Each step runs the machine, then the animation states, then the animator,
 * and the render phase would draw the cell of the animator. The handlers read the input: standing or running, the hero
 * runs while {@link #RUN_FROM} to {@link #RUN_TO} hold the run, jumps at {@link #JUMP_AT} and attacks at
 * {@link #ATTACK_AT}. The jump plays its animation once and holds its last cell until its handler lands; the attack has
 * no handler at all: the animation states request {@link Move#IDLE} when its animation finishes. The step is a power of
 * two of a second so that the times and heights are exact. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class AnimationStatesExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 16.0;
    /** Number of steps of the run. */
    public static final int STEPS = 48;
    /** First step of the run held. */
    public static final int RUN_FROM = 8;
    /** Last step of the run held. */
    public static final int RUN_TO = 31;
    /** Step of the jump pressed. */
    public static final int JUMP_AT = 16;
    /** Step of the attack pressed. */
    public static final int ATTACK_AT = 40;
    /** Upward speed at the start of a jump, in meters per second. */
    public static final double JUMP_SPEED = 4.0;
    /** Gravity, in meters per second squared. */
    public static final double GRAVITY = 16.0;

    /** The machine of the heroes. */
    private static final StateMachine<Move, Hero> MACHINE = createMachine();
    /** The animations of the states of the heroes. */
    private static final AnimationStates<Move> ANIMATIONS = Sheet.createStates();

    /**
     * Private constructor.
     */
    private AnimationStatesExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the machine of the heroes: one handler for the ground, one for the jump, none for the attack.
     *
     * @return The machine.
     */
    private static StateMachine<Move, Hero> createMachine()
    {
        final StateHandler<Move, Hero> ground = new Ground();
        final StateMachineBuilder<Move, Hero> builder = new StateMachineBuilder<>(Move.class);
        builder.handler(Move.IDLE, ground);
        builder.handler(Move.RUN, ground);
        builder.handler(Move.JUMP, new Jump());
        builder.allow(Move.IDLE, Move.RUN).allow(Move.IDLE, Move.JUMP).allow(Move.IDLE, Move.ATTACK);
        builder.allow(Move.RUN, Move.IDLE).allow(Move.RUN, Move.JUMP).allow(Move.RUN, Move.ATTACK);
        builder.allow(Move.JUMP, Move.IDLE).allow(Move.JUMP, Move.RUN);
        builder.allow(Move.ATTACK, Move.IDLE);
        return builder.build();
    }

    /**
     * Runs the example.
     *
     * @return The states entered with the step of their entry, such as {@code "IDLE 0, RUN 8"}, and the cell drawn
     *         after each step, from the first.
     */
    public static Result run()
    {
        final Hero hero = new Hero();
        final StateTrack<Move> track = new StateTrack<>();
        final Animator animator = new Animator();
        final StringBuilder entries = new StringBuilder();
        final StringBuilder cells = new StringBuilder();

        MACHINE.start(track, hero, Move.IDLE);
        ANIMATIONS.update(MACHINE, track, animator);
        entries.append(track.getState()).append(' ').append(0);

        for (int step = 1; step <= STEPS; step++)
        {
            hero.run = step >= RUN_FROM && step <= RUN_TO;
            hero.jump = step == JUMP_AT;
            hero.attack = step == ATTACK_AT;

            MACHINE.update(track, hero, STEP_SECONDS);
            ANIMATIONS.update(MACHINE, track, animator);
            animator.update(STEP_SECONDS);

            if (track.isEntered())
            {
                entries.append(", ").append(track.getState()).append(' ').append(step);
            }
            if (step > 1)
            {
                cells.append(' ');
            }
            cells.append(animator.getFrame());
        }
        return new Result(entries.toString(), cells.toString());
    }

    /**
     * Result of the example.
     *
     * @param entries The states entered with the step of their entry, in order.
     * @param cells The cell drawn after each step, from the first, separated by a space.
     * @since 11.0.0
     */
    public record Result(String entries, String cells)
    {
        // Value type of the example.
    }

    /**
     * What the hero does.
     *
     * @since 11.0.0
     */
    public enum Move
    {
        /** Stands. */
        IDLE,
        /** Runs. */
        RUN,
        /** Jumps, until it lands. */
        JUMP,
        /** Attacks, until its animation finishes. */
        ATTACK
    }

    /**
     * The animations of the sheet of the heroes, their durations powers of two of a second.
     */
    private static final class Sheet
    {
        /** Standing: cells 0 and 1, a quarter of a second each, looping. */
        private static final Animation IDLE = new Animation(new int[]
        {
            0, 1
        }, 0.25, AnimationLoop.LOOP);
        /** Running: cells 2 to 5, an eighth of a second each, looping. */
        private static final Animation RUN = new Animation(new int[]
        {
            2, 3, 4, 5
        }, 0.125, AnimationLoop.LOOP);
        /** Jumping: cells 6 to 8, rising, at the top, falling, played once. */
        private static final Animation JUMP = new Animation(new int[]
        {
            6, 7, 8
        }, 0.125, AnimationLoop.ONCE);
        /** Attacking: cells 9 to 11, played once, then back to idle. */
        private static final Animation ATTACK = new Animation(new int[]
        {
            9, 10, 11
        }, 0.125, AnimationLoop.ONCE);

        /**
         * Private constructor.
         */
        private Sheet()
        {
            throw new UnsupportedOperationException();
        }

        /**
         * Builds the animations of the states of the heroes: the attack goes back to idle when its animation finishes.
         *
         * @return The animation states.
         */
        private static AnimationStates<Move> createStates()
        {
            final AnimationStatesBuilder<Move> builder = new AnimationStatesBuilder<>(Move.class);
            builder.animation(Move.IDLE, IDLE);
            builder.animation(Move.RUN, RUN);
            builder.animation(Move.JUMP, JUMP);
            builder.animation(Move.ATTACK, ATTACK, Move.IDLE);
            return builder.build();
        }
    }

    /**
     * The context of the handlers: the input and the height of the hero.
     */
    private static final class Hero
    {
        /** The run is held. */
        private boolean run;
        /** The jump is pressed. */
        private boolean jump;
        /** The attack is pressed. */
        private boolean attack;
        /** Height above the ground, in meters. */
        private double height;
        /** Vertical speed, in meters per second, up. */
        private double speed;

        /**
         * Creates a hero on the ground, with no input.
         */
        Hero()
        {
            super();
        }
    }

    /**
     * On the ground, standing or running: attacks, jumps, runs or stands, after the input.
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
            final Move next;
            if (hero.attack)
            {
                next = Move.ATTACK;
            }
            else if (hero.jump)
            {
                next = Move.JUMP;
            }
            else if (hero.run)
            {
                next = Move.RUN;
            }
            else
            {
                next = Move.IDLE;
            }
            return next;
        }
    }

    /**
     * In the air: leaves the ground on entry, rises and falls, and lands running or standing.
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
            hero.height += hero.speed * stepSeconds;
            hero.speed -= GRAVITY * stepSeconds;
            final Move next;
            if (hero.height > 0.0)
            {
                next = Move.JUMP;
            }
            else
            {
                hero.height = 0.0;
                next = hero.run ? Move.RUN : Move.IDLE;
            }
            return next;
        }
    }
}
