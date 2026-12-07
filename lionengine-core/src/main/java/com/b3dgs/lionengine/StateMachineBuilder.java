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
package com.b3dgs.lionengine;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * Builds a {@link StateMachine}: the handler of each state and the allowed transitions (REQ-FSM-001, ADR-0230,
 * ADR-0235).
 *
 * <p>
 * A state without a handler does nothing and keeps itself. A transition is allowed only once declared: from a state to
 * another with {@link #allow(Enum, Enum)}, between every two different states with {@link #allowAll()}; re-entry,
 * from a state to itself, which leaves and enters it again, is allowed only by {@link #allow(Enum, Enum)} with the
 * same state twice. The builder may go on after {@link #build()}: the machines it built do not change. Not
 * thread-safe; one builder per thread.
 * </p>
 *
 * @param <S> The type of the states, an enum.
 * @param <C> The type of the context given to every call of a handler.
 * @since 11.0.0
 */
public final class StateMachineBuilder<S extends Enum<S>, C>
{
    /** The states, in their declaration order. */
    private final S[] states;
    /** Handlers by state. */
    private final Map<S, StateHandler<S, C>> handlers;
    /** Allowed transitions, {@code from.ordinal() * states.length + to.ordinal()}. */
    private final boolean[] allowed;

    /**
     * Creates a builder with no handler and no allowed transition.
     *
     * @param type The enum of the states, not {@code null}.
     * @throws IllegalArgumentException If the type is {@code null} or not an enum.
     */
    public StateMachineBuilder(Class<S> type)
    {
        super();

        if (type == null || !type.isEnum())
        {
            throw new IllegalArgumentException("State type must be an enum: " + type);
        }
        states = type.getEnumConstants();
        handlers = new EnumMap<>(type);
        allowed = new boolean[states.length * states.length];
    }

    /**
     * Sets the handler of a state.
     *
     * @param state The state, not {@code null}.
     * @param handler The handler of the state, not {@code null}.
     * @return This builder.
     * @throws IllegalArgumentException If an argument is {@code null} or the state already has a handler.
     */
    public StateMachineBuilder<S, C> handler(S state, StateHandler<S, C> handler)
    {
        if (state == null || handler == null)
        {
            throw new IllegalArgumentException("State and handler must not be null: " + state);
        }
        if (handlers.containsKey(state))
        {
            throw new IllegalArgumentException("State already has a handler: " + state);
        }
        handlers.put(state, handler);
        return this;
    }

    /**
     * Allows the change from a state to another, or the re-entry of a state when both are the same. Allowing a
     * transition twice changes nothing.
     *
     * @param from The state left, not {@code null}.
     * @param to The state entered, not {@code null}.
     * @return This builder.
     * @throws IllegalArgumentException If a state is {@code null}.
     */
    public StateMachineBuilder<S, C> allow(S from, S to)
    {
        if (from == null || to == null)
        {
            throw new IllegalArgumentException("Transition states must not be null: " + from + ", " + to);
        }
        allowed[from.ordinal() * states.length + to.ordinal()] = true;
        return this;
    }

    /**
     * Allows every change between two different states. Re-entry stays allowed only where declared with
     * {@link #allow(Enum, Enum)}.
     *
     * @return This builder.
     */
    public StateMachineBuilder<S, C> allowAll()
    {
        for (final S from : states)
        {
            for (final S to : states)
            {
                if (from != to)
                {
                    allowed[from.ordinal() * states.length + to.ordinal()] = true;
                }
            }
        }
        return this;
    }

    /**
     * Builds the machine from the handlers and transitions declared so far.
     *
     * @return The machine, immutable.
     */
    public StateMachine<S, C> build()
    {
        return new StateMachine<>(states.length, new EnumMap<>(handlers), Arrays.copyOf(allowed, allowed.length));
    }
}
