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
import java.util.Arrays;
import java.util.List;

/**
 * Builds {@link Bindings} in code: declares the actions and binds input codes to them (REQ-IN-001, REQ-IN-004,
 * ADR-0035, ADR-0096, ADR-0098).
 *
 * <p>
 * An action may have several codes and a code may serve several actions. Binding a code declares its action. A digital
 * action takes buttons; an analog action takes buttons, each with a sign ({@code -1} or {@code 1}, the value it gives
 * while held), and axes ({@link GamepadAxis}), each with a sign that inverts it when {@code -1} and a dead zone
 * (default {@link Bindings#DEFAULT_DEAD_ZONE}). Errors are reported at the call that makes them. Not thread-safe; one
 * builder per bindings, usually at startup.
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
    /** Sign of each code of each declared action, by id, parallel to {@link #codes}. */
    private final int[][] signs = new int[Action.MAX_ID + 1][];
    /** Dead zone of each code of each declared action, by id, parallel to {@link #codes}. */
    private final double[][] deadZones = new double[Action.MAX_ID + 1][];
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
            signs[id] = new int[CODES_CAPACITY];
            deadZones[id] = new double[CODES_CAPACITY];
            order.add(action);
        }
        else if (!declared.equals(action))
        {
            throw new IllegalArgumentException("Action id " + id + " already declared by " + declared);
        }
        return this;
    }

    /**
     * Binds a code to an action with the sign {@code 1}, declaring the action if needed: a button to a digital action,
     * a button or an axis to an analog action (an axis with {@link Bindings#DEFAULT_DEAD_ZONE}).
     *
     * @param action The action (never {@code null}).
     * @param code The input code, such as {@link Key#SPACE} or {@link GamepadAxis#LEFT_X}.
     * @return This builder.
     * @throws IllegalArgumentException If the action cannot be declared ({@link #declare(Action)}), the code is not
     *             defined, is an axis and the action digital, or is already bound to this action.
     */
    public BindingsBuilder bind(Action action, int code)
    {
        return bind(action, code, 1);
    }

    /**
     * Binds a code to an action with a sign, declaring the action if needed. For an analog action, a button gives the
     * sign while held and an axis is multiplied by it (with {@link Bindings#DEFAULT_DEAD_ZONE}); a digital action takes
     * the sign {@code 1} only.
     *
     * @param action The action (never {@code null}).
     * @param code The input code, such as {@link Key#LEFT} or {@link GamepadAxis#LEFT_Y}.
     * @param sign {@code -1} or {@code 1}.
     * @return This builder.
     * @throws IllegalArgumentException If the action cannot be declared ({@link #declare(Action)}), the code is not
     *             defined, is an axis and the action digital, is already bound to this action, the sign is not
     *             {@code -1} or {@code 1}, or is {@code -1} and the action digital.
     */
    public BindingsBuilder bind(Action action, int code, int sign)
    {
        declare(action);
        InputCodes.checkCode(code);
        throwIfError(checkBinding(action, code, sign));
        add(action.id(), code, sign, Bindings.DEFAULT_DEAD_ZONE);
        return this;
    }

    /**
     * Binds an axis to an analog action with a sign and a dead zone, declaring the action if needed.
     *
     * <p>
     * A stick axis takes the radial dead zone of its stick: below it the magnitude of the stick is {@code 0}, above it
     * the magnitude is rescaled from {@code [deadZone, 1]} to {@code [0, 1]}. A trigger takes it on its own value.
     * </p>
     *
     * @param action The action, analog (never {@code null}).
     * @param axis The axis code, such as {@link GamepadAxis#LEFT_X}.
     * @param sign {@code -1} to invert the axis, or {@code 1}.
     * @param deadZone The dead zone, in {@code [0, 1)}.
     * @return This builder.
     * @throws IllegalArgumentException If the action cannot be declared ({@link #declare(Action)}), is digital, the
     *             code is not an axis or is already bound to this action, the sign is not {@code -1} or {@code 1}, or
     *             the dead zone is outside {@code [0, 1)}.
     */
    public BindingsBuilder bind(Action action, int axis, int sign, double deadZone)
    {
        declare(action);
        InputCodes.checkCode(axis);
        throwIfError(checkDeadZone(axis, deadZone));
        throwIfError(checkBinding(action, axis, sign));
        add(action.id(), axis, sign, deadZone);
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
        final int[][] signsById = new int[byId.length][];
        final double[][] deadZonesById = new double[byId.length][];
        for (int i = 0; i < order.size(); i++)
        {
            final int id = order.get(i).id();
            byId[id] = actions[id];
            codesById[id] = Arrays.copyOf(codes[id], counts[id]);
            signsById[id] = Arrays.copyOf(signs[id], counts[id]);
            deadZonesById[id] = Arrays.copyOf(deadZones[id], counts[id]);
        }
        return new Bindings(List.copyOf(order), byId, codesById, signsById, deadZonesById);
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
     * Checks the dead zone of a binding.
     *
     * @param code A defined code.
     * @param deadZone The dead zone.
     * @return The error message, {@code null} if the code is an axis and the dead zone in {@code [0, 1)}.
     */
    static String checkDeadZone(int code, double deadZone)
    {
        String error = null;
        if (!InputCodes.isAxis(code))
        {
            error = Bindings.ERROR_DEAD_ZONE_BUTTON + InputCodes.getName(code);
        }
        else if (Double.isNaN(deadZone) || deadZone < 0.0 || deadZone >= 1.0)
        {
            error = Bindings.ERROR_DEAD_ZONE + deadZone;
        }
        return error;
    }

    /**
     * Checks a binding of a defined code to a declared action.
     *
     * @param action The declared action.
     * @param code A defined code.
     * @param sign The sign.
     * @return The error message, {@code null} if the binding is valid: the sign is {@code -1} or {@code 1}, an axis or
     *         the sign {@code -1} only on an analog action, and the code not yet bound to the action.
     */
    String checkBinding(Action action, int code, int sign)
    {
        String error = null;
        if (sign != 1 && sign != -1)
        {
            error = Bindings.ERROR_SIGN + sign;
        }
        else if (action.kind() == ActionKind.DIGITAL && InputCodes.isAxis(code))
        {
            error = Bindings.ERROR_AXIS_DIGITAL + action.name();
        }
        else if (action.kind() == ActionKind.DIGITAL && sign != 1)
        {
            error = Bindings.ERROR_SIGN_DIGITAL + action.name();
        }
        else if (isBound(action, code))
        {
            error = Bindings.ERROR_DUPLICATE + InputCodes.getName(code);
        }
        return error;
    }

    /**
     * Throws an error message, if any.
     *
     * @param error The message, {@code null} if none.
     * @throws IllegalArgumentException If {@code error} is not {@code null}.
     */
    private static void throwIfError(String error)
    {
        if (error != null)
        {
            throw new IllegalArgumentException(error);
        }
    }

    /**
     * Adds a checked binding to a declared action, growing its tables if needed.
     *
     * @param id The action id.
     * @param code The code.
     * @param sign The sign.
     * @param deadZone The dead zone.
     */
    private void add(int id, int code, int sign, double deadZone)
    {
        if (counts[id] == codes[id].length)
        {
            final int length = counts[id] * 2;
            codes[id] = Arrays.copyOf(codes[id], length);
            signs[id] = Arrays.copyOf(signs[id], length);
            deadZones[id] = Arrays.copyOf(deadZones[id], length);
        }
        codes[id][counts[id]] = code;
        signs[id][counts[id]] = sign;
        deadZones[id][counts[id]] = deadZone;
        counts[id]++;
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
