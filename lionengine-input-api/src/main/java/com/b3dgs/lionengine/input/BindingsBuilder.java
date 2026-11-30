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
package com.b3dgs.lionengine.input;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds {@link Bindings} in code: declares the actions and binds input codes to them (REQ-IN-001, ADR-0035,
 * ADR-0096).
 *
 * <p>
 * An action may have several codes and a code may serve several actions. Binding a code declares its action. Errors
 * are reported at the call that makes them. Not thread-safe; one builder per bindings, usually at startup.
 * </p>
 *
 * @since 11.0.0
 */
public final class BindingsBuilder
{
    /** Initial capacity of the codes of an action. */
    private static final int CODES_CAPACITY = 4;

    /** Declared actions, by id, {@code null} where none. */
    private final Action[] actions = new Action[Action.MAX_ID + 1];
    /** Codes of each declared action, by id, the first {@link #counts} entries used. */
    private final int[][] codes = new int[Action.MAX_ID + 1][];
    /** Number of codes of each declared action, by id. */
    private final int[] counts = new int[Action.MAX_ID + 1];
    /** Declared actions, in declaration order. */
    private final List<Action> order = new ArrayList<>();

    /**
     * Creates an empty builder.
     */
    public BindingsBuilder()
    {
        super();
    }

    /**
     * Declares an action, bound to no code yet. Declaring the same action again does nothing.
     *
     * @param action The action (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the action is {@code null}, or another action of the same id or name is
     *             declared.
     */
    public BindingsBuilder declare(Action action)
    {
        if (action == null)
        {
            throw new IllegalArgumentException("Action must not be null");
        }
        final int id = action.id();
        final Action declared = actions[id];
        if (declared == null)
        {
            checkName(action);
            actions[id] = action;
            codes[id] = new int[CODES_CAPACITY];
            order.add(action);
        }
        else if (!declared.equals(action))
        {
            throw new IllegalArgumentException("Action id " + id + " already declared by " + declared);
        }
        return this;
    }

    /**
     * Binds a code to an action, declaring the action if needed.
     *
     * @param action The action, digital (never {@code null}).
     * @param code The input code, such as {@link Key#SPACE}.
     * @return This builder.
     * @throws IllegalArgumentException If the action cannot be declared ({@link #declare(Action)}), is
     *             {@link ActionKind#ANALOG} (ADR-0096), the code is not defined, or is already bound to this action.
     */
    public BindingsBuilder bind(Action action, int code)
    {
        declare(action);
        InputCodes.checkCode(code);
        if (action.kind() != ActionKind.DIGITAL)
        {
            throw new IllegalArgumentException(Bindings.ERROR_ANALOG + action.name());
        }
        if (isBound(action, code))
        {
            throw new IllegalArgumentException(Bindings.ERROR_DUPLICATE + InputCodes.getName(code));
        }
        final int id = action.id();
        if (counts[id] == codes[id].length)
        {
            final int[] grown = new int[counts[id] * 2];
            System.arraycopy(codes[id], 0, grown, 0, counts[id]);
            codes[id] = grown;
        }
        codes[id][counts[id]] = code;
        counts[id]++;
        return this;
    }

    /**
     * Creates the bindings. The builder can be changed and used again afterwards: the bindings keep their own copy.
     *
     * @return The bindings of the declared actions.
     */
    public Bindings build()
    {
        final Action[] byId = new Action[maxId() + 1];
        final int[][] codesById = new int[byId.length][];
        for (int i = 0; i < order.size(); i++)
        {
            final int id = order.get(i).id();
            byId[id] = actions[id];
            codesById[id] = new int[counts[id]];
            System.arraycopy(codes[id], 0, codesById[id], 0, counts[id]);
        }
        return new Bindings(List.copyOf(order), byId, codesById);
    }

    /**
     * Checks whether a code is bound to a declared action.
     *
     * @param action The declared action.
     * @param code The code.
     * @return {@code true} if bound.
     */
    boolean isBound(Action action, int code)
    {
        final int id = action.id();
        final int[] bound = codes[id];
        boolean found = false;
        for (int i = 0; i < counts[id] && !found; i++)
        {
            found = bound[i] == code;
        }
        return found;
    }

    /**
     * Checks that no other declared action has the name of an action.
     *
     * @param action The action to declare.
     * @throws IllegalArgumentException If the name is taken.
     */
    private void checkName(Action action)
    {
        for (int i = 0; i < order.size(); i++)
        {
            if (order.get(i).name().equals(action.name()))
            {
                throw new IllegalArgumentException("Action name already declared: " + action.name());
            }
        }
    }

    /**
     * Returns the largest declared id.
     *
     * @return The largest id, {@code -1} if no action is declared.
     */
    private int maxId()
    {
        int max = -1;
        for (int i = 0; i < order.size(); i++)
        {
            max = Math.max(max, order.get(i).id());
        }
        return max;
    }
}
