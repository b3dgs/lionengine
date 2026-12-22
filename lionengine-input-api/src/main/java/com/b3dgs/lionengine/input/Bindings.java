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

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Schema;

/**
 * Binding table: the input codes bound to each action (REQ-IN-001, REQ-IN-004, ADR-0035, ADR-0096, ADR-0098,
 * ADR-0465).
 *
 * <p>
 * Built in code with {@link BindingsBuilder}, or read from a definition file with {@link #read(JsonValue, List)}; the
 * table a player changed is saved with {@link #write(JsonWriter)} and read again over the default one with {@link
 * #read(JsonValue, Bindings)}. A digital action is down when any of its codes is down. An analog action takes the value
 * of largest magnitude among its bindings: a button gives its sign while held, an axis its value after the dead zone,
 * times its sign. Several codes per action and several actions per code are allowed. Immutable, so one table can serve
 * several {@link InputState}s; rebinding is a new table given to {@link InputState#setBindings(Bindings)}.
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
 *     "move_x": ["-KEY_LEFT", "KEY_RIGHT", "GAMEPAD_AXIS_LEFT_X"],
 *     "move_y": ["-KEY_UP", "KEY_DOWN", { "code": "GAMEPAD_AXIS_LEFT_Y", "deadZone": 0.2 }],
 *     "pause": []
 *   }
 * }
 * </pre>
 *
 * <p>
 * {@value #ACTIONS} has one member per action the game declares, named by {@link Action#name()}: an array of code names
 * ({@link InputCodes}), empty for an unbound action. A leading {@code -} gives the sign {@code -1} to a binding of an
 * analog action. An axis takes {@link #DEFAULT_DEAD_ZONE}, or the dead zone of an object {@code {"code": name,
 * "deadZone": value}} with both members required. A missing action, an unknown action or code name, a code given twice
 * for one action, an axis or a sign {@code -} on a digital action, a dead zone on a button or outside {@code [0, 1)},
 * an unknown field and a wrong header are refused with a {@link DefinitionException} giving the file, line, column,
 * JSON path and, where it applies, the action name.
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
    /** Member holding the code name of a binding object. */
    public static final String CODE = "code";
    /** Member holding the dead zone of a binding object. */
    public static final String DEAD_ZONE = "deadZone";
    /** Dead zone of an axis binding that states none (ADR-0035). */
    public static final double DEFAULT_DEAD_ZONE = 0.15;
    /** Prefix of a code name bound with the sign {@code -1}. */
    public static final String NEGATIVE = "-";

    /** Error start: code bound twice to one action. */
    static final String ERROR_DUPLICATE = "Code bound twice to the action: ";
    /** Error start: axis bound to a digital action. */
    static final String ERROR_AXIS_DIGITAL = "Axes can be bound to analog actions only: ";
    /** Error start: sign -1 on a digital action. */
    static final String ERROR_SIGN_DIGITAL = "A digital action takes the sign 1 only: ";
    /** Error start: invalid sign. */
    static final String ERROR_SIGN = "Sign must be -1 or 1: ";
    /** Error start: dead zone on a button. */
    static final String ERROR_DEAD_ZONE_BUTTON = "Dead zone applies to axes only: ";
    /** Error start: dead zone out of range. */
    static final String ERROR_DEAD_ZONE = "Dead zone must be in [0, 1): ";

    /** Error: an action of the file the game does not declare. */
    private static final String ERROR_UNKNOWN = "Action not declared by the game";
    /** Error: an action of the game the file does not bind. */
    private static final String ERROR_MISSING = "Missing value";

    /** No action. */
    private static final int[] NONE = new int[0];

    /**
     * Returns the schema of the root of a bindings definition file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game. The actions of the file are those the game declares, which the schema cannot
     * state.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return BindingsSchema.SCHEMA;
    }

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
        final JsonObject object = root.asObject();
        return read(new Configuration(object), actions, object);
    }

    /**
     * Reads the bindings a player saved, over the default ones: an action missing from the file, such as one added to
     * the game since the save, takes its bindings in the defaults.
     *
     * <p>
     * An action the file declares takes exactly the codes of the file, none for an empty array. The defaults of a
     * missing action are taken as they are, even when the player gave one of their codes to another action:
     * {@link #getActions(int)} finds the actions that share a code. An action the defaults do not declare is still
     * refused.
     * </p>
     *
     * @param root The parsed file, from {@link com.b3dgs.lionengine.JsonReader} (never {@code null}).
     * @param defaults The default bindings, which declare every action of the game (never {@code null}).
     * @return The bindings of the actions of the defaults, in their order.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws DefinitionException If the file is not a valid bindings file of version 1 for these actions.
     */
    public static Bindings read(JsonValue root, Bindings defaults)
    {
        if (root == null || defaults == null)
        {
            throw new IllegalArgumentException("Root and defaults must not be null");
        }
        final JsonObject object = root.asObject();
        return read(new Configuration(object), defaults.getActions(), object, defaults);
    }

    /**
     * Reads a bindings definition file through its parameters (ADR-0331).
     *
     * @param file The configuration of the file.
     * @param actions The actions the game declares, each required in the file.
     * @param root The object of the file, to locate an error at a binding, {@code null} to locate it at its action.
     * @return The bindings.
     * @throws IllegalArgumentException If two actions share an id or a name.
     * @throws DefinitionException If the file is not a valid bindings file of version 1 for these actions.
     */
    static Bindings read(Configuration file, List<Action> actions, JsonObject root)
    {
        return read(file, actions, root, null);
    }

    /**
     * Reads a bindings definition file through its parameters, over default bindings if any.
     *
     * @param file The configuration of the file.
     * @param actions The actions the game declares.
     * @param root The object of the file, to locate an error at a binding, {@code null} to locate it at its action.
     * @param defaults The bindings of the actions missing from the file, {@code null} to refuse a missing action.
     * @return The bindings.
     * @throws IllegalArgumentException If two actions share an id or a name.
     * @throws DefinitionException If the file is not a valid bindings file of version 1 for these actions.
     */
    private static Bindings read(Configuration file, List<Action> actions, JsonObject root, Bindings defaults)
    {
        BindingsSchema.KIND.read(file);
        BindingsSchema.FILE_VERSION.readInt(file);
        final Map<String, List<Object>> codes = BindingsSchema.ACTIONS.read(file);
        final Configuration table = file.getObject(ACTIONS);
        final BindingsBuilder builder = new BindingsBuilder();
        final Set<String> names = new HashSet<>();
        for (int i = 0; i < actions.size(); i++)
        {
            final Action action = actions.get(i);
            builder.declare(action);
            names.add(action.name());
            if (defaults == null && !codes.containsKey(action.name()))
            {
                throw table.createError(action.name(), ERROR_MISSING);
            }
        }
        for (final String name : codes.keySet())
        {
            if (!names.contains(name))
            {
                throw table.createError(name, ERROR_UNKNOWN);
            }
        }
        for (int i = 0; i < actions.size(); i++)
        {
            final Action action = actions.get(i);
            final List<Object> bindings = codes.get(action.name());
            if (bindings == null)
            {
                builder.copy(defaults, action);
            }
            else
            {
                readCodes(builder, action, bindings, new Locator(root, table, action));
            }
        }
        file.checkAllRead();
        return builder.build();
    }

    /**
     * Reads the codes of one action.
     *
     * @param builder The builder, with the action declared.
     * @param action The action.
     * @param bindings The bindings of the action, read through the parameter: code names or binding objects.
     * @param locator The locator of the errors of the action.
     * @throws DefinitionException If a binding is invalid.
     */
    private static void readCodes(BindingsBuilder builder, Action action, List<Object> bindings, Locator locator)
    {
        final int count = bindings.size();
        for (int i = 0; i < count; i++)
        {
            final Object value = bindings.get(i);
            if (value instanceof final Configuration binding)
            {
                final String name = BindingsSchema.CODE.read(binding);
                final double deadZone = BindingsSchema.DEAD_ZONE.readDouble(binding);
                final int code = getCode(name, locator, i);
                locator.check(BindingsBuilder.checkDeadZone(code, deadZone), i);
                locator.check(builder.checkBinding(action, code, getSign(name)), i);
                builder.bindAxis(action, code, getSign(name), deadZone);
            }
            else
            {
                final String name = (String) value;
                final int code = getCode(name, locator, i);
                locator.check(builder.checkBinding(action, code, getSign(name)), i);
                builder.bindCode(action, code, getSign(name));
            }
        }
    }

    /**
     * Returns the code of a code name with an optional sign prefix.
     *
     * @param name The name, such as {@code -KEY_LEFT}.
     * @param locator The locator of the errors of the action.
     * @param index The index of the binding in the action.
     * @return The code.
     * @throws DefinitionException If it names no code.
     */
    private static int getCode(String name, Locator locator, int index)
    {
        String code = name;
        if (name.startsWith(NEGATIVE))
        {
            code = name.substring(NEGATIVE.length());
        }
        locator.check(InputCodes.isName(code) ? null : InputCodes.ERROR_NAME + code, index);
        return InputCodes.getCode(code);
    }

    /**
     * Returns the sign of a code name with an optional sign prefix.
     *
     * @param name The name, such as {@code -KEY_LEFT}.
     * @return {@code -1} with the prefix {@link #NEGATIVE}, {@code 1} without.
     */
    private static int getSign(String name)
    {
        return name.startsWith(NEGATIVE) ? -1 : 1;
    }

    /** Declared actions, in declaration order. */
    private final List<Action> declared;
    /** Declared actions, by id, {@code null} where none. */
    private final Action[] byId;
    /** Codes of each declared action, by id. */
    private final int[][] codesById;
    /** Sign of each code of each declared action, by id, parallel to {@link #codesById}. */
    private final int[][] signsById;
    /** Dead zone of each code of each declared action, by id, parallel to {@link #codesById}. */
    private final double[][] deadZonesById;
    /** Ids of the actions bound to each code, by code. */
    private final int[][] idsByCode = new int[InputCodes.LIMIT][];

    /**
     * Creates the bindings; built by {@link BindingsBuilder}.
     *
     * @param actions The declared actions, in declaration order, unmodifiable.
     * @param byId The actions by id, owned by these bindings.
     * @param codesById The codes of each action by id, owned by these bindings.
     * @param signsById The sign of each code of each action by id, owned by these bindings.
     * @param deadZonesById The dead zone of each code of each action by id, owned by these bindings.
     */
    Bindings(List<Action> actions, Action[] byId, int[][] codesById, int[][] signsById, double[][] deadZonesById)
    {
        declared = actions;
        this.byId = byId;
        this.codesById = codesById;
        this.signsById = signsById;
        this.deadZonesById = deadZonesById;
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
     * Returns the actions bound to a code, for example to warn a player who gives one key to two actions.
     *
     * @param code The input code, such as {@link Key#SPACE}.
     * @return The actions, by increasing id, empty if the code is free (unmodifiable, created at each call).
     * @throws IllegalArgumentException If the code is not defined.
     */
    public List<Action> getActions(int code)
    {
        InputCodes.checkCode(code);
        final int[] ids = idsByCode[code];
        final Action[] actions = new Action[ids.length];
        for (int i = 0; i < ids.length; i++)
        {
            actions[i] = byId[ids[i]];
        }
        return List.of(actions);
    }

    /**
     * Writes these bindings as a bindings definition file, which {@link #read(JsonValue, List)} and
     * {@link #read(JsonValue, Bindings)} read back to the same table: the actions in declaration order, each with its
     * codes in binding order, their sign, and their dead zone when it is not {@link #DEFAULT_DEAD_ZONE}.
     *
     * <p>
     * Writes one object where the writer expects a value: a whole document, or the value of a member of a larger one.
     * </p>
     *
     * @param writer The writer (never {@code null}), at a place that takes a value.
     * @throws IllegalArgumentException If {@code writer} is {@code null}.
     * @throws IllegalStateException If the writer does not take a value there.
     */
    public void write(JsonWriter writer)
    {
        if (writer == null)
        {
            throw new IllegalArgumentException("Writer must not be null");
        }
        writer.beginObject().name(Configuration.FORMAT).value(FORMAT).name(Configuration.VERSION).value(VERSION);
        writer.name(ACTIONS).beginObject();
        for (int i = 0; i < declared.size(); i++)
        {
            final Action action = declared.get(i);
            writer.name(action.name()).beginArray();
            for (int index = 0; index < codesById[action.id()].length; index++)
            {
                write(writer, action.id(), index);
            }
            writer.endArray();
        }
        writer.endObject().endObject();
    }

    /**
     * Writes one binding: its code name with its sign, in an object with its dead zone when it is not the default one.
     *
     * @param writer The writer.
     * @param id The action id.
     * @param index The index of the binding in the action.
     */
    private void write(JsonWriter writer, int id, int index)
    {
        final String name = InputCodes.getName(codesById[id][index]);
        final String signed = signsById[id][index] < 0 ? NEGATIVE + name : name;
        final double deadZone = deadZonesById[id][index];
        if (Double.compare(deadZone, DEFAULT_DEAD_ZONE) == 0)
        {
            writer.value(signed);
        }
        else
        {
            writer.beginObject().name(CODE).value(signed).name(DEAD_ZONE).value(deadZone).endObject();
        }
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
     * Returns the codes of a declared action, without copy.
     *
     * @param id The id of a declared action.
     * @return The codes, in binding order (shared, never modified).
     */
    int[] codesOf(int id)
    {
        return codesById[id];
    }

    /**
     * Returns the signs of the codes of a declared action, without copy.
     *
     * @param id The id of a declared action.
     * @return The signs, parallel to {@link #codesOf(int)} (shared, never modified).
     */
    int[] signsOf(int id)
    {
        return signsById[id];
    }

    /**
     * Returns the dead zones of the codes of a declared action, without copy.
     *
     * @param id The id of a declared action.
     * @return The dead zones, parallel to {@link #codesOf(int)}, {@link #DEFAULT_DEAD_ZONE} for a button (shared, never
     *         modified).
     */
    double[] deadZonesOf(int id)
    {
        return deadZonesById[id];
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

    /**
     * Locates the errors of the bindings of one action: at the binding in the file, or at the action when the file
     * object is not available.
     */
    private static final class Locator
    {
        /** The object of the file, {@code null} if not available. */
        private final JsonObject root;
        /** The configuration of the actions, to locate an error at an action. */
        private final Configuration table;
        /** The action. */
        private final Action action;

        /**
         * Creates a locator.
         *
         * @param root The object of the file, {@code null} to locate at the action.
         * @param table The configuration of the actions.
         * @param action The action.
         */
        Locator(JsonObject root, Configuration table, Action action)
        {
            this.root = root;
            this.table = table;
            this.action = action;
        }

        /**
         * Throws the error of a binding, if any.
         *
         * @param error The error message, {@code null} if none.
         * @param index The index of the binding in the action.
         * @throws DefinitionException If {@code error} is not {@code null}.
         */
        void check(String error, int index)
        {
            if (error != null)
            {
                if (root == null)
                {
                    throw table.createError(action.name(), error);
                }
                final JsonValue value = root.get(ACTIONS).asObject().get(action.name()).asArray().get(index);
                throw new DefinitionException(error, value, null, action.name());
            }
        }
    }
}
