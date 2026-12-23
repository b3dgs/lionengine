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
 * Builds the actions of a game: gives each one the next identifier, from {@code 0}, and keeps their list for
 * {@link Bindings#read(com.b3dgs.lionengine.JsonValue, List)} and {@link BindingsLoader}, so that no action is
 * numbered by hand nor forgotten there (REQ-IN-001, ADR-0472).
 *
 * <p>
 * An object of the game, such as a field of the class that holds its actions: the engine keeps no list of actions of
 * its own, and several sets coexist (ADR-0020).
 * </p>
 *
 * <pre>
 * final class Controls
 * {
 *     private final ActionSet actions = new ActionSet();
 *     final Action jump = actions.digital("jump");
 *     final Action move = actions.analog("move");
 * }
 * </pre>
 *
 * <p>
 * The order of the calls gives the identifiers, so the two sides of a network game or a recording and its replay create
 * the same actions in the same order; the names, not the identifiers, are written in a bindings file. Not thread-safe:
 * used once, at startup.
 * </p>
 *
 * @since 11.0.0
 */
public final class ActionSet
{
    /** Actions, by identifier. */
    private final List<Action> actions = new ArrayList<>();

    /**
     * Creates an empty set.
     */
    public ActionSet()
    {
        super();
    }

    /**
     * Creates the next action of the set, digital: a button, down or up.
     *
     * @param name The action name in bindings files (never {@code null} nor blank), unique in the set.
     * @return The action, of kind {@link ActionKind#DIGITAL}.
     * @throws IllegalArgumentException If the name is {@code null}, blank or already in the set, or the set already has
     *             {@link Action#MAX_ID}{@code  + 1} actions.
     */
    public Action digital(String name)
    {
        return add(name, ActionKind.DIGITAL);
    }

    /**
     * Creates the next action of the set, analog: a value in {@code [-1, 1]}.
     *
     * @param name The action name in bindings files (never {@code null} nor blank), unique in the set.
     * @return The action, of kind {@link ActionKind#ANALOG}.
     * @throws IllegalArgumentException If the name is {@code null}, blank or already in the set, or the set already has
     *             {@link Action#MAX_ID}{@code  + 1} actions.
     */
    public Action analog(String name)
    {
        return add(name, ActionKind.ANALOG);
    }

    /**
     * Returns the actions created until now.
     *
     * @return A copy of the actions, by identifier (unmodifiable).
     */
    public List<Action> getActions()
    {
        return List.copyOf(actions);
    }

    /**
     * Adds an action.
     *
     * @param name The action name.
     * @param kind The action kind.
     * @return The action.
     * @throws IllegalArgumentException If the name is invalid or taken, or the set is full.
     */
    private Action add(String name, ActionKind kind)
    {
        for (int i = 0; i < actions.size(); i++)
        {
            if (actions.get(i).name().equals(name))
            {
                throw new IllegalArgumentException("Action name already in the set: " + name);
            }
        }
        final Action action = new Action(actions.size(), name, kind);
        actions.add(action);
        return action;
    }
}
