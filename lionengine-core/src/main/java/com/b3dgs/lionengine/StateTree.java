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
 * Which state of a {@link StateMachine} holds which (ADR-0588). Immutable; no call allocates.
 *
 * @param <S> The type of the states, an enum.
 */
final class StateTree<S extends Enum<S>>
{
    /** The state that holds each nested state. */
    private final Map<S, S> parents;
    /** The state entered in each state that holds others. */
    private final Map<S, S> initials;
    /** The number of states that hold each state. */
    private final int[] levels;
    /** The largest number of states that hold a state. */
    private final int depth;

    /**
     * Creates the tree.
     *
     * @param states The states, in their declaration order.
     * @param parents The state that holds each nested state, without cycle, copied.
     * @param initials The state entered in each state that holds others, copied.
     */
    StateTree(S[] states, Map<S, S> parents, Map<S, S> initials)
    {
        super();

        this.parents = new EnumMap<>(parents);
        this.initials = new EnumMap<>(initials);
        levels = new int[states.length];
        int deepest = 0;
        for (final S state : states)
        {
            S parent = parents.get(state);
            while (parent != null)
            {
                levels[state.ordinal()]++;
                parent = parents.get(parent);
            }
            deepest = Math.max(deepest, levels[state.ordinal()]);
        }
        depth = deepest;
    }

    /**
     * Returns the number of states.
     *
     * @return The states of the enum, nested or not.
     */
    int size()
    {
        return levels.length;
    }

    /**
     * Returns the state that directly holds another.
     *
     * @param state The state.
     * @return The state that holds it, {@code null} if none.
     */
    S getParent(S state)
    {
        return parents.get(state);
    }

    /**
     * Returns the state entered when a state is named: itself, or the first one nested in it, down to one that holds
     * no other.
     *
     * @param state The state named.
     * @return The state entered.
     */
    S getEntered(S state)
    {
        S entered = state;
        S next = initials.get(state);
        while (next != null)
        {
            entered = next;
            next = initials.get(next);
        }
        return entered;
    }

    /**
     * Returns whether a state holds another, at any depth, or is the same.
     *
     * @param holder The state that may hold the other.
     * @param state The other state.
     * @return {@code true} if it does.
     */
    boolean holds(S holder, S state)
    {
        S current = state;
        while (current != null && !current.equals(holder))
        {
            current = parents.get(current);
        }
        return current != null;
    }

    /**
     * Returns the innermost state kept by a change: it holds the state left and, strictly, the state named.
     *
     * @param from The state left.
     * @param to The state named by the change.
     * @return The state kept, {@code null} if none.
     */
    S getKept(S from, S to)
    {
        S kept = parents.get(to);
        while (kept != null && !holds(kept, from))
        {
            kept = parents.get(kept);
        }
        return kept;
    }

    /**
     * Returns the number of states that hold a state.
     *
     * @param state The state.
     * @return The number, {@code 0} for a state nested in none.
     */
    int getLevel(S state)
    {
        return levels[state.ordinal()];
    }

    /**
     * Returns the largest number of states that hold a state.
     *
     * @return The number, {@code 0} without nested states.
     */
    int getDepth()
    {
        return depth;
    }
}
