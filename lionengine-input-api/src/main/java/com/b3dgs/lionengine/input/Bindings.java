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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonValue;

/**
 * Binding table: the input codes bound to each action (REQ-IN-001, ADR-0035, ADR-0096).
 *
 * <p>
 * Built in code with {@link BindingsBuilder}, or read from a definition file with {@link #read(JsonValue, List)}. A
 * digital action is down when any of its codes is down. Several codes per action and several actions per code are
 * allowed. Immutable, so one table can serve several {@link InputState}s; rebinding is a new table given to
 * {@link InputState#setBindings(Bindings)}.
 * </p>
 *
 * <p>
 * Definition file ({@link Configuration#FORMAT} {@value #FORMAT}, {@link Configuration#VERSION} {@value #VERSION}):
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.bindings",
 *   "version": 1,
 *   "actions": {
 *     "jump": ["KEY_SPACE", "GAMEPAD_A"],
 *     "fire": ["POINTER_LEFT"],
 *     "pause": []
 *   }
 * }
 * </pre>
 *
 * <p>
 * {@value #ACTIONS} has one member per action the game declares, named by {@link Action#name()}: an array of code names
 * ({@link InputCodes}), empty for an unbound action. A missing action, an unknown action or code name, a code given
 * twice for one action, a code bound to an analog action, an unknown field and a wrong header are refused with a
 * {@link DefinitionException} giving the file, line, column, JSON path and, where it applies, the action name.
 * </p>
 *
 * @since 11.0.0
 */
public final class Bindings
{
    /** Kind of a bindings definition file. */
    public static final String FORMAT = "lionengine.bindings";
    /** Newest version of the bindings definition file. */
    public static final int VERSION = 1;
    /** Member holding the codes of each action. */
    public static final String ACTIONS = "actions";

    /** Error start: code bound twice to one action. */
    static final String ERROR_DUPLICATE = "Code bound twice to the action: ";
    /** Error start: code bound to an analog action. */
    static final String ERROR_ANALOG = "Codes cannot be bound to an analog action yet: ";

    /** No action. */
    private static final int[] NONE = new int[0];

    /**
     * Reads a bindings definition file.
     *
     * @param root The parsed file, from {@link com.b3dgs.lionengine.JsonReader} (never {@code null}).
     * @param actions The actions the game declares, each required in the file (never {@code null}).
     * @return The bindings.
     * @throws IllegalArgumentException If an argument is {@code null}, or two actions share an id or a name.
     * @throws DefinitionException If the file is not a valid bindings file of version 1 for these actions.
     */
    public static Bindings read(JsonValue root, List<Action> actions)
    {
        if (root == null || actions == null)
        {
            throw new IllegalArgumentException("Root and actions must not be null");
        }
        final Configuration file = new Configuration(root.asObject());
        file.checkFormat(FORMAT, VERSION);
        final Configuration table = file.getObject(ACTIONS);
        final BindingsBuilder builder = new BindingsBuilder();
        for (int i = 0; i < actions.size(); i++)
        {
            final Action action = actions.get(i);
            builder.declare(action);
            readCodes(builder, action, table.getArray(action.name()));
        }
        file.checkAllRead();
        return builder.build();
    }

    /**
     * Reads the codes of one action.
     *
     * @param builder The builder, with the action declared.
     * @param action The action.
     * @param names The code names of the action.
     * @throws DefinitionException If a name is not a string or no code, a code is repeated, or the action is analog.
     */
    private static void readCodes(BindingsBuilder builder, Action action, JsonArray names)
    {
        final int count = names.size();
        for (int i = 0; i < count; i++)
        {
            final JsonValue value = names.get(i);
            final String name = value.asString();
            if (!InputCodes.isName(name))
            {
                throw new DefinitionException(InputCodes.ERROR_NAME + name, value, null, action.name());
            }
            if (action.kind() != ActionKind.DIGITAL)
            {
                throw new DefinitionException(ERROR_ANALOG + action.name(), value, null, action.name());
            }
            final int code = InputCodes.getCode(name);
            if (builder.isBound(action, code))
            {
                throw new DefinitionException(ERROR_DUPLICATE + name, value, null, action.name());
            }
            builder.bind(action, code);
        }
    }

    /** Declared actions, in declaration order. */
    private final List<Action> declared;
    /** Declared actions, by id, {@code null} where none. */
    private final Action[] byId;
    /** Codes of each declared action, by id. */
    private final int[][] codesById;
    /** Ids of the actions bound to each code, by code. */
    private final int[][] idsByCode = new int[InputCodes.LIMIT][];

    /**
     * Creates the bindings; built by {@link BindingsBuilder}.
     *
     * @param actions The declared actions, in declaration order, unmodifiable.
     * @param byId The actions by id, owned by these bindings.
     * @param codesById The codes of each action by id, owned by these bindings.
     */
    Bindings(List<Action> actions, Action[] byId, int[][] codesById)
    {
        declared = actions;
        this.byId = byId;
        this.codesById = codesById;
        final int[] counts = new int[InputCodes.LIMIT];
        for (int id = 0; id < byId.length; id++)
        {
            if (byId[id] != null)
            {
                count(counts, codesById[id]);
            }
        }
        for (int code = 0; code < InputCodes.LIMIT; code++)
        {
            idsByCode[code] = counts[code] == 0 ? NONE : new int[counts[code]];
            counts[code] = 0;
        }
        for (int id = 0; id < byId.length; id++)
        {
            if (byId[id] != null)
            {
                index(counts, id);
            }
        }
    }

    /**
     * Returns the declared actions.
     *
     * @return The actions, in declaration order (unmodifiable).
     */
    public List<Action> getActions()
    {
        return declared;
    }

    /**
     * Checks whether an action is declared.
     *
     * @param action The action, may be {@code null}.
     * @return {@code true} if declared here.
     */
    public boolean contains(Action action)
    {
        return action != null && action.id() < byId.length && action.equals(byId[action.id()]);
    }

    /**
     * Returns the codes bound to an action.
     *
     * @param action The declared action.
     * @return A copy of its codes, in binding order (empty if unbound).
     * @throws IllegalArgumentException If the action is not declared here.
     */
    public int[] getCodes(Action action)
    {
        if (!contains(action))
        {
            throw new IllegalArgumentException(InputState.ERROR_UNDECLARED + action);
        }
        return codesById[action.id()].clone();
    }

    /**
     * Returns the size of the tables indexed by action id.
     *
     * @return The largest declared id plus one.
     */
    int getIdLimit()
    {
        return byId.length;
    }

    /**
     * Returns the action of an id.
     *
     * @param id The id, in {@code [0, getIdLimit()[}.
     * @return The action, {@code null} if none has this id.
     */
    Action getAction(int id)
    {
        return byId[id];
    }

    /**
     * Returns the ids of the actions bound to a code, without copy.
     *
     * @param code The code, in {@code [0, InputCodes.LIMIT[}.
     * @return The ids (shared, never modified).
     */
    int[] getActionIds(int code)
    {
        return idsByCode[code];
    }

    /**
     * Counts the actions of each code.
     *
     * @param counts The count per code.
     * @param codes The codes of one action.
     */
    private static void count(int[] counts, int[] codes)
    {
        for (int i = 0; i < codes.length; i++)
        {
            counts[codes[i]]++;
        }
    }

    /**
     * Stores an action id in the table of each of its codes.
     *
     * @param next The next free index per code.
     * @param id The action id.
     */
    private void index(int[] next, int id)
    {
        final int[] codes = codesById[id];
        for (int i = 0; i < codes.length; i++)
        {
            final int code = codes[i];
            idsByCode[code][next[code]] = id;
            next[code]++;
        }
    }
}
