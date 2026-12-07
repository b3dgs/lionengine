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

import java.util.EnumMap;
import java.util.Map;

/**
 * Builds {@link AnimationStates}: the animation of each state and the next state of a state whose animation is played
 * once (REQ-ANIM-004, ADR-0230, ADR-0237).
 *
 * <p>
 * A state is given at most one animation. A next state is accepted only with an {@link AnimationLoop#ONCE}
 * animation, the only kind that finishes; it may be the state itself, which re-enters it if the machine allows it. The
 * builder may go on after {@link #build()}: the animation states it built do not change. Not thread-safe; one builder
 * per thread.
 * </p>
 *
 * @param <S> The type of the states, an enum.
 * @since 11.0.0
 */
public final class AnimationStatesBuilder<S extends Enum<S>>
{
    /** Name of the state in messages. */
    private static final String NAME_STATE = "State";
    /** Name of the animation in messages. */
    private static final String NAME_ANIMATION = "Animation";

    /** Animations by state. */
    private final Map<S, Animation> animations;
    /** Next states by state. */
    private final Map<S, S> nexts;

    /**
     * Creates a builder with no animation.
     *
     * @param type The enum of the states, not {@code null}.
     * @throws IllegalArgumentException If the type is {@code null} or not an enum.
     */
    public AnimationStatesBuilder(Class<S> type)
    {
        super();

        if (type == null || !type.isEnum())
        {
            throw new IllegalArgumentException("State type must be an enum: " + type);
        }
        animations = new EnumMap<>(type);
        nexts = new EnumMap<>(type);
    }

    /**
     * Sets the animation of a state, played from its first frame each time the state is entered.
     *
     * @param state The state, not {@code null}.
     * @param animation The animation of the state, not {@code null}.
     * @return This builder.
     * @throws IllegalArgumentException If an argument is {@code null} or the state already has an animation.
     */
    public AnimationStatesBuilder<S> animation(S state, Animation animation)
    {
        ImageCache.checkNotNull(state, NAME_STATE);
        ImageCache.checkNotNull(animation, NAME_ANIMATION);
        if (animations.containsKey(state))
        {
            throw new IllegalArgumentException("State already has an animation: " + state);
        }
        animations.put(state, animation);
        return this;
    }

    /**
     * Sets the animation of a state, played once from its first frame each time the state is entered, and the state
     * requested on the machine when it finishes.
     *
     * @param state The state, not {@code null}.
     * @param animation The animation of the state, {@link AnimationLoop#ONCE}, not {@code null}.
     * @param next The state requested when the animation finishes, not {@code null}.
     * @return This builder.
     * @throws IllegalArgumentException If an argument is {@code null}, the animation is not
     *             {@link AnimationLoop#ONCE} or the state already has an animation; the builder is then unchanged.
     */
    public AnimationStatesBuilder<S> animation(S state, Animation animation, S next)
    {
        ImageCache.checkNotNull(state, NAME_STATE);
        ImageCache.checkNotNull(next, "Next state");
        ImageCache.checkNotNull(animation, NAME_ANIMATION);
        if (animation.getLoop() != AnimationLoop.ONCE)
        {
            throw new IllegalArgumentException("Next state "
                                               + next
                                               + " of "
                                               + state
                                               + " needs an animation played once, not "
                                               + animation.getLoop());
        }
        animation(state, animation);
        nexts.put(state, next);
        return this;
    }

    /**
     * Builds the animation states from the animations and next states given so far.
     *
     * @return The animation states, immutable.
     */
    public AnimationStates<S> build()
    {
        return new AnimationStates<>(new EnumMap<>(animations), new EnumMap<>(nexts));
    }
}
