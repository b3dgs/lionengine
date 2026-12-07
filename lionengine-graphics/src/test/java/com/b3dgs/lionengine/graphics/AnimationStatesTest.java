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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.StateMachine;
import com.b3dgs.lionengine.StateMachineBuilder;
import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link AnimationStates} and {@link AnimationStatesBuilder}: the animation of a state played on its entry only,
 * a state without an animation leaving the animator as it is, the next state requested when a {@code ONCE} animation
 * finishes and applied at the next update of the machine, the refusals, and the form of an {@link AnimatedSprite}
 * (REQ-ANIM-004, ADR-0230, ADR-0237).
 */
final class AnimationStatesTest
{
    /** Step of the tests in seconds, exact in binary. */
    private static final double STEP = 0.25;
    /** Idle: two cells, looping. */
    private static final Animation IDLE_ANIMATION = new Animation(new int[]
    {
        0, 1
    }, STEP, AnimationLoop.LOOP);
    /** Attack: two cells, played once, then back to idle. */
    private static final Animation ATTACK_ANIMATION = new Animation(new int[]
    {
        2, 3
    }, STEP, AnimationLoop.ONCE);
    /** Jump: one cell, played once, with no next state. */
    private static final Animation JUMP_ANIMATION = new Animation(new int[]
    {
        4
    }, STEP, AnimationLoop.ONCE);
    /** Swing: two cells, to and fro. */
    private static final Animation SWING_ANIMATION = new Animation(new int[]
    {
        5, 6
    }, STEP, AnimationLoop.PING_PONG);
    /** A cell outside the sheet of the hero, which has 8. */
    private static final Animation OUTSIDE_ANIMATION = new Animation(new int[]
    {
        8
    }, STEP, AnimationLoop.LOOP);
    /** Key of the hero image: 64 by 32 pixels, 8 cells of 16 pixels. */
    private static final ResourceKey HERO = new ResourceKey("sprites/hero.png");
    /** Id of the hero sheet. */
    private static final ResourceKey HERO_SHEET = new ResourceKey("sheets/hero");

    /** The context of the machine: the handlers need none. */
    private final Object context = new Object();
    /** The animation states under test: idle, an attack back to idle, a jump, no animation for the wait. */
    private AnimationStates<Move> states;
    /** The machine: every change allowed, idle re-entry too. */
    private StateMachine<Move, Object> machine;
    /** The track of the object. */
    private StateTrack<Move> track;
    /** The animator of the object. */
    private Animator animator;

    /**
     * Creates the animation states, the machine, the track and the animator for each test.
     */
    @BeforeEach
    void prepare()
    {
        states = new AnimationStatesBuilder<>(Move.class).animation(Move.IDLE, IDLE_ANIMATION)
                                                         .animation(Move.ATTACK, ATTACK_ANIMATION, Move.IDLE)
                                                         .animation(Move.JUMP, JUMP_ANIMATION)
                                                         .build();
        machine = new StateMachineBuilder<Move, Object>(Move.class).allowAll().allow(Move.IDLE, Move.IDLE).build();
        track = new StateTrack<>();
        animator = new Animator();
    }

    /**
     * Starts the track in a state and updates the animation states, as the game does after a start.
     *
     * @param initial The initial state.
     */
    private void start(Move initial)
    {
        machine.start(track, context, initial);
        states.update(machine, track, animator);
    }

    /**
     * Runs a step in the order of the game: the machine, the animation states, then the animator.
     */
    private void step()
    {
        machine.update(track, context, STEP);
        states.update(machine, track, animator);
        animator.update(STEP);
    }

    /**
     * The builder gives each state its animation and next state; a state without them has none.
     */
    @Test
    void testBuilder()
    {
        assertSame(IDLE_ANIMATION, states.getAnimation(Move.IDLE));
        assertSame(ATTACK_ANIMATION, states.getAnimation(Move.ATTACK));
        assertSame(JUMP_ANIMATION, states.getAnimation(Move.JUMP));
        assertNull(states.getAnimation(Move.WAIT));
        assertNull(states.getNext(Move.IDLE));
        assertEquals(Move.IDLE, states.getNext(Move.ATTACK));
        assertNull(states.getNext(Move.JUMP));
        assertNull(states.getNext(Move.WAIT));
    }

    /**
     * The builder refuses a {@code null} type, state, animation or next state, and a second animation for a state.
     */
    @Test
    void testBuilderRefusals()
    {
        final AnimationStatesBuilder<Move> builder = new AnimationStatesBuilder<>(Move.class);
        builder.animation(Move.IDLE, IDLE_ANIMATION);

        assertThrows(IllegalArgumentException.class, () -> new AnimationStatesBuilder<Move>(null));
        assertThrows(IllegalArgumentException.class, () -> builder.animation(null, IDLE_ANIMATION));
        assertThrows(IllegalArgumentException.class, () -> builder.animation(Move.RUN, null));
        assertThrows(IllegalArgumentException.class, () -> builder.animation(Move.IDLE, JUMP_ANIMATION));
        assertThrows(IllegalArgumentException.class, () -> builder.animation(null, JUMP_ANIMATION, Move.IDLE));
        assertThrows(IllegalArgumentException.class, () -> builder.animation(Move.JUMP, null, Move.IDLE));
        assertThrows(IllegalArgumentException.class, () -> builder.animation(Move.JUMP, JUMP_ANIMATION, null));
        assertThrows(IllegalArgumentException.class, () -> builder.animation(Move.IDLE, JUMP_ANIMATION, Move.RUN));

        final AnimationStates<Move> built = builder.build();
        assertSame(IDLE_ANIMATION, built.getAnimation(Move.IDLE));
        assertNull(built.getAnimation(Move.JUMP));
        assertNull(built.getNext(Move.IDLE));
    }

    /**
     * A next state given with an animation that is not played once is refused, and the builder is unchanged.
     */
    @Test
    void testNextRefusedOnLoopingAnimation()
    {
        final AnimationStatesBuilder<Move> builder = new AnimationStatesBuilder<>(Move.class);

        final IllegalArgumentException loop = assertThrows(IllegalArgumentException.class,
                                                           () -> builder.animation(Move.RUN,
                                                                                   IDLE_ANIMATION,
                                                                                   Move.IDLE));
        assertEquals("Next state IDLE of RUN needs an animation played once, not LOOP", loop.getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.animation(Move.RUN, SWING_ANIMATION, Move.IDLE));

        final AnimationStates<Move> built = builder.build();
        assertNull(built.getAnimation(Move.RUN));
        assertNull(built.getNext(Move.RUN));
        builder.animation(Move.RUN, SWING_ANIMATION);
        assertSame(SWING_ANIMATION, builder.build().getAnimation(Move.RUN));
    }

    /**
     * The animation states built do not change when the builder goes on.
     */
    @Test
    void testBuildCopies()
    {
        final AnimationStatesBuilder<Move> builder = new AnimationStatesBuilder<>(Move.class);
        builder.animation(Move.IDLE, IDLE_ANIMATION);
        final AnimationStates<Move> first = builder.build();

        builder.animation(Move.ATTACK, ATTACK_ANIMATION, Move.IDLE);
        final AnimationStates<Move> second = builder.build();

        assertNull(first.getAnimation(Move.ATTACK));
        assertNull(first.getNext(Move.ATTACK));
        assertSame(ATTACK_ANIMATION, second.getAnimation(Move.ATTACK));
        assertEquals(Move.IDLE, second.getNext(Move.ATTACK));
    }

    /**
     * The getters refuse a {@code null} state.
     */
    @Test
    void testGettersRefuseNull()
    {
        assertThrows(IllegalArgumentException.class, () -> states.getAnimation(null));
        assertThrows(IllegalArgumentException.class, () -> states.getNext(null));
    }

    /**
     * The update after the start plays the animation of the initial state from its first frame.
     */
    @Test
    void testStartPlaysInitialState()
    {
        start(Move.IDLE);

        assertEquals(AnimatorState.PLAYING, animator.getState());
        assertSame(IDLE_ANIMATION, animator.getAnimation());
        assertEquals(0, animator.getFrameIndex());
        assertEquals(0, animator.getFrame());
    }

    /**
     * The animation is played on the entry of a state only: the next updates let the animator go on.
     */
    @Test
    void testPlayedOnEntryOnly()
    {
        start(Move.IDLE);

        step();
        assertEquals(1, animator.getFrame());
        step();
        assertEquals(0, animator.getFrame());
        step();
        assertEquals(1, animator.getFrame());
        assertSame(IDLE_ANIMATION, animator.getAnimation());
        assertEquals(Move.IDLE, track.getState());
    }

    /**
     * Entering a state plays its animation from its first frame, also when the animator plays it already.
     */
    @Test
    void testReentryPlaysFromFirstFrame()
    {
        start(Move.IDLE);
        step();
        assertEquals(1, animator.getFrameIndex());

        machine.request(track, Move.IDLE);
        machine.update(track, context, STEP);
        assertTrue(track.isEntered());
        states.update(machine, track, animator);

        assertEquals(0, animator.getFrameIndex());
        assertEquals(0.0, animator.getFrameTime());
        assertEquals(AnimatorState.PLAYING, animator.getState());
    }

    /**
     * A state without an animation leaves the animator as it is: the animation of the state left goes on.
     */
    @Test
    void testStateWithoutAnimationLeavesAnimator()
    {
        start(Move.IDLE);
        step();
        machine.request(track, Move.WAIT);

        step();

        assertEquals(Move.WAIT, track.getState());
        assertSame(IDLE_ANIMATION, animator.getAnimation());
        assertEquals(AnimatorState.PLAYING, animator.getState());
        assertEquals(0, animator.getFrame());
        step();
        assertEquals(1, animator.getFrame());
    }

    /**
     * When the animation of a state with a next state finishes, the next state is requested at the next update of
     * the animation states, applied at the next update of the machine, and its animation played.
     */
    @Test
    void testNextRequestedWhenFinished()
    {
        start(Move.IDLE);
        machine.request(track, Move.ATTACK);
        step();
        assertEquals(Move.ATTACK, track.getState());
        assertSame(ATTACK_ANIMATION, animator.getAnimation());
        assertEquals(3, animator.getFrame());

        step();
        assertEquals(AnimatorState.FINISHED, animator.getState());
        assertNull(track.getRequest());

        machine.update(track, context, STEP);
        states.update(machine, track, animator);
        assertEquals(Move.ATTACK, track.getState());
        assertEquals(Move.IDLE, track.getRequest());
        animator.update(STEP);
        assertEquals(3, animator.getFrame());

        machine.update(track, context, STEP);
        assertEquals(Move.IDLE, track.getState());
        assertEquals(Move.ATTACK, track.getPrevious());
        assertTrue(track.isEntered());
        states.update(machine, track, animator);
        assertSame(IDLE_ANIMATION, animator.getAnimation());
        assertEquals(AnimatorState.PLAYING, animator.getState());
        assertEquals(0, animator.getFrame());
        assertNull(track.getRequest());
    }

    /**
     * A finished animation of a state without a next state requests nothing: the state stays until left.
     */
    @Test
    void testFinishedWithoutNextRequestsNothing()
    {
        start(Move.JUMP);
        step();
        assertEquals(AnimatorState.FINISHED, animator.getState());

        step();
        step();

        assertEquals(Move.JUMP, track.getState());
        assertNull(track.getRequest());
        assertEquals(4, animator.getFrame());
    }

    /**
     * A request pending when the animation finishes, made by the game, is kept.
     */
    @Test
    void testPendingRequestKept()
    {
        start(Move.ATTACK);
        step();
        step();
        assertEquals(AnimatorState.FINISHED, animator.getState());

        machine.update(track, context, STEP);
        machine.request(track, Move.JUMP);
        states.update(machine, track, animator);

        assertEquals(Move.JUMP, track.getRequest());
        step();
        assertEquals(Move.JUMP, track.getState());
        assertSame(JUMP_ANIMATION, animator.getAnimation());
    }

    /**
     * Entering a state without an animation while the animator is finished requests nothing, and the next state of a
     * state left finished is not requested for it.
     */
    @Test
    void testEnteredWithoutAnimationWhileFinished()
    {
        start(Move.ATTACK);
        step();
        step();
        assertEquals(AnimatorState.FINISHED, animator.getState());
        machine.request(track, Move.WAIT);

        step();
        assertEquals(Move.WAIT, track.getState());
        assertNull(track.getRequest());
        step();
        assertNull(track.getRequest());
        assertEquals(Move.WAIT, track.getState());
        assertSame(ATTACK_ANIMATION, animator.getAnimation());
    }

    /**
     * A next state that the machine does not allow from the current state is refused by the machine, and nothing is
     * requested.
     */
    @Test
    void testNextNotAllowed()
    {
        machine = new StateMachineBuilder<Move, Object>(Move.class).allow(Move.IDLE, Move.ATTACK).build();
        start(Move.IDLE);
        machine.request(track, Move.ATTACK);
        step();
        step();
        machine.update(track, context, STEP);

        final IllegalStateException refused = assertThrows(IllegalStateException.class,
                                                           () -> states.update(machine, track, animator));
        assertEquals("Transition not allowed: ATTACK -> IDLE", refused.getMessage());
        assertNull(track.getRequest());
        assertEquals(Move.ATTACK, track.getState());
    }

    /**
     * The update refuses a {@code null} argument and a track not started, and changes nothing.
     */
    @Test
    void testUpdateRefusals()
    {
        final StateTrack<Move> idle = new StateTrack<>();
        machine.start(track, context, Move.IDLE);

        assertThrows(IllegalArgumentException.class, () -> states.update(null, track, animator));
        assertThrows(IllegalArgumentException.class, () -> states.update(machine, null, animator));
        assertThrows(IllegalArgumentException.class, () -> states.update(machine, track, (Animator) null));
        assertThrows(IllegalArgumentException.class, () -> states.update(machine, track, (AnimatedSprite) null));
        assertThrows(IllegalStateException.class, () -> states.update(machine, idle, animator));
        assertFalse(idle.isStarted());
        assertEquals(AnimatorState.STOPPED, animator.getState());
        assertNull(animator.getAnimation());
    }

    /**
     * The form of an animated sprite plays the animation of the state entered, shows its frames, requests the next
     * state when it finishes, and refuses an animation whose frames are not frames of the sprite.
     */
    @Test
    void testAnimatedSprite()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(HERO, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        final AnimatedSprite hero = new AnimatedSprite(new Sprite(group.add(HERO_SHEET, HERO, new SheetGrid(16, 16))));

        machine.start(track, context, Move.ATTACK);
        states.update(machine, track, hero);
        assertSame(ATTACK_ANIMATION, hero.getAnimation());
        assertEquals(2, hero.getSprite().getFrame());
        hero.update(STEP);
        assertEquals(3, hero.getSprite().getFrame());
        hero.update(STEP);
        assertEquals(AnimatorState.FINISHED, hero.getState());

        machine.update(track, context, STEP);
        states.update(machine, track, hero);
        assertEquals(Move.IDLE, track.getRequest());
        machine.update(track, context, STEP);
        states.update(machine, track, hero);
        assertSame(IDLE_ANIMATION, hero.getAnimation());
        assertEquals(0, hero.getSprite().getFrame());

        final AnimationStates<Move> outside = new AnimationStatesBuilder<>(Move.class).animation(Move.JUMP,
                                                                                                 OUTSIDE_ANIMATION)
                                                                                      .build();
        machine.request(track, Move.JUMP);
        machine.update(track, context, STEP);
        assertThrows(IllegalArgumentException.class, () -> outside.update(machine, track, hero));
        assertSame(IDLE_ANIMATION, hero.getAnimation());
    }

    /**
     * States of the tests.
     */
    private enum Move
    {
        /** Stands, looping. */
        IDLE,
        /** Runs, without animation in the tests of the update. */
        RUN,
        /** Attacks once, then back to idle. */
        ATTACK,
        /** Jumps once, with no next state. */
        JUMP,
        /** Waits, without animation. */
        WAIT
    }
}
