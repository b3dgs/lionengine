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

/**
 * An input action declared by the game, such as "jump" or "fire": game logic reads actions, never devices
 * (REQ-IN-001, ADR-0035, ADR-0096).
 *
 * <p>
 * The {@code id} indexes the per-action tables of {@link Bindings} and {@link InputState}: keep ids small and dense,
 * from 0. The {@code name} is the member of the action in a bindings file. Within one {@link Bindings}, ids and names
 * are unique. {@link #digital(int, String)} and {@link #analog(int, String)} create one. Immutable.
 * </p>
 *
 * @param id The action id, in {@code [0, MAX_ID]}.
 * @param name The action name in bindings files (never {@code null} nor blank).
 * @param kind The action kind (never {@code null}).
 * @since 11.0.0
 */
public record Action(int id, String name, ActionKind kind)
{
    /** Largest action id. */
    public static final int MAX_ID = 255;

    /**
     * Creates a digital action: a button, down or up.
     *
     * @param id The action id, in {@code [0, MAX_ID]}.
     * @param name The action name in bindings files (never {@code null} nor blank).
     * @return The action, of kind {@link ActionKind#DIGITAL}.
     * @throws IllegalArgumentException If an argument is invalid.
     */
    public static Action digital(int id, String name)
    {
        return new Action(id, name, ActionKind.DIGITAL);
    }

    /**
     * Creates an analog action: a value in {@code [-1, 1]}.
     *
     * @param id The action id, in {@code [0, MAX_ID]}.
     * @param name The action name in bindings files (never {@code null} nor blank).
     * @return The action, of kind {@link ActionKind#ANALOG}.
     * @throws IllegalArgumentException If an argument is invalid.
     */
    public static Action analog(int id, String name)
    {
        return new Action(id, name, ActionKind.ANALOG);
    }

    /**
     * Creates an action.
     *
     * @param id The action id, in {@code [0, MAX_ID]}.
     * @param name The action name in bindings files (never {@code null} nor blank).
     * @param kind The action kind (never {@code null}).
     * @throws IllegalArgumentException If an argument is invalid.
     */
    public Action
    {
        if (id < 0 || id > MAX_ID)
        {
            throw new IllegalArgumentException("Action id outside [0, " + MAX_ID + "]: " + id);
        }
        if (name == null || name.isBlank())
        {
            throw new IllegalArgumentException("Action name must not be null nor blank: " + name);
        }
        if (kind == null)
        {
            throw new IllegalArgumentException("Action kind must not be null");
        }
    }
}
