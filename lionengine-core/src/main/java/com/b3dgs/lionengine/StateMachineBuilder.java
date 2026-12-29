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
 * same state twice.
 * </p>
 *
 * <p>
 * A state may hold others, with {@link #nest(Enum, Enum)}: what they share is then written once, a handler that runs in
 * all of them and the transitions that leave any of them (ADR-0588). A transition allowed from a state is allowed from
 * every state it holds, at any depth, but the re-entry of one of these, which it declares itself. A transition to a
 * state that holds others enters the first one nested in it.
 * </p>
 *
 * <p>
 * The builder may go on after {@link #build()}: the machines it built do not change. Not
 * thread-safe; one builder per thread.
 * </p>
 *
 * @param <S> The type of the states, an enum.
 * @param <C> The type of the context given to every call of a handler.
 * @since 11.0.0
 */
public final class StateMachineBuilder<S extends Enum<S>, C>
{
    /** Separator of the two states in a message. */
    private static final String SEPARATOR = ", ";

    /** The states, in their declaration order. */
    private final S[] states;
    /** Handlers by state. */
    private final Map<S, StateHandler<S, C>> handlers;
    /** Declared transitions, {@code from.ordinal() * states.length + to.ordinal()}. */
    private final boolean[] allowed;
    /** The state that holds each nested state. */
    private final Map<S, S> parents;
    /** The first state nested in each state that holds others. */
    private final Map<S, S> initials;
    /** {@code true} if every change between two different states is allowed. */
    private boolean all;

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
        parents = new EnumMap<>(type);
        initials = new EnumMap<>(type);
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
     * Nests a state in another, which may be nested in a third one. The first state nested in a state is the one
     * entered when a change, a request or a start names the state that holds it.
     *
     * @param parent The state that holds the other, not {@code null}.
     * @param child The state held, not {@code null}, held by no state yet.
     * @return This builder.
     * @throws IllegalArgumentException If a state is {@code null}, the child is already nested, or it is the parent or
     *             holds it.
     */
    public StateMachineBuilder<S, C> nest(S parent, S child)
    {
        if (parent == null || child == null)
        {
            throw new IllegalArgumentException("Nested states must not be null: " + parent + SEPARATOR + child);
        }
        if (parents.containsKey(child))
        {
            throw new IllegalArgumentException("State already nested: " + child);
        }
        if (holds(child, parent))
        {
            throw new IllegalArgumentException("State nested in itself: " + child);
        }
        parents.put(child, parent);
        initials.putIfAbsent(parent, child);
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
            throw new IllegalArgumentException("Transition states must not be null: " + from + SEPARATOR + to);
        }
        allowed[from.ordinal() * states.length + to.ordinal()] = true;
        return this;
    }

    /**
     * Allows every change between two different states. Re-entry stays allowed only where declared with
     * {@link #allow(Enum, Enum)}, and so does the change from a state to one that holds it, which enters it again.
     *
     * @return This builder.
     */
    public StateMachineBuilder<S, C> allowAll()
    {
        all = true;
        return this;
    }

    /**
     * Builds the machine from the handlers, the nested states and the transitions declared so far.
     *
     * @return The machine, immutable.
     */
    public StateMachine<S, C> build()
    {
        final boolean[] transitions = new boolean[allowed.length];
        for (final S from : states)
        {
            for (final S to : states)
            {
                transitions[from.ordinal() * states.length + to.ordinal()] = isAllowed(from, to);
            }
        }
        return new StateMachine<>(new EnumMap<>(handlers), new StateTree<>(states, parents, initials), transitions);
    }

    /**
     * Returns whether a state holds another, at any depth, or is the same.
     *
     * @param holder The state that may hold the other.
     * @param state The other state.
     * @return {@code true} if it does.
     */
    private boolean holds(S holder, S state)
    {
        S current = state;
        while (current != null && !current.equals(holder))
        {
            current = parents.get(current);
        }
        return current != null;
    }

    /**
     * Returns whether a transition is declared from a state or from one that holds it, the entered state being the last
     * one looked at: what is declared above it says nothing of its re-entry.
     *
     * @param from The state left.
     * @param to The state entered.
     * @return {@code true} if the machine allows it.
     */
    private boolean isAllowed(S from, S to)
    {
        boolean found = all && !holds(to, from);
        S current = from;
        while (current != null && !found)
        {
            found = allowed[current.ordinal() * states.length + to.ordinal()];
            current = current.equals(to) ? null : parents.get(current);
        }
        return found;
    }
}
