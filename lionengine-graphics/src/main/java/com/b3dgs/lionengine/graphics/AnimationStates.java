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

import java.util.Map;

import com.b3dgs.lionengine.StateMachine;
import com.b3dgs.lionengine.StateTrack;

/**
 * The animations of the states of a {@link StateMachine}, shared by the objects of a kind: the animation of an object
 * follows its state (REQ-ANIM-004, ADR-0230, ADR-0237).
 *
 * <p>
 * Built once per kind of object by an {@link AnimationStatesBuilder}: the {@link Animation} of each state, and for a
 * state whose animation is {@link AnimationLoop#ONCE}, an optional next state, requested on the machine when the
 * animation finishes (an attack back to idle). A state without an animation leaves the animator as it is.
 * </p>
 *
 * <p>
 * The game calls {@link #update(StateMachine, StateTrack, Animator)} once per step for each object, after the update
 * of its machine and before the update of its animator, and once after the start of its track:
 * </p>
 *
 * <ol>
 * <li>when the track entered its state in the last call of the machine, the animation of that state, if any, is played
 * from its first frame ({@link Animator#play(Animation)}), also when the animator already plays it;</li>
 * <li>otherwise, when the state has a next state, the animator is {@link AnimatorState#FINISHED} and the track has no
 * pending request, the next state is requested ({@link StateMachine#request(StateTrack, Enum)}), applied at the next
 * update of the machine. A request already pending, made by the game, is kept.</li>
 * </ol>
 *
 * <p>
 * The next state is thus entered two updates of the machine after the update of the animator that finished the
 * animation, its last frame shown one more step. {@link #update(StateMachine, StateTrack, AnimatedSprite)} does the
 * same for an {@link AnimatedSprite}.
 * </p>
 *
 * <p>
 * Immutable: it holds no state of an object and may be shared by any number of objects and machines over the same
 * states. Runtime thread only, with the tracks and animators it updates; the updates allocate nothing.
 * </p>
 *
 * @param <S> The type of the states, an enum.
 * @since 11.0.0
 */
public final class AnimationStates<S extends Enum<S>>
{
    /** Name of the machine in messages. */
    private static final String NAME_MACHINE = "Machine";
    /** Name of the track in messages. */
    private static final String NAME_TRACK = "Track";
    /** Name of the state in messages. */
    private static final String NAME_STATE = "State";

    /** Animations by state; a state without one leaves the animator as it is. */
    private final Map<S, Animation> animations;
    /** Next states by state, only for states whose animation is {@link AnimationLoop#ONCE}. */
    private final Map<S, S> nexts;

    /**
     * Creates the animation states; built by {@link AnimationStatesBuilder#build()}.
     *
     * @param animations The animations by state, owned by this object.
     * @param nexts The next states by state, owned by this object.
     */
    AnimationStates(Map<S, Animation> animations, Map<S, S> nexts)
    {
        super();

        this.animations = animations;
        this.nexts = nexts;
    }

    /**
     * Checks the machine and the track given to an update.
     *
     * @param machine The machine.
     * @param track The track.
     * @throws IllegalArgumentException If the machine or the track is {@code null}.
     * @throws IllegalStateException If the track is not started.
     */
    private static void check(StateMachine<?, ?> machine, StateTrack<?> track)
    {
        ImageCache.checkNotNull(machine, NAME_MACHINE);
        ImageCache.checkNotNull(track, NAME_TRACK);
        if (!track.isStarted())
        {
            throw new IllegalStateException("Track is not started");
        }
    }

    /**
     * Plays the animation of the state entered, or requests the next state of a finished animation (see the class
     * description). Allocates nothing.
     *
     * @param machine The machine of the object, over the same states.
     * @param track The track of the object, started.
     * @param animator The animator of the object.
     * @throws IllegalArgumentException If an argument is {@code null}; nothing changes then.
     * @throws IllegalStateException If the track is not started, or the machine does not allow the next state from the
     *             current state; nothing changes then.
     */
    public void update(StateMachine<S, ?> machine, StateTrack<S> track, Animator animator)
    {
        check(machine, track);
        ImageCache.checkNotNull(animator, "Animator");
        final Animation entered = getEntered(track);
        if (entered == null)
        {
            requestNext(machine, track, animator.getState());
        }
        else
        {
            animator.play(entered);
        }
    }

    /**
     * Plays the animation of the state entered on the sprite, which shows its first frame, or requests the next state
     * of a finished animation (see the class description). Allocates nothing.
     *
     * @param machine The machine of the object, over the same states.
     * @param track The track of the object, started.
     * @param sprite The animated sprite of the object.
     * @throws IllegalArgumentException If an argument is {@code null}, or a frame of the animation to play is not a
     *             frame of the sprite; nothing changes then.
     * @throws IllegalStateException If the track is not started, or the machine does not allow the next state from the
     *             current state; nothing changes then.
     */
    public void update(StateMachine<S, ?> machine, StateTrack<S> track, AnimatedSprite sprite)
    {
        check(machine, track);
        ImageCache.checkNotNull(sprite, "Sprite");
        final Animation entered = getEntered(track);
        if (entered == null)
        {
            requestNext(machine, track, sprite.getState());
        }
        else
        {
            sprite.play(entered);
        }
    }

    /**
     * Returns the animation of a state.
     *
     * @param state The state, not {@code null}.
     * @return The animation, {@code null} if the state has none.
     * @throws IllegalArgumentException If the state is {@code null}.
     */
    public Animation getAnimation(S state)
    {
        ImageCache.checkNotNull(state, NAME_STATE);
        return animations.get(state);
    }

    /**
     * Returns the next state of a state, requested when its {@link AnimationLoop#ONCE} animation finishes.
     *
     * @param state The state, not {@code null}.
     * @return The next state, {@code null} if the state has none.
     * @throws IllegalArgumentException If the state is {@code null}.
     */
    public S getNext(S state)
    {
        ImageCache.checkNotNull(state, NAME_STATE);
        return nexts.get(state);
    }

    /**
     * Returns the animation to play: the one of the state entered in the last call of the machine.
     *
     * @param track The track, started.
     * @return The animation of the state entered, {@code null} if the state was not just entered or has none.
     */
    private Animation getEntered(StateTrack<S> track)
    {
        final Animation entered;
        if (track.isEntered())
        {
            entered = animations.get(track.getState());
        }
        else
        {
            entered = null;
        }
        return entered;
    }

    /**
     * Requests the next state of the current state when its animation finished and no request is pending.
     *
     * @param machine The machine.
     * @param track The track, started.
     * @param played The state of the animator.
     * @throws IllegalStateException If the machine does not allow the next state from the current state.
     */
    private void requestNext(StateMachine<S, ?> machine, StateTrack<S> track, AnimatorState played)
    {
        final S next = nexts.get(track.getState());
        final boolean finished = !track.isEntered() && played == AnimatorState.FINISHED;
        if (finished && next != null && track.getRequest() == null)
        {
            machine.request(track, next);
        }
    }
}
